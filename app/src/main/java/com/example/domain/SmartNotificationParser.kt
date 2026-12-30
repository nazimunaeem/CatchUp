package com.example.domain

import com.example.data.db.KeywordRuleEntity
import com.example.data.db.MutedPatternEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.model.DefaultKeywordSeeds
import com.example.data.model.DefaultMutedSeeds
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
    val isMutedNoise: Boolean = false,
    val matchedMutePattern: String? = null,
    val matchedMuteId: Long? = null,
)

/**
 * Pure Kotlin on-device notification classifier and date/time extractor.
 * Supports English, Bangla (বাংলা script + digits), and Banglish offline on API 24+.
 * Includes a smart noise shield to drop weather, social reactions, and muted patterns
 * while still keeping critical academic/exam/urgent notices (e.g. "Exam postponed due to rain").
 */
object SmartNotificationParser {

    private val timeRegex = Regex(
        pattern = """\b((?:1[0-2]|0?[1-9])(?::([0-5]\d))?\s*(am|pm)|([01]?\d|2[0-3]):([0-5]\d))\b""",
        option = RegexOption.IGNORE_CASE,
    )

    // Bangla / Banglish time like "সকাল ১০:৩০ টায়", "বিকাল ৪ টা", "10 tay", "9 ta"
    private val bnTimeRegex = Regex(
        pattern = """(সকাল|দুপুর|বিকাল|বিকেল|সন্ধ্যা|রাত|রাতে|ভোর|sokal|shokal|dupur|bikal|bikel|sondha|shondha|rat|rate|bhor)?\s*([0-2]?\d)(?::([0-5]\d))?\s*(?:টায়|টায়|টা|tay|tae|ta)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val monthDayRegex = Regex(
        pattern = """\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{1,2})(?:st|nd|rd|th)?\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val dayMonthRegex = Regex(
        pattern = """(\d{1,2})(?:st|nd|rd|th|শে|ই|এ|তারিখ)?\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?|জানুয়ারি|জানুয়ারি|ফেব্রুয়ারি|ফেব্রুয়ারি|মার্চ|এপ্রিল|মে|জুন|জুলাই|আগস্ট|সেপ্টেম্বর|অক্টোবর|নভেম্বর|ডিসেম্বর)""",
        option = RegexOption.IGNORE_CASE,
    )

    private val bnMonthDayRegex = Regex(
        pattern = """(জানুয়ারি|জানুয়ারি|ফেব্রুয়ারি|ফেব্রুয়ারি|মার্চ|এপ্রিল|মে|জুন|জুলাই|আগস্ট|সেপ্টেম্বর|অক্টোবর|নভেম্বর|ডিসেম্বর)\s*(\d{1,2})""",
    )

    private val numericDateRegex = Regex(
        pattern = """\b(\d{1,2})[/-](\d{1,2})(?:[/-](\d{2,4}))?\b""",
    )

    private val isoDateRegex = Regex(
        pattern = """\b(20\d{2})-(\d{2})-(\d{2})\b""",
    )

    private val weekdayRegex = Regex(
        pattern = """\b(next\s+)?(monday|mon|tuesday|tue|tues|wednesday|wed|thursday|thu|thur|thurs|friday|fri|saturday|sat|sunday|sun|shonibar|sonibar|robibar|robbar|sombar|shombar|mongolbar|budhbar|budbar|brihospotibar|brihoshotibar|shukrobar|sukrobar)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val bnWeekdayRegex = Regex(
        pattern = """(শনিবার|রবিবার|সোমবার|মঙ্গলবার|বুধবার|বৃহস্পতিবার|শুক্রবার)""",
    )

    private val relativeDayRegex = Regex(
        pattern = """\b(today|tonight|tomorrow|tmrw|tmr|day after tomorrow|ajke|aajke|aj\s*rate|ajke\s*rate|aaj|aj|agamikal|kalke|kal|porshudin|porshu|parshu)\b""",
        option = RegexOption.IGNORE_CASE,
    )

    private val bnRelativeDayRegex = Regex(
        pattern = """(পরশুদিন|পরশু|আগামীকাল|কালকে|কাল|আজকে রাতে|আজ রাতে|আজকে|আজ)""",
    )

    private val offerPatternRegex = Regex(
        pattern = """(\d{1,3}\s*%\s*(?:off|ছাড়|ছাড়|char|chhar)|flat\s*(?:₹|\$|৳|rs\.?|tk\.?|bdt|inr|usd)?\s*\d+\s*(?:off|ছাড়|ছাড়|char)?|(?:save|ছাড়|ছাড়|cashback)\s*(?:₹|\$|৳|rs\.?|tk\.?|bdt|inr|usd)?\s*\d+|\d+\s*(?:টাকা|tk|taka|bdt)\s*(?:ছাড়|ছাড়|off|char|chhar|cashback))""",
        option = RegexOption.IGNORE_CASE,
    )

    // Words that indicate a bare date actually means a scheduled event/deadline (not weather/memories)
    private val dateActionCueRegex = Regex(
        pattern = """(\b(?:due|by|until|before|deadline|starts?|ends?|scheduled?|submit|register|pay|last\s+day|expires?|at\s+\d)\b|তারিখ|শেষ|জমা|পর্যন্ত|মধ্যে|tarikh|shesh|sesh|joma|porjonto)""",
        option = RegexOption.IGNORE_CASE,
    )

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "have", "has", "was", "were",
        "are", "but", "not", "you", "your", "our", "their", "they", "them", "she", "his",
        "her", "its", "just", "now", "new", "out", "about", "into", "over", "after", "on",
        "at", "in", "of", "to", "a", "an", "is", "it", "be", "by", "or", "as",
    )

    fun parse(
        title: String,
        body: String,
        activeRules: List<KeywordRuleEntity>? = null,
        mutedPatterns: List<MutedPatternEntity>? = null,
        referenceTimeMillis: Long = System.currentTimeMillis(),
    ): ParsedAlertResult {
        val rawCombined = "$title $body".trim()
        val combined = normalizeBanglaDigits(rawCombined)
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

        val mutesToEvaluate = mutedPatterns ?: DefaultMutedSeeds.patterns.mapIndexed { idx, seed ->
            MutedPatternEntity(
                id = (idx + 1).toLong(),
                pattern = seed.pattern,
                groupLabel = seed.groupLabel,
                enabled = true,
                isDefault = true,
            )
        }

        // Evaluate positive keep-rules first so critical academic notices survive weak noise words
        val matched = mutableListOf<KeywordRuleEntity>()
        val categoryScores = mutableMapOf<AlertCategory, Int>()

        for (rule in rulesToEvaluate) {
            if (!rule.enabled) continue
            val kw = normalizeBanglaDigits(rule.keyword).trim().lowercase(Locale.US)
            if (kw.isEmpty()) continue
            if (matchesKeyword(lower, kw)) {
                matched.add(rule)
                val bonus = rule.priority.weight * 2
                categoryScores[rule.targetCategory] = (categoryScores[rule.targetCategory] ?: 0) + bonus
            }
        }

        val offerSignal = offerPatternRegex.find(combined)?.value
        if (offerSignal != null) {
            categoryScores[AlertCategory.OFFER] = (categoryScores[AlertCategory.OFFER] ?: 0) + 6
        }

        // Check noise / muted patterns
        var matchedMute: MutedPatternEntity? = null
        for (mute in mutesToEvaluate) {
            if (!mute.enabled) continue
            val pat = normalizeBanglaDigits(mute.pattern).trim().lowercase(Locale.US)
            if (pat.isEmpty()) continue
            if (matchesKeyword(lower, pat)) {
                matchedMute = mute
                break
            }
        }

        // Allow critical academic/exam/class/meeting/urgent updates to break through weather words
        // (e.g. "Exam postponed tomorrow due to heavy rain" MUST still remind the user!)
        val hasStrongOverride = matched.any {
            it.priority == AlertPriority.CRITICAL &&
                it.targetCategory in setOf(
                    AlertCategory.EXAM,
                    AlertCategory.CLASS_UPDATE,
                    AlertCategory.MEETING,
                    AlertCategory.DEADLINE,
                    AlertCategory.URGENT,
                )
        }

        if (matchedMute != null && !hasStrongOverride) {
            return ParsedAlertResult(
                category = AlertCategory.GENERAL,
                priority = AlertPriority.LOW,
                matchedKeywords = emptyList(),
                extractedDateText = null,
                extractedEventMillis = null,
                isImportant = false,
                isMutedNoise = true,
                matchedMutePattern = matchedMute.pattern,
                matchedMuteId = matchedMute.id.takeIf { it > 0L },
            )
        }

        val resolvedCategory = categoryScores.entries
            .maxWithOrNull(
                compareBy<Map.Entry<AlertCategory, Int>> { it.value }
                    .thenBy { categoryTieBreak(it.key) },
            )?.key ?: AlertCategory.GENERAL

        val extracted = extractDateAndTime(combined, referenceTimeMillis)
        val hasDate = extracted != null
        val hasActionCue = dateActionCueRegex.containsMatchIn(combined)
        val hasExplicitTime = timeRegex.containsMatchIn(combined) || bnTimeRegex.containsMatchIn(combined)

        // Avoid auto-nagging on vague date-only chatter like "Sunny today" or "Memories from Monday"
        val dateCountsAsImportant = hasDate && (hasExplicitTime || hasActionCue)

        var resolvedPriority = matched.maxByOrNull { it.priority.weight }?.priority
            ?: if (offerSignal != null) AlertPriority.HIGH else AlertPriority.LOW
        if (hasDate && (matched.isNotEmpty() || offerSignal != null) && resolvedPriority == AlertPriority.NORMAL) {
            resolvedPriority = AlertPriority.HIGH
        }

        val isSoonKeyword = listOf(
            "today", "tonight", "tomorrow", "tmrw",
            "aj", "ajke", "kal", "kalke", "agamikal",
            "আজ", "আজকে", "কাল", "কালকে", "আগামীকাল",
        ).any { lower.contains(it) }

        if (hasDate && isSoonKeyword) {
            resolvedPriority = if (resolvedCategory != AlertCategory.GENERAL) {
                AlertPriority.CRITICAL
            } else if (dateCountsAsImportant) {
                AlertPriority.NORMAL
            } else {
                AlertPriority.LOW
            }
        }

        val finalCategory = if (resolvedCategory == AlertCategory.GENERAL && dateCountsAsImportant) {
            AlertCategory.DEADLINE
        } else {
            resolvedCategory
        }

        val distinctKeywords = buildList {
            addAll(matched.map { it.keyword })
            if (offerSignal != null) add(offerSignal.trim())
        }.distinctBy { it.lowercase(Locale.US) }

        val isImportant = matched.isNotEmpty() || offerSignal != null || dateCountsAsImportant

        return ParsedAlertResult(
            category = finalCategory,
            priority = resolvedPriority,
            matchedKeywords = distinctKeywords,
            extractedDateText = if (isImportant) extracted?.first else null,
            extractedEventMillis = if (isImportant) extracted?.second else null,
            isImportant = isImportant,
            isMutedNoise = false,
            matchedMutePattern = null,
            matchedMuteId = null,
        )
    }

    /**
     * Generates clean 1–3 word candidate phrases from a notification so the Easy Trainer
     * lets the user mute/keep similar messages in a single tap.
     */
    fun suggestTrainPhrases(title: String, body: String): List<String> {
        val text = normalizeBanglaDigits("$title $body").trim()
        val lower = text.lowercase(Locale.US)
        val suggestions = mutableListOf<String>()

        // Known high-signal noise phrases first
        val knownTemplates = listOf(
            "reacted to your", "reacted with", "liked your", "loved your",
            "commented on your", "replied to your", "added to their story",
            "friend request", "started following", "is live now", "tagged you",
            "weather", "forecast", "temperature", "mostly cloudy", "partly cloudy",
            "light rain", "heavy rain", "thunderstorm", "আবহাওয়া", "রিয়াক্ট",
            "লাইক দিয়েছেন", "কমেন্ট করেছেন", "স্টোরিতে",
        )
        knownTemplates.forEach { tpl ->
            if (lower.contains(tpl)) suggestions.add(tpl)
        }

        // Tokenize meaningful words & adjacent bigrams from body/title
        val cleanTokens = text
            .replace(Regex("""[^\p{L}\p{N}\u0980-\u09FF\s]"""), " ")
            .split(Regex("""\s+"""))
            .map { it.trim().lowercase(Locale.US) }
            .filter { token ->
                val isBangla = token.any { it.code in 0x0980..0x09FF }
                (isBangla && token.length >= 2) || (token.length >= 4 && token !in stopWords && !token.all { it.isDigit() })
            }

        for (i in 0 until cleanTokens.size - 1) {
            if (suggestions.size >= 6) break
            val bigram = "${cleanTokens[i]} ${cleanTokens[i + 1]}"
            if (bigram !in suggestions) suggestions.add(bigram)
        }
        for (word in cleanTokens) {
            if (suggestions.size >= 8) break
            if (word !in suggestions) suggestions.add(word)
        }

        return suggestions.distinct().take(6)
    }

    private fun matchesKeyword(lowerText: String, normalizedKeyword: String): Boolean {
        val hasNonAscii = normalizedKeyword.any { it.code > 127 }
        // Java regex \b does not match Bengali Unicode script boundaries, so use substring checks for Bangla
        return if (hasNonAscii || normalizedKeyword.contains(" ") || normalizedKeyword.endsWith(":")) {
            lowerText.contains(normalizedKeyword)
        } else {
            Regex("""\b${Regex.escape(normalizedKeyword)}\b""", RegexOption.IGNORE_CASE)
                .containsMatchIn(lowerText)
        }
    }

    /** Converts Bengali digits (০-৯) into ASCII digits (0-9) for reliable regex parsing. */
    fun normalizeBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '\u09E6'..'\u09EF') {
                sb.append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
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

        // 2. Relative day keywords (English, Banglish & Bangla)
        if (!foundDate) {
            val bnMatch = bnRelativeDayRegex.find(text)?.value
            val enMatch = if (bnMatch == null) relativeDayRegex.find(text)?.value?.lowercase(Locale.US) else null
            val token = bnMatch ?: enMatch
            if (token != null) {
                when {
                    token.contains("day after tomorrow") || token.contains("porshu") || token.contains("parshu") || token.contains("পরশু") -> {
                        eventCal.add(Calendar.DAY_OF_YEAR, 2)
                        dateLabel = "In 2 days (${formatShortDate(eventCal)})"
                    }
                    token.contains("tomorrow") || token == "tmrw" || token == "tmr" || token.contains("kal") || token.contains("কাল") -> {
                        eventCal.add(Calendar.DAY_OF_YEAR, 1)
                        dateLabel = "Tomorrow"
                    }
                    token == "tonight" || token.contains("rate") || token.contains("রাতে") -> {
                        dateLabel = "Tonight"
                        if (!timeRegex.containsMatchIn(text) && !bnTimeRegex.containsMatchIn(text)) {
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

        // 3. Named Month + Day (English & Bangla months)
        if (!foundDate) {
            val mdMatch = monthDayRegex.find(text)
            val dmMatch = dayMonthRegex.find(text)
            val bnMdMatch = bnMonthDayRegex.find(text)
            val monthToken: String?
            val dayVal: Int?
            when {
                mdMatch != null -> {
                    monthToken = mdMatch.groupValues[1]
                    dayVal = mdMatch.groupValues[2].toIntOrNull()
                }
                dmMatch != null -> {
                    dayVal = dmMatch.groupValues[1].toIntOrNull()
                    monthToken = dmMatch.groupValues[2]
                }
                bnMdMatch != null -> {
                    monthToken = bnMdMatch.groupValues[1]
                    dayVal = bnMdMatch.groupValues[2].toIntOrNull()
                }
                else -> {
                    monthToken = null
                    dayVal = null
                }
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

        // 5. Weekday (English, Banglish & Bangla)
        if (!foundDate) {
            val bnDay = bnWeekdayRegex.find(text)?.value
            val enMatch = if (bnDay == null) weekdayRegex.find(text) else null
            val isNext = enMatch?.groupValues?.get(1)?.isNotBlank() == true
            val targetDow = when {
                bnDay != null -> parseWeekday(bnDay)
                enMatch != null -> parseWeekday(enMatch.groupValues[2])
                else -> null
            }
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

        // 6. Standard time extraction (10:30 AM, 2pm, 14:00)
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

        // 7. Bangla & Banglish time extraction ("সকাল ১০:৩০ টায়", "বিকাল ৪ টা", "rat 9 tay")
        if (!foundTime) {
            bnTimeRegex.find(text)?.let { match ->
                val period = match.groupValues[1].lowercase(Locale.US)
                val rawHour = match.groupValues[2].toIntOrNull() ?: return@let
                val minute = match.groupValues[3].toIntOrNull() ?: 0
                if (rawHour in 1..23 && minute in 0..59) {
                    val hour24 = when {
                        period.isNotEmpty() && listOf("বিকাল", "বিকেল", "সন্ধ্যা", "bikal", "bikel", "sondha", "shondha").any { period.contains(it) } -> {
                            if (rawHour < 12) rawHour + 12 else rawHour
                        }
                        period.isNotEmpty() && listOf("রাত", "রাতে", "rat", "rate").any { period.contains(it) } -> {
                            when {
                                rawHour == 12 -> 0
                                rawHour in 1..11 -> if (rawHour >= 6) rawHour + 12 else rawHour
                                else -> rawHour
                            }
                        }
                        period.isNotEmpty() && listOf("দুপুর", "dupur").any { period.contains(it) } -> {
                            if (rawHour in 1..4) rawHour + 12 else rawHour
                        }
                        period.isNotEmpty() && listOf("সকাল", "ভোর", "sokal", "shokal", "bhor").any { period.contains(it) } -> {
                            if (rawHour == 12) 0 else rawHour
                        }
                        else -> rawHour
                    }
                    eventCal.set(Calendar.HOUR_OF_DAY, hour24)
                    eventCal.set(Calendar.MINUTE, minute)
                    eventCal.set(Calendar.SECOND, 0)
                    eventCal.set(Calendar.MILLISECOND, 0)
                    foundTime = true
                }
            }
        }

        if (!foundDate && !foundTime) return null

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

    private fun parseMonthIndex(token: String): Int? = when {
        token.startsWith("jan", true) || token.contains("জানু") -> Calendar.JANUARY
        token.startsWith("feb", true) || token.contains("ফেব্রু") -> Calendar.FEBRUARY
        token.startsWith("mar", true) || token.contains("মার্চ") -> Calendar.MARCH
        token.startsWith("apr", true) || token.contains("এপ্রিল") -> Calendar.APRIL
        token.startsWith("may", true) || token == "মে" -> Calendar.MAY
        token.startsWith("jun", true) || token.contains("জুন") -> Calendar.JUNE
        token.startsWith("jul", true) || token.contains("জুলাই") -> Calendar.JULY
        token.startsWith("aug", true) || token.contains("আগস্ট") -> Calendar.AUGUST
        token.startsWith("sep", true) || token.contains("সেপ্টে") -> Calendar.SEPTEMBER
        token.startsWith("oct", true) || token.contains("অক্টো") -> Calendar.OCTOBER
        token.startsWith("nov", true) || token.contains("নভে") -> Calendar.NOVEMBER
        token.startsWith("dec", true) || token.contains("ডিসে") -> Calendar.DECEMBER
        else -> null
    }

    private fun parseWeekday(token: String): Int? {
        val low = token.lowercase(Locale.US)
        return when {
            low.startsWith("mon") || low.startsWith("som") || low.startsWith("shom") || token.contains("সোম") -> Calendar.MONDAY
            low.startsWith("tue") || low.startsWith("mongol") || token.contains("মঙ্গল") -> Calendar.TUESDAY
            low.startsWith("wed") || low.startsWith("bud") || token.contains("বুধ") -> Calendar.WEDNESDAY
            low.startsWith("thu") || low.startsWith("brih") || token.contains("বৃহ") -> Calendar.THURSDAY
            low.startsWith("fri") || low.startsWith("shuk") || low.startsWith("suk") || token.contains("শুক্র") -> Calendar.FRIDAY
            low.startsWith("sat") || low.startsWith("shon") || low.startsWith("son") || token.contains("শনি") -> Calendar.SATURDAY
            low.startsWith("sun") || low.startsWith("rob") || token.contains("রবি") -> Calendar.SUNDAY
            else -> null
        }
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
