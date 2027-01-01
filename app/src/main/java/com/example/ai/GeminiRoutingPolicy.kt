package com.example.ai

import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.domain.ParsedAlertResult
import java.util.Locale

/**
 * Pure Kotlin routing gate that decides whether a notification is ambiguous enough
 * to escalate to Gemini, protecting privacy, battery, and daily quota.
 */
object GeminiRoutingPolicy {

    private val sensitivePattern = Regex(
        pattern = """(\botp\b|one[- ]time\s+password|verification\s+code|login\s+code|security\s+code|passcode|\bpin\b|\bcvv\b|password\s+reset|2fa|a/c\s*no|account\s+(?:debited|credited|balance)|txn\s*id|bkash\s*pin|nagad\s*pin|ওটিপি|পিন|পাসওয়ার্ড)""",
        option = RegexOption.IGNORE_CASE,
    )

    private val chatterShortPattern = Regex(
        pattern = """^(ok|okay|k|thanks|thank you|thx|hi|hello|hey|good morning|good night|hmm|lol|haha|nice|great|done|seen|👍|😂|❤️|\s)+$""",
        option = RegexOption.IGNORE_CASE,
    )

    fun looksSensitive(title: String, body: String): Boolean {
        return sensitivePattern.containsMatchIn("$title $body")
    }

    /**
     * Returns true ONLY for genuinely borderline notifications that benefit from Gemini:
     * - Never muted noise (already blocked locally)
     * - Never sensitive OTP/banking messages when privacy guard is enabled
     * - Never trivial 1-2 word greetings or very short fragments
     * - Never already-certain CRITICAL exam/class/deadline/urgent local hits
     */
    fun shouldEscalateToGemini(
        localResult: ParsedAlertResult,
        title: String,
        body: String,
        skipSensitive: Boolean,
        hasRemainingQuota: Boolean,
    ): Boolean {
        if (!hasRemainingQuota) return false
        if (localResult.isMutedNoise) return false

        val combined = "$title $body".trim()
        if (combined.length < 18) return false
        if (chatterShortPattern.matches(combined)) return false
        if (skipSensitive && looksSensitive(title, body)) return false

        // Skip Gemini when local rules already have high certainty on critical academic/urgent alerts
        val alreadyCertainCritical = localResult.isImportant &&
            localResult.priority == AlertPriority.CRITICAL &&
            localResult.matchedKeywords.isNotEmpty() &&
            localResult.category in setOf(
                AlertCategory.EXAM,
                AlertCategory.CLASS_UPDATE,
                AlertCategory.MEETING,
                AlertCategory.DEADLINE,
                AlertCategory.URGENT,
            )
        if (alreadyCertainCritical) return false

        // Escalate borderline cases:
        // 1) Local parser couldn't classify it clearly (GENERAL or not important)
        // 2) Local hit was weak (single keyword / NORMAL or LOW priority / no extracted date)
        val isUncertainLocal = !localResult.isImportant ||
            localResult.category == AlertCategory.GENERAL ||
            localResult.priority == AlertPriority.LOW ||
            (localResult.priority == AlertPriority.NORMAL && localResult.extractedDateText == null)

        return isUncertainLocal
    }

    fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }
}
