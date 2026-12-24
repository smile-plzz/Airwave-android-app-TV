package io.github.smileplzz.airwave.data.repository

import io.github.smileplzz.airwave.core.database.HistoryEntity
import io.github.smileplzz.airwave.core.database.LibraryDao
import io.github.smileplzz.airwave.domain.model.ChannelHealth
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class DefaultLibraryRepository @Inject constructor(private val dao: LibraryDao) : LibraryRepository {

    override val favouriteIds: Flow<List<String>> = dao.favourites()
    override val historyIds: Flow<List<String>> = dao.history()
    override val health: Flow<Map<String, ChannelHealth>> = dao.health().map { rows ->
        rows.associate {
            it.channelId to ChannelHealth(
                it.channelId, it.lastSuccessAt, it.lastFailureAt, it.consecutiveFailures, it.averageStartupMs,
            )
        }
    }

    override suspend fun toggleFavourite(channelId: String) = dao.toggleFavourite(channelId, now())
    override suspend fun recordWatched(channelId: String) = dao.putHistory(HistoryEntity(channelId, now()))
    override suspend fun clearHistory() = dao.clearHistory()
    override suspend fun recordPlaybackSuccess(channelId: String, startupMs: Long) =
        dao.recordSuccess(channelId, startupMs, now())

    override suspend fun recordPlaybackFailure(channelId: String) = dao.recordFailure(channelId, now())

    private fun now() = System.currentTimeMillis()
}
