package com.example.ai

import android.util.Log
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Collections
import java.util.Locale

data class GeminiVerdict(
    val keep: Boolean,
    val category: AlertCategory,
    val priority: AlertPriority,
    val extractedDateText: String?,
    val keywords: List<String>,
    val reason: String,
    val modelUsed: String,
)

sealed interface GeminiClassifyResult {
    data class Success(val verdict: GeminiVerdict, val fromCache: Boolean = false) : GeminiClassifyResult
    data class Error(val message: String) : GeminiClassifyResult
}

/**
 * Hybrid cloud classifier powered by Firebase AI Logic (`Firebase.ai`).
 * Uses gemini-4-hydrogen (LOW thinking) with automatic split-timeout failover to
 * gemini-3.5-flash-lite (MINIMAL thinking) for transient errors only.
 */
object GeminiNotificationClassifier {

    private const val TAG = "GeminiClassifier"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_CACHE_ENTRIES = 64

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
    )

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "decision" to Schema.enumeration(
                values = listOf("KEEP", "IGNORE"),
                description = "KEEP only if actionable/important (exam, class update, meeting, deadline, urgent notice, scholarship, fee waiver, real discount/offer). IGNORE casual chat, reactions, weather chatter, ads without real benefit, or spam.",
            ),
            "category" to Schema.enumeration(
                values = listOf("EXAM", "CLASS_UPDATE", "MEETING", "DEADLINE", "URGENT", "OFFER", "GENERAL"),
                description = "Best matching CatchUp category.",
            ),
            "priority" to Schema.enumeration(
                values = listOf("CRITICAL", "HIGH", "NORMAL", "LOW"),
                description = "CRITICAL for same-day/tomorrow exams, postponed classes, urgent actions; HIGH for deadlines/meetings/valuable offers; NORMAL for upcoming info; LOW for ignored clutter.",
            ),
            "extractedDateText" to Schema.string(
                description = "Concise human date/time if present, e.g. 'Tomorrow · 10:30 AM' or 'Jan 15'. Empty string if none.",
                nullable = true,
            ),
            "keywords" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 short exact phrases from the notification worth highlighting.",
            ),
            "reason" to Schema.string(
                description = "Short 1-line explanation under 80 characters.",
            ),
        ),
        optionalProperties = listOf("extractedDateText"),
    )

    private val systemPrompt = content {
        text(
            """
            You classify Android notifications for CatchUp (English, Bangla বাংলা, and Banglish).
            Understand Bengali script, Bengali digits (০-৯), and Banglish like "kal porikkha", "class hobe na", "joma", "britti", "char", "meeting pichano".
            KEEP: exams, postponed/cancelled/rescheduled classes, meetings, interviews, deadlines, submissions, urgent alerts, scholarships, fee waivers, valuable cashback/discounts/vouchers.
            IGNORE: social media likes/reactions/comments/story views, weather forecasts (UNLESS an exam/class/event is cancelled/postponed due to weather), casual friend chat, generic spam.
            Return ONLY raw JSON matching the schema.
            """.trimIndent(),
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@GeminiNotificationClassifier.responseSchema
        // Shared with thinking tokens; generous budget prevents truncation.
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Lazily constructed so Firebase.ai is only evaluated after App Check is configured.
    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
        )
    }

    // Bounded in-memory LRU cache avoids re-querying Gemini on repeated similar notifications.
    private val resultCache: MutableMap<String, GeminiVerdict> = Collections.synchronizedMap(
        object : LinkedHashMap<String, GeminiVerdict>(MAX_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, GeminiVerdict>?): Boolean {
                return size > MAX_CACHE_ENTRIES
            }
        },
    )

    suspend fun classify(
        sourceAppName: String,
        title: String,
        body: String,
        useCache: Boolean = true,
    ): GeminiClassifyResult {
        val cacheKey = "${sourceAppName.lowercase(Locale.US)}|${title.trim().lowercase(Locale.US)}|${body.trim().lowercase(Locale.US)}"
        if (useCache) {
            resultCache[cacheKey]?.let { cached ->
                return GeminiClassifyResult.Success(verdict = cached, fromCache = true)
            }
        }

        val prompt = buildString {
            appendLine("App: ${sourceAppName.take(80)}")
            appendLine("Title: ${title.take(200)}")
            appendLine("Body: ${body.take(800)}")
        }

        return try {
            val (jsonText, modelUsed) = runWithFallback { model, name ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString() to name
            }

            if (jsonText.isBlank()) {
                return GeminiClassifyResult.Error("Gemini returned an empty response.")
            }

            val verdict = parseVerdictJson(jsonText, modelUsed)
            if (useCache) {
                resultCache[cacheKey] = verdict
            }
            GeminiClassifyResult.Success(verdict = verdict, fromCache = false)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini classification timed out after fallback attempt", e)
            GeminiClassifyResult.Error("Gemini timed out. Falling back to local rules.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini classification failed", e)
            GeminiClassifyResult.Error(e.localizedMessage ?: "Gemini classification failed.")
        }
    }

    private fun parseVerdictJson(jsonText: String, modelUsed: String): GeminiVerdict {
        val obj = JSONObject(jsonText)
        val decision = obj.optString("decision", "IGNORE").uppercase(Locale.US)
        val categoryName = obj.optString("category", "GENERAL").uppercase(Locale.US)
        val priorityName = obj.optString("priority", "NORMAL").uppercase(Locale.US)
        val rawDate = if (obj.isNull("extractedDateText")) null else obj.optString("extractedDateText").trim()
        val keywordsArr = obj.optJSONArray("keywords")
        val keywords = buildList {
            if (keywordsArr != null) {
                for (i in 0 until minOf(keywordsArr.length(), 4)) {
                    val item = keywordsArr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        val reason = obj.optString("reason", "").trim().take(120)

        val category = runCatching { AlertCategory.valueOf(categoryName) }.getOrDefault(AlertCategory.GENERAL)
        val priority = runCatching { AlertPriority.valueOf(priorityName) }.getOrDefault(AlertPriority.NORMAL)

        return GeminiVerdict(
            keep = decision == "KEEP",
            category = category,
            priority = priority,
            extractedDateText = rawDate?.takeIf { it.isNotEmpty() },
            keywords = keywords,
            reason = reason,
            modelUsed = modelUsed,
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL) }
    }
}
