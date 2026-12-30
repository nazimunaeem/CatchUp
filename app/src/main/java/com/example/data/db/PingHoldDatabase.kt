package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.DefaultKeywordSeeds
import com.example.data.model.DefaultMutedSeeds

@Database(
    entities = [
        CapturedAlertEntity::class,
        KeywordRuleEntity::class,
        WatchedAppEntity::class,
        MutedPatternEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(AlertTypeConverters::class)
abstract class PingHoldDatabase : RoomDatabase() {
    abstract fun alertDao(): AlertDao

    suspend fun ensureDefaultRulesSeeded() {
        val dao = alertDao()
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
        dao.insertMutedPatterns(
            DefaultMutedSeeds.patterns.map { seed ->
                MutedPatternEntity(
                    pattern = seed.pattern,
                    groupLabel = seed.groupLabel,
                    enabled = true,
                    isDefault = true,
                    hitCount = 0,
                )
            },
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: PingHoldDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `muted_patterns` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `pattern` TEXT NOT NULL,
                        `groupLabel` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `hitCount` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_muted_patterns_pattern` ON `muted_patterns` (`pattern`)",
                )
            }
        }

        fun getInstance(context: Context): PingHoldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PingHoldDatabase::class.java,
                    "pinghold.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
