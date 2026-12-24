package io.github.smileplzz.airwave.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.PlayerRoute
import io.github.smileplzz.airwave.core.player.ChannelPlayer
import io.github.smileplzz.airwave.core.player.PlaybackListener
import io.github.smileplzz.airwave.core.player.PlaybackQueue
import io.github.smileplzz.airwave.core.preferences.AppPreferences
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import io.github.smileplzz.airwave.domain.usecase.ObserveLibrary
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    playerFactory: ChannelPlayer.Factory,
    observeLibrary: ObserveLibrary,
    private val catalogue: CatalogueRepository,
    private val library: LibraryRepository,
    private val preferences: AppPreferences,
    private val queue: PlaybackQueue,
) : ViewModel(), PlaybackListener {

    val channelPlayer = playerFactory.create(viewModelScope, this)

    private val _channel = MutableStateFlow<Channel?>(null)
    val channel = _channel.asStateFlow()

    val context = observeLibrary()
        .map { ChannelContext(it.catalogue, it.favouriteIds.toSet(), it.health) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChannelContext())

    val favourites = observeLibrary()
        .map { it.favourites }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val queued: List<Channel> get() = queue.channels

    private var switching: Job? = null

    init {
        viewModelScope.launch {
            val source = (catalogue.state.first { it is CatalogueState.Ready } as CatalogueState.Ready).catalogue
            val id = saved.get<String>(CURRENT) ?: saved.toRoute<PlayerRoute>().channelId
            val channel = source.channel(id) ?: queue.channels.find { it.id == id } ?: return@launch
            // The queue is empty when the system restarted the app straight into the player.
            if (channel !in queue.channels) queue.start(source.channels, channel)
            channelPlayer.setMaxQuality(preferences.settings.first().maxQuality)
            open(channel, waitMs = 0)
        }
    }

    fun play(channel: Channel) {
        if (channel.id != _channel.value?.id) open(channel, waitMs = 0)
    }

    /** Starts a new queue, for when the viewer picks from favourites inside the player. */
    fun playFrom(channels: List<Channel>, channel: Channel) {
        queue.start(channels, channel)
        play(channel)
    }

    /** The name changes at once; the stream loads after a beat, so holding the button skips quickly. */
    fun step(by: Int) {
        val current = _channel.value ?: return
        open(queue.step(current, by), waitMs = 350)
    }

    private fun open(channel: Channel, waitMs: Long) {
        _channel.value = channel
        saved[CURRENT] = channel.id
        queue.currentId = channel.id
        switching?.cancel()
        channelPlayer.prepareToSwitch()
        switching = viewModelScope.launch {
            delay(waitMs)
            val source = (catalogue.state.value as? CatalogueState.Ready)?.catalogue
            val others = if (preferences.settings.first().tryOtherFeeds) source?.alternates(channel).orEmpty() else emptyList()
            channelPlayer.play(channel, others)
        }
    }

    fun toggleFavourite() {
        val current = _channel.value ?: return
        viewModelScope.launch { library.toggleFavourite(current.id) }
    }

    override fun onStarted(feed: Channel, startupMs: Long) {
        val opened = _channel.value ?: return
        viewModelScope.launch {
            library.recordPlaybackSuccess(feed.id, startupMs)
            library.recordWatched(opened.id)
        }
    }

    override fun onFailed(feed: Channel) {
        viewModelScope.launch { library.recordPlaybackFailure(feed.id) }
    }

    override fun onCleared() = channelPlayer.release()

    private companion object {
        const val CURRENT = "current"
    }
}
