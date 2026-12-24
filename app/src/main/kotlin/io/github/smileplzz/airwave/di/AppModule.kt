package io.github.smileplzz.airwave.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.smileplzz.airwave.core.database.AirwaveDatabase
import io.github.smileplzz.airwave.core.network.StreamClient
import io.github.smileplzz.airwave.core.utils.ApplicationScope
import io.github.smileplzz.airwave.data.repository.DefaultCatalogueRepository
import io.github.smileplzz.airwave.data.repository.DefaultLibraryRepository
import io.github.smileplzz.airwave.domain.repository.CatalogueRepository
import io.github.smileplzz.airwave.domain.repository.LibraryRepository
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.Cache
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Catalogue client. The HTTP cache lets an unchanged playlist be confirmed instead of downloaded again. */
    @Provides
    @Singleton
    fun catalogueClient(@ApplicationContext context: Context): OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(context.cacheDir, "catalogue"), 40L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Stream client: shorter timeouts, and live segments are never cached. */
    @Provides
    @Singleton
    @StreamClient
    fun streamClient(client: OkHttpClient): OkHttpClient = client.newBuilder()
        .cache(null)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AirwaveDatabase =
        Room.databaseBuilder(context, AirwaveDatabase::class.java, "airwave.db").build()

    @Provides
    fun catalogueDao(database: AirwaveDatabase) = database.catalogue()

    @Provides
    fun libraryDao(database: AirwaveDatabase) = database.library()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }
}

@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {
    @Binds
    fun catalogue(repository: DefaultCatalogueRepository): CatalogueRepository

    @Binds
    fun library(repository: DefaultLibraryRepository): LibraryRepository
}
