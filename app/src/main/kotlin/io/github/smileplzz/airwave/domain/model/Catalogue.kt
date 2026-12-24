package io.github.smileplzz.airwave.domain.model

import androidx.compose.runtime.Immutable

/** A filter entry with the number of channels behind it. */
@Immutable
data class Facet(val key: String, val label: String, val count: Int, val flag: String? = null)

/**
 * The whole channel catalogue with its category, country and language indexes, built once per refresh
 * so that browsing and filtering never touch the network or the database.
 */
@Immutable
class Catalogue(
    val channels: List<Channel>,
    countries: List<Country>,
    languages: List<Language>,
) {
    private val byId = channels.associateBy { it.id }
    private val byBaseId = channels.groupBy { it.baseId }
    private val byCategory = index { it.categories }
    private val byCountry = index { listOfNotNull(it.countryCode) }
    private val byLanguage = index { it.languageCodes }
    private val countryByCode = countries.associateBy { it.code }
    private val languageByCode = languages.associateBy { it.code }

    val isEmpty: Boolean get() = channels.isEmpty()

    /** Best known categories first, then the rest by size. The set itself always comes from the source. */
    val categories: List<Facet> = byCategory
        .map { (name, items) -> Facet(name, name, items.size) }
        .sortedWith(
            compareBy<Facet> { facet -> LEADING_CATEGORIES.indexOf(facet.key).let { if (it < 0) Int.MAX_VALUE else it } }
                .thenByDescending { it.count },
        )

    val countries: List<Facet> = byCountry
        .map { (code, items) -> Facet(code, countryName(code), items.size, countryByCode[code]?.flag) }
        .sortedBy { it.label }

    val languages: List<Facet> = byLanguage
        .map { (code, items) -> Facet(code, languageName(code), items.size) }
        .sortedBy { it.label }

    fun channel(id: String): Channel? = byId[id]

    fun channels(ids: Collection<String>): List<Channel> = ids.mapNotNull(byId::get)

    /** Other feeds of the same channel, used when the chosen one will not play. */
    fun alternates(channel: Channel): List<Channel> =
        byBaseId[channel.baseId].orEmpty().filter { it.id != channel.id }

    fun countryName(code: String): String = countryByCode[code]?.name ?: code

    fun languageName(code: String): String = languageByCode[code]?.name ?: code

    fun filter(filter: ChannelFilter): List<Channel> {
        val pools = listOfNotNull(
            filter.category?.let { byCategory[it].orEmpty() },
            filter.country?.let { byCountry[it].orEmpty() },
            filter.language?.let { byLanguage[it].orEmpty() },
        )
        val smallest = pools.minByOrNull { it.size } ?: return channels
        return smallest.filter(filter::matches)
    }

    /** The same filter entries, counted within [filter] and without those that would lead to an empty list. */
    fun categoriesWithin(filter: ChannelFilter) = recount(categories, filter.copy(category = null)) { it.categories }

    fun countriesWithin(filter: ChannelFilter) =
        recount(countries, filter.copy(country = null)) { listOfNotNull(it.countryCode) }

    fun languagesWithin(filter: ChannelFilter) = recount(languages, filter.copy(language = null)) { it.languageCodes }

    private inline fun recount(facets: List<Facet>, others: ChannelFilter, keys: (Channel) -> List<String>): List<Facet> {
        if (others.isEmpty) return facets
        val counts = HashMap<String, Int>()
        for (channel in filter(others)) for (key in keys(channel)) counts[key] = (counts[key] ?: 0) + 1
        return facets.mapNotNull { facet -> counts[facet.key]?.let { facet.copy(count = it) } }
    }

    private inline fun index(keys: (Channel) -> List<String>): Map<String, List<Channel>> {
        val result = HashMap<String, MutableList<Channel>>()
        for (channel in channels) {
            for (key in keys(channel)) result.getOrPut(key) { ArrayList() }.add(channel)
        }
        return result
    }

    companion object {
        val EMPTY = Catalogue(emptyList(), emptyList(), emptyList())

        /** Editorial order only. A category missing from the source simply does not appear. */
        private val LEADING_CATEGORIES = listOf(
            "News", "Sports", "Movies", "Music", "Entertainment", "Documentary",
            "Kids", "Education", "Science", "Travel", "Lifestyle", "Religious",
        )
    }
}

/** Country and language are deliberately independent: a Bengali channel need not be from Bangladesh. */
@Immutable
data class ChannelFilter(
    val category: String? = null,
    val country: String? = null,
    val language: String? = null,
) {
    val isEmpty: Boolean get() = category == null && country == null && language == null

    fun matches(channel: Channel): Boolean =
        (category == null || category in channel.categories) &&
            (country == null || country == channel.countryCode) &&
            (language == null || language in channel.languageCodes)
}
