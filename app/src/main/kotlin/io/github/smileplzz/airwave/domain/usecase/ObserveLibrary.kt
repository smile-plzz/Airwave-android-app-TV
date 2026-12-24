package io.github.smileplzz.airwave.domain.usecase

import io.github.smileplzz.airwave.core.preferences.AppPreferences
import io.github.smileplzz.airwave.core.preferences.Settings
import io.github.smileplzz.airwave.domain.model.Catalogue
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.ChannelHealth
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The catalogue joined with what this viewer has saved, watched and seen fail. */
data class Library(
    val catalogueState: CatalogueState,
    val favouriteIds: List<String>,
    val historyIds: List<String>,
    val health: Map<String, ChannelHealth>,
    val settings: Settings,
) {
    val catalogue: Catalogue = (catalogueState as? CatalogueState.Ready)?.catalogue ?: Catalogue.EMPTY
    val favourites: List<Channel> get() = catalogue.channels(favouriteIds)
    val history: List<Channel> get() = catalogue.channels(historyIds)

    /** For suggestions only. Lists the viewer opens on purpose always show everything. */
    fun recommendable(channels: List<Channel>): List<Channel> =
        if (settings.hideUnreliable) channels.filter { health[it.id]?.isUnreliable != true } else channels
}

class ObserveLibrary @Inject constructor(
    private val catalogue: CatalogueRepository,
    private val library: LibraryRepository,
    private val preferences: AppPreferences,
) {
    operator fun invoke(): Flow<Library> = combine(
        catalogue.state, library.favouriteIds, library.historyIds, library.health, preferences.settings, ::Library,
    )
}
