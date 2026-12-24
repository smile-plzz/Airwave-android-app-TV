package io.github.smileplzz.airwave.domain

import io.github.smileplzz.airwave.domain.model.Catalogue
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.ChannelFilter
import io.github.smileplzz.airwave.domain.model.ChannelHealth
import io.github.smileplzz.airwave.domain.model.Country
import io.github.smileplzz.airwave.domain.model.Language
import io.github.smileplzz.airwave.domain.usecase.SearchChannels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun channel(
    id: String,
    name: String,
    country: String? = null,
    languages: List<String> = emptyList(),
    categories: List<String> = emptyList(),
    altNames: List<String> = emptyList(),
) = Channel(
    id = id, baseId = id.substringBefore('@'), name = name, streamUrl = "https://example.com/$id",
    countryCode = country, languageCodes = languages, categories = categories, altNames = altNames,
)

private val catalogue = Catalogue(
    channels = listOf(
        channel("Somoy.bd@SD", "Somoy TV", "BD", listOf("ben"), listOf("News"), listOf("সময় টিভি")),
        channel("Somoy.bd@HD", "Somoy TV HD", "BD", listOf("ben"), listOf("News")),
        channel("Jalsha.in@SD", "Star Jalsha", "IN", listOf("ben"), listOf("Entertainment")),
        channel("BdEnglish.bd@SD", "Dhaka English", "BD", listOf("eng"), listOf("News", "Weather")),
        channel("Tele.fr@SD", "Télé Musique", "FR", listOf("fra"), listOf("Music")),
        channel("Bare.xx@SD", "Bare"),
    ),
    countries = listOf(Country("BD", "Bangladesh"), Country("IN", "India"), Country("FR", "France"), Country("AF", "Afghanistan")),
    languages = listOf(Language("ben", "Bengali"), Language("eng", "English"), Language("fra", "French")),
)

class CatalogueTest {

    private fun names(filter: ChannelFilter) = catalogue.filter(filter).map { it.name }

    @Test
    fun `country and language are independent filters`() {
        assertEquals(listOf("Somoy TV", "Somoy TV HD", "Dhaka English"), names(ChannelFilter(country = "BD")))
        assertEquals(listOf("Somoy TV", "Somoy TV HD", "Star Jalsha"), names(ChannelFilter(language = "ben")))
        assertEquals(listOf("Dhaka English"), names(ChannelFilter(country = "BD", language = "eng")))
    }

    @Test
    fun `filters combine, and an empty filter keeps everything`() {
        assertEquals(listOf("Star Jalsha"), names(ChannelFilter("Entertainment", "IN", "ben")))
        assertTrue(names(ChannelFilter("Music", "BD")).isEmpty())
        assertEquals(6, names(ChannelFilter()).size)
    }

    @Test
    fun `facets come from the channels, with leading categories first`() {
        assertEquals(listOf("News", "Music", "Entertainment", "Weather"), catalogue.categories.map { it.key })
        assertEquals(listOf("Bangladesh", "France", "India"), catalogue.countries.map { it.label })
        assertEquals(3, catalogue.languages.first { it.key == "ben" }.count)
    }

    @Test
    fun `filter choices are counted within the other filters`() {
        val within = ChannelFilter(category = "News", country = "BD")
        assertEquals(listOf("News" to 3, "Weather" to 1), catalogue.categoriesWithin(within).map { it.key to it.count })
        assertEquals(listOf("ben" to 2, "eng" to 1), catalogue.languagesWithin(within).map { it.key to it.count })
    }

    @Test
    fun `alternates are other feeds of the same channel only`() {
        val somoy = catalogue.channel("Somoy.bd@SD")!!
        assertEquals(listOf("Somoy.bd@HD"), catalogue.alternates(somoy).map { it.id })
    }

    @Test
    fun `health marks repeated failures without treating old ones as current`() {
        val health = ChannelHealth("a", lastFailureAt = 1_000, consecutiveFailures = 3)
        assertTrue(health.isUnreliable)
        assertTrue(health.isTemporarilyUnavailable(2_000))
        assertFalse(health.isTemporarilyUnavailable(1_000 + ChannelHealth.UNAVAILABLE_WINDOW_MS))
        assertFalse(health.copy(consecutiveFailures = 0).isUnreliable)
    }
}

class SearchChannelsTest {

    private val search = SearchChannels()

    private fun names(query: String) = search(catalogue, query).map { it.name }

    @Test
    fun `matches names, accents and alternative names`() {
        assertEquals(listOf("Somoy TV", "Somoy TV HD"), names("som"))
        assertEquals(listOf("Télé Musique"), names("tele mus"))
        assertEquals(listOf("Somoy TV"), names("সময়"))
    }

    @Test
    fun `matches country, language and category together`() {
        assertEquals(setOf("Somoy TV", "Somoy TV HD", "Dhaka English"), names("bangladesh").toSet())
        assertEquals(setOf("Somoy TV", "Somoy TV HD"), names("bengali news").toSet())
    }

    @Test
    fun `name matches rank above metadata matches`() {
        assertEquals("Dhaka English", names("english").first())
    }

    @Test
    fun `blank and unmatched queries return nothing`() {
        assertTrue(names("  ").isEmpty())
        assertTrue(names("zzz").isEmpty())
    }
}
