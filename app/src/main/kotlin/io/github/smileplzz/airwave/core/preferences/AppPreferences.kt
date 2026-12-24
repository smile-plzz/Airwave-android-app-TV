package io.github.smileplzz.airwave.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class MaxQuality(val height: Int?) { AUTO(null), HD(720), SD(480) }

data class Settings(
    val homeCountry: String = "BD",
    val homeLanguage: String = "ben",
    val maxQuality: MaxQuality = MaxQuality.AUTO,
    val tryOtherFeeds: Boolean = true,
    val hideUnreliable: Boolean = true,
    val autoRefresh: Boolean = true,
    val resumeOnLaunch: Boolean = false,
    val lastRefreshAt: Long? = null,
)

@Singleton
class AppPreferences @Inject constructor(private val store: DataStore<Preferences>) {

    val settings: Flow<Settings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { values ->
            val defaults = Settings()
            Settings(
                homeCountry = values[HOME_COUNTRY] ?: defaults.homeCountry,
                homeLanguage = values[HOME_LANGUAGE] ?: defaults.homeLanguage,
                maxQuality = MaxQuality.entries.find { it.name == values[MAX_QUALITY] } ?: defaults.maxQuality,
                tryOtherFeeds = values[TRY_OTHER_FEEDS] ?: defaults.tryOtherFeeds,
                hideUnreliable = values[HIDE_UNRELIABLE] ?: defaults.hideUnreliable,
                autoRefresh = values[AUTO_REFRESH] ?: defaults.autoRefresh,
                resumeOnLaunch = values[RESUME_ON_LAUNCH] ?: defaults.resumeOnLaunch,
                lastRefreshAt = values[LAST_REFRESH_AT],
            )
        }

    suspend fun update(transform: (Settings) -> Settings) {
        val next = transform(settings.first())
        store.edit { values ->
            values[HOME_COUNTRY] = next.homeCountry
            values[HOME_LANGUAGE] = next.homeLanguage
            values[MAX_QUALITY] = next.maxQuality.name
            values[TRY_OTHER_FEEDS] = next.tryOtherFeeds
            values[HIDE_UNRELIABLE] = next.hideUnreliable
            values[AUTO_REFRESH] = next.autoRefresh
            values[RESUME_ON_LAUNCH] = next.resumeOnLaunch
        }
    }

    suspend fun setLastRefresh(at: Long) {
        store.edit { it[LAST_REFRESH_AT] = at }
    }

    private companion object {
        val HOME_COUNTRY = stringPreferencesKey("home_country")
        val HOME_LANGUAGE = stringPreferencesKey("home_language")
        val MAX_QUALITY = stringPreferencesKey("max_quality")
        val TRY_OTHER_FEEDS = booleanPreferencesKey("try_other_feeds")
        val HIDE_UNRELIABLE = booleanPreferencesKey("hide_unreliable")
        val AUTO_REFRESH = booleanPreferencesKey("auto_refresh")
        val RESUME_ON_LAUNCH = booleanPreferencesKey("resume_on_launch")
        val LAST_REFRESH_AT = longPreferencesKey("last_refresh_at")
    }
}
