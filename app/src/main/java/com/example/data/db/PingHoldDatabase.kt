package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.DefaultKeywordSeeds

@Database(
    entities = [
        CapturedAlertEntity::class,
        KeywordRuleEntity::class,
        WatchedAppEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(AlertTypeConverters::class)
abstract class PingHoldDatabase : RoomDatabase() {
    abstract fun alertDao(): AlertDao

    suspend fun ensureDefaultRulesSeeded() {
        val dao = alertDao()
        if (dao.countRules() == 0) {
            dao.insertRules(
                DefaultKeywordSeeds.rules.map { seed ->
                    KeywordRuleEntity(
                        keyword = seed.keyword,
                        targetCategory = seed.category,
                        priority = seed.priority,
                        enabled = true,
                        isDefault = true,
                    )
                },
            )
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: PingHoldDatabase? = null

        fun getInstance(context: Context): PingHoldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PingHoldDatabase::class.java,
                    "pinghold.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
