package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.model.AlertStatus
import com.example.data.model.AppWatchMode

@Entity(
    tableName = "captured_alerts",
    indices = [
        Index(value = ["status", "receivedAt"]),
        Index(value = ["category"]),
        Index(value = ["notificationKey"]),
    ],
)
data class CapturedAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val notificationKey: String,
    val sourcePackage: String,
    val sourceAppName: String,
    val title: String,
    val body: String,
    val category: AlertCategory,
    val priority: AlertPriority,
    val extractedDateText: String? = null,
    val extractedEventMillis: Long? = null,
    val matchedKeywords: String = "",
    val receivedAt: Long = System.currentTimeMillis(),
    val status: AlertStatus = AlertStatus.PENDING,
    val isTracked: Boolean = true,
    val repeatIntervalMinutes: Int = 10,
    val nextReminderAt: Long? = null,
    val snoozedUntil: Long? = null,
    val remindCount: Int = 0,
    val acknowledgedAt: Long? = null,
    val userNote: String? = null,
    val isPinned: Boolean = false,
) {
    fun keywordList(): List<String> =
        matchedKeywords.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

@Entity(
    tableName = "keyword_rules",
    indices = [Index(value = ["keyword"], unique = true)],
)
data class KeywordRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val keyword: String,
    val targetCategory: AlertCategory,
    val priority: AlertPriority,
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
)

@Entity(tableName = "watched_apps")
data class WatchedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val mode: AppWatchMode = AppWatchMode.SMART_FILTER,
)

@Entity(
    tableName = "muted_patterns",
    indices = [Index(value = ["pattern"], unique = true)],
)
data class MutedPatternEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val pattern: String,
    val groupLabel: String = "Custom",
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
    val hitCount: Int = 0,
)

class AlertTypeConverters {
    @TypeConverter
    fun fromCategory(value: AlertCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): AlertCategory =
        runCatching { AlertCategory.valueOf(value) }.getOrDefault(AlertCategory.GENERAL)

    @TypeConverter
    fun fromPriority(value: AlertPriority): String = value.name

    @TypeConverter
    fun toPriority(value: String): AlertPriority =
        runCatching { AlertPriority.valueOf(value) }.getOrDefault(AlertPriority.NORMAL)

    @TypeConverter
    fun fromStatus(value: AlertStatus): String = value.name

    @TypeConverter
    fun toStatus(value: String): AlertStatus =
        runCatching { AlertStatus.valueOf(value) }.getOrDefault(AlertStatus.PENDING)

    @TypeConverter
    fun fromAppWatchMode(value: AppWatchMode): String = value.name

    @TypeConverter
    fun toAppWatchMode(value: String): AppWatchMode =
        runCatching { AppWatchMode.valueOf(value) }.getOrDefault(AppWatchMode.SMART_FILTER)
}
