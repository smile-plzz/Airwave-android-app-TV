package io.github.smileplzz.airwave.domain.usecase

import io.github.smileplzz.airwave.domain.model.Catalogue
import io.github.smileplzz.airwave.domain.model.Channel
import java.text.Normalizer
import javax.inject.Inject

/**
 * Local search over name, alternative names, country, language and category.
 *
 * Every word of the query has to match something. Matches on the name rank above matches on metadata,
 * so "music" lists channels called Music before every channel in the Music category.
 */
class SearchChannels @Inject constructor() {

    private class Entry(
        val channel: Channel,
        val name: String,
        val altNames: List<String>,
        val metadata: String,
    )

    private var indexed: Pair<Catalogue, List<Entry>>? = null

    @Synchronized
    private fun entriesFor(catalogue: Catalogue): List<Entry> {
        indexed?.let { (source, entries) -> if (source === catalogue) return entries }
        val entries = catalogue.channels.map { channel ->
            val metadata = buildList {
                addAll(channel.categories)
                channel.countryCode?.let { add(catalogue.countryName(it)) }
                channel.languageCodes.forEach { add(catalogue.languageName(it)) }
            }
            Entry(
                channel = channel,
                name = normalise(channel.name),
                altNames = channel.altNames.map(::normalise),
                metadata = normalise(metadata.joinToString(" ")),
            )
        }
        indexed = catalogue to entries
        return entries
    }

    operator fun invoke(catalogue: Catalogue, query: String, limit: Int = 200): List<Channel> {
        // Before the empty check, so opening the search screen prepares the index for the first letter.
        val entries = entriesFor(catalogue)
        val phrase = normalise(query)
        if (phrase.isEmpty()) return emptyList()
        val words = phrase.split(' ')
        return entries
            .mapNotNull { entry -> score(entry, phrase, words)?.let { it to entry } }
            .sortedWith(compareBy({ it.first }, { it.second.name.length }, { it.second.name }))
            .take(limit)
            .map { it.second.channel }
    }

    /** Lower is better, null means no match. */
    private fun score(entry: Entry, phrase: String, words: List<String>): Int? = when {
        entry.name == phrase -> 0
        entry.name.startsWith(phrase) -> 1
        entry.name.containsWord(phrase) -> 2
        entry.altNames.any { it.startsWith(phrase) || it.containsWord(phrase) } -> 3
        entry.name.contains(phrase) -> 4
        words.all { entry.name.contains(it) } -> 5
        words.all { word -> entry.name.contains(word) || entry.altNames.any { word in it } || entry.metadata.containsWord(word) } -> 6
        else -> null
    }

    private fun String.containsWord(prefix: String) = startsWith(prefix) || contains(" $prefix")

    companion object {
        private val MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val SEPARATORS = Regex("[^\\p{L}\\p{M}\\p{N}+]+")

        /** Lower case, accents removed, punctuation collapsed, so "tele" finds "Télé". */
        fun normalise(text: String): String {
            val plain = if (Normalizer.isNormalized(text, Normalizer.Form.NFD)) text
            else Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "")
            return plain.lowercase().replace(SEPARATORS, " ").trim()
        }
    }
}
