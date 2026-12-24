package io.github.smileplzz.airwave.data.remote

import android.util.JsonReader
import android.util.JsonToken
import io.github.smileplzz.airwave.data.parser.M3uEntry
import io.github.smileplzz.airwave.data.parser.M3uParser
import io.github.smileplzz.airwave.domain.model.Country
import io.github.smileplzz.airwave.domain.model.Language
import java.io.BufferedReader
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request

/** The parts of the iptv-org database that the playlist itself does not carry. */
class ChannelMetadata(
    val channels: Map<String, Details>,
    /** Keyed by full feed id, for example `SomoyTV.bd@SD`. */
    val languages: Map<String, List<String>>,
    /** Base ids that must not be listed: adult channels and copyright-holder removals. */
    val excluded: Set<String>,
    val countries: List<Country>,
    val languageNames: List<Language>,
) {
    class Details(val country: String?, val altNames: List<String>)
}

/**
 * Read-only client for the files iptv-org publishes on GitHub Pages.
 *
 * Parsing uses the platform's [JsonReader] on purpose. The metadata is 16 MB of JSON, read mostly on the first
 * launch, when the app's own code has not been compiled yet. The platform reader always is, which makes that
 * launch several times faster than with a bundled JSON library.
 */
class IptvOrgApi(private val client: OkHttpClient, private val baseUrl: String) {

    @Inject
    constructor(client: OkHttpClient) : this(client, "https://iptv-org.github.io")

    suspend fun playlist(): List<M3uEntry> = get("/iptv/index.m3u") { reader ->
        M3uParser.parse(reader).toList()
    }

    /** The channel and feed files are large, so they are streamed and only the needed fields are kept. */
    suspend fun metadata(): ChannelMetadata = coroutineScope {
        val channels = async { details() }
        val languages = async { feedLanguages() }
        val blocked = async { blocked() }
        val countries = async { countries() }
        val names = async { languageNames() }
        val (details, adult) = channels.await()
        ChannelMetadata(details, languages.await(), blocked.await() + adult, countries.await(), names.await())
    }

    private suspend fun details(): Pair<Map<String, ChannelMetadata.Details>, Set<String>> {
        val details = HashMap<String, ChannelMetadata.Details>(65_536)
        val adult = HashSet<String>()
        forEachObject("/api/channels.json") { json ->
            var id = ""
            var country: String? = null
            var altNames = emptyList<String>()
            var isAdult = false
            json.fields { name ->
                when (name) {
                    "id" -> id = json.nextString()
                    "country" -> country = json.stringOrNull()
                    "alt_names" -> altNames = json.strings()
                    "is_nsfw" -> isAdult = json.nextBoolean()
                    else -> json.skipValue()
                }
            }
            if (isAdult) adult += id
            details[id] = ChannelMetadata.Details(country, altNames)
        }
        return details to adult
    }

    private suspend fun feedLanguages(): Map<String, List<String>> {
        val result = HashMap<String, List<String>>(65_536)
        forEachObject("/api/feeds.json") { json ->
            var channel = ""
            var id = ""
            var languages = emptyList<String>()
            json.fields { name ->
                when (name) {
                    "channel" -> channel = json.nextString()
                    "id" -> id = json.nextString()
                    "languages" -> languages = json.strings()
                    else -> json.skipValue()
                }
            }
            result["$channel@$id"] = languages
        }
        return result
    }

    private suspend fun blocked(): Set<String> = buildSet {
        forEachObject("/api/blocklist.json") { json ->
            json.fields { if (it == "channel") add(json.nextString()) else json.skipValue() }
        }
    }

    private suspend fun countries(): List<Country> = named("/api/countries.json", ::Country)

    private suspend fun languageNames(): List<Language> = named("/api/languages.json") { code, name, _ -> Language(code, name) }

    private suspend fun <T> named(path: String, create: (code: String, name: String, flag: String?) -> T): List<T> =
        buildList {
            forEachObject(path) { json ->
                var code = ""
                var label = ""
                var flag: String? = null
                json.fields { name ->
                    when (name) {
                        "code" -> code = json.nextString()
                        "name" -> label = json.nextString()
                        "flag" -> flag = json.stringOrNull()
                        else -> json.skipValue()
                    }
                }
                add(create(code, label, flag))
            }
        }

    private suspend fun forEachObject(path: String, read: (JsonReader) -> Unit) = get(path) { source ->
        val json = JsonReader(source)
        try {
            json.beginArray()
            while (json.hasNext()) read(json)
            json.endArray()
        } catch (error: IllegalStateException) {
            // The platform reader's way of saying a value has an unexpected type.
            throw IOException("Unexpected content in $path", error)
        }
    }

    private inline fun JsonReader.fields(read: (String) -> Unit) {
        beginObject()
        while (hasNext()) read(nextName())
        endObject()
    }

    private fun JsonReader.stringOrNull(): String? =
        if (peek() == JsonToken.NULL) null.also { nextNull() } else nextString()

    private fun JsonReader.strings(): List<String> {
        beginArray()
        if (!hasNext()) {
            endArray()
            return emptyList()
        }
        val items = ArrayList<String>(2)
        while (hasNext()) items += nextString()
        endArray()
        return items
    }

    private suspend fun <T> get(path: String, read: (BufferedReader) -> T): T = runInterruptible(Dispatchers.IO) {
        client.newCall(Request.Builder().url(baseUrl + path).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $path")
            response.body.byteStream().bufferedReader().use(read)
        }
    }
}
