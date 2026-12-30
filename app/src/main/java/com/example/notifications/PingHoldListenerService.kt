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
import java.lang.ref.WeakReference

class PingHoldListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = WeakReference(this)
        // Capture any notifications still sitting in the tray (including ones posted earlier today before install)
        serviceScope.launch {
            scanActiveTrayInternal()
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        // Fast synchronous pre-filter before allocating a coroutine or hitting Room
        if (!shouldInspect(sbn)) return
        serviceScope.launch {
            processStatusBarNotification(sbn)
        }
    }

    private fun shouldInspect(sbn: StatusBarNotification): Boolean {
        if (sbn.packageName == packageName) return false

        val app = applicationContext as? PingHoldApplication
        if (app != null && app.container.alertRepository.isPackageIgnoredFast(sbn.packageName)) {
            return false
        }

        val notification = sbn.notification ?: return false
        val flags = notification.flags
        // Skip ongoing media/services, foreground service badges, and group summary containers
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return false
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        if ((flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return false

        // Skip high-frequency non-message system categories to save battery
        when (notification.category) {
            Notification.CATEGORY_PROGRESS,
            Notification.CATEGORY_TRANSPORT,
            Notification.CATEGORY_SERVICE,
            Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_STATUS,
            -> return false
        }

        val extras = notification.extras ?: return false
        // Skip live progress bars (downloads, uploads, file copies)
        if (extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0) > 0 &&
            extras.getInt(Notification.EXTRA_PROGRESS, 0) < extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        ) {
            return false
        }
        return true
    }

    private suspend fun scanActiveTrayInternal(): Int {
        val active = runCatching { activeNotifications }.getOrNull() ?: return 0
        var processed = 0
        for (sbn in active) {
            if (shouldInspect(sbn) && processStatusBarNotification(sbn)) {
                processed++
            }
        }
        return processed
    }

    private suspend fun processStatusBarNotification(sbn: StatusBarNotification): Boolean {
        val notification = sbn.notification ?: return false
        val extras = notification.extras ?: return false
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
        if (title.isEmpty() && body.isEmpty()) return false

        val app = applicationContext as? PingHoldApplication ?: return false
        val appName = PermissionUtils.getAppLabel(this, sbn.packageName)

        val insertedId = app.container.alertRepository.ingestNotification(
            notificationKey = sbn.key ?: "${sbn.packageName}:${sbn.id}",
            sourcePackage = sbn.packageName,
            sourceAppName = appName,
            title = title.ifEmpty { appName },
            body = body,
            postedAt = sbn.postTime,
        )
        return insertedId != null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        serviceScope.cancel()
    }

    companion object {
        @Volatile
        private var activeInstance: WeakReference<PingHoldListenerService>? = null

        suspend fun scanCurrentTray(): Int? {
            val service = activeInstance?.get() ?: return null
            return service.scanActiveTrayInternal()
        }
    }
}
