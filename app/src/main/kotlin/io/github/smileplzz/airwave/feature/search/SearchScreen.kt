package io.github.smileplzz.airwave.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Icon
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.core.player.PlaybackQueue
import io.github.smileplzz.airwave.core.ui.AirwaveColors
import io.github.smileplzz.airwave.core.ui.AirwaveShapes
import io.github.smileplzz.airwave.core.ui.AirwaveType
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.core.ui.ChannelList
import io.github.smileplzz.airwave.core.ui.Default
import io.github.smileplzz.airwave.core.ui.FocusSurface
import io.github.smileplzz.airwave.core.ui.Label
import io.github.smileplzz.airwave.core.ui.MutedLabel
import io.github.smileplzz.airwave.core.ui.SafeArea
import io.github.smileplzz.airwave.core.ui.rememberFocusMemory
import io.github.smileplzz.airwave.core.ui.remembersFocus
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import io.github.smileplzz.airwave.domain.usecase.ObserveLibrary
import io.github.smileplzz.airwave.domain.usecase.SearchChannels
import io.github.smileplzz.airwave.feature.actions.ChannelActionsPanel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchState(
    /** The query [results] belong to, which can briefly lag behind what has been typed. */
    val query: String = "",
    val results: List<Channel> = emptyList(),
    val context: ChannelContext = ChannelContext(),
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    observeLibrary: ObserveLibrary,
    search: SearchChannels,
    private val library: LibraryRepository,
    private val queue: PlaybackQueue,
) : ViewModel() {

    val query = saved.getStateFlow("query", "")

    val state = combine(observeLibrary(), query) { library, query ->
        SearchState(
            query,
            search(library.catalogue, query),
            ChannelContext(library.catalogue, library.favouriteIds.toSet(), library.health),
        )
    }.conflate().flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchState())

    fun type(text: String) = set(query.value + text)
    fun backspace() = set(query.value.dropLast(1))
    fun clear() = set("")

    private fun set(text: String) {
        saved["query"] = text.trimStart().take(40)
    }

    fun play(channel: Channel) = queue.start(state.value.results, channel)

    fun toggleFavourite(channel: Channel) {
        viewModelScope.launch { library.toggleFavourite(channel.id) }
    }
}

/**
 * Uses its own keyboard: the system one covers half the screen and hides results while typing.
 * A physical keyboard or phone remote app also works.
 */
@Composable
fun SearchScreen(onPlay: (Channel) -> Unit, viewModel: SearchViewModel = hiltViewModel()) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val memory = rememberFocusMemory()
    var options by remember { mutableStateOf<Channel?>(null) }
    // Keys and results share one memory, so focus comes back to whichever was used last.
    memory.Default("a") { true }

    Row(
        Modifier.fillMaxSize()
            .padding(start = SafeArea.RailWidth + 24.dp, end = SafeArea.Horizontal)
            .onPreviewKeyEvent { event ->
                val typed = event.utf16CodePoint.toChar()
                when {
                    event.type != KeyEventType.KeyDown -> false
                    event.key == Key.Backspace -> true.also { viewModel.backspace() }
                    typed.isLetterOrDigit() -> true.also { viewModel.type(typed.lowercase()) }
                    else -> false
                }
            },
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        Column(
            Modifier.width(328.dp).padding(vertical = SafeArea.Vertical),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Label("Search", style = AirwaveType.Title)
            Box(
                Modifier.padding(vertical = 8.dp).fillMaxWidth().height(52.dp)
                    .background(AirwaveColors.Surface, AirwaveShapes.Medium).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    MutedLabel("Channel, country, language", style = AirwaveType.Body)
                } else {
                    Label(query, style = AirwaveType.Heading)
                }
            }
            for (row in KEYS) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (key in row) {
                        val label = key.toString()
                        KeyButton({ viewModel.type(label) }, Modifier.remembersFocus(memory, label).width(48.dp)) {
                            Label(label, style = AirwaveType.Heading)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconKey(Icons.Rounded.SpaceBar, "Space", Modifier.remembersFocus(memory, "space")) { viewModel.type(" ") }
                IconKey(Icons.AutoMirrored.Rounded.Backspace, "Delete", Modifier.remembersFocus(memory, "delete"), viewModel::backspace)
                IconKey(Icons.Rounded.Clear, "Clear", Modifier.remembersFocus(memory, "clear"), viewModel::clear)
            }
        }

        if (state.results.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                if (query.isBlank()) {
                    Label("Find a channel", style = AirwaveType.Heading)
                    MutedLabel("Try a name, or combine words like \"news bengali\".", style = AirwaveType.Body, maxLines = 2)
                } else if (state.query != query) {
                    Label("Searching", style = AirwaveType.Heading)
                } else {
                    Label("No channels match \"$query\"", style = AirwaveType.Heading, maxLines = 2)
                    MutedLabel("Check the spelling or try fewer letters.", style = AirwaveType.Body, maxLines = 2)
                }
            }
        } else {
            ChannelList(
                channels = state.results,
                context = state.context,
                memory = memory,
                onPlay = {
                    viewModel.play(it)
                    onPlay(it)
                },
                onOptions = { options = it },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                takeInitialFocus = false,
            )
        }
    }

    options?.let { channel ->
        ChannelActionsPanel(
            channel = channel,
            summary = state.context.summary(channel),
            isFavourite = state.context.isFavourite(channel),
            onPlay = {
                viewModel.play(channel)
                onPlay(channel)
            },
            onToggleFavourite = { viewModel.toggleFavourite(channel) },
            onDismiss = { options = null },
        )
    }
}

private val KEYS = listOf("abcdef", "ghijkl", "mnopqr", "stuvwx", "yz1234", "567890")

@Composable
private fun KeyButton(onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    FocusSurface(onClick, modifier, shape = AirwaveShapes.Small, focusedScale = 1.08f) {
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun IconKey(icon: ImageVector, description: String, modifier: Modifier, onClick: () -> Unit) {
    KeyButton(onClick, modifier.width(104.dp)) { Icon(icon, description, Modifier.size(24.dp)) }
}
