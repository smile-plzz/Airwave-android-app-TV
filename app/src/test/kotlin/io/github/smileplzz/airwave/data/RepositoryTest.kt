package io.github.smileplzz.airwave.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sun.net.httpserver.HttpServer
import io.github.smileplzz.airwave.core.database.AirwaveDatabase
import io.github.smileplzz.airwave.core.preferences.AppPreferences
import io.github.smileplzz.airwave.data.remote.IptvOrgApi
import io.github.smileplzz.airwave.data.repository.DefaultCatalogueRepository
import io.github.smileplzz.airwave.data.repository.DefaultLibraryRepository
import io.github.smileplzz.airwave.domain.model.ChannelFilter
import io.github.smileplzz.airwave.domain.repository.CatalogueState
import io.github.smileplzz.airwave.domain.repository.RefreshFailure
import io.github.smileplzz.airwave.domain.repository.RefreshStatus
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Real Room, DataStore and HTTP; only the server's content is ours. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class RepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val files = HashMap<String, String>()
    private val folder: File = Files.createTempDirectory("airwave").toFile()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var server: HttpServer
    private lateinit var database: AirwaveDatabase
    private lateinit var preferences: AppPreferences

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                val body = files[exchange.requestURI.path]?.toByteArray()
                if (body == null) exchange.sendResponseHeaders(503, -1) else {
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.write(body)
                }
                exchange.close()
            }
            start()
        }
        database = Room.inMemoryDatabaseBuilder(context, AirwaveDatabase::class.java).build()
        preferences = AppPreferences(PreferenceDataStoreFactory.create(scope = scope) { File(folder, "s.preferences_pb") })
        publish(channelCount = 200)
        files["/api/channels.json"] = """[
            {"id":"Ch1.bd","name":"x","country":"BD","alt_names":["Alt"],"is_nsfw":false,"extra":{"a":[1]}},
            {"id":"Ch2.bd","name":"x","country":"BD","is_nsfw":true},
            {"id":"Ch3.bd","name":"x","country":"BD"}]"""
        files["/api/feeds.json"] = """[{"channel":"Ch1.bd","id":"SD","languages":["ben"]}]"""
        files["/api/blocklist.json"] = """[{"channel":"Ch3.bd","reason":"dmca"}]"""
        files["/api/countries.json"] = """[{"name":"Bangladesh","code":"BD","flag":"F"}]"""
        files["/api/languages.json"] = """[{"code":"ben","name":"Bengali"},{"code":"zzz","name":"Unused"}]"""
    }

    @After
    fun tearDown() {
        server.stop(0)
        database.close()
        scope.cancel()
        folder.deleteRecursively()
    }

    private fun publish(channelCount: Int) {
        files["/iptv/index.m3u"] = buildString {
            append("#EXTM3U\n")
            for (i in 1..channelCount) append("#EXTINF:-1 tvg-id=\"Ch$i.bd@SD\" group-title=\"News\",Channel $i\nhttps://example.com/$i\n")
        }
    }

    private fun repository() = DefaultCatalogueRepository(
        IptvOrgApi(OkHttpClient(), "http://127.0.0.1:${server.address.port}"), database.catalogue(), preferences, scope,
    )

    private fun DefaultCatalogueRepository.ready() = (state.value as CatalogueState.Ready).catalogue

    @Test
    fun `downloads, enriches and filters the catalogue`() = runBlocking {
        val repository = repository()
        assertTrue(repository.refresh())

        val catalogue = repository.ready()
        assertEquals(198, catalogue.channels.size)
        assertNull("adult", catalogue.channel("Ch2.bd@SD"))
        assertNull("takedown", catalogue.channel("Ch3.bd@SD"))
        assertEquals(listOf("Ch1.bd@SD"), catalogue.filter(ChannelFilter(language = "ben")).map { it.id })
        assertEquals("Bangladesh", catalogue.countryName("BD"))
        assertTrue(preferences.settings.first().lastRefreshAt != null)
    }

    @Test
    fun `cached catalogue is available offline after a restart`() = runBlocking {
        repository().refresh()
        files.clear()

        val restarted = repository()
        val state = restarted.state.first { it != CatalogueState.Loading } as CatalogueState.Ready
        assertEquals(198, state.catalogue.channels.size)
        assertEquals(listOf("Alt"), state.catalogue.channel("Ch1.bd@SD")!!.altNames)

        assertFalse(restarted.refresh())
        assertEquals(RefreshStatus.Failed(RefreshFailure.NETWORK), restarted.refreshStatus.value)
        assertEquals(198, restarted.ready().channels.size)
    }

    @Test
    fun `a truncated playlist does not replace a good one`() = runBlocking {
        val repository = repository()
        repository.refresh()
        publish(channelCount = 20)

        assertFalse(repository.refresh())
        assertEquals(RefreshStatus.Failed(RefreshFailure.BAD_DATA), repository.refreshStatus.value)
        assertEquals(198, repository.ready().channels.size)
    }

    @Test
    fun `without the blocklist a first run is refused and an update adds nothing new`() = runBlocking {
        val blocklist = files.remove("/api/blocklist.json")!!
        assertFalse(repository().refresh())

        files["/api/blocklist.json"] = blocklist
        val repository = repository()
        repository.refresh()
        files.remove("/api/blocklist.json")
        publish(channelCount = 250)
        assertTrue(repository.refresh())
        assertEquals(198, repository.ready().channels.size)
    }

    @Test
    fun `favourites, history and health survive a catalogue refresh`() = runBlocking {
        val library = DefaultLibraryRepository(database.library())
        library.toggleFavourite("Ch1.bd@SD")
        library.recordWatched("Ch1.bd@SD")
        library.recordWatched("Ch5.bd@SD")
        library.recordWatched("Ch1.bd@SD")
        repeat(3) { library.recordPlaybackFailure("Ch9.bd@SD") }
        repository().refresh()

        assertEquals(listOf("Ch1.bd@SD"), library.favouriteIds.first())
        assertEquals(setOf("Ch1.bd@SD", "Ch5.bd@SD"), library.historyIds.first().toSet())
        assertTrue(library.health.first().getValue("Ch9.bd@SD").isUnreliable)

        library.recordPlaybackSuccess("Ch9.bd@SD", 800)
        assertFalse(library.health.first().getValue("Ch9.bd@SD").isUnreliable)
        library.toggleFavourite("Ch1.bd@SD")
        assertTrue(library.favouriteIds.first().isEmpty())
    }
}
