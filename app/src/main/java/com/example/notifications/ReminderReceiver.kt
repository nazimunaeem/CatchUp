package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.PingHoldApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alertId = intent.getLongExtra(ReminderNotifier.EXTRA_ALERT_ID, -1L)
        if (alertId <= 0L) return

        val app = context.applicationContext as? PingHoldApplication ?: return
        val repository = app.container.alertRepository
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ReminderNotifier.ACTION_REMIND -> repository.handleReminderTick(alertId)
                    ReminderNotifier.ACTION_ACKNOWLEDGE -> repository.acknowledgeAlert(alertId)
                    ReminderNotifier.ACTION_SNOOZE_15 -> repository.snoozeAlert(alertId, 15)
                    ReminderNotifier.ACTION_SNOOZE_60 -> repository.snoozeAlert(alertId, 60)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
