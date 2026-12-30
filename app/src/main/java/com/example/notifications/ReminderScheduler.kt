package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object ReminderScheduler {

    private const val COALESCE_BUCKET_MS = 5L * 60_000L // 5-minute wake-up coalescing grid
    private const val FLEX_WINDOW_MS = 3L * 60_000L     // 3-minute Doze-friendly batch window
    private const val MAX_BACKOFF_MINUTES = 60

    /**
     * Computes a battery-aware next repeat interval.
     * For non-critical unacknowledged alerts, gradually stretches the interval
     * after repeated pings so forgotten reminders don't drain battery all day.
     */
    fun computeAdaptiveIntervalMinutes(
        baseIntervalMinutes: Int,
        remindCount: Int,
        isCritical: Boolean,
        adaptiveBackoffEnabled: Boolean,
    ): Int {
        val safeBase = baseIntervalMinutes.coerceAtLeast(1)
        if (!adaptiveBackoffEnabled || isCritical) return safeBase
        if (safeBase >= MAX_BACKOFF_MINUTES) return safeBase

        val multiplier = when {
            remindCount < 3 -> 1.0
            remindCount < 6 -> 1.5
            remindCount < 10 -> 2.0
            else -> 3.0
        }
        return (safeBase * multiplier).toInt().coerceIn(safeBase, MAX_BACKOFF_MINUTES)
    }

    /**
     * Aligns trigger times to a 5-minute bucket when battery saver is on and interval >= 5m,
     * allowing multiple pending reminders to share a single CPU wake-up.
     */
    fun alignTriggerMillis(
        rawTriggerAtMillis: Long,
        intervalMinutes: Int,
        batterySaverEnabled: Boolean,
        isCritical: Boolean,
    ): Long {
        if (!batterySaverEnabled || isCritical || intervalMinutes < 5) {
            return rawTriggerAtMillis
        }
        val remainder = rawTriggerAtMillis % COALESCE_BUCKET_MS
        return if (remainder == 0L) {
            rawTriggerAtMillis
        } else {
            rawTriggerAtMillis + (COALESCE_BUCKET_MS - remainder)
        }
    }

    fun scheduleReminder(
        context: Context,
        alertId: Long,
        triggerAtMillis: Long,
        useBatteryFriendlyWindow: Boolean = false,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderNotifier.ACTION_REMIND
            putExtra(ReminderNotifier.EXTRA_ALERT_ID, alertId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alertId.toInt().let { if (it == 0) 5000 else it + 5000 },
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            if (useBatteryFriendlyWindow) {
                alarmManager.setWindow(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    FLEX_WINDOW_MS,
                    pi,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pi,
                )
            }
        }
    }

    fun cancelReminder(context: Context, alertId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderNotifier.ACTION_REMIND
            putExtra(ReminderNotifier.EXTRA_ALERT_ID, alertId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alertId.toInt().let { if (it == 0) 5000 else it + 5000 },
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pi)
    }
}
