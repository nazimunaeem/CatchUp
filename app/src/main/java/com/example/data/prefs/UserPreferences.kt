package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
}
