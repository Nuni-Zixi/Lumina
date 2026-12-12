package com.lumina.downloader.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun fromStatus(status: DownloadStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.FAILED)

    @TypeConverter
    fun fromCategory(category: FileCategory): String = category.name

    @TypeConverter
    fun toCategory(value: String): FileCategory =
        runCatching { FileCategory.valueOf(value) }.getOrDefault(FileCategory.OTHER)
}

@Database(entities = [DownloadEntity::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class LuminaDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var INSTANCE: LuminaDatabase? = null

        fun getInstance(context: Context): LuminaDatabase {
            return INSTANCE ?: synchronized(this) {
                val appCtx = context.applicationContext
                val targetDb = appCtx.getDatabasePath("lumina_downloads.db")
                val legacyDb = appCtx.getDatabasePath("prism_downloads.db")
                if (!targetDb.exists() && legacyDb.exists()) {
                    runCatching {
                        targetDb.parentFile?.mkdirs()
                        legacyDb.copyTo(targetDb, overwrite = false)
                        listOf("-wal", "-shm").forEach { suffix ->
                            val legExtra = java.io.File(legacyDb.absolutePath + suffix)
                            val tgtExtra = java.io.File(targetDb.absolutePath + suffix)
                            if (legExtra.exists() && !tgtExtra.exists()) {
                                legExtra.copyTo(tgtExtra, overwrite = false)
                            }
                        }
                    }
                }
                INSTANCE ?: Room.databaseBuilder(
                    appCtx,
                    LuminaDatabase::class.java,
                    "lumina_downloads.db"
                )
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
