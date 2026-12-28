package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeFormatters {
    fun relativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = nowMillis - timestampMillis
        if (diff < 60_000L) return "Just now"
        val minutes = diff / 60_000L
        if (minutes < 60) return "${minutes}m ago"
        val hours = minutes / 60
        if (hours < 24) return "${hours}h ago"
        val days = hours / 24
        if (days == 1L) return "Yesterday"
        return SimpleDateFormat("MMM d", Locale.US).format(Date(timestampMillis))
    }

    fun countdownUntil(targetMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String? {
        if (targetMillis == null) return null
        val diff = targetMillis - nowMillis
        if (diff <= 0L) return "Due now"
        val minutes = (diff / 60_000L).coerceAtLeast(1)
        return when {
            minutes < 60 -> "in ${minutes}m"
            minutes < 24 * 60 -> {
                val h = minutes / 60
                val m = minutes % 60
                if (m == 0L) "in ${h}h" else "in ${h}h ${m}m"
            }
            else -> "in ${minutes / (24 * 60)}d"
        }
    }

    fun formatDateTime(timestampMillis: Long): String =
        SimpleDateFormat("EEE, MMM d · h:mm a", Locale.US).format(Date(timestampMillis))

    fun formatHour(hour: Int): String {
        val h = hour.coerceIn(0, 23)
        return when {
            h == 0 -> "12 AM"
            h < 12 -> "$h AM"
            h == 12 -> "12 PM"
            else -> "${h - 12} PM"
        }
    }

    fun timelineBucket(eventMillis: Long?, receivedAt: Long): String {
        val reference = eventMillis ?: return "No Date Detected"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = reference }
        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        val weekEnd = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7) }

        return when {
            sameDay(target, now) -> "Today"
            sameDay(target, tomorrow) -> "Tomorrow"
            target.before(now) -> "Earlier / Due Soon"
            target.before(weekEnd) -> "This Week"
            else -> "Upcoming"
        }
    }

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
