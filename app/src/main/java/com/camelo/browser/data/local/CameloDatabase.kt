package com.camelo.browser.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        FireproofSiteEntity::class,
        BlockedTrackerLogEntity::class,
        PrivacyWhitelistEntity::class,
        DownloadEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class CameloDatabase : RoomDatabase() {
    abstract fun cameloDao(): CameloDao

    companion object {
        @Volatile
        private var INSTANCE: CameloDatabase? = null

        fun getInstance(context: Context): CameloDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CameloDatabase::class.java,
                    "camelo_browser.db",
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
