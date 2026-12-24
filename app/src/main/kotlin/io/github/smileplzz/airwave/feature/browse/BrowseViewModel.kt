package io.github.smileplzz.airwave.feature.browse

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.BrowseRoute
import io.github.smileplzz.airwave.core.player.PlaybackQueue
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.ChannelFilter
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import io.github.smileplzz.airwave.domain.usecase.ObserveLibrary
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class BrowseState(
    val title: String,
    val catalogueState: CatalogueState,
    val filter: ChannelFilter,
    val channels: List<Channel>,
    val context: ChannelContext,
    val homeCountry: String,
    val homeLanguage: String,
)

@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    observeLibrary: ObserveLibrary,
    private val catalogue: CatalogueRepository,
    private val library: LibraryRepository,
    private val queue: PlaybackQueue,
) : ViewModel() {

    private val initial = saved.toRoute<BrowseRoute>().let { ChannelFilter(it.category, it.country, it.language) }

    // Kept in saved state so filters survive the system reclaiming the app in the background.
    private val filter = combine(
        saved.getStateFlow("filter.category", initial.category),
        saved.getStateFlow("filter.country", initial.country),
        saved.getStateFlow("filter.language", initial.language),
        ::ChannelFilter,
    )

    private var filtered: Triple<Any, ChannelFilter, List<Channel>>? = null

    val state = combine(observeLibrary(), filter) { library, filter ->
        val source = library.catalogue
        val channels = filtered?.takeIf { it.first === source && it.second == filter }?.third
            ?: source.filter(filter).also { filtered = Triple(source, filter, it) }
        BrowseState(
            title = title(filter, source::countryName, source::languageName),
            catalogueState = library.catalogueState,
            filter = filter,
            channels = channels,
            context = ChannelContext(source, library.favouriteIds.toSet(), library.health),
            homeCountry = library.settings.homeCountry,
            homeLanguage = library.settings.homeLanguage,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lastPlayedId: String? get() = queue.currentId

    fun setFilter(filter: ChannelFilter) {
        saved["filter.category"] = filter.category
        saved["filter.country"] = filter.country
        saved["filter.language"] = filter.language
    }

    fun play(channel: Channel) = queue.start(state.value?.channels.orEmpty(), channel)

    fun toggleFavourite(channel: Channel) {
        viewModelScope.launch { library.toggleFavourite(channel.id) }
    }

    fun retry() = catalogue.requestRefresh()

    private fun title(filter: ChannelFilter, country: (String) -> String, language: (String) -> String): String =
        listOfNotNull(filter.category, filter.country?.let(country), filter.language?.let(language))
            .joinToString(" · ").ifEmpty { "Live TV" }
}
