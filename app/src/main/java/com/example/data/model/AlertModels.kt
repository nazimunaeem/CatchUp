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

        // Bangla (বাংলা) — Exams
        DefaultRuleSeed("পরীক্ষা", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("মিডটার্ম", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("ফাইনাল পরীক্ষা", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("কুইজ", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("ভাইভা", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("এডমিট কার্ড", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("সিট প্ল্যান", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("রেজাল্ট", AlertCategory.EXAM, AlertPriority.HIGH),

        // Bangla (বাংলা) — Class Updates
        DefaultRuleSeed("ক্লাস স্থগিত", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("ক্লাস বাতিল", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("স্থগিত", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("বাতিল", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("ক্লাস হবে না", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("ক্লাস পিছিয়েছে", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("রুম পরিবর্তন", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("সময় পরিবর্তন", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("এক্সট্রা ক্লাস", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("লেকচার", AlertCategory.CLASS_UPDATE, AlertPriority.NORMAL),
        DefaultRuleSeed("ল্যাব", AlertCategory.CLASS_UPDATE, AlertPriority.NORMAL),

        // Bangla (বাংলা) — Meetings
        DefaultRuleSeed("মিটিং", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("বৈঠক", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("সাক্ষাৎকার", AlertCategory.MEETING, AlertPriority.CRITICAL),
        DefaultRuleSeed("ইন্টারভিউ", AlertCategory.MEETING, AlertPriority.CRITICAL),
        DefaultRuleSeed("অ্যাপয়েন্টমেন্ট", AlertCategory.MEETING, AlertPriority.HIGH),

        // Bangla (বাংলা) — Dates & Deadlines
        DefaultRuleSeed("শেষ তারিখ", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("জমা দিতে হবে", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("জমা", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("অ্যাসাইনমেন্ট", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("রেজিস্ট্রেশন", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("ফি জমা", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("ডেডলাইন", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("ফর্ম ফিলাপ", AlertCategory.DEADLINE, AlertPriority.HIGH),

        // Bangla (বাংলা) — Urgent
        DefaultRuleSeed("জরুরি", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("জরুরী", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("গুরুত্বপূর্ণ নোটিশ", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("অবশ্যই", AlertCategory.URGENT, AlertPriority.HIGH),
        DefaultRuleSeed("নোটিশ", AlertCategory.URGENT, AlertPriority.HIGH),

        // Bangla (বাংলা) — Beneficial Offers
        DefaultRuleSeed("বৃত্তি", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("উপবৃত্তি", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("ছাড়", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("অফার", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("ক্যাশব্যাক", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("কুপন", AlertCategory.OFFER, AlertPriority.NORMAL),
        DefaultRuleSeed("ভাউচার", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("বোনাস", AlertCategory.OFFER, AlertPriority.NORMAL),
        DefaultRuleSeed("স্কলারশিপ", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("মেয়াদ শেষ", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("ইন্টার্নশিপ", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("ফ্রি", AlertCategory.OFFER, AlertPriority.NORMAL),

        // Banglish — Exams
        DefaultRuleSeed("porikkha", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("poriksha", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("mid term", AlertCategory.EXAM, AlertPriority.CRITICAL),
        DefaultRuleSeed("class test", AlertCategory.EXAM, AlertPriority.HIGH),
        DefaultRuleSeed("seat plan", AlertCategory.EXAM, AlertPriority.HIGH),

        // Banglish — Class Updates
        DefaultRuleSeed("class hobe na", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("class nai", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("class off", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("class bondho", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("pichano", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("pichiyeche", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("pichayeche", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("sthagit", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("batil", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("somoy change", AlertCategory.CLASS_UPDATE, AlertPriority.HIGH),
        DefaultRuleSeed("postpone", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),
        DefaultRuleSeed("reschedule", AlertCategory.CLASS_UPDATE, AlertPriority.CRITICAL),

        // Banglish — Meetings
        DefaultRuleSeed("meeting ache", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("meet korbo", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("kotha hobe", AlertCategory.MEETING, AlertPriority.NORMAL),
        DefaultRuleSeed("zoom link", AlertCategory.MEETING, AlertPriority.HIGH),
        DefaultRuleSeed("meet link", AlertCategory.MEETING, AlertPriority.HIGH),

        // Banglish — Dates & Deadlines
        DefaultRuleSeed("shesh tarikh", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("sesh tarikh", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("last tarikh", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("joma", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("submit korte hobe", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("fee dite hobe", AlertCategory.DEADLINE, AlertPriority.CRITICAL),
        DefaultRuleSeed("form fillup", AlertCategory.DEADLINE, AlertPriority.HIGH),
        DefaultRuleSeed("form fill up", AlertCategory.DEADLINE, AlertPriority.HIGH),

        // Banglish — Urgent
        DefaultRuleSeed("joruri", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("joroori", AlertCategory.URGENT, AlertPriority.CRITICAL),
        DefaultRuleSeed("oboshshoi", AlertCategory.URGENT, AlertPriority.HIGH),
        DefaultRuleSeed("obossoi", AlertCategory.URGENT, AlertPriority.HIGH),
        DefaultRuleSeed("notice", AlertCategory.URGENT, AlertPriority.HIGH),

        // Banglish — Beneficial Offers
        DefaultRuleSeed("britti", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("upobritti", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("char", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("chhar", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("offer cholche", AlertCategory.OFFER, AlertPriority.HIGH),
        DefaultRuleSeed("offer shesh", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("meyad shesh", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("waiver", AlertCategory.OFFER, AlertPriority.CRITICAL),
        DefaultRuleSeed("free te", AlertCategory.OFFER, AlertPriority.HIGH),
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

data class DefaultMutedSeed(
    val pattern: String,
    val groupLabel: String,
)

object DefaultMutedSeeds {
    const val GROUP_SOCIAL = "Social"
    const val GROUP_WEATHER = "Weather"
    const val GROUP_SYSTEM = "System"
    const val GROUP_CUSTOM = "Custom"

    val patterns: List<DefaultMutedSeed> = listOf(
        // Social reactions & chatter (English)
        DefaultMutedSeed("reacted to your", GROUP_SOCIAL),
        DefaultMutedSeed("reacted with", GROUP_SOCIAL),
        DefaultMutedSeed("liked your", GROUP_SOCIAL),
        DefaultMutedSeed("loved your", GROUP_SOCIAL),
        DefaultMutedSeed("haha at your", GROUP_SOCIAL),
        DefaultMutedSeed("wow at your", GROUP_SOCIAL),
        DefaultMutedSeed("commented on your", GROUP_SOCIAL),
        DefaultMutedSeed("replied to your", GROUP_SOCIAL),
        DefaultMutedSeed("shared your post", GROUP_SOCIAL),
        DefaultMutedSeed("added to their story", GROUP_SOCIAL),
        DefaultMutedSeed("posted a new reel", GROUP_SOCIAL),
        DefaultMutedSeed("started following you", GROUP_SOCIAL),
        DefaultMutedSeed("friend request", GROUP_SOCIAL),
        DefaultMutedSeed("accepted your friend", GROUP_SOCIAL),
        DefaultMutedSeed("people you may know", GROUP_SOCIAL),
        DefaultMutedSeed("memories on facebook", GROUP_SOCIAL),
        DefaultMutedSeed("is live now", GROUP_SOCIAL),
        DefaultMutedSeed("was live", GROUP_SOCIAL),
        DefaultMutedSeed("tagged you in", GROUP_SOCIAL),
        DefaultMutedSeed("suggested for you", GROUP_SOCIAL),
        DefaultMutedSeed("sent a sticker", GROUP_SOCIAL),
        DefaultMutedSeed("poked you", GROUP_SOCIAL),

        // Social reactions (Bangla & Banglish)
        DefaultMutedSeed("রিয়াক্ট", GROUP_SOCIAL),
        DefaultMutedSeed("লাইক দিয়েছেন", GROUP_SOCIAL),
        DefaultMutedSeed("কমেন্ট করেছেন", GROUP_SOCIAL),
        DefaultMutedSeed("শেয়ার করেছেন", GROUP_SOCIAL),
        DefaultMutedSeed("স্টোরিতে", GROUP_SOCIAL),
        DefaultMutedSeed("ফ্রেন্ড রিকোয়েস্ট", GROUP_SOCIAL),
        DefaultMutedSeed("react diyeche", GROUP_SOCIAL),
        DefaultMutedSeed("like diyeche", GROUP_SOCIAL),

        // Weather (English, Bangla & Banglish)
        DefaultMutedSeed("weather", GROUP_WEATHER),
        DefaultMutedSeed("forecast", GROUP_WEATHER),
        DefaultMutedSeed("temperature", GROUP_WEATHER),
        DefaultMutedSeed("humidity", GROUP_WEATHER),
        DefaultMutedSeed("uv index", GROUP_WEATHER),
        DefaultMutedSeed("feels like", GROUP_WEATHER),
        DefaultMutedSeed("mostly sunny", GROUP_WEATHER),
        DefaultMutedSeed("mostly cloudy", GROUP_WEATHER),
        DefaultMutedSeed("partly cloudy", GROUP_WEATHER),
        DefaultMutedSeed("clear sky", GROUP_WEATHER),
        DefaultMutedSeed("light rain", GROUP_WEATHER),
        DefaultMutedSeed("heavy rain", GROUP_WEATHER),
        DefaultMutedSeed("chance of rain", GROUP_WEATHER),
        DefaultMutedSeed("thunderstorm", GROUP_WEATHER),
        DefaultMutedSeed("air quality", GROUP_WEATHER),
        DefaultMutedSeed("sunrise", GROUP_WEATHER),
        DefaultMutedSeed("sunset", GROUP_WEATHER),
        DefaultMutedSeed("আবহাওয়া", GROUP_WEATHER),
        DefaultMutedSeed("তাপমাত্রা", GROUP_WEATHER),
        DefaultMutedSeed("বৃষ্টির পূর্বাভাস", GROUP_WEATHER),
        DefaultMutedSeed("পূর্বাভাস", GROUP_WEATHER),
        DefaultMutedSeed("abhawa", GROUP_WEATHER),

        // System / utility noise
        DefaultMutedSeed("download complete", GROUP_SYSTEM),
        DefaultMutedSeed("app updated", GROUP_SYSTEM),
        DefaultMutedSeed("apps updated", GROUP_SYSTEM),
        DefaultMutedSeed("software update", GROUP_SYSTEM),
        DefaultMutedSeed("fully charged", GROUP_SYSTEM),
        DefaultMutedSeed("screenshot saved", GROUP_SYSTEM),
        DefaultMutedSeed("backup complete", GROUP_SYSTEM),
        DefaultMutedSeed("wi-fi connected", GROUP_SYSTEM),
        DefaultMutedSeed("usb debugging", GROUP_SYSTEM),
    )
}
