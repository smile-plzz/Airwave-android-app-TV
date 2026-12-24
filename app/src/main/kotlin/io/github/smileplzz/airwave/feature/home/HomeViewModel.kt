package io.github.smileplzz.airwave.feature.home

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.smileplzz.airwave.core.player.PlaybackQueue
import io.github.smileplzz.airwave.core.ui.ChannelContext
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.ChannelFilter
import io.github.smileplzz.airwave.domain.model.Facet
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import io.github.smileplzz.airwave.domain.usecase.Library
import io.github.smileplzz.airwave.domain.usecase.ObserveLibrary
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
sealed interface HomeShelf {
    val id: String
    val title: String

    data class Resume(val channel: Channel) : HomeShelf {
        override val id = "resume"
        override val title = "Continue watching"
    }

    /** [queue] is the full list behind the shelf, so channel up/down goes past the last card. */
    data class Channels(
        override val id: String,
        override val title: String,
        val items: List<Channel>,
        val queue: List<Channel>,
    ) : HomeShelf

    data class Facets(
        override val id: String,
        override val title: String,
        val kind: FacetKind,
        val items: List<Facet>,
        val hasMore: Boolean,
    ) : HomeShelf
}

/** Part of a navigation route, which looks the class up by name at run time. */
@Keep
enum class FacetKind { CATEGORY, COUNTRY, LANGUAGE }

@Immutable
sealed interface HomeState {
    data object Loading : HomeState
    data class Unavailable(val refreshing: Boolean) : HomeState
    data class Ready(val shelves: List<HomeShelf>, val context: ChannelContext) : HomeState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeLibrary: ObserveLibrary,
    private val catalogue: CatalogueRepository,
    private val library: LibraryRepository,
    private val queue: PlaybackQueue,
) : ViewModel() {

    val state = observeLibrary()
        .map { library ->
            when (val state = library.catalogueState) {
                CatalogueState.Loading -> HomeState.Loading
                is CatalogueState.Unavailable -> HomeState.Unavailable(state.refreshing)
                is CatalogueState.Ready -> HomeState.Ready(
                    shelves(library),
                    ChannelContext(library.catalogue, library.favouriteIds.toSet(), library.health),
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState.Loading)

    fun play(channel: Channel, from: List<Channel>) = queue.start(from, channel)

    fun toggleFavourite(channel: Channel) {
        viewModelScope.launch { library.toggleFavourite(channel.id) }
    }

    fun retry() = catalogue.requestRefresh()
}

internal const val SHELF_SIZE = 20
private const val FACET_SHELF_SIZE = 12

/** Shelves with nothing in them are left out rather than shown empty. */
internal fun shelves(library: Library): List<HomeShelf> = buildList {
    val catalogue = library.catalogue
    val history = library.history

    fun channels(id: String, title: String, all: List<Channel>) {
        if (all.isNotEmpty()) add(HomeShelf.Channels(id, title, all.take(SHELF_SIZE), all))
    }

    fun facets(id: String, title: String, kind: FacetKind, all: List<Facet>) {
        if (all.isNotEmpty()) {
            add(HomeShelf.Facets(id, title, kind, all.take(FACET_SHELF_SIZE), all.size > FACET_SHELF_SIZE))
        }
    }

    history.firstOrNull()?.let { add(HomeShelf.Resume(it)) }
    channels("recent", "Recently watched", history.drop(1))
    channels("favourites", "Your favourites", library.favourites)
    facets("categories", "Browse by category", FacetKind.CATEGORY, catalogue.categories)

    val country = library.settings.homeCountry
    val language = library.settings.homeLanguage
    channels(
        "country", "From ${catalogue.countryName(country)}",
        library.recommendable(catalogue.filter(ChannelFilter(country = country))),
    )
    channels(
        "language", "${catalogue.languageName(language)} channels",
        library.recommendable(catalogue.filter(ChannelFilter(language = language))),
    )
    facets("countries", "Explore by country", FacetKind.COUNTRY, catalogue.countries.sortedByDescending { it.count })
    facets("languages", "Explore by language", FacetKind.LANGUAGE, catalogue.languages.sortedByDescending { it.count })
}
