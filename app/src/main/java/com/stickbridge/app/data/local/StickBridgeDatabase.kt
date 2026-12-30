package com.stickbridge.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StickerPackEntity::class,
        StickerEntity::class,
        LogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class StickBridgeDatabase : RoomDatabase() {
    abstract fun stickerPackDao(): StickerPackDao
    abstract fun logDao(): LogDao

    companion object {
        @Volatile
        private var INSTANCE: StickBridgeDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stickers ADD COLUMN thumbnailFileId TEXT")
                db.execSQL("ALTER TABLE stickers ADD COLUMN thumbnailFilePath TEXT")
            }
        }

        fun getInstance(context: Context): StickBridgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StickBridgeDatabase::class.java,
                    "stickbridge.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
