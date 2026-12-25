package com.example.core.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * Persistent local download record preserved across app updates via Room migrations.
 * Never uses destructive migration; stores media in app-specific external files dir.
 */
@Entity(tableName = "preserved_downloads")
data class PreservedDownloadEntity(
    @PrimaryKey val stableMediaId: String,
    val title: String,
    val mediaType: String,
    val relativeFilePath: String,
    val subtitlePath: String = "",
    val sha256Checksum: String = "",
    val sizeBytes: Long = 0L,
    val playbackPositionMs: Long = 0L,
    val bookmarked: Boolean = false,
    val schemaVersionAdded: Int = 2,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_cache_meta")
data class LocalCacheMetaEntity(
    @PrimaryKey val cacheKey: String,
    val value: String,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Dao
interface PreservedDownloadDao {
    @Query("SELECT * FROM preserved_downloads ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<PreservedDownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PreservedDownloadEntity)

    @Query("DELETE FROM preserved_downloads WHERE stableMediaId = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM preserved_downloads")
    suspend fun count(): Int
}

@Dao
interface LocalCacheMetaDao {
    @Query("SELECT * FROM local_cache_meta WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): LocalCacheMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meta: LocalCacheMetaEntity)
}

@Database(
    entities = [PreservedDownloadEntity::class, LocalCacheMetaEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MovieBoxLocalDatabase : RoomDatabase() {
    abstract fun preservedDownloadDao(): PreservedDownloadDao
    abstract fun localCacheMetaDao(): LocalCacheMetaDao

    companion object {
        private const val DB_NAME = "moviebox_admin_persistent.db"

        /**
         * Non-destructive migration preserving all existing download records,
         * playback positions, bookmarks, and preferences across app versions.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE preserved_downloads ADD COLUMN schemaVersionAdded INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        @Volatile
        private var instance: MovieBoxLocalDatabase? = null

        fun getInstance(context: Context): MovieBoxLocalDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MovieBoxLocalDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}

/**
 * Manages persistent storage directories outside temporary cache directories so
 * user downloads, subtitles, and metadata survive APK upgrades intact.
 */
class PersistentStorageHelper(private val context: Context) {
    fun downloadsDir(): File {
        val dir = context.getExternalFilesDir("downloads") ?: File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun updatesDir(): File {
        val dir = context.getExternalFilesDir("updates") ?: File(context.filesDir, "updates")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportsDir(): File {
        val dir = File(context.filesDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun resolveSafeDownloadFile(relativePath: String): File {
        val base = downloadsDir().canonicalFile
        val target = File(base, relativePath).canonicalFile
        require(target.path.startsWith(base.path + File.separator)) {
            "Unsafe download path rejected."
        }
        return target
    }
}
