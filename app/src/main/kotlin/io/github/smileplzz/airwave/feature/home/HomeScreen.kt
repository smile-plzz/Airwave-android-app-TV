package io.github.smileplzz.airwave.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.smileplzz.airwave.core.ui.ActionButton
import io.github.smileplzz.airwave.core.ui.AirwaveColors
import io.github.smileplzz.airwave.core.ui.AirwaveType
import io.github.smileplzz.airwave.core.ui.ChannelCard
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.core.ui.ChannelLogo
import io.github.smileplzz.airwave.core.ui.Default
import io.github.smileplzz.airwave.core.ui.FocusMemory
import io.github.smileplzz.airwave.core.ui.FocusSurface
import io.github.smileplzz.airwave.core.ui.Label
import io.github.smileplzz.airwave.core.ui.Message
import io.github.smileplzz.airwave.core.ui.MutedLabel
import io.github.smileplzz.airwave.core.ui.SafeArea
import io.github.smileplzz.airwave.core.ui.rememberFocusMemory
import io.github.smileplzz.airwave.core.ui.remembersFocus
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.Facet
import io.github.smileplzz.airwave.feature.actions.ChannelActionsPanel
import io.github.smileplzz.airwave.feature.categories.FacetTile
import java.util.Date
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    onPlay: (Channel) -> Unit,
    onOpenFacet: (FacetKind, Facet) -> Unit,
    onOpenAll: (FacetKind) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        HomeState.Loading -> Unit
        is HomeState.Unavailable -> CatalogueUnavailable(current.refreshing, viewModel::retry)
        is HomeState.Ready -> HomeContent(
            state = current,
            onPlay = { channel, queue ->
                viewModel.play(channel, queue)
                onPlay(channel)
            },
            onToggleFavourite = viewModel::toggleFavourite,
            onOpenFacet = onOpenFacet,
            onOpenAll = onOpenAll,
        )
    }
}

@Composable
fun CatalogueUnavailable(refreshing: Boolean, onRetry: () -> Unit) {
    if (refreshing) {
        Message("Getting channels", "Downloading the channel list for the first time. This takes a few seconds.", busy = true)
    } else {
        Message("No channel list yet", "Airwave could not download the channel list. Check the TV's internet connection.") {
            val memory = remember { FocusMemory("retry") }
            ActionButton("Try again", onRetry, Modifier.remembersFocus(memory, "retry"))
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeState.Ready,
    onPlay: (Channel, List<Channel>) -> Unit,
    onToggleFavourite: (Channel) -> Unit,
    onOpenFacet: (FacetKind, Facet) -> Unit,
    onOpenAll: (FacetKind) -> Unit,
) {
    val memory = rememberFocusMemory()
    var options by remember { mutableStateOf<Channel?>(null) }
    val keys = remember(state.shelves) { state.shelves.flatMapTo(LinkedHashSet()) { it.keys() } }
    memory.Default(keys.firstOrNull()) { it in keys }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = SafeArea.Vertical),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        item(key = "header") { Header() }
        items(state.shelves, key = { it.id }) { shelf ->
            when (shelf) {
                is HomeShelf.Resume -> Shelf(shelf.title) {
                    item {
                        ResumeCard(
                            shelf.channel, state.context,
                            onClick = { onPlay(shelf.channel, state.context.catalogue.channels) },
                            onLongClick = { options = shelf.channel },
                            modifier = Modifier.remembersFocus(memory, shelf.key(shelf.channel.id)),
                        )
                    }
                }
                is HomeShelf.Channels -> Shelf(shelf.title) {
                    items(shelf.items, key = { it.id }) { channel ->
                        ChannelCard(
                            channel, state.context,
                            onClick = { onPlay(channel, shelf.queue) },
                            onLongClick = { options = channel },
                            modifier = Modifier.remembersFocus(memory, shelf.key(channel.id)),
                        )
                    }
                }
                is HomeShelf.Facets -> Shelf(shelf.title) {
                    items(shelf.items, key = { it.key }) { facet ->
                        FacetTile(
                            facet, shelf.kind,
                            onClick = { onOpenFacet(shelf.kind, facet) },
                            modifier = Modifier.width(212.dp).remembersFocus(memory, shelf.key(facet.key)),
                        )
                    }
                    if (shelf.hasMore) item(key = SEE_ALL) {
                        FocusSurface(
                            onClick = { onOpenAll(shelf.kind) },
                            modifier = Modifier.remembersFocus(memory, shelf.key(SEE_ALL)),
                        ) {
                            Row(Modifier.height(64.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                                Label("See all")
                            }
                        }
                    }
                }
            }
        }
    }

    options?.let { channel ->
        ChannelActionsPanel(
            channel = channel,
            summary = state.context.summary(channel),
            isFavourite = state.context.isFavourite(channel),
            onPlay = { onPlay(channel, state.context.catalogue.channels) },
            onToggleFavourite = { onToggleFavourite(channel) },
            onDismiss = { options = null },
        )
    }
}

private const val SEE_ALL = "see-all"

private fun HomeShelf.key(item: String) = "$id/$item"

private fun HomeShelf.keys(): List<String> = when (this) {
    is HomeShelf.Resume -> listOf(key(channel.id))
    is HomeShelf.Channels -> items.map { key(it.id) }
    is HomeShelf.Facets -> items.map { key(it.key) } + key(SEE_ALL)
}

@Composable
private fun Header() {
    val context = LocalContext.current
    val time by produceState("") {
        while (true) {
            value = android.text.format.DateFormat.getTimeFormat(context).format(Date())
            delay(10_000)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(start = CONTENT_START, end = SafeArea.Horizontal),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label("Airwave", style = AirwaveType.Title)
        Label(time, style = AirwaveType.Heading, color = AirwaveColors.TextMuted)
    }
}

private val CONTENT_START = SafeArea.RailWidth + 24.dp

/** Focus returns to the card last used in this row, not to whichever one is geometrically closest. */
@Composable
private fun Shelf(title: String, content: LazyListScope.() -> Unit) {
    Column {
        Label(title, Modifier.padding(start = CONTENT_START, bottom = 12.dp), AirwaveType.Heading)
        LazyRow(
            modifier = Modifier.focusRestorer(),
            contentPadding = PaddingValues(start = CONTENT_START, end = SafeArea.Horizontal, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun ResumeCard(
    channel: Channel,
    context: ChannelContext,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(onClick, modifier.width(480.dp), onLongClick, focusedScale = 1.02f) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            ChannelLogo(channel.name, channel.logoUrl, Modifier.width(192.dp).height(108.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Label(channel.name, style = AirwaveType.Title, maxLines = 2)
                MutedLabel(context.summary(channel), maxLines = 2)
            }
        }
    }
}
