package io.github.smileplzz.airwave.parser

import io.github.smileplzz.airwave.data.parser.CatalogueBuilder
import io.github.smileplzz.airwave.data.parser.M3uEntry
import io.github.smileplzz.airwave.data.remote.ChannelMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueBuilderTest {

    private fun entry(title: String, id: String?, url: String = "https://example.com/$title", groups: List<String> = emptyList()) =
        M3uEntry(title = title, url = url, tvgId = id, groups = groups)

    private val metadata = ChannelMetadata(
        channels = mapOf("SomoyTV.bd" to ChannelMetadata.Details("BD", listOf("Somoy News"))),
        languages = mapOf("SomoyTV.bd@SD" to listOf("ben")),
        excluded = setOf("Removed.us"),
        countries = emptyList(),
        languageNames = emptyList(),
    )

    private fun build(vararg entries: M3uEntry, metadata: ChannelMetadata? = this.metadata) =
        CatalogueBuilder.build(entries.asSequence(), metadata)

    @Test
    fun `separates name, quality and labels`() {
        val channel = build(entry("Somoy TV (720p) [Not 24/7;Geo-blocked]", "SomoyTV.bd@SD")).single()

        assertEquals("Somoy TV", channel.name)
        assertEquals("720p", channel.quality)
        assertTrue(channel.geoBlocked)
        assertTrue(channel.notAlwaysOn)
    }

    @Test
    fun `adds country, language and alternative names from metadata`() {
        val channel = build(entry("Somoy TV", "SomoyTV.bd@SD")).single()

        assertEquals("SomoyTV.bd", channel.baseId)
        assertEquals("BD", channel.countryCode)
        assertEquals(listOf("ben"), channel.languageCodes)
        assertEquals(listOf("Somoy News"), channel.altNames)
    }

    @Test
    fun `leaves out blocked channels, duplicates and unplayable protocols`() {
        val channels = build(
            entry("Removed", "Removed.us@SD"),
            entry("Srt", "Srt.us@SD", url = "srt://example.com:4001"),
            entry("Kept", "Kept.us@SD"),
            entry("Kept again", "Kept.us@SD"),
        )
        assertEquals(listOf("Kept"), channels.map { it.name })
    }

    @Test
    fun `keeps earlier details when metadata is missing`() {
        val before = build(entry("Somoy TV", "SomoyTV.bd@SD")).associateBy { it.id }
        val after = CatalogueBuilder.build(sequenceOf(entry("Somoy TV", "SomoyTV.bd@SD")), null, before).single()

        assertEquals(listOf("ben"), after.languageCodes)
        assertEquals("BD", after.countryCode)
    }

    @Test
    fun `does not invent missing details`() {
        val channel = build(entry("Mystery", null, groups = listOf("Undefined"))).single()

        assertTrue(channel.categories.isEmpty())
        assertTrue(channel.languageCodes.isEmpty())
        assertNull(channel.countryCode)
        assertNull(channel.logoUrl)
    }
}
