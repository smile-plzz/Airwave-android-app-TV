package io.github.smileplzz.airwave.domain.repository

import io.github.smileplzz.airwave.domain.model.Catalogue
import io.github.smileplzz.airwave.domain.model.ChannelHealth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

sealed interface CatalogueState {
    /** Reading the local copy; the network has not been needed yet. */
    data object Loading : CatalogueState

    /** Nothing cached and nothing downloaded. */
    data class Unavailable(val refreshing: Boolean) : CatalogueState

    data class Ready(val catalogue: Catalogue) : CatalogueState
}

sealed interface RefreshStatus {
    data object Idle : RefreshStatus
    data object Running : RefreshStatus
    data class Failed(val reason: RefreshFailure) : RefreshStatus
}

enum class RefreshFailure { NETWORK, BAD_DATA }

interface CatalogueRepository {
    val state: StateFlow<CatalogueState>
    val refreshStatus: StateFlow<RefreshStatus>

    /** Downloads and swaps in a new catalogue. On failure the current one stays in place. */
    suspend fun refresh(): Boolean

    /** Refreshes in the background when there is no catalogue or the cached one is old. */
    fun refreshIfStale()

    fun requestRefresh()
}

interface LibraryRepository {
    /** Newest first. */
    val favouriteIds: Flow<List<String>>

    /** Most recently watched first. */
    val historyIds: Flow<List<String>>
    val health: Flow<Map<String, ChannelHealth>>

    suspend fun toggleFavourite(channelId: String)
    suspend fun recordWatched(channelId: String)
    suspend fun clearHistory()
    suspend fun recordPlaybackSuccess(channelId: String, startupMs: Long)
    suspend fun recordPlaybackFailure(channelId: String)
}
