package io.github.smileplzz.airwave.data.parser

import io.github.smileplzz.airwave.data.remote.ChannelMetadata
import io.github.smileplzz.airwave.domain.model.Channel
import java.util.Locale

/** Turns raw playlist entries plus iptv-org metadata into normalised channels. */
object CatalogueBuilder {

    private val LABEL = Regex("\\s*\\[([^\\]]*)]\\s*$")
    private val QUALITY = Regex("\\s*\\((\\d{3,4}[pi])\\)\\s*$")
    private val PLAYABLE_SCHEMES = listOf("http://", "https://", "rtsp://")
    private const val UNCATEGORISED = "undefined"

    /**
     * @param previous channels from the last good catalogue, used to fill country, language and
     * alternative names when [metadata] could not be downloaded this time.
     */
    fun build(
        entries: Sequence<M3uEntry>,
        metadata: ChannelMetadata?,
        previous: Map<String, Channel> = emptyMap(),
    ): List<Channel> {
        val seen = HashSet<String>()
        return entries.mapNotNull { entry ->
            if (PLAYABLE_SCHEMES.none { entry.url.startsWith(it, ignoreCase = true) }) return@mapNotNull null
            val title = parseTitle(entry.title)
            val id = entry.tvgId ?: entry.url
            val baseId = id.substringBefore('@')
            if (metadata != null && baseId in metadata.excluded) return@mapNotNull null
            if (title.name.isEmpty() || !seen.add(id)) return@mapNotNull null

            val details = metadata?.channels?.get(baseId)
            val known = previous[id]
            Channel(
                id = id,
                baseId = baseId,
                name = title.name,
                streamUrl = entry.url,
                altNames = details?.altNames ?: known?.altNames.orEmpty(),
                logoUrl = entry.logo?.takeIf { it.startsWith("http", ignoreCase = true) },
                categories = entry.groups.filterNot { it.equals(UNCATEGORISED, ignoreCase = true) }.distinct(),
                countryCode = details?.country ?: known?.countryCode ?: countryFromId(entry.tvgId),
                languageCodes = metadata?.languages?.get(id) ?: known?.languageCodes.orEmpty(),
                quality = title.quality,
                geoBlocked = title.labels.any { it.equals("Geo-blocked", ignoreCase = true) },
                notAlwaysOn = title.labels.any { it.equals("Not 24/7", ignoreCase = true) },
                userAgent = entry.userAgent,
                referrer = entry.referrer,
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }).toList()
    }

    private class Title(val name: String, val quality: String?, val labels: List<String>)

    /** Splits "Channel HD (720p) [Geo-blocked]" into its name, quality and labels. */
    private fun parseTitle(raw: String): Title {
        var name = raw.trim()
        val labels = ArrayList<String>()
        while (name.endsWith(']')) {
            val match = LABEL.find(name) ?: break
            labels += match.groupValues[1].split(';').map { it.trim() }
            name = name.removeRange(match.range)
        }
        val quality = if (name.endsWith(')')) QUALITY.find(name) else null
        if (quality != null) name = name.removeRange(quality.range)
        return Title(name.trim(), quality?.groupValues?.get(1), labels)
    }

    private fun countryFromId(tvgId: String?): String? =
        tvgId?.substringBefore('@')?.substringAfterLast('.', "")
            ?.takeIf { it.length == 2 && it.all { char -> char in 'a'..'z' } }
            ?.uppercase(Locale.ROOT)
}
