package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object ReminderScheduler {

    fun scheduleReminder(context: Context, alertId: Long, triggerAtMillis: Long) {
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
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pi,
            )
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
