package io.github.smileplzz.airwave.data.parser

import java.io.BufferedReader

/** One playlist entry, exactly as listed: no enrichment and no guessing. */
data class M3uEntry(
    val title: String,
    val url: String,
    val tvgId: String? = null,
    val tvgName: String? = null,
    val logo: String? = null,
    val groups: List<String> = emptyList(),
    val userAgent: String? = null,
    val referrer: String? = null,
)

/**
 * Streaming parser for extended M3U playlists.
 *
 * Malformed entries are skipped rather than failing the playlist: an `#EXTINF` without a URL is dropped,
 * and a URL without an `#EXTINF` is ignored.
 */
object M3uParser {

    fun parse(reader: BufferedReader): Sequence<M3uEntry> = sequence {
        var info: String? = null
        val options = HashMap<String, String>()

        for (raw in reader.lineSequence()) {
            val line = raw.removePrefix("\uFEFF").trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    info = line
                    options.clear()
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val option = line.substring("#EXTVLCOPT:".length)
                    val split = option.indexOf('=')
                    if (split > 0) options[option.substring(0, split).trim().lowercase()] = option.substring(split + 1).trim()
                }
                line.startsWith("#") -> Unit
                else -> {
                    info?.let { yield(entry(it, line, options)) }
                    info = null
                    options.clear()
                }
            }
        }
    }

    private fun entry(info: String, url: String, options: Map<String, String>): M3uEntry {
        val (attributes, title) = readInfo(info)
        fun attribute(name: String) = attributes[name]?.takeIf { it.isNotBlank() }
        return M3uEntry(
            title = title.ifBlank { attribute("tvg-name") ?: "" },
            url = url,
            tvgId = attribute("tvg-id"),
            tvgName = attribute("tvg-name"),
            logo = attribute("tvg-logo"),
            groups = attribute("group-title")?.split(';')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
            userAgent = attribute("http-user-agent") ?: options["http-user-agent"],
            referrer = attribute("http-referrer") ?: options["http-referrer"],
        )
    }

    /**
     * Reads `key="value"` pairs, then the title after the first comma that is outside quotes.
     * Values legitimately contain commas (user agents do), so splitting on the last comma is wrong.
     *
     * It jumps between quotes with `indexOf` rather than walking characters: there are millions of them.
     */
    private fun readInfo(line: String): Pair<Map<String, String>, String> {
        val attributes = HashMap<String, String>()
        var position = line.indexOf(':') + 1
        while (true) {
            val open = line.indexOf('"', position)
            val comma = line.indexOf(',', position)
            if (comma >= 0 && (open < 0 || comma < open)) return attributes to line.substring(comma + 1).trim()
            if (open < 0) return attributes to ""

            val close = line.indexOf('"', open + 1)
            // Unterminated quote: treat everything after the last comma as the title.
            if (close < 0) return attributes to line.substringAfterLast(',', "").trim()

            val equals = line.lastIndexOf('=', open)
            if (equals >= position) {
                val keyStart = line.lastIndexOf(' ', equals) + 1
                attributes[line.substring(maxOf(keyStart, position), equals).lowercase()] = line.substring(open + 1, close)
            }
            position = close + 1
        }
    }
}
