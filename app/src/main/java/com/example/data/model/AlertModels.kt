package com.example.data.model

enum class AlertCategory(
    val displayName: String,
    val shortLabel: String,
    val description: String,
) {
    EXAM(
        displayName = "Exam Update",
        shortLabel = "Exams",
        description = "Midterms, finals, quizzes, viva, hall tickets, and exam schedules",
    ),
    CLASS_UPDATE(
        displayName = "Class Update",
        shortLabel = "Classes",
        description = "Postponed, rescheduled, cancelled lectures, or room changes",
    ),
    MEETING(
        displayName = "Meeting",
        shortLabel = "Meetings",
        description = "Team syncs, interviews, advisor calls, and scheduled appointments",
    ),
    DEADLINE(
        displayName = "Date & Deadline",
        shortLabel = "Dates",
        description = "Assignments, submissions, registrations, payments, and due dates",
    ),
    URGENT(
        displayName = "Urgent",
        shortLabel = "Urgent",
        description = "Time-critical alerts requiring immediate acknowledgement",
    ),
    OFFER(
        displayName = "Beneficial Offer",
        shortLabel = "Offers",
        description = "Scholarships, discounts, cashback, waivers, vouchers, and expiring rewards",
    ),
    GENERAL(
        displayName = "Other",
        shortLabel = "Other",
        description = "Captured notifications that did not match a priority rule",
    ),
}

enum class AlertPriority(
    val displayName: String,
    val weight: Int,
) {
    CRITICAL("Critical", 4),
    HIGH("High", 3),
    NORMAL("Normal", 2),
    LOW("Low", 1),
}

enum class AlertStatus(val displayName: String) {
    PENDING("Pending"),
    SNOOZED("Snoozed"),
    ACKNOWLEDGED("Got It"),
    IGNORED("Ignored"),
}

enum class AppWatchMode(val displayName: String, val subtitle: String) {
    SMART_FILTER("Smart Filter", "Only track messages matching keywords or dates"),
    ALWAYS_TRACK("Always Track", "Persistently remind me for every message"),
    IGNORE("Ignore", "Never capture notifications from this app"),
}

data class DefaultRuleSeed(
    val keyword: String,
    val category: AlertCategory,
    val priority: AlertPriority,
)

object DefaultKeywordSeeds {
    val rules: List<DefaultRuleSeed> = listOf(
        // Exams
        DefaultRuleSeed("exam", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("midterm", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("final exam", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("quiz", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("viva", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("test date", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("exam date", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("admit card", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("hall ticket", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("seating", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("result out", AlertCategory.EXAM, AlertPriority.HIGH),

        // Class Updates
        DefaultRuleSeed("postponed", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("rescheduled", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("class cancelled", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("canceled", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("cancelled", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("lecture", AlertCategory.CLASS_UPDATE, AlertPriority.NORMAL),
        DefaultRuleSeed("room change", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("venue changed", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("lab shifted", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("no class", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("extra class", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("moved to", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("preponed", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),

        // Meetings
        DefaultRuleSeed("meeting", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("zoom", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("google meet", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("teams call", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("interview", AlertCategory.MEETING, AlertPriority.CRITICAL),
        DefaultRuleSeed("appointment", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("standup", AlertCategory.MEETING, AlertPriority.NORMAL),
        DefaultRuleSeed("call at", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("sync up", AlertCategory.MEETING, AlertPriority.NORMAL),

        // Deadlines & Dates
        DefaultRuleSeed("deadline", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("due today", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("due tomorrow", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("submission", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("assignment", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("last date", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("registration", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("fee due", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("submit by", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("extended to", AlertCategory.DEADLINE, AlertPriority.HIGH),

        // Urgent
        DefaultRuleSeed("urgent", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("asap", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("important notice", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("mandatory", AlertCategory.URGENT, AlertPriority.HIGH),
        DefaultRuleSeed("reminder:", AlertCategory.URGENT, AlertPriority.HIGH),
        DefaultRuleSeed("action required", AlertCategory.URGENT, AlertPriority.CRITICAL),

        // Beneficial Offers
        DefaultRuleSeed("scholarship", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("fellowship", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("grant", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("fee waiver", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("stipend", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("student discount", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("cashback", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("coupon", AlertCategory.OFFER, AlertPriority.NORMAL),
        DefaultRuleSeed("promo code", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("voucher", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("reward points", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("points expiring", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("offer expires", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("limited time offer", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("discount", AlertCategory.OFFER, AlertPriority.NORMAL),
        DefaultRuleSeed("free trial", AlertCategory.OFFER, AlertPriority.NORMAL),
        DefaultRuleSeed("free certification", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("flash sale", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("internship", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("referral bonus", AlertCategory.OFFER, AlertPriority.NORMAL),
        DefaultRuleSeed("claim now", AlertCategory.OFFER, AlertPriority.HIGH),
    )

    val autoTrackedCategories: Set<String> = setOf(
        AlertCategory.EXAM.name,
        AlertCategory.CLASS_UPDATE.name,
        AlertCategory.MEETING.name,
        AlertCategory.DEADLINE.name,
        AlertCategory.URGENT.name,
        AlertCategory.OFFER.name,
    )
}
