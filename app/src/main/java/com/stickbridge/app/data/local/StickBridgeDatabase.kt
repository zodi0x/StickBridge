package com.stickbridge.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StickerPackEntity::class,
        StickerEntity::class,
        LogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StickBridgeDatabase : RoomDatabase() {
    abstract fun stickerPackDao(): StickerPackDao
    abstract fun logDao(): LogDao

    companion object {
        @Volatile
        private var INSTANCE: StickBridgeDatabase? = null

        fun getInstance(context: Context): StickBridgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StickBridgeDatabase::class.java,
                    "stickbridge.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
