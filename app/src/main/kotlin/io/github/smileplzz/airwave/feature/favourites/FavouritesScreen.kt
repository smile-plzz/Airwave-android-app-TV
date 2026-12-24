package io.github.smileplzz.airwave.feature.favourites

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.core.player.PlaybackQueue
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.core.ui.Message
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import io.github.smileplzz.airwave.domain.usecase.ObserveLibrary
import io.github.smileplzz.airwave.feature.browse.ChannelBrowser
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FavouritesViewModel @Inject constructor(
    observeLibrary: ObserveLibrary,
    private val library: LibraryRepository,
    private val queue: PlaybackQueue,
) : ViewModel() {
    val state = observeLibrary().flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lastPlayedId: String? get() = queue.currentId

    fun play(channel: Channel) = queue.start(state.value?.favourites.orEmpty(), channel)

    fun toggleFavourite(channel: Channel) {
        viewModelScope.launch { library.toggleFavourite(channel.id) }
    }
}

@Composable
fun FavouritesScreen(onPlay: (Channel) -> Unit, viewModel: FavouritesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val library = state ?: return
    if (library.catalogueState == CatalogueState.Loading) return
    val channels = library.favourites
    if (channels.isEmpty()) {
        return Message(
            "No favourites yet",
            "Hold OK on any channel and choose Add to favourites. Your channels will be listed here.",
        )
    }

    ChannelBrowser(
        title = "Favourites",
        channels = channels,
        context = ChannelContext(library.catalogue, library.favouriteIds.toSet(), library.health),
        returnTo = viewModel.lastPlayedId,
        onPlay = {
            viewModel.play(it)
            onPlay(it)
        },
        onToggleFavourite = viewModel::toggleFavourite,
        empty = {},
    )
}
