package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.CapturedAlertEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.prefs.PingHoldSettings
import java.util.Calendar

object ReminderNotifier {

    const val CHANNEL_URGENT = "pinghold_urgent_alerts"
    const val CHANNEL_DIGEST = "pinghold_digest"

    const val ACTION_REMIND = "com.aistudio.pinghold.ACTION_REMIND"
    const val ACTION_ACKNOWLEDGE = "com.aistudio.pinghold.ACTION_ACKNOWLEDGE"
    const val ACTION_SNOOZE_15 = "com.aistudio.pinghold.ACTION_SNOOZE_15"
    const val ACTION_SNOOZE_60 = "com.aistudio.pinghold.ACTION_SNOOZE_60"

    const val EXTRA_ALERT_ID = "extra_alert_id"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val urgentSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val urgentChannel = NotificationChannel(
            CHANNEL_URGENT,
            context.getString(R.string.channel_urgent_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_urgent_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 140, 220)
            setSound(urgentSound, audioAttrs)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            context.getString(R.string.channel_digest_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_digest_desc)
        }

        nm.createNotificationChannel(urgentChannel)
        nm.createNotificationChannel(digestChannel)
    }

    fun isInQuietHours(settings: PingHoldSettings, alertPriority: AlertPriority): Boolean {
        if (!settings.quietHoursEnabled) return false
        if (settings.overrideQuietForCritical && alertPriority == AlertPriority.CRITICAL) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val start = settings.quietStartHour
        val end = settings.quietEndHour
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    fun nextQuietHoursEndMillis(settings: PingHoldSettings, nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, settings.quietEndHour)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun postPersistentAlert(
        context: Context,
        alert: CapturedAlertEntity,
        settings: PingHoldSettings,
        forceNotify: Boolean = false,
    ): Boolean {
        if (!PermissionUtils.isPostNotificationsGranted(context)) return false
        if (!forceNotify && isInQuietHours(settings, alert.priority)) return false

        ensureChannels(context)

        val notifId = alert.id.toInt().let { if (it == 0) 9999 else it + 1000 }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ALERT_ID, alert.id)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val ackIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_ACKNOWLEDGE
            putExtra(EXTRA_ALERT_ID, alert.id)
        }
        val ackPi = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 1,
            ackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snooze15Intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_15
            putExtra(EXTRA_ALERT_ID, alert.id)
        }
        val snooze15Pi = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 2,
            snooze15Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snooze60Intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_60
            putExtra(EXTRA_ALERT_ID, alert.id)
        }
        val snooze60Pi = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 3,
            snooze60Intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val accentColor = categoryColor(alert.category)
        val emoji = categoryEmoji(alert.category)
        val displayTitle = "$emoji ${categoryBadge(alert.category)} · ${alert.title}"
        val rawBody = alert.body.ifBlank { "Tap to review." }
        val keywords = alert.keywordList()

        // Collapsed preview: minimal colored date + body
        val preview = android.text.SpannableStringBuilder().apply {
            alert.extractedDateText?.let { date ->
                val start = length
                append("📅 $date")
                setSpan(
                    android.text.style.ForegroundColorSpan(accentColor),
                    start,
                    length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                setSpan(
                    android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    start,
                    length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                append(" · ")
            }
            append(colorizeText(rawBody, keywords, accentColor))
        }

        // Expanded body: minimal lines with colored date, keywords, and repeat count
        val expanded = android.text.SpannableStringBuilder().apply {
            alert.extractedDateText?.let { date ->
                val start = length
                append("📅 $date")
                setSpan(
                    android.text.style.ForegroundColorSpan(accentColor),
                    start,
                    length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                setSpan(
                    android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    start,
                    length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                append("\n")
            }
            append(colorizeText(rawBody, keywords, accentColor))
            append("\n")
            val metaStart = length
            val pingCount = alert.remindCount + 1
            append("${alert.sourceAppName} · #$pingCount · every ${alert.repeatIntervalMinutes}m")
            setSpan(
                android.text.style.ForegroundColorSpan(0xFF64748B.toInt()),
                metaStart,
                length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_URGENT)
            .setSmallIcon(R.drawable.ic_stat_pinghold)
            .setColor(accentColor)
            .setContentTitle(displayTitle)
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(false)
            .setOngoing(settings.pinPersistentNotification)
            .setOnlyAlertOnce(false)
            .setContentIntent(contentPi)
            .addAction(0, "✅ ${context.getString(R.string.action_got_it)}", ackPi)
            .addAction(0, "💤 15m", snooze15Pi)
            .addAction(0, "⏰ 1h", snooze60Pi)

        if (!settings.soundEnabled) {
            builder.setSilent(true)
        } else if (settings.vibrationEnabled) {
            builder.setVibrate(longArrayOf(0, 220, 140, 220))
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun cancelAlertNotification(context: Context, alertId: Long) {
        val notifId = alertId.toInt().let { if (it == 0) 9999 else it + 1000 }
        NotificationManagerCompat.from(context).cancel(notifId)
    }

    private fun colorizeText(
        text: String,
        keywords: List<String>,
        accentColor: Int,
    ): android.text.SpannableStringBuilder {
        val ssb = android.text.SpannableStringBuilder(text)
        val highlightTerms = keywords
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase() }

        for (term in highlightTerms) {
            val regex = Regex(Regex.escape(term), RegexOption.IGNORE_CASE)
            for (match in regex.findAll(text)) {
                ssb.setSpan(
                    android.text.style.ForegroundColorSpan(accentColor),
                    match.range.first,
                    match.range.last + 1,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                ssb.setSpan(
                    android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    match.range.first,
                    match.range.last + 1,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
        }
        return ssb
    }

    private fun categoryEmoji(category: AlertCategory): String = when (category) {
        AlertCategory.EXAM -> "📝"
        AlertCategory.CLASS_UPDATE -> "📢"
        AlertCategory.MEETING -> "🤝"
        AlertCategory.DEADLINE -> "📅"
        AlertCategory.URGENT -> "🚨"
        AlertCategory.OFFER -> "🎁"
        AlertCategory.GENERAL -> "🔔"
    }

    private fun categoryColor(category: AlertCategory): Int = when (category) {
        AlertCategory.EXAM -> 0xFFD64541.toInt()
        AlertCategory.CLASS_UPDATE -> 0xFFD97706.toInt()
        AlertCategory.MEETING -> 0xFF2563EB.toInt()
        AlertCategory.DEADLINE -> 0xFF7C3AED.toInt()
        AlertCategory.URGENT -> 0xFFDB2777.toInt()
        AlertCategory.OFFER -> 0xFF059669.toInt()
        AlertCategory.GENERAL -> 0xFF475569.toInt()
    }

    private fun categoryBadge(category: AlertCategory): String = when (category) {
        AlertCategory.EXAM -> "Exam"
        AlertCategory.CLASS_UPDATE -> "Class"
        AlertCategory.MEETING -> "Meeting"
        AlertCategory.DEADLINE -> "Date"
        AlertCategory.URGENT -> "Urgent"
        AlertCategory.OFFER -> "Offer"
        AlertCategory.GENERAL -> "Note"
    }
}
