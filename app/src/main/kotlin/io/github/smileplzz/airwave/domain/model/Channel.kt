package io.github.smileplzz.airwave.domain.model

import androidx.compose.runtime.Immutable

/**
 * One playable feed from the catalogue.
 *
 * [id] is the playlist's `tvg-id`, for example `SomoyTV.bd@SD`. [baseId] is the part before the `@`,
 * shared by every feed of the same channel, and is what alternate feeds are matched on.
 */
@Immutable
data class Channel(
    val id: String,
    val baseId: String,
    val name: String,
    val streamUrl: String,
    val altNames: List<String> = emptyList(),
    val logoUrl: String? = null,
    val categories: List<String> = emptyList(),
    val countryCode: String? = null,
    val languageCodes: List<String> = emptyList(),
    val quality: String? = null,
    val geoBlocked: Boolean = false,
    val notAlwaysOn: Boolean = false,
    val userAgent: String? = null,
    val referrer: String? = null,
)

@Immutable
data class Country(val code: String, val name: String, val flag: String? = null)

@Immutable
data class Language(val code: String, val name: String)

/** What this device has observed about a stream. Never inferred, only recorded from real playback. */
@Immutable
data class ChannelHealth(
    val channelId: String,
    val lastSuccessAt: Long? = null,
    val lastFailureAt: Long? = null,
    val consecutiveFailures: Int = 0,
    val averageStartupMs: Long? = null,
) {
    /** Failing repeatedly, so it should stay out of the home shelves. It is never removed from lists. */
    val isUnreliable: Boolean get() = consecutiveFailures >= UNRELIABLE_AFTER

    /** Failed recently enough that the list should say so. */
    fun isTemporarilyUnavailable(now: Long): Boolean =
        consecutiveFailures > 0 && lastFailureAt != null && now - lastFailureAt < UNAVAILABLE_WINDOW_MS

    companion object {
        const val UNRELIABLE_AFTER = 3
        const val UNAVAILABLE_WINDOW_MS = 6 * 60 * 60 * 1000L
    }
}
