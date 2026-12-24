package io.github.smileplzz.airwave.parser

import io.github.smileplzz.airwave.data.parser.M3uEntry
import io.github.smileplzz.airwave.data.parser.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    private fun parse(text: String): List<M3uEntry> = M3uParser.parse(text.trimIndent().reader().buffered()).toList()

    @Test
    fun `reads every supported attribute`() {
        val entry = parse(
            """
            #EXTM3U x-tvg-url="https://example.com/guide.xml"
            #EXTINF:-1 tvg-id="SomoyTV.bd@SD" tvg-name="Somoy" tvg-logo="https://example.com/a.png" group-title="News;General",Somoy TV (720p)
            https://example.com/live.m3u8
            """,
        ).single()

        assertEquals("SomoyTV.bd@SD", entry.tvgId)
        assertEquals("Somoy", entry.tvgName)
        assertEquals("https://example.com/a.png", entry.logo)
        assertEquals(listOf("News", "General"), entry.groups)
        assertEquals("Somoy TV (720p)", entry.title)
        assertEquals("https://example.com/live.m3u8", entry.url)
    }

    @Test
    fun `commas inside a quoted user agent do not end the attributes`() {
        val entry = parse(
            """
            #EXTINF:-1 tvg-id="A.us" http-user-agent="Mozilla/5.0 (KHTML, like Gecko)" group-title="News",Channel, the second
            http://example.com/a
            """,
        ).single()

        assertEquals("Mozilla/5.0 (KHTML, like Gecko)", entry.userAgent)
        assertEquals("Channel, the second", entry.title)
    }

    @Test
    fun `reads request headers from VLC options and drops them for the next entry`() {
        val (first, second) = parse(
            """
            #EXTINF:-1,One
            #EXTVLCOPT:http-referrer=https://example.com/?a=b
            #EXTVLCOPT:http-user-agent=Agent/1.0
            http://example.com/1
            #EXTINF:-1,Two
            http://example.com/2
            """,
        )

        assertEquals("https://example.com/?a=b", first.referrer)
        assertEquals("Agent/1.0", first.userAgent)
        assertNull(second.referrer)
        assertNull(second.userAgent)
    }

    @Test
    fun `malformed entries are skipped without losing the rest`() {
        val entries = parse(
            """
            http://example.com/no-info
            #EXTINF:-1,Missing url
            #EXTINF:-1 tvg-id="broken,Unclosed quote
            http://example.com/unclosed
            #EXTINF
            http://example.com/bare
            #EXTINF:-1 tvg-id="" group-title="",Good
            http://example.com/good
            """,
        )

        assertEquals(listOf("Unclosed quote", "", "Good"), entries.map { it.title })
        assertNull(entries.last().tvgId)
        assertTrue(entries.last().groups.isEmpty())
    }

    @Test
    fun `handles windows line endings, a byte order mark and an empty file`() {
        val entries = M3uParser.parse("\uFEFF#EXTM3U\r\n#EXTINF:-1,A\r\nhttp://a\r\n".reader().buffered()).toList()
        assertEquals("http://a", entries.single().url)
        assertTrue(parse("").isEmpty())
    }
}
