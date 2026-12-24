package io.github.smileplzz.airwave.feature.player

import android.view.KeyEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Icon
import io.github.smileplzz.airwave.core.player.PlaybackProblem
import io.github.smileplzz.airwave.core.player.PlaybackState
import io.github.smileplzz.airwave.core.player.TrackOption
import io.github.smileplzz.airwave.core.ui.ActionButton
import io.github.smileplzz.airwave.core.ui.AirwaveColors
import io.github.smileplzz.airwave.core.ui.AirwaveShapes
import io.github.smileplzz.airwave.core.ui.AirwaveType
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.core.ui.ChannelList
import io.github.smileplzz.airwave.core.ui.ChannelLogo
import io.github.smileplzz.airwave.core.ui.FocusMemory
import io.github.smileplzz.airwave.core.ui.FocusSurface
import io.github.smileplzz.airwave.core.ui.Label
import io.github.smileplzz.airwave.core.ui.OptionPanel
import io.github.smileplzz.airwave.core.ui.PanelOption
import io.github.smileplzz.airwave.core.ui.SafeArea
import io.github.smileplzz.airwave.core.ui.Spinner
import io.github.smileplzz.airwave.core.ui.remembersFocus
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.feature.actions.ChannelActionsPanel
import io.github.smileplzz.airwave.feature.actions.ReportPanel
import kotlinx.coroutines.delay

private enum class Overlay { NONE, CONTROLS, GUIDE, ACTIONS, AUDIO, SUBTITLES, REPORT }

private const val CONTROLS_TIMEOUT_MS = 5_000L
private const val BANNER_TIMEOUT_MS = 3_000L
private const val SEEK_STEP_MS = 10_000L

@Composable
fun PlayerScreen(onExit: () -> Unit, viewModel: PlayerViewModel = hiltViewModel()) {
    val player = viewModel.channelPlayer
    val channel by viewModel.channel.collectAsStateWithLifecycle()
    val playback by player.state.collectAsStateWithLifecycle()
    val tracks by player.tracks.collectAsStateWithLifecycle()
    val context by viewModel.context.collectAsStateWithLifecycle()
    val favourites by viewModel.favourites.collectAsStateWithLifecycle()

    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var activity by remember { mutableIntStateOf(0) }
    var bannerVisible by remember { mutableStateOf(false) }
    val root = remember { FocusRequester() }
    val failed = playback as? PlaybackState.Failed

    LifecycleStartEffect(Unit) {
        player.onStart()
        onStopOrDispose { player.onStop() }
    }

    LaunchedEffect(overlay, failed == null) {
        if (overlay == Overlay.NONE && failed == null) runCatching { root.requestFocus() }
    }
    LaunchedEffect(overlay, activity) {
        if (overlay == Overlay.CONTROLS) {
            delay(CONTROLS_TIMEOUT_MS)
            overlay = Overlay.NONE
        }
    }
    LaunchedEffect(channel?.id) {
        bannerVisible = true
        delay(BANNER_TIMEOUT_MS)
        bannerVisible = false
    }
    BackHandler { if (overlay == Overlay.NONE) onExit() else overlay = Overlay.NONE }

    fun open(next: Overlay) {
        overlay = next
        activity++
    }

    var longPressed by remember { mutableStateOf(false) }

    /**
     * Keys that no button on screen consumed. Anything returned as handled here never moves focus,
     * so direction keys are only claimed while there is nothing to move between.
     */
    fun onKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val watching = overlay == Overlay.NONE && failed == null
        return when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (!watching) return false
                if (down && event.repeatCount == 0) longPressed = false
                if (down && event.repeatCount > 0 && !longPressed) {
                    longPressed = true
                    open(Overlay.ACTIONS)
                }
                if (!down && !longPressed) open(Overlay.CONTROLS)
                true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (overlay != Overlay.NONE && overlay != Overlay.CONTROLS) return false
                if (down) open(Overlay.GUIDE)
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (!watching) return false
                if (down) {
                    val delta = if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -SEEK_STEP_MS else SEEK_STEP_MS
                    if (!player.seekBy(delta)) open(Overlay.CONTROLS)
                }
                true
            }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                if (down) open(Overlay.ACTIONS)
                true
            }
            else -> false
        }
    }

    /** Keys that mean the same thing whatever is on screen. */
    fun onGlobalKey(event: KeyEvent): Boolean {
        activity++
        val action: () -> Unit = when (event.keyCode) {
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> ({ viewModel.step(1) })
            KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> ({ viewModel.step(-1) })
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> player::togglePause
            KeyEvent.KEYCODE_MEDIA_STOP -> onExit
            else -> return false
        }
        // In the guide these page through the list instead.
        if (overlay == Overlay.GUIDE && event.keyCode in listOf(KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_CHANNEL_DOWN)) return false
        if (event.action == KeyEvent.ACTION_DOWN) action()
        return true
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onPreviewKeyEvent { onGlobalKey(it.nativeKeyEvent) }
            .onKeyEvent { onKey(it.nativeKeyEvent) },
    ) {
        VideoSurface(viewModel, keepScreenOn = failed == null && playback != PlaybackState.Paused)
        // Focus holder while nothing else is shown: the video itself has nothing to select.
        Box(Modifier.fillMaxSize().focusRequester(root).focusable())

        val current = channel ?: return@Box

        if (playback == PlaybackState.Playing && !tracks.hasVideo) AudioOnly(current)
        if (overlay != Overlay.GUIDE) Status(playback, current)

        AnimatedVisibility(
            visible = overlay == Overlay.CONTROLS || (overlay == Overlay.NONE && bannerVisible && failed == null),
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Column(
                Modifier.fillMaxWidth().background(AirwaveColors.Scrim)
                    .padding(horizontal = SafeArea.Horizontal, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                NowPlaying(current, context, playback)
                if (overlay == Overlay.CONTROLS) {
                    Controls(
                        paused = playback == PlaybackState.Paused,
                        isFavourite = context.isFavourite(current),
                        hasAudioChoice = tracks.audio.size > 1,
                        hasSubtitles = tracks.subtitles.isNotEmpty(),
                        onPrevious = { viewModel.step(-1) },
                        onPlayPause = player::togglePause,
                        onNext = { viewModel.step(1) },
                        onFavourite = viewModel::toggleFavourite,
                        onOpen = ::open,
                    )
                }
            }
        }

        if (failed != null && overlay == Overlay.NONE) {
            Failure(
                channel = current,
                problem = failed.problem,
                onRetry = player::retry,
                onNext = { viewModel.step(1) },
                onGuide = { open(Overlay.GUIDE) },
                onReport = { open(Overlay.REPORT) },
            )
        }

        if (overlay == Overlay.GUIDE) {
            Guide(
                queue = viewModel.queued,
                favourites = favourites,
                current = current,
                context = context,
                onPlay = { list, picked ->
                    overlay = Overlay.NONE
                    viewModel.playFrom(list, picked)
                },
            )
        }

        when (overlay) {
            Overlay.ACTIONS -> ChannelActionsPanel(
                channel = current,
                summary = context.summary(current),
                isFavourite = context.isFavourite(current),
                onPlay = null,
                onToggleFavourite = viewModel::toggleFavourite,
                onDismiss = { overlay = Overlay.NONE },
            )
            Overlay.REPORT -> ReportPanel(current) { overlay = Overlay.NONE }
            Overlay.AUDIO -> TrackPanel("Audio", tracks.audio, offLabel = null, { it?.let(player::selectAudio) }) { overlay = Overlay.NONE }
            Overlay.SUBTITLES -> TrackPanel("Subtitles", tracks.subtitles, "Off", player::selectSubtitles) { overlay = Overlay.NONE }
            else -> Unit
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(viewModel: PlayerViewModel, keepScreenOn: Boolean) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            PlayerView(context).apply {
                useController = false
                isFocusable = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                setKeepContentOnPlayerReset(false)
                player = viewModel.channelPlayer.player
            }
        },
        update = { it.keepScreenOn = keepScreenOn },
        onRelease = { it.player = null },
    )
}

@Composable
private fun AudioOnly(channel: Channel) {
    Column(
        Modifier.fillMaxSize().background(AirwaveColors.Background),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ChannelLogo(channel.name, channel.logoUrl, Modifier.width(256.dp).height(144.dp))
        Label("Audio only", style = AirwaveType.Heading, color = AirwaveColors.TextMuted)
    }
}

@Composable
private fun Status(playback: PlaybackState, channel: Channel) {
    val text = when (playback) {
        PlaybackState.Idle, PlaybackState.Loading -> "Starting ${channel.name}"
        PlaybackState.Buffering -> "Buffering"
        is PlaybackState.Recovering -> "Connection problem. Trying again"
        PlaybackState.SwitchingFeed -> "Trying another feed of ${channel.name}"
        PlaybackState.WaitingForNetwork -> "No internet connection. Playback resumes when it is back"
        PlaybackState.Playing, PlaybackState.Paused, is PlaybackState.Failed -> return
    }
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spinner()
        Label(
            text,
            Modifier.background(AirwaveColors.Scrim, AirwaveShapes.Small).padding(horizontal = 16.dp, vertical = 8.dp),
            AirwaveType.Heading,
            AirwaveColors.Text,
        )
    }
}

@Composable
private fun NowPlaying(channel: Channel, context: ChannelContext, playback: PlaybackState) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        ChannelLogo(channel.name, channel.logoUrl, Modifier.width(112.dp).height(63.dp))
        Column(Modifier.weight(1f)) {
            Label(channel.name, style = AirwaveType.Title, color = AirwaveColors.Text)
            Label(context.summary(channel), style = AirwaveType.Body, color = AirwaveColors.TextMuted)
        }
        when (playback) {
            PlaybackState.Playing -> Label("Live", style = AirwaveType.Heading, color = AirwaveColors.Accent)
            PlaybackState.Paused -> Label("Paused", style = AirwaveType.Heading, color = AirwaveColors.TextMuted)
            else -> Unit
        }
    }
}

@Composable
private fun Controls(
    paused: Boolean,
    isFavourite: Boolean,
    hasAudioChoice: Boolean,
    hasSubtitles: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onFavourite: () -> Unit,
    onOpen: (Overlay) -> Unit,
) {
    val memory = remember { FocusMemory("play") }
    var hint by remember { mutableStateOf("") }

    @Composable
    fun Control(key: String, icon: ImageVector, label: String, onClick: () -> Unit) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier.remembersFocus(memory, key).onFocusChanged { if (it.hasFocus) hint = label },
            container = AirwaveColors.SurfaceHigh,
            focusedScale = 1.08f,
        ) {
            Icon(icon, label, Modifier.padding(horizontal = 18.dp, vertical = 12.dp).size(26.dp))
        }
        // Play/Pause and the favourite label change while focused.
        if (memory.current == key) LaunchedEffect(label) { hint = label }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Control("previous", Icons.Rounded.SkipPrevious, "Previous channel", onPrevious)
        Control("play", if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (paused) "Play" else "Pause", onPlayPause)
        Control("next", Icons.Rounded.SkipNext, "Next channel", onNext)
        Control("guide", Icons.AutoMirrored.Rounded.List, "Channel list") { onOpen(Overlay.GUIDE) }
        Control(
            "favourite",
            if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (isFavourite) "Remove from favourites" else "Add to favourites",
            onFavourite,
        )
        if (hasAudioChoice) Control("audio", Icons.Rounded.Audiotrack, "Audio") { onOpen(Overlay.AUDIO) }
        if (hasSubtitles) Control("subtitles", Icons.Rounded.Subtitles, "Subtitles") { onOpen(Overlay.SUBTITLES) }
        Control("report", Icons.Rounded.Flag, "Report a problem") { onOpen(Overlay.REPORT) }
        Label(hint, Modifier.padding(start = 12.dp), AirwaveType.Body, AirwaveColors.TextMuted)
    }
}

@Composable
private fun Failure(
    channel: Channel,
    problem: PlaybackProblem,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onGuide: () -> Unit,
    onReport: () -> Unit,
) {
    val memory = remember { FocusMemory("retry") }
    Column(
        Modifier.fillMaxSize().background(AirwaveColors.Background),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ChannelLogo(channel.name, channel.logoUrl, Modifier.width(192.dp).height(108.dp))
        Label("${channel.name} is not playing", Modifier.padding(top = 8.dp), AirwaveType.Title, AirwaveColors.Text)
        Label(explain(problem, channel), style = AirwaveType.Body, color = AirwaveColors.TextMuted, maxLines = 2)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton("Try again", onRetry, Modifier.remembersFocus(memory, "retry"))
            ActionButton("Next channel", onNext)
            ActionButton("Channel list", onGuide)
            ActionButton("Report", onReport)
        }
    }
}

private fun explain(problem: PlaybackProblem, channel: Channel): String = when (problem) {
    PlaybackProblem.OFFLINE -> "This TV is not connected to the internet."
    PlaybackProblem.TIMEOUT -> "The stream took too long to respond. It may be offline right now."
    PlaybackProblem.UNREACHABLE -> "The stream's server could not be reached. It may be offline right now."
    PlaybackProblem.REFUSED ->
        if (channel.geoBlocked) "The broadcaster refused the connection. This channel is limited to certain regions."
        else "The broadcaster refused the connection. The stream may have moved or be limited to certain regions."
    PlaybackProblem.UNSUPPORTED -> "This TV cannot decode the stream's format."
}

/** Channel list beside the picture, so changing channel never means leaving the player. */
@Composable
private fun Guide(
    queue: List<Channel>,
    favourites: List<Channel>,
    current: Channel,
    context: ChannelContext,
    onPlay: (List<Channel>, Channel) -> Unit,
) {
    var showFavourites by remember { mutableStateOf(false) }
    val list = if (showFavourites) favourites else queue
    val memory = remember { FocusMemory(current.id) }

    Column(
        Modifier.fillMaxHeight().width(440.dp).background(AirwaveColors.Scrim).padding(start = SafeArea.Horizontal, end = 20.dp),
    ) {
        Row(
            Modifier.padding(top = SafeArea.Vertical, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GuideTab("Channels", !showFavourites) { showFavourites = false }
            GuideTab("Favourites", showFavourites) { showFavourites = true }
        }
        if (list.isEmpty()) {
            Label(
                "No favourites yet. Hold OK while watching to add this channel.",
                Modifier.padding(top = 12.dp), AirwaveType.Body, AirwaveColors.TextMuted, maxLines = 3,
            )
        } else {
            val start = remember(list) { (list.indexOfFirst { it.id == current.id } - 2).coerceAtLeast(0) }
            key(showFavourites) {
                ChannelList(
                    channels = list,
                    context = context,
                    memory = memory,
                    onPlay = { onPlay(list, it) },
                    onOptions = {},
                    state = rememberLazyListState(start),
                    contentPadding = PaddingValues(bottom = SafeArea.Vertical),
                    takeInitialFocus = !showFavourites,
                    playingId = current.id,
                )
            }
        }
    }
}

@Composable
private fun GuideTab(label: String, selected: Boolean, onClick: () -> Unit) {
    FocusSurface(onClick, selected = selected, container = AirwaveColors.SurfaceHigh) {
        Label(label, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
private fun TrackPanel(
    title: String,
    options: List<TrackOption>,
    offLabel: String?,
    onSelect: (TrackOption?) -> Unit,
    onDismiss: () -> Unit,
) {
    val rows = listOfNotNull(offLabel?.let { PanelOption("off", it) }) +
        options.mapIndexed { index, option -> PanelOption(index.toString(), option.label) }
    val selected = options.indexOfFirst { it.selected }
    OptionPanel(
        title = title,
        options = rows,
        selected = if (selected >= 0) selected.toString() else "off",
        onSelect = { key -> onSelect(key.toIntOrNull()?.let(options::getOrNull)) },
        onDismiss = onDismiss,
    )
}
