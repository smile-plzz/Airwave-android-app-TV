package io.github.smileplzz.airwave.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey val id: String,
    val baseId: String,
    val name: String,
    val streamUrl: String,
    val altNames: List<String>,
    val logoUrl: String?,
    val categories: List<String>,
    val countryCode: String?,
    val languageCodes: List<String>,
    val quality: String?,
    val geoBlocked: Boolean,
    val notAlwaysOn: Boolean,
    val userAgent: String?,
    val referrer: String?,
    val position: Int,
)

@Entity(tableName = "countries")
data class CountryEntity(@PrimaryKey val code: String, val name: String, val flag: String?)

@Entity(tableName = "languages")
data class LanguageEntity(@PrimaryKey val code: String, val name: String)

// Library tables refer to channels by id only, with no foreign key, so replacing the catalogue
// never deletes a favourite whose stream is missing from one refresh.
@Entity(tableName = "favourites")
data class FavouriteEntity(@PrimaryKey val channelId: String, val addedAt: Long)

@Entity(tableName = "history")
data class HistoryEntity(@PrimaryKey val channelId: String, val watchedAt: Long)

@Entity(tableName = "health")
data class HealthEntity(
    @PrimaryKey val channelId: String,
    val lastSuccessAt: Long?,
    val lastFailureAt: Long?,
    val consecutiveFailures: Int,
    val averageStartupMs: Long?,
)

class Converters {
    @TypeConverter
    fun fromList(value: List<String>): String = value.joinToString(SEPARATOR)

    @TypeConverter
    fun toList(value: String): List<String> = if (value.isEmpty()) emptyList() else value.split(SEPARATOR)

    private companion object {
        /** ASCII unit separator: cannot occur in names, unlike a comma or semicolon. */
        const val SEPARATOR = "\u001F"
    }
}

@Dao
abstract class CatalogueDao {
    @Query("SELECT * FROM channels ORDER BY position")
    abstract suspend fun channels(): List<ChannelEntity>

    @Query("SELECT * FROM countries")
    abstract suspend fun countries(): List<CountryEntity>

    @Query("SELECT * FROM languages")
    abstract suspend fun languages(): List<LanguageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertChannels(items: List<ChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertCountries(items: List<CountryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertLanguages(items: List<LanguageEntity>)

    @Query("DELETE FROM channels")
    protected abstract suspend fun clearChannels()

    /** All or nothing: an interrupted refresh leaves the previous catalogue untouched. */
    @Transaction
    open suspend fun replace(
        channels: List<ChannelEntity>,
        countries: List<CountryEntity>,
        languages: List<LanguageEntity>,
    ) {
        clearChannels()
        insertChannels(channels)
        insertCountries(countries)
        insertLanguages(languages)
    }
}

@Dao
abstract class LibraryDao {
    @Query("SELECT channelId FROM favourites ORDER BY addedAt DESC")
    abstract fun favourites(): Flow<List<String>>

    @Query("SELECT channelId FROM history ORDER BY watchedAt DESC LIMIT 50")
    abstract fun history(): Flow<List<String>>

    @Query("SELECT * FROM health")
    abstract fun health(): Flow<List<HealthEntity>>

    @Query("SELECT * FROM health WHERE channelId = :channelId")
    abstract suspend fun healthOf(channelId: String): HealthEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun addFavourite(item: FavouriteEntity)

    @Query("DELETE FROM favourites WHERE channelId = :channelId")
    protected abstract suspend fun removeFavourite(channelId: String): Int

    @Transaction
    open suspend fun toggleFavourite(channelId: String, now: Long) {
        if (removeFavourite(channelId) == 0) addFavourite(FavouriteEntity(channelId, now))
    }

    @Upsert
    abstract suspend fun putHistory(item: HistoryEntity)

    @Query("DELETE FROM history")
    abstract suspend fun clearHistory()

    @Upsert
    abstract suspend fun putHealth(item: HealthEntity)

    @Transaction
    open suspend fun recordSuccess(channelId: String, startupMs: Long, now: Long) {
        val current = healthOf(channelId)
        val average = current?.averageStartupMs?.let { (it * 3 + startupMs) / 4 } ?: startupMs
        putHealth(HealthEntity(channelId, now, current?.lastFailureAt, 0, average))
    }

    @Transaction
    open suspend fun recordFailure(channelId: String, now: Long) {
        val current = healthOf(channelId)
        putHealth(
            HealthEntity(
                channelId = channelId,
                lastSuccessAt = current?.lastSuccessAt,
                lastFailureAt = now,
                consecutiveFailures = (current?.consecutiveFailures ?: 0) + 1,
                averageStartupMs = current?.averageStartupMs,
            ),
        )
    }
}

@Database(
    entities = [
        ChannelEntity::class, CountryEntity::class, LanguageEntity::class,
        FavouriteEntity::class, HistoryEntity::class, HealthEntity::class,
    ],
    version = 1,
)
@TypeConverters(Converters::class)
abstract class AirwaveDatabase : RoomDatabase() {
    abstract fun catalogue(): CatalogueDao
    abstract fun library(): LibraryDao
}
