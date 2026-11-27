package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.AlarmEntity
import com.example.model.CustomRingtoneEntity
import com.example.model.OfflineZmanimEntity

@Database(
    entities = [
        AlarmEntity::class,
        CustomRingtoneEntity::class,
        OfflineZmanimEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun customRingtoneDao(): CustomRingtoneDao
    abstract fun offlineZmanimDao(): OfflineZmanimDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_ringtones` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `offline_zmanim` (
                        `cacheKey` TEXT NOT NULL,
                        `providerId` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `locationName` TEXT NOT NULL,
                        `latKey` TEXT NOT NULL,
                        `lonKey` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `itemsJson` TEXT NOT NULL,
                        `sunriseMillis` INTEGER NOT NULL,
                        `sunsetMillis` INTEGER NOT NULL,
                        `solarNoonMillis` INTEGER NOT NULL,
                        `alotMillis` INTEGER NOT NULL,
                        `tzaitMillis` INTEGER NOT NULL,
                        `daylightLengthMinutes` INTEGER NOT NULL,
                        `shaahZmanitMinutes` INTEGER NOT NULL,
                        `hebrewDate` TEXT,
                        `parsha` TEXT,
                        `downloadedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shachar_alarms.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
