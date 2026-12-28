package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.School
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.ui.theme.CategoryClassUpdate
import com.example.ui.theme.CategoryClassUpdateDarkTint
import com.example.ui.theme.CategoryClassUpdateTint
import com.example.ui.theme.CategoryDeadline
import com.example.ui.theme.CategoryDeadlineDarkTint
import com.example.ui.theme.CategoryDeadlineTint
import com.example.ui.theme.CategoryExam
import com.example.ui.theme.CategoryExamDarkTint
import com.example.ui.theme.CategoryExamTint
import com.example.ui.theme.CategoryGeneral
import com.example.ui.theme.CategoryGeneralDarkTint
import com.example.ui.theme.CategoryGeneralTint
import com.example.ui.theme.CategoryMeeting
import com.example.ui.theme.CategoryMeetingDarkTint
import com.example.ui.theme.CategoryMeetingTint
import com.example.ui.theme.CategoryOffer
import com.example.ui.theme.CategoryOfferDarkTint
import com.example.ui.theme.CategoryOfferTint
import com.example.ui.theme.CategoryUrgent
import com.example.ui.theme.CategoryUrgentDarkTint
import com.example.ui.theme.CategoryUrgentTint
import com.example.ui.theme.LocalIsDarkTheme

data class CategoryVisual(
    val accent: Color,
    val tint: Color,
    val icon: ImageVector,
)

@Composable
fun AlertCategory.visual(): CategoryVisual {
    val isDark = LocalIsDarkTheme.current
    return when (this) {
        AlertCategory.EXAM -> CategoryVisual(
            accent = if (isDark) Color(0xFFFF7A73) else CategoryExam,
            tint = if (isDark) CategoryExamDarkTint else CategoryExamTint,
            icon = Icons.Rounded.School,
        )
        AlertCategory.CLASS_UPDATE -> CategoryVisual(
            accent = if (isDark) Color(0xFFF5A645) else CategoryClassUpdate,
            tint = if (isDark) CategoryClassUpdateDarkTint else CategoryClassUpdateTint,
            icon = Icons.Rounded.EventBusy,
        )
        AlertCategory.MEETING -> CategoryVisual(
            accent = if (isDark) Color(0xFF7CA7FF) else CategoryMeeting,
            tint = if (isDark) CategoryMeetingDarkTint else CategoryMeetingTint,
            icon = Icons.Rounded.Groups,
        )
        AlertCategory.DEADLINE -> CategoryVisual(
            accent = if (isDark) Color(0xFFB38CFF) else CategoryDeadline,
            tint = if (isDark) CategoryDeadlineDarkTint else CategoryDeadlineTint,
            icon = Icons.Rounded.CalendarMonth,
        )
        AlertCategory.URGENT -> CategoryVisual(
            accent = if (isDark) Color(0xFFF970A7) else CategoryUrgent,
            tint = if (isDark) CategoryUrgentDarkTint else CategoryUrgentTint,
            icon = Icons.Rounded.PriorityHigh,
        )
        AlertCategory.OFFER -> CategoryVisual(
            accent = if (isDark) Color(0xFF34D399) else CategoryOffer,
            tint = if (isDark) CategoryOfferDarkTint else CategoryOfferTint,
            icon = Icons.Rounded.LocalOffer,
        )
        AlertCategory.GENERAL -> CategoryVisual(
            accent = if (isDark) Color(0xFF9BA8BE) else CategoryGeneral,
            tint = if (isDark) CategoryGeneralDarkTint else CategoryGeneralTint,
            icon = Icons.Rounded.NotificationsActive,
        )
    }
}

fun AlertPriority.badgeLabel(): String = when (this) {
    AlertPriority.CRITICAL -> "CRITICAL"
    AlertPriority.HIGH -> "HIGH"
    AlertPriority.NORMAL -> "NORMAL"
    AlertPriority.LOW -> "LOW"
}
