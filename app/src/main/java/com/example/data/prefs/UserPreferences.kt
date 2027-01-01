package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AlertCategory
import com.example.data.model.DefaultKeywordSeeds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pingHoldDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pinghold_prefs",
)

data class PingHoldSettings(
    val defaultRepeatMinutes: Int = 10,
    val pinPersistentNotification: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 7,
    val overrideQuietForCritical: Boolean = true,
    val autoTrackCategories: Set<String> = DefaultKeywordSeeds.autoTrackedCategories,
    val captureUnmatchedMessages: Boolean = true,
    // Battery efficiency settings
    val batterySaverEnabled: Boolean = true,
    val adaptiveBackoffEnabled: Boolean = true,
    // In-app updater settings
    val updateRepo: String = "",
    val autoCheckUpdates: Boolean = false,
    val includePrereleaseUpdates: Boolean = false,
    val lastUpdateCheckMillis: Long = 0L,
    // Hybrid Gemini classifier settings
    val geminiEnabled: Boolean = true,
    val geminiSkipSensitive: Boolean = true,
    val geminiDailyLimit: Int = 30,
    val geminiCallsToday: Int = 0,
    val geminiCountDayKey: String = "",
    val geminiLastStatus: String = "",
) {
    fun shouldAutoTrack(category: AlertCategory): Boolean =
        autoTrackCategories.contains(category.name)
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_REPEAT_MINUTES = intPreferencesKey("default_repeat_minutes")
        val PIN_PERSISTENT_NOTIFICATION = booleanPreferencesKey("pin_persistent_notification")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
        val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
        val OVERRIDE_QUIET_CRITICAL = booleanPreferencesKey("override_quiet_critical")
        val AUTO_TRACK_CATEGORIES = stringSetPreferencesKey("auto_track_categories")
        val CAPTURE_UNMATCHED = booleanPreferencesKey("capture_unmatched")
        val BATTERY_SAVER_ENABLED = booleanPreferencesKey("battery_saver_enabled")
        val ADAPTIVE_BACKOFF_ENABLED = booleanPreferencesKey("adaptive_backoff_enabled")
        val UPDATE_REPO = stringPreferencesKey("update_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val INCLUDE_PRERELEASE_UPDATES = booleanPreferencesKey("include_prerelease_updates")
        val LAST_UPDATE_CHECK_MILLIS = longPreferencesKey("last_update_check_millis")
        val GEMINI_ENABLED = booleanPreferencesKey("gemini_enabled")
        val GEMINI_SKIP_SENSITIVE = booleanPreferencesKey("gemini_skip_sensitive")
        val GEMINI_DAILY_LIMIT = intPreferencesKey("gemini_daily_limit")
        val GEMINI_CALLS_TODAY = intPreferencesKey("gemini_calls_today")
        val GEMINI_COUNT_DAY_KEY = stringPreferencesKey("gemini_count_day_key")
        val GEMINI_LAST_STATUS = stringPreferencesKey("gemini_last_status")
    }

    val settings: Flow<PingHoldSettings> = context.pingHoldDataStore.data.map { prefs ->
        PingHoldSettings(
            defaultRepeatMinutes = prefs[Keys.DEFAULT_REPEAT_MINUTES] ?: 10,
            pinPersistentNotification = prefs[Keys.PIN_PERSISTENT_NOTIFICATION] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietStartHour = prefs[Keys.QUIET_START_HOUR] ?: 23,
            quietEndHour = prefs[Keys.QUIET_END_HOUR] ?: 7,
            overrideQuietForCritical = prefs[Keys.OVERRIDE_QUIET_CRITICAL] ?: true,
            autoTrackCategories = prefs[Keys.AUTO_TRACK_CATEGORIES]
                ?: DefaultKeywordSeeds.autoTrackedCategories,
            captureUnmatchedMessages = prefs[Keys.CAPTURE_UNMATCHED] ?: true,
            batterySaverEnabled = prefs[Keys.BATTERY_SAVER_ENABLED] ?: true,
            adaptiveBackoffEnabled = prefs[Keys.ADAPTIVE_BACKOFF_ENABLED] ?: true,
            updateRepo = prefs[Keys.UPDATE_REPO].orEmpty(),
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: false,
            includePrereleaseUpdates = prefs[Keys.INCLUDE_PRERELEASE_UPDATES] ?: false,
            lastUpdateCheckMillis = prefs[Keys.LAST_UPDATE_CHECK_MILLIS] ?: 0L,
            geminiEnabled = prefs[Keys.GEMINI_ENABLED] ?: true,
            geminiSkipSensitive = prefs[Keys.GEMINI_SKIP_SENSITIVE] ?: true,
            geminiDailyLimit = prefs[Keys.GEMINI_DAILY_LIMIT] ?: 30,
            geminiCallsToday = prefs[Keys.GEMINI_CALLS_TODAY] ?: 0,
            geminiCountDayKey = prefs[Keys.GEMINI_COUNT_DAY_KEY].orEmpty(),
            geminiLastStatus = prefs[Keys.GEMINI_LAST_STATUS].orEmpty(),
        )
    }

    suspend fun current(): PingHoldSettings = settings.first()

    suspend fun setDefaultRepeatMinutes(minutes: Int) {
        context.pingHoldDataStore.edit { it[Keys.DEFAULT_REPEAT_MINUTES] = minutes.coerceIn(1, 180) }
    }

    suspend fun setPinPersistentNotification(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.PIN_PERSISTENT_NOTIFICATION] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setQuietHoursRange(startHour: Int, endHour: Int) {
        context.pingHoldDataStore.edit {
            it[Keys.QUIET_START_HOUR] = startHour.coerceIn(0, 23)
            it[Keys.QUIET_END_HOUR] = endHour.coerceIn(0, 23)
        }
    }

    suspend fun setOverrideQuietForCritical(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.OVERRIDE_QUIET_CRITICAL] = enabled }
    }

    suspend fun toggleAutoTrackCategory(category: AlertCategory, enabled: Boolean) {
        context.pingHoldDataStore.edit { prefs ->
            val current = (prefs[Keys.AUTO_TRACK_CATEGORIES]
                ?: DefaultKeywordSeeds.autoTrackedCategories).toMutableSet()
            if (enabled) current.add(category.name) else current.remove(category.name)
            prefs[Keys.AUTO_TRACK_CATEGORIES] = current
        }
    }

    suspend fun setCaptureUnmatchedMessages(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.CAPTURE_UNMATCHED] = enabled }
    }

    suspend fun setBatterySaverEnabled(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.BATTERY_SAVER_ENABLED] = enabled }
    }

    suspend fun setAdaptiveBackoffEnabled(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.ADAPTIVE_BACKOFF_ENABLED] = enabled }
    }

    suspend fun setUpdateRepo(repo: String) {
        context.pingHoldDataStore.edit { it[Keys.UPDATE_REPO] = repo.trim() }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setIncludePrereleaseUpdates(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.INCLUDE_PRERELEASE_UPDATES] = enabled }
    }

    suspend fun setLastUpdateCheckMillis(timestamp: Long) {
        context.pingHoldDataStore.edit { it[Keys.LAST_UPDATE_CHECK_MILLIS] = timestamp }
    }

    suspend fun setGeminiEnabled(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.GEMINI_ENABLED] = enabled }
    }

    suspend fun setGeminiSkipSensitive(enabled: Boolean) {
        context.pingHoldDataStore.edit { it[Keys.GEMINI_SKIP_SENSITIVE] = enabled }
    }

    suspend fun setGeminiDailyLimit(limit: Int) {
        context.pingHoldDataStore.edit { it[Keys.GEMINI_DAILY_LIMIT] = limit.coerceIn(5, 200) }
    }

    suspend fun recordGeminiCall(dayKey: String, status: String) {
        context.pingHoldDataStore.edit { prefs ->
            val currentDay = prefs[Keys.GEMINI_COUNT_DAY_KEY].orEmpty()
            val nextCount = if (currentDay == dayKey) (prefs[Keys.GEMINI_CALLS_TODAY] ?: 0) + 1 else 1
            prefs[Keys.GEMINI_COUNT_DAY_KEY] = dayKey
            prefs[Keys.GEMINI_CALLS_TODAY] = nextCount
            prefs[Keys.GEMINI_LAST_STATUS] = status.take(180)
        }
    }

    suspend fun setGeminiLastStatus(status: String) {
        context.pingHoldDataStore.edit { it[Keys.GEMINI_LAST_STATUS] = status.take(180) }
    }
}
