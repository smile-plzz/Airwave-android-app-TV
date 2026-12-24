package io.github.smileplzz.airwave

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import dagger.hilt.android.HiltAndroidApp
import io.github.smileplzz.airwave.core.network.StreamClient
import io.github.smileplzz.airwave.core.preferences.AppPreferences
import io.github.smileplzz.airwave.core.utils.ApplicationScope
import io.github.smileplzz.airwave.data.repository.CatalogueRefreshWorker
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

@HiltAndroidApp
class AirwaveApp : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var preferences: AppPreferences
    @Inject @StreamClient lateinit var httpClient: Provider<OkHttpClient>
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            preferences.settings.map { it.autoRefresh }.distinctUntilChanged().collect { enabled ->
                CatalogueRefreshWorker.schedule(this@AirwaveApp, enabled)
            }
        }
    }

    /** Logos come from hundreds of hosts, so they are kept on disk and memory use is capped for small TVs. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { httpClient.get() }))
            add(SvgDecoder.Factory())
        }
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.15).build() }
        .diskCache {
            DiskCache.Builder().directory(cacheDir.resolve("logos")).maxSizeBytes(80L * 1024 * 1024).build()
        }
        .crossfade(120)
        .build()
}
