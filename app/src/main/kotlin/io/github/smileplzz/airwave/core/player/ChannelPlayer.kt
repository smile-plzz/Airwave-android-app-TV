package io.github.smileplzz.airwave.core.player

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.smileplzz.airwave.core.network.NetworkMonitor
import io.github.smileplzz.airwave.core.network.StreamClient
import io.github.smileplzz.airwave.core.preferences.MaxQuality
import io.github.smileplzz.airwave.domain.model.Channel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data object Loading : PlaybackState
    data object Buffering : PlaybackState
    data object Playing : PlaybackState
    data object Paused : PlaybackState
    data class Recovering(val attempt: Int) : PlaybackState
    data object SwitchingFeed : PlaybackState
    data object WaitingForNetwork : PlaybackState
    data class Failed(val problem: PlaybackProblem) : PlaybackState
}

data class TrackOption(val label: String, val selected: Boolean, val group: Tracks.Group, val index: Int)

data class TrackOptions(
    val audio: List<TrackOption> = emptyList(),
    val subtitles: List<TrackOption> = emptyList(),
    val hasVideo: Boolean = true,
)

/** Outcomes worth remembering about a feed. */
interface PlaybackListener {
    fun onStarted(feed: Channel, startupMs: Long)
    fun onFailed(feed: Channel)
}

/**
 * One reusable ExoPlayer plus the recovery rules around it.
 * All methods must be called on the main thread.
 */
@OptIn(UnstableApi::class)
class ChannelPlayer private constructor(
    context: Context,
    private val httpClient: OkHttpClient,
    private val network: NetworkMonitor,
    private val scope: CoroutineScope,
    private val listener: PlaybackListener,
) : Player.Listener {

    class Factory @Inject constructor(
        @param:ApplicationContext private val context: Context,
        @param:StreamClient private val httpClient: OkHttpClient,
        private val network: NetworkMonitor,
    ) {
        fun create(scope: CoroutineScope, listener: PlaybackListener) =
            ChannelPlayer(context, httpClient, network, scope, listener)
    }

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 40_000, 1_000, 3_000)
                .build(),
        )
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    val state = _state.asStateFlow()

    private val _tracks = MutableStateFlow(TrackOptions())
    val tracks = _tracks.asStateFlow()

    private val policy = RecoveryPolicy()
    private var feeds: List<Channel> = emptyList()
    private var feedIndex = 0
    private var assumeHls = false
    private var startedAt = 0L
    private var reportedStart = false
    private var watchdog: Job? = null
    private var recovery: Job? = null
    private var stability: Job? = null
    private var stopped = false

    private val feed: Channel? get() = feeds.getOrNull(feedIndex)

    init {
        player.addListener(this)
    }

    fun setMaxQuality(quality: MaxQuality) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, quality.height ?: Int.MAX_VALUE)
            .build()
    }

    /** Stops the current stream at once and shows [PlaybackState.Loading], before [play] is called. */
    fun prepareToSwitch() {
        cancelJobs()
        player.stop()
        _state.value = PlaybackState.Loading
    }

    fun play(channel: Channel, otherFeeds: List<Channel>) {
        cancelJobs()
        feeds = listOf(channel) + otherFeeds
        feedIndex = 0
        policy.start(otherFeeds.size)
        // Track choices belong to the previous channel; the quality limit is kept.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        player.playWhenReady = true
        load(PlaybackState.Loading)
    }

    fun retry() {
        val current = feeds.firstOrNull() ?: return
        play(current, feeds.drop(1))
    }

    fun togglePause() {
        when {
            _state.value is PlaybackState.Failed -> retry()
            player.playWhenReady -> player.pause()
            else -> {
                // Resuming live television should be live again, not minutes behind.
                if (player.isCurrentMediaItemLive && !player.isCurrentMediaItemSeekable) player.seekToDefaultPosition()
                player.play()
            }
        }
    }

    /** Moves within the live window. Returns false when the stream has none. */
    fun seekBy(deltaMs: Long): Boolean {
        if (!player.isCurrentMediaItemSeekable || player.playbackState != Player.STATE_READY) return false
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: return false
        if (duration < MIN_SEEKABLE_WINDOW_MS) return false
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0, duration))
        return true
    }

    fun selectAudio(option: TrackOption) = select(C.TRACK_TYPE_AUDIO, option)

    /** Null turns subtitles off. */
    fun selectSubtitles(option: TrackOption?) = select(C.TRACK_TYPE_TEXT, option)

    private fun select(type: Int, option: TrackOption?) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(type)
            .setTrackTypeDisabled(type, option == null)
            .apply { option?.let { addOverride(TrackSelectionOverride(it.group.mediaTrackGroup, it.index)) } }
            .build()
    }

    /** The app left the screen: free the decoder and the connection. */
    fun onStop() {
        stopped = true
        cancelJobs()
        player.stop()
    }

    /** The app is back: rejoin the live stream. */
    fun onStart() {
        if (!stopped) return
        stopped = false
        if (feed != null && _state.value !is PlaybackState.Failed) {
            player.playWhenReady = true
            load(PlaybackState.Loading)
        }
    }

    fun release() {
        cancelJobs()
        player.removeListener(this)
        player.release()
    }

    private fun load(state: PlaybackState) {
        val current = feed ?: return
        _state.value = state
        reportedStart = false
        startedAt = SystemClock.elapsedRealtime()

        val headers = buildMap { current.referrer?.let { put("Referer", it) } }
        val http = OkHttpDataSource.Factory(httpClient)
            .setUserAgent(current.userAgent ?: DEFAULT_USER_AGENT)
            .setDefaultRequestProperties(headers)
        val item = MediaItem.Builder()
            .setUri(current.streamUrl)
            .apply { if (assumeHls) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()
        player.setMediaSource(DefaultMediaSourceFactory(http).createMediaSource(item))
        player.prepare()
        watch(STARTUP_TIMEOUT_MS)
    }

    private fun watch(timeoutMs: Long) {
        watchdog?.cancel()
        watchdog = scope.launch {
            delay(timeoutMs)
            fail(if (network.isOnline) PlaybackProblem.TIMEOUT else PlaybackProblem.OFFLINE)
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) = update()

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = update()

    private fun update() {
        when (player.playbackState) {
            Player.STATE_BUFFERING -> if (reportedStart) {
                stability?.cancel()
                _state.value = PlaybackState.Buffering
                watch(STALL_TIMEOUT_MS)
            }
            Player.STATE_READY -> {
                watchdog?.cancel()
                _state.value = if (player.playWhenReady) PlaybackState.Playing else PlaybackState.Paused
                val current = feed
                if (!reportedStart && current != null) {
                    reportedStart = true
                    listener.onStarted(current, SystemClock.elapsedRealtime() - startedAt)
                }
                if (stability?.isActive != true) {
                    stability = scope.launch {
                        delay(STABLE_AFTER_MS)
                        policy.onStable()
                    }
                }
            }
            // A live stream that "ends" has been cut off by the server.
            Player.STATE_ENDED -> fail(PlaybackProblem.UNREACHABLE)
            Player.STATE_IDLE -> Unit
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            player.seekToDefaultPosition()
            player.prepare()
            return
        }
        // Many playlist URLs hide an HLS stream behind a path with no extension.
        if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && !assumeHls) {
            assumeHls = true
            load(_state.value)
            return
        }
        fail(classify(error))
    }

    private fun classify(error: PlaybackException): PlaybackProblem = when {
        !network.isOnline -> PlaybackProblem.OFFLINE
        error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
            val status = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode ?: 0
            if (status in 400..499 && status != 408 && status != 429) PlaybackProblem.REFUSED else PlaybackProblem.UNREACHABLE
        }
        error.errorCode in 2000..2999 -> PlaybackProblem.UNREACHABLE
        error.errorCode in 3000..6999 -> PlaybackProblem.UNSUPPORTED
        else -> PlaybackProblem.UNREACHABLE
    }

    private fun fail(problem: PlaybackProblem) {
        watchdog?.cancel()
        stability?.cancel()
        recovery?.cancel()
        player.stop()
        when (val action = policy.onFailure(problem)) {
            is RecoveryAction.Retry -> {
                _state.value = PlaybackState.Recovering(action.attempt)
                recovery = scope.launch {
                    delay(action.delayMs)
                    load(PlaybackState.Recovering(action.attempt))
                }
            }
            RecoveryAction.NextFeed -> {
                feed?.let(listener::onFailed)
                feedIndex++
                assumeHls = false
                load(PlaybackState.SwitchingFeed)
            }
            RecoveryAction.WaitForNetwork -> {
                _state.value = PlaybackState.WaitingForNetwork
                recovery = scope.launch {
                    network.online.first { it }
                    load(PlaybackState.Loading)
                }
            }
            RecoveryAction.GiveUp -> {
                feed?.let(listener::onFailed)
                _state.value = PlaybackState.Failed(problem)
            }
        }
    }

    override fun onTracksChanged(tracks: Tracks) {
        _tracks.value = TrackOptions(
            audio = options(tracks, C.TRACK_TYPE_AUDIO, "Audio"),
            subtitles = options(tracks, C.TRACK_TYPE_TEXT, "Subtitles"),
            hasVideo = tracks.isEmpty || tracks.containsType(C.TRACK_TYPE_VIDEO),
        )
    }

    private fun options(tracks: Tracks, type: Int, fallback: String): List<TrackOption> =
        tracks.groups.filter { it.type == type && it.isSupported }.flatMap { group ->
            (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it }
        }.mapIndexed { position, (group, index) ->
            val format = group.getTrackFormat(index)
            val language = format.language?.takeIf { it != C.LANGUAGE_UNDETERMINED }
                ?.let { Locale.forLanguageTag(it).displayLanguage }
            val label = listOfNotNull(format.label, language).distinct().joinToString(" · ")
            TrackOption(label.ifBlank { "$fallback ${position + 1}" }, group.isTrackSelected(index), group, index)
        }

    private fun cancelJobs() {
        watchdog?.cancel()
        recovery?.cancel()
        stability?.cancel()
        assumeHls = false
    }

    private companion object {
        const val DEFAULT_USER_AGENT = "Airwave/1.0 (Android TV) ExoPlayer"
        const val STARTUP_TIMEOUT_MS = 20_000L
        const val STALL_TIMEOUT_MS = 15_000L
        const val STABLE_AFTER_MS = 30_000L
        const val MIN_SEEKABLE_WINDOW_MS = 60_000L
    }
}
