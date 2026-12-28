package com.example.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.PingHoldApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PingHoldListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        val flags = notification.flags
        // Ignore silent ongoing media/service notifications and group summaries
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        val body = when {
            bigText.isNotEmpty() -> bigText
            text.isNotEmpty() -> text
            subText.isNotEmpty() -> subText
            else -> ""
        }
        if (title.isEmpty() && body.isEmpty()) return

        val app = applicationContext as? PingHoldApplication ?: return
        val appName = PermissionUtils.getAppLabel(this, sbn.packageName)

        serviceScope.launch {
            app.container.alertRepository.ingestNotification(
                notificationKey = sbn.key ?: "${sbn.packageName}:${sbn.id}",
                sourcePackage = sbn.packageName,
                sourceAppName = appName,
                title = title.ifEmpty { appName },
                body = body,
                postedAt = sbn.postTime,
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
