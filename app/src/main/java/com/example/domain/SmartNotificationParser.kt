package com.example.domain

import com.example.data.db.KeywordRuleEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.model.DefaultKeywordSeeds
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ParsedAlertResult(
    val category: AlertCategory,
    val priority: AlertPriority,
    val matchedKeywords: List<String>,
    val extractedDateText: String?,
    val extractedEventMillis: Long?,
    val isImportant: Boolean,
)

/**
 * Pure Kotlin on-device notification classifier and date/time extractor.
 * Works offline on API 24+ using java.util.Calendar for zero cloud leakage.
 */
object SmartNotificationParser {

    private val timeRegex = Regex(
        pattern = """\b((?:1[0-2]|0?[1-9])(?::([0-5]\d))?\s*(am|pm)|([01]?\d|2[0-3]):([0-5]\d))\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val monthDayRegex = Regex(
        pattern = """\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{1,2})(?:st|nd|rd|th)?\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val dayMonthRegex = Regex(
        pattern = """\b(\d{1,2})(?:st|nd|rd|th)?\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val numericDateRegex = Regex(
        pattern = """\b(\d{1,2})[/-](\d{1,2})(?:[/-](\d{2,4}))?\b""",
    )

    private val isoDateRegex = Regex(
        pattern = """\b(20\d{2})-(\d{2})-(\d{2})\b""",
    )

    private val weekdayRegex = Regex(
        pattern = """\b(next\s+)?(monday|mon|tuesday|tue|tues|wednesday|wed|thursday|thu|thur|thurs|friday|fri|saturday|sat|sunday|sun)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val relativeDayRegex = Regex(
        pattern = """\b(today|tonight|tomorrow|tmrw|tmr|day after tomorrow)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val offerPatternRegex = Regex(
        pattern = """\b(\d{1,3}\s*%\s*off|flat\s*(?:₹|\$|rs\.?|inr|usd)?\s*\d+\s*off|save\s*(?:₹|\$|rs\.?|inr|usd)?\s*\d+)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    fun parse(
        title: String,
        body: String,
        activeRules: List<KeywordRuleEntity>? = null,
        referenceTimeMillis: Long = System.currentTimeMillis(),
    ): ParsedAlertResult {
        val combined = "$title $body".trim()
        val lower = combined.lowercase(Locale.US)

        val rulesToEvaluate = activeRules ?: DefaultKeywordSeeds.rules.map {
            KeywordRuleEntity(
                keyword = it.keyword,
                targetCategory = it.category,
                priority = it.priority,
                enabled = true,
                isDefault = true,
            )
        }

        val matched = mutableListOf<KeywordRuleEntity>()
        val categoryScores = mutableMapOf<AlertCategory, Int>()

        for (rule in rulesToEvaluate) {
            if (!rule.enabled) continue
            val kw = rule.keyword.trim().lowercase(Locale.US)
            if (kw.isEmpty()) continue
            val isHit = if (kw.contains(" ") || kw.endsWith(":")) {
                lower.contains(kw)
            } else {
                Regex("""\b${Regex.escape(kw)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower)
            }
            if (isHit) {
                matched.add(rule)
                val bonus = rule.priority.weight * 2
                categoryScores[rule.targetCategory] = (categoryScores[rule.targetCategory] ?: 0) + bonus
            }
        }

        val offerSignal = offerPatternRegex.find(combined)?.value
        if (offerSignal != null) {
            categoryScores[AlertCategory.OFFER] = (categoryScores[AlertCategory.OFFER] ?: 0) + 6
        }

        // Priority tie-break favors postponed/exam/urgent signals when multiple categories match
        val resolvedCategory = categoryScores.entries
            .maxWithOrNull(
                compareBy<Map.Entry<AlertCategory, Int>> { it.value }
                    .thenBy { categoryTieBreak(it.key) },
            )?.key ?: AlertCategory.GENERAL

        val extracted = extractDateAndTime(combined, referenceTimeMillis)
        val hasDate = extracted != null

        // Escalate priority if there's an explicit date/time alongside a matched rule
        var resolvedPriority = matched.maxByOrNull { it.priority.weight }?.priority
            ?: if (offerSignal != null) AlertPriority.HIGH else AlertPriority.LOW
        if (hasDate && (matched.isNotEmpty() || offerSignal != null) && resolvedPriority == AlertPriority.NORMAL) {
            resolvedPriority = AlertPriority.HIGH
        }
        if (hasDate && (lower.contains("today") || lower.contains("tonight") || lower.contains("tomorrow") || lower.contains("tmrw"))) {
            if (resolvedCategory != AlertCategory.GENERAL) {
                resolvedPriority = AlertPriority.CRITICAL
            } else {
                resolvedPriority = AlertPriority.NORMAL
            }
        }

        val finalCategory = if (resolvedCategory == AlertCategory.GENERAL && hasDate) {
            AlertCategory.DEADLINE
        } else {
            resolvedCategory
        }

        val distinctKeywords = buildList {
            addAll(matched.map { it.keyword })
            if (offerSignal != null) add(offerSignal.trim())
        }.distinctBy { it.lowercase(Locale.US) }
        val isImportant = matched.isNotEmpty() || hasDate || offerSignal != null

        return ParsedAlertResult(
            category = finalCategory,
            priority = resolvedPriority,
            matchedKeywords = distinctKeywords,
            extractedDateText = extracted?.first,
            extractedEventMillis = extracted?.second,
            isImportant = isImportant,
        )
    }

    private fun categoryTieBreak(category: AlertCategory): Int = when (category) {
        AlertCategory.CLASS_UPDATE -> 7
        AlertCategory.EXAM -> 6
        AlertCategory.URGENT -> 5
        AlertCategory.DEADLINE -> 4
        AlertCategory.OFFER -> 3
        AlertCategory.MEETING -> 2
        AlertCategory.GENERAL -> 0
    }

    private fun extractDateAndTime(
        text: String,
        referenceMillis: Long,
    ): Pair<String, Long>? {
        val baseCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        val eventCal = Calendar.getInstance().apply { timeInMillis = referenceMillis }
        var foundDate = false
        var foundTime = false
        var dateLabel: String? = null

        // 1. ISO date yyyy-MM-dd
        isoDateRegex.find(text)?.let { match ->
            val year = match.groupValues[1].toIntOrNull()
            val month = match.groupValues[2].toIntOrNull()
            val day = match.groupValues[3].toIntOrNull()
            if (year != null && month in 1..12 && day in 1..31) {
                eventCal.set(Calendar.YEAR, year)
                eventCal.set(Calendar.MONTH, month!! - 1)
                eventCal.set(Calendar.DAY_OF_MONTH, day!!)
                foundDate = true
                dateLabel = formatDateLabel(eventCal, baseCal)
            }
        }

        // 2. Relative day keywords
        if (!foundDate) {
            relativeDayRegex.find(text)?.let { match ->
                val token = match.value.lowercase(Locale.US)
                when {
                    token.contains("day after tomorrow") -> {
                        eventCal.add(Calendar.DAY_OF_YEAR, 2)
                        dateLabel = "In 2 days (${formatShortDate(eventCal)})"
                    }
                    token.contains("tomorrow") || token == "tmrw" || token == "tmr" -> {
                        eventCal.add(Calendar.DAY_OF_YEAR, 1)
                        dateLabel = "Tomorrow"
                    }
                    token == "tonight" -> {
                        dateLabel = "Tonight"
                        if (!timeRegex.containsMatchIn(text)) {
                            eventCal.set(Calendar.HOUR_OF_DAY, 20)
                            eventCal.set(Calendar.MINUTE, 0)
                            foundTime = true
                        }
                    }
                    else -> {
                        dateLabel = "Today"
                    }
                }
                foundDate = true
            }
        }

        // 3. Named Month + Day ("Jan 15" / "15 Jan")
        if (!foundDate) {
            val mdMatch = monthDayRegex.find(text)
            val dmMatch = dayMonthRegex.find(text)
            val monthToken: String?
            val dayVal: Int?
            if (mdMatch != null) {
                monthToken = mdMatch.groupValues[1]
                dayVal = mdMatch.groupValues[2].toIntOrNull()
            } else if (dmMatch != null) {
                dayVal = dmMatch.groupValues[1].toIntOrNull()
                monthToken = dmMatch.groupValues[2]
            } else {
                monthToken = null
                dayVal = null
            }
            val monthIdx = monthToken?.let { parseMonthIndex(it) }
            if (monthIdx != null && dayVal != null && dayVal in 1..31) {
                eventCal.set(Calendar.MONTH, monthIdx)
                eventCal.set(Calendar.DAY_OF_MONTH, dayVal)
                if (eventCal.before(baseCal)) {
                    eventCal.add(Calendar.YEAR, 1)
                }
                foundDate = true
                dateLabel = formatDateLabel(eventCal, baseCal)
            }
        }

        // 4. Numeric date (dd/MM or dd-MM)
        if (!foundDate) {
            numericDateRegex.find(text)?.let { match ->
                val a = match.groupValues[1].toIntOrNull() ?: return@let
                val b = match.groupValues[2].toIntOrNull() ?: return@let
                val yStr = match.groupValues[3]
                // Disambiguate dd/MM vs MM/dd smartly
                val (day, month) = if (a > 12 && b in 1..12) {
                    a to b
                } else if (b > 12 && a in 1..12) {
                    b to a
                } else {
                    a to b
                }
                if (month in 1..12 && day in 1..31) {
                    eventCal.set(Calendar.MONTH, month - 1)
                    eventCal.set(Calendar.DAY_OF_MONTH, day)
                    if (yStr.isNotEmpty()) {
                        val yr = yStr.toIntOrNull() ?: eventCal.get(Calendar.YEAR)
                        eventCal.set(Calendar.YEAR, if (yr < 100) 2000 + yr else yr)
                    } else if (eventCal.before(baseCal)) {
                        eventCal.add(Calendar.YEAR, 1)
                    }
                    foundDate = true
                    dateLabel = formatDateLabel(eventCal, baseCal)
                }
            }
        }

        // 5. Weekday ("Friday", "next Monday")
        if (!foundDate) {
            weekdayRegex.find(text)?.let { match ->
                val isNext = match.groupValues[1].isNotBlank()
                val targetDow = parseWeekday(match.groupValues[2])
                if (targetDow != null) {
                    val currentDow = baseCal.get(Calendar.DAY_OF_WEEK)
                    var daysAhead = (targetDow - currentDow + 7) % 7
                    if (daysAhead == 0 || (isNext && daysAhead < 7)) {
                        daysAhead += 7
                    }
                    eventCal.add(Calendar.DAY_OF_YEAR, daysAhead)
                    foundDate = true
                    dateLabel = SimpleDateFormat("EEE, MMM d", Locale.US).format(eventCal.time)
                }
            }
        }

        // 6. Time extraction
        timeRegex.find(text)?.let { match ->
            val amPm = match.groupValues[3].lowercase(Locale.US)
            if (amPm.isNotEmpty()) {
                val rawHour = match.groupValues[1].substringBefore(":").replace(Regex("[^0-9]"), "").toIntOrNull() ?: 9
                val minute = match.groupValues[2].toIntOrNull() ?: 0
                val hour24 = when {
                    amPm == "pm" && rawHour < 12 -> rawHour + 12
                    amPm == "am" && rawHour == 12 -> 0
                    else -> rawHour
                }
                eventCal.set(Calendar.HOUR_OF_DAY, hour24)
                eventCal.set(Calendar.MINUTE, minute)
                eventCal.set(Calendar.SECOND, 0)
                eventCal.set(Calendar.MILLISECOND, 0)
                foundTime = true
            } else {
                val hour24 = match.groupValues[4].toIntOrNull()
                val minute = match.groupValues[5].toIntOrNull()
                if (hour24 != null && minute != null && hour24 in 0..23 && minute in 0..59) {
                    eventCal.set(Calendar.HOUR_OF_DAY, hour24)
                    eventCal.set(Calendar.MINUTE, minute)
                    eventCal.set(Calendar.SECOND, 0)
                    eventCal.set(Calendar.MILLISECOND, 0)
                    foundTime = true
                }
            }
        }

        if (!foundDate && !foundTime) return null

        // Default time if date only
        if (foundDate && !foundTime) {
            eventCal.set(Calendar.HOUR_OF_DAY, 9)
            eventCal.set(Calendar.MINUTE, 0)
            eventCal.set(Calendar.SECOND, 0)
            eventCal.set(Calendar.MILLISECOND, 0)
        }

        val timeFormatted = if (foundTime) {
            SimpleDateFormat("h:mm a", Locale.US).format(eventCal.time)
        } else {
            null
        }

        val combinedLabel = when {
            dateLabel != null && timeFormatted != null -> "$dateLabel · $timeFormatted"
            dateLabel != null -> dateLabel!!
            else -> {
                if (eventCal.before(baseCal)) eventCal.add(Calendar.DAY_OF_YEAR, 1)
                val prefix = if (isSameDay(eventCal, baseCal)) "Today" else "Tomorrow"
                "$prefix · $timeFormatted"
            }
        }

        return combinedLabel to eventCal.timeInMillis
    }

    private fun parseMonthIndex(token: String): Int? = when (token.take(3).lowercase(Locale.US)) {
        "jan" -> Calendar.JANUARY
        "feb" -> Calendar.FEBRUARY
        "mar" -> Calendar.MARCH
        "apr" -> Calendar.APRIL
        "may" -> Calendar.MAY
        "jun" -> Calendar.JUNE
        "jul" -> Calendar.JULY
        "aug" -> Calendar.AUGUST
        "sep" -> Calendar.SEPTEMBER
        "oct" -> Calendar.OCTOBER
        "nov" -> Calendar.NOVEMBER
        "dec" -> Calendar.DECEMBER
        else -> null
    }

    private fun parseWeekday(token: String): Int? = when (token.take(3).lowercase(Locale.US)) {
        "mon" -> Calendar.MONDAY
        "tue" -> Calendar.TUESDAY
        "wed" -> Calendar.WEDNESDAY
        "thu" -> Calendar.THURSDAY
        "fri" -> Calendar.FRIDAY
        "sat" -> Calendar.SATURDAY
        "sun" -> Calendar.SUNDAY
        else -> null
    }

    private fun formatDateLabel(eventCal: Calendar, baseCal: Calendar): String {
        val tomorrow = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return when {
            isSameDay(eventCal, baseCal) -> "Today"
            isSameDay(eventCal, tomorrow) -> "Tomorrow"
            else -> formatShortDate(eventCal)
        }
    }

    private fun formatShortDate(cal: Calendar): String =
        SimpleDateFormat("EEE, MMM d", Locale.US).format(cal.time)

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
