package io.github.smileplzz.airwave.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import io.github.smileplzz.airwave.domain.model.Catalogue
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.ChannelHealth
import kotlinx.coroutines.launch

/** Everything a channel row needs beyond the channel itself. */
@Immutable
data class ChannelContext(
    val catalogue: Catalogue = Catalogue.EMPTY,
    val favourites: Set<String> = emptySet(),
    val health: Map<String, ChannelHealth> = emptyMap(),
) {
    fun isFavourite(channel: Channel) = channel.id in favourites

    fun recentlyFailed(channel: Channel) =
        health[channel.id]?.isTemporarilyUnavailable(System.currentTimeMillis()) == true

    fun country(channel: Channel): String? = channel.countryCode?.let(catalogue::countryName)

    fun languages(channel: Channel): String? =
        channel.languageCodes.takeIf { it.isNotEmpty() }?.joinToString(", ") { catalogue.languageName(it) }

    fun summary(channel: Channel): String =
        listOfNotNull(country(channel), channel.languageCodes.firstOrNull()?.let(catalogue::languageName), channel.categories.firstOrNull())
            .joinToString("  ·  ")
}

@Composable
fun ChannelRow(
    channel: Channel,
    context: ChannelContext,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
) {
    FocusSurface(onClick, modifier.fillMaxWidth(), onLongClick, selected, focusedScale = 1.01f) {
        Row(
            Modifier.padding(8.dp).height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ChannelLogo(channel.name, channel.logoUrl, Modifier.width(80.dp).height(48.dp))
            Column(Modifier.weight(1f)) {
                Label(channel.name, style = AirwaveType.Heading)
                MutedLabel(context.summary(channel))
            }
            if (context.recentlyFailed(channel)) MutedLabel("Failed recently", Modifier.padding(end = 8.dp))
            if (context.isFavourite(channel)) {
                Icon(Icons.Rounded.Favorite, "Favourite", Modifier.padding(end = 8.dp).size(20.dp))
            }
        }
    }
}

@Composable
fun ChannelCard(
    channel: Channel,
    context: ChannelContext,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(onClick, modifier.width(176.dp), onLongClick, focusedScale = 1.05f) {
        Column(Modifier.padding(8.dp)) {
            ChannelLogo(channel.name, channel.logoUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            Label(channel.name, Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))
            MutedLabel(
                channel.categories.take(2).joinToString(", ").ifEmpty { context.country(channel) ?: "Live" },
                Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
            )
        }
    }
}

/**
 * Lazy channel list with remembered focus. Channel up/down on the remote jumps a page at a time,
 * because holding Down through thousands of rows is not navigation.
 */
@Composable
fun ChannelList(
    channels: List<Channel>,
    context: ChannelContext,
    memory: FocusMemory,
    onPlay: (Channel) -> Unit,
    onOptions: (Channel) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(vertical = SafeArea.Vertical),
    takeInitialFocus: Boolean = true,
    playingId: String? = null,
) {
    val scope = rememberCoroutineScope()
    var focusedIndex by remember { mutableIntStateOf(0) }
    val ids = remember(channels) { channels.mapTo(HashSet()) { it.id } }

    if (takeInitialFocus) memory.Default(channels.firstOrNull()?.id) { it in ids }

    // The focused row can vanish (a favourite removed, a refresh): stay at the same place in the list.
    var previousIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(channels) {
        val current = memory.current
        if (current != null && current in previousIds && current !in ids && channels.isNotEmpty()) {
            memory.request(channels[focusedIndex.coerceAtMost(channels.lastIndex)].id)
        }
        previousIds = ids
    }

    // Coming back from the player on a different channel: bring that row on screen so it can take focus.
    LaunchedEffect(Unit) {
        val index = channels.indexOfFirst { it.id == memory.target }
        if (memory.pending && index >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            state.scrollToItem((index - 2).coerceAtLeast(0))
        }
    }

    fun jump(by: Int) {
        val index = (focusedIndex + by).coerceIn(0, channels.lastIndex)
        scope.launch {
            state.scrollToItem((index - 2).coerceAtLeast(0))
            memory.request(channels[index].id)
        }
    }

    LazyColumn(
        modifier = modifier.onPreviewKeyEvent { event ->
            val by = when (event.key) {
                Key.ChannelDown, Key.PageDown -> PAGE
                Key.ChannelUp, Key.PageUp -> -PAGE
                else -> return@onPreviewKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown && channels.isNotEmpty()) jump(by)
            true
        },
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(channels, key = { _, channel -> channel.id }) { index, channel ->
            ChannelRow(
                channel = channel,
                context = context,
                onClick = { onPlay(channel) },
                onLongClick = { onOptions(channel) },
                selected = channel.id == playingId,
                modifier = Modifier.remembersFocus(memory, channel.id).trackFocusIndex { focusedIndex = index },
            )
        }
    }
}

private const val PAGE = 8
