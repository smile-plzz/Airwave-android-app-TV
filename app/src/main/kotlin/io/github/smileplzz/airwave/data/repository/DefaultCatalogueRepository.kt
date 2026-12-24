package io.github.smileplzz.airwave.data.repository

import android.util.Log
import io.github.smileplzz.airwave.core.database.CatalogueDao
import io.github.smileplzz.airwave.core.database.ChannelEntity
import io.github.smileplzz.airwave.core.database.CountryEntity
import io.github.smileplzz.airwave.core.database.LanguageEntity
import io.github.smileplzz.airwave.core.preferences.AppPreferences
import io.github.smileplzz.airwave.core.utils.ApplicationScope
import io.github.smileplzz.airwave.data.parser.CatalogueBuilder
import io.github.smileplzz.airwave.data.remote.ChannelMetadata
import io.github.smileplzz.airwave.data.remote.IptvOrgApi
import io.github.smileplzz.airwave.domain.model.Catalogue
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.Country
import io.github.smileplzz.airwave.domain.model.Language
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.repository.RefreshFailure
import io.github.smileplzz.airwave.domain.repository.RefreshStatus
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

@Singleton
class DefaultCatalogueRepository @Inject constructor(
    private val api: IptvOrgApi,
    private val dao: CatalogueDao,
    private val preferences: AppPreferences,
    @param:ApplicationScope private val scope: CoroutineScope,
) : CatalogueRepository {

    private val _state = MutableStateFlow<CatalogueState>(CatalogueState.Loading)
    override val state = _state.asStateFlow()

    private val _refreshStatus = MutableStateFlow<RefreshStatus>(RefreshStatus.Idle)
    override val refreshStatus = _refreshStatus.asStateFlow()

    private val refreshLock = Mutex()
    private val cacheLoaded = scope.async(Dispatchers.Default) { loadCache() }

    private suspend fun loadCache() {
        val channels = dao.channels().map { it.toDomain() }
        _state.value = if (channels.isEmpty()) {
            CatalogueState.Unavailable(refreshing = false)
        } else {
            CatalogueState.Ready(
                Catalogue(
                    channels = channels,
                    countries = dao.countries().map { Country(it.code, it.name, it.flag) },
                    languages = dao.languages().map { Language(it.code, it.name) },
                ),
            )
        }
    }

    override fun requestRefresh() {
        scope.launch { refresh() }
    }

    override fun refreshIfStale() {
        scope.launch {
            cacheLoaded.await()
            val settings = preferences.settings.first()
            val age = System.currentTimeMillis() - (settings.lastRefreshAt ?: 0)
            val missing = _state.value !is CatalogueState.Ready
            if (missing || (settings.autoRefresh && age !in 0..STALE_AFTER_MS)) refresh()
        }
    }

    override suspend fun refresh(): Boolean {
        cacheLoaded.await()
        if (!refreshLock.tryLock()) return false
        try {
            _refreshStatus.value = RefreshStatus.Running
            if (_state.value !is CatalogueState.Ready) _state.value = CatalogueState.Unavailable(refreshing = true)
            withContext(Dispatchers.Default) {
                val download = download()
                // Show it before storing it: writing thousands of rows is slow on a cheap TV.
                _state.value = CatalogueState.Ready(download.catalogue())
                download.store()
            }
            preferences.setLastRefresh(System.currentTimeMillis())
            _refreshStatus.value = RefreshStatus.Idle
            return true
        } catch (error: IOException) {
            fail(RefreshFailure.NETWORK, error)
        } catch (error: BadCatalogueException) {
            fail(RefreshFailure.BAD_DATA, error)
        } finally {
            if (_refreshStatus.value == RefreshStatus.Running) _refreshStatus.value = RefreshStatus.Idle
            refreshLock.unlock()
        }
        return false
    }

    private fun fail(reason: RefreshFailure, error: Exception) {
        Log.w(TAG, "Catalogue refresh failed, keeping the previous one", error)
        if (_state.value !is CatalogueState.Ready) _state.value = CatalogueState.Unavailable(refreshing = false)
        _refreshStatus.value = RefreshStatus.Failed(reason)
    }

    private suspend fun download(): Download = coroutineScope {
        val playlist = async { api.playlist() }
        val metadata = async { metadataOrNull() }
        val current = (_state.value as? CatalogueState.Ready)?.catalogue
        val details = metadata.await()

        // Without metadata there is no adult or takedown filter, so a first run must not go ahead without it.
        if (details == null && current == null) throw IOException("Channel metadata is unavailable")

        val previous = current?.channels.orEmpty().associateBy { it.id }
        val entries = playlist.await()
        val channels = CatalogueBuilder.build(entries.asSequence(), details, previous)
            .let { built -> if (details == null) built.filter { it.id in previous } else built }
        if (channels.size < MIN_CHANNELS || channels.size < previous.size / 2) {
            throw BadCatalogueException("Only ${channels.size} channels, had ${previous.size}")
        }

        val countries = details?.countries ?: dao.countries().map { Country(it.code, it.name, it.flag) }
        val usedLanguages = channels.flatMapTo(HashSet()) { it.languageCodes }
        val languages = details?.languageNames?.filter { it.code in usedLanguages }
            ?: dao.languages().map { Language(it.code, it.name) }

        Download(channels, countries, languages)
    }

    private inner class Download(
        private val channels: List<Channel>,
        private val countries: List<Country>,
        private val languages: List<Language>,
    ) {
        fun catalogue() = Catalogue(channels, countries, languages)

        suspend fun store() = dao.replace(
            channels = channels.mapIndexed { index, channel -> channel.toEntity(index) },
            countries = countries.map { CountryEntity(it.code, it.name, it.flag) },
            languages = languages.map { LanguageEntity(it.code, it.name) },
        )
    }

    private suspend fun metadataOrNull(): ChannelMetadata? = try {
        api.metadata()
    } catch (error: IOException) {
        Log.w(TAG, "Metadata download failed", error)
        null
    }

    private class BadCatalogueException(message: String) : Exception(message)

    private companion object {
        const val TAG = "Catalogue"
        const val MIN_CHANNELS = 100
        const val STALE_AFTER_MS = 24 * 60 * 60 * 1000L
    }
}

internal fun ChannelEntity.toDomain() = Channel(
    id = id, baseId = baseId, name = name, streamUrl = streamUrl, altNames = altNames, logoUrl = logoUrl,
    categories = categories, countryCode = countryCode, languageCodes = languageCodes, quality = quality,
    geoBlocked = geoBlocked, notAlwaysOn = notAlwaysOn, userAgent = userAgent, referrer = referrer,
)

internal fun Channel.toEntity(position: Int) = ChannelEntity(
    id = id, baseId = baseId, name = name, streamUrl = streamUrl, altNames = altNames, logoUrl = logoUrl,
    categories = categories, countryCode = countryCode, languageCodes = languageCodes, quality = quality,
    geoBlocked = geoBlocked, notAlwaysOn = notAlwaysOn, userAgent = userAgent, referrer = referrer,
    position = position,
)
