package io.github.smileplzz.airwave.feature.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.smileplzz.airwave.core.ui.ActionButton
import io.github.smileplzz.airwave.core.ui.AirwaveColors
import io.github.smileplzz.airwave.core.ui.AirwaveType
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.core.ui.ChannelList
import io.github.smileplzz.airwave.core.ui.ChannelLogo
import io.github.smileplzz.airwave.core.ui.Default
import io.github.smileplzz.airwave.core.ui.FocusMemory
import io.github.smileplzz.airwave.core.ui.Label
import io.github.smileplzz.airwave.core.ui.MutedLabel
import io.github.smileplzz.airwave.core.ui.OptionPanel
import io.github.smileplzz.airwave.core.ui.PanelOption
import io.github.smileplzz.airwave.core.ui.SafeArea
import io.github.smileplzz.airwave.core.ui.Tag
import io.github.smileplzz.airwave.core.ui.rememberFocusMemory
import io.github.smileplzz.airwave.core.ui.remembersFocus
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.ChannelFilter
import io.github.smileplzz.airwave.domain.model.Facet
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.feature.actions.ChannelActionsPanel
import io.github.smileplzz.airwave.feature.categories.channelCount
import io.github.smileplzz.airwave.feature.home.CatalogueUnavailable
import io.github.smileplzz.airwave.feature.home.FacetKind

/** Live TV, and any single category, country or language: the same list with a different starting filter. */
@Composable
fun BrowseScreen(onPlay: (Channel) -> Unit, viewModel: BrowseViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    (current.catalogueState as? CatalogueState.Unavailable)?.let {
        return CatalogueUnavailable(it.refreshing, viewModel::retry)
    }
    if (current.catalogueState !is CatalogueState.Ready) return

    var picking by remember { mutableStateOf<FacetKind?>(null) }

    // A new filter is a new list: start at its first channel.
    key(current.filter) {
        ChannelBrowser(
            title = current.title,
            channels = current.channels,
            context = current.context,
            returnTo = viewModel.lastPlayedId,
            onPlay = {
                viewModel.play(it)
                onPlay(it)
            },
            onToggleFavourite = viewModel::toggleFavourite,
            filters = { memory ->
                FilterButton("Category", current.filter.category, Modifier.remembersFocus(memory, FIRST_FILTER)) {
                    picking = FacetKind.CATEGORY
                }
                FilterButton("Country", current.filter.country?.let(current.context.catalogue::countryName)) {
                    picking = FacetKind.COUNTRY
                }
                FilterButton("Language", current.filter.language?.let(current.context.catalogue::languageName)) {
                    picking = FacetKind.LANGUAGE
                }
            },
            empty = {
                Label("No channels match these filters", style = AirwaveType.Heading)
                MutedLabel("Change a filter on the right.", style = AirwaveType.Body)
            },
        )
    }

    picking?.let { kind ->
        val catalogue = current.context.catalogue
        FilterPanel(
            kind = kind,
            facets = remember(catalogue, current.filter, kind) {
                when (kind) {
                    FacetKind.CATEGORY -> catalogue.categoriesWithin(current.filter)
                    FacetKind.COUNTRY -> catalogue.countriesWithin(current.filter)
                    FacetKind.LANGUAGE -> catalogue.languagesWithin(current.filter)
                }
            },
            pinned = when (kind) {
                FacetKind.CATEGORY -> emptyList()
                FacetKind.COUNTRY -> listOf(current.homeCountry)
                FacetKind.LANGUAGE -> listOf(current.homeLanguage, "eng")
            },
            selected = current.filter.value(kind),
            onSelect = { viewModel.setFilter(current.filter.with(kind, it)) },
            onDismiss = { picking = null },
        )
    }
}

private const val FIRST_FILTER = "filter/first"

private fun ChannelFilter.value(kind: FacetKind): String? = when (kind) {
    FacetKind.CATEGORY -> category
    FacetKind.COUNTRY -> country
    FacetKind.LANGUAGE -> language
}

private fun ChannelFilter.with(kind: FacetKind, value: String?): ChannelFilter = when (kind) {
    FacetKind.CATEGORY -> copy(category = value)
    FacetKind.COUNTRY -> copy(country = value)
    FacetKind.LANGUAGE -> copy(language = value)
}

@Composable
private fun FilterButton(label: String, value: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    ActionButton(label, onClick, modifier.fillMaxWidth(), trailing = value ?: "All", selected = value != null)
}

@Composable
private fun FilterPanel(
    kind: FacetKind,
    facets: List<Facet>,
    pinned: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember(facets, pinned) {
        val first = pinned.distinct().mapNotNull { key -> facets.find { it.key == key } }
        listOf(PanelOption("", "All")) +
            (first + (facets - first.toSet())).map { PanelOption(it.key, it.label, it.count.toString()) }
    }
    OptionPanel(
        title = when (kind) {
            FacetKind.CATEGORY -> "Category"
            FacetKind.COUNTRY -> "Country"
            FacetKind.LANGUAGE -> "Language"
        },
        options = options,
        selected = selected.orEmpty(),
        onSelect = { onSelect(it.ifEmpty { null }) },
        onDismiss = onDismiss,
    )
}

/** Channel list on the left, details of the focused channel on the right. */
@Composable
fun ChannelBrowser(
    title: String,
    channels: List<Channel>,
    context: ChannelContext,
    returnTo: String?,
    onPlay: (Channel) -> Unit,
    onToggleFavourite: (Channel) -> Unit,
    empty: @Composable () -> Unit,
    filters: (@Composable (FocusMemory) -> Unit)? = null,
) {
    val remembered = rememberFocusMemory()
    // Back from the player: go to the channel that was on last, which may not be the one it was opened with.
    val memory = remember(remembered) {
        remembered.apply {
            if (returnTo != null && current != null && channels.any { it.id == returnTo }) request(returnTo)
        }
    }
    var options by remember { mutableStateOf<Channel?>(null) }
    val focused = remember(memory.current, channels) { channels.find { it.id == memory.current } ?: channels.firstOrNull() }

    Row(
        Modifier.fillMaxSize().padding(start = SafeArea.RailWidth + 24.dp, end = SafeArea.Horizontal),
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        if (channels.isEmpty()) {
            memory.Default(FIRST_FILTER) { false }
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) { empty() }
        } else {
            ChannelList(channels, context, memory, onPlay, { options = it }, Modifier.weight(1f).fillMaxHeight())
        }
        Column(Modifier.width(320.dp).fillMaxHeight().padding(vertical = SafeArea.Vertical)) {
            Label(title, style = AirwaveType.Title)
            MutedLabel(channelCount(channels.size))
            Spacer(Modifier.height(20.dp))
            focused?.let { ChannelDetails(it, context) }
            Spacer(Modifier.weight(1f))
            filters?.let {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { it(memory) }
            }
        }
    }

    options?.let { channel ->
        ChannelActionsPanel(
            channel = channel,
            summary = context.summary(channel),
            isFavourite = context.isFavourite(channel),
            onPlay = { onPlay(channel) },
            onToggleFavourite = { onToggleFavourite(channel) },
            onDismiss = { options = null },
        )
    }
}

@Composable
private fun ChannelDetails(channel: Channel, context: ChannelContext) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChannelLogo(channel.name, channel.logoUrl, Modifier.width(176.dp).height(99.dp))
        Label(channel.name, Modifier.padding(top = 6.dp), AirwaveType.Heading, maxLines = 2)
        MutedLabel(listOfNotNull(context.country(channel), context.languages(channel)).joinToString("  ·  "), maxLines = 2)
        if (channel.categories.isNotEmpty()) MutedLabel(channel.categories.joinToString(", "))
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            channel.quality?.let { Tag(it) }
            if (channel.geoBlocked) Tag("Region-locked", AirwaveColors.Warning)
            if (channel.notAlwaysOn) Tag("Not 24/7", AirwaveColors.Warning)
        }
        MutedLabel(availability(channel, context), Modifier.padding(top = 4.dp), maxLines = 2)
    }
}

/** States only what has been observed on this TV. A listed stream is not a working stream. */
private fun availability(channel: Channel, context: ChannelContext): String {
    val health = context.health[channel.id]
    return when {
        health == null -> "Not tried on this TV yet"
        health.consecutiveFailures == 0 -> "Played last time on this TV"
        context.recentlyFailed(channel) -> "Did not play when last tried"
        else -> "Has failed on this TV before"
    }
}
