package com.example

import com.example.ai.GeminiRoutingPolicy
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.domain.ParsedAlertResult
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiRoutingPolicyTest {

    private fun result(
        category: AlertCategory = AlertCategory.GENERAL,
        priority: AlertPriority = AlertPriority.LOW,
        important: Boolean = false,
        muted: Boolean = false,
        keywords: List<String> = emptyList(),
        dateText: String? = null,
    ) = ParsedAlertResult(
        category = category,
        priority = priority,
        matchedKeywords = keywords,
        extractedDateText = dateText,
        extractedEventMillis = null,
        isImportant = important,
        isMutedNoise = muted,
    )

    @Test
    fun `skips muted noise and sensitive otp alerts`() {
        assertFalse(
            GeminiRoutingPolicy.shouldEscalateToGemini(
                localResult = result(muted = true),
                title = "Facebook",
                body = "Someone reacted to your post yesterday",
                skipSensitive = true,
                hasRemainingQuota = true,
            ),
        )
        assertFalse(
            GeminiRoutingPolicy.shouldEscalateToGemini(
                localResult = result(),
                title = "Bank Alert",
                body = "Your OTP code is 492018 for login verification",
                skipSensitive = true,
                hasRemainingQuota = true,
            ),
        )
    }

    @Test
    fun `skips already certain critical exam alerts and short greetings`() {
        assertFalse(
            GeminiRoutingPolicy.shouldEscalateToGemini(
                localResult = result(
                    category = AlertCategory.EXAM,
                    priority = AlertPriority.CRITICAL,
                    important = true,
                    keywords = listOf("exam", "tomorrow"),
                    dateText = "Tomorrow",
                ),
                title = "Exam Update",
                body = "Final exam postponed to tomorrow 10 AM",
                skipSensitive = true,
                hasRemainingQuota = true,
            ),
        )
        assertFalse(
            GeminiRoutingPolicy.shouldEscalateToGemini(
                localResult = result(),
                title = "Alex",
                body = "ok thanks",
                skipSensitive = true,
                hasRemainingQuota = true,
            ),
        )
    }

    @Test
    fun `escalates ambiguous banglish messages when quota remains`() {
        assertTrue(
            GeminiRoutingPolicy.shouldEscalateToGemini(
                localResult = result(category = AlertCategory.GENERAL, priority = AlertPriority.LOW, important = false),
                title = "CR Notice",
                body = "Sir bolsen kal sokale lab file dite hobe na hole viva nibe na",
                skipSensitive = true,
                hasRemainingQuota = true,
            ),
        )
        // Respects daily quota cap
        assertFalse(
            GeminiRoutingPolicy.shouldEscalateToGemini(
                localResult = result(category = AlertCategory.GENERAL, priority = AlertPriority.LOW, important = false),
                title = "CR Notice",
                body = "Sir bolsen kal sokale lab file dite hobe na hole viva nibe na",
                skipSensitive = true,
                hasRemainingQuota = false,
            ),
        )
    }
}
