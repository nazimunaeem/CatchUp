package com.example.cloud

import androidx.annotation.Keep
import com.example.data.db.CapturedAlertEntity
import com.example.data.db.KeywordRuleEntity
import com.example.data.db.MutedPatternEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.model.AlertStatus
import com.example.data.prefs.PingHoldSettings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

@Keep
@IgnoreExtraProperties
data class SyncedAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceAppName: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = AlertCategory.GENERAL.name,
    val priority: String = AlertPriority.NORMAL.name,
    val status: String = AlertStatus.PENDING.name,
    val pinned: Boolean = false,
    val repeatIntervalMinutes: Int = 10,
    val extractedDateText: String? = null,
    val matchedKeywords: String? = null,
    val userNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap<String, Any?> {
        put("userId", ownerUid)
        put("sourceAppName", sourceAppName.trim().ifEmpty { "Notification" }.take(120))
        put("title", title.trim().ifEmpty { "Alert" }.take(200))
        put("body", body.take(2000))
        put("category", safeCategoryName(category))
        put("priority", safePriorityName(priority))
        put("status", safeStatusName(status))
        put("pinned", pinned)
        put("repeatIntervalMinutes", repeatIntervalMinutes.coerceIn(1, 180))
        put("extractedDateText", extractedDateText?.trim()?.take(120)?.ifEmpty { null })
        put("matchedKeywords", matchedKeywords?.trim()?.take(400)?.ifEmpty { null })
        put("userNote", userNote?.trim()?.take(500)?.ifEmpty { null })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any?> = mapOf(
        "sourceAppName" to sourceAppName.trim().ifEmpty { "Notification" }.take(120),
        "title" to title.trim().ifEmpty { "Alert" }.take(200),
        "body" to body.take(2000),
        "category" to safeCategoryName(category),
        "priority" to safePriorityName(priority),
        "status" to safeStatusName(status),
        "pinned" to pinned,
        "repeatIntervalMinutes" to repeatIntervalMinutes.coerceIn(1, 180),
        "extractedDateText" to extractedDateText?.trim()?.take(120)?.ifEmpty { null },
        "matchedKeywords" to matchedKeywords?.trim()?.take(400)?.ifEmpty { null },
        "userNote" to userNote?.trim()?.take(500)?.ifEmpty { null },
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toLocalEntity(): CapturedAlertEntity = CapturedAlertEntity(
        notificationKey = "cloud:$id",
        sourcePackage = "com.example.cloud",
        sourceAppName = sourceAppName.ifBlank { "Cloud Backup" },
        title = title.ifBlank { "Alert" },
        body = body,
        category = runCatching { AlertCategory.valueOf(category) }.getOrDefault(AlertCategory.GENERAL),
        priority = runCatching { AlertPriority.valueOf(priority) }.getOrDefault(AlertPriority.NORMAL),
        extractedDateText = extractedDateText,
        matchedKeywords = matchedKeywords.orEmpty(),
        receivedAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        status = runCatching { AlertStatus.valueOf(status) }.getOrDefault(AlertStatus.PENDING),
        isTracked = status == AlertStatus.PENDING.name || status == AlertStatus.SNOOZED.name,
        repeatIntervalMinutes = repeatIntervalMinutes.coerceIn(1, 180),
        userNote = userNote,
        isPinned = pinned,
    )

    companion object {
        fun fromLocal(entity: CapturedAlertEntity, ownerUid: String): SyncedAlert = SyncedAlert(
            id = stableAlertDocId(entity),
            userId = ownerUid,
            sourceAppName = entity.sourceAppName.trim().ifEmpty { "Notification" }.take(120),
            title = entity.title.trim().ifEmpty { "Alert" }.take(200),
            body = entity.body.take(2000),
            category = entity.category.name,
            priority = entity.priority.name,
            status = entity.status.name,
            pinned = entity.isPinned,
            repeatIntervalMinutes = entity.repeatIntervalMinutes.coerceIn(1, 180),
            extractedDateText = entity.extractedDateText?.trim()?.take(120)?.ifEmpty { null },
            matchedKeywords = entity.matchedKeywords.trim().take(400).ifEmpty { null },
            userNote = entity.userNote?.trim()?.take(500)?.ifEmpty { null },
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SyncedRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val keyword: String = "",
    val targetCategory: String = AlertCategory.GENERAL.name,
    val priority: String = AlertPriority.NORMAL.name,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "keyword" to keyword.trim().lowercase().take(100),
        "targetCategory" to safeCategoryName(targetCategory),
        "priority" to safePriorityName(priority),
        "enabled" to enabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "keyword" to keyword.trim().lowercase().take(100),
        "targetCategory" to safeCategoryName(targetCategory),
        "priority" to safePriorityName(priority),
        "enabled" to enabled,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    companion object {
        fun fromLocal(entity: KeywordRuleEntity, ownerUid: String): SyncedRule = SyncedRule(
            id = stableRuleDocId(entity.keyword),
            userId = ownerUid,
            keyword = entity.keyword.trim().lowercase().take(100),
            targetCategory = entity.targetCategory.name,
            priority = entity.priority.name,
            enabled = entity.enabled,
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SyncedMutedPattern(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pattern: String = "",
    val groupLabel: String = "Custom",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "pattern" to pattern.trim().lowercase().take(120),
        "groupLabel" to groupLabel.trim().ifEmpty { "Custom" }.take(40),
        "enabled" to enabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "pattern" to pattern.trim().lowercase().take(120),
        "groupLabel" to groupLabel.trim().ifEmpty { "Custom" }.take(40),
        "enabled" to enabled,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    companion object {
        fun fromLocal(entity: MutedPatternEntity, ownerUid: String): SyncedMutedPattern = SyncedMutedPattern(
            id = stableMuteDocId(entity.pattern),
            userId = ownerUid,
            pattern = entity.pattern.trim().lowercase().take(120),
            groupLabel = entity.groupLabel.trim().ifEmpty { "Custom" }.take(40),
            enabled = entity.enabled,
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SyncedSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val defaultRepeatMinutes: Int = 10,
    val quietHoursEnabled: Boolean = false,
    val batterySaverEnabled: Boolean = true,
    val adaptiveBackoffEnabled: Boolean = true,
    val geminiEnabled: Boolean = true,
    val geminiSkipSensitive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "defaultRepeatMinutes" to defaultRepeatMinutes.coerceIn(1, 180),
        "quietHoursEnabled" to quietHoursEnabled,
        "batterySaverEnabled" to batterySaverEnabled,
        "adaptiveBackoffEnabled" to adaptiveBackoffEnabled,
        "geminiEnabled" to geminiEnabled,
        "geminiSkipSensitive" to geminiSkipSensitive,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "defaultRepeatMinutes" to defaultRepeatMinutes.coerceIn(1, 180),
        "quietHoursEnabled" to quietHoursEnabled,
        "batterySaverEnabled" to batterySaverEnabled,
        "adaptiveBackoffEnabled" to adaptiveBackoffEnabled,
        "geminiEnabled" to geminiEnabled,
        "geminiSkipSensitive" to geminiSkipSensitive,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    companion object {
        const val DOC_ID = "preferences"

        fun fromLocal(settings: PingHoldSettings, ownerUid: String): SyncedSettings = SyncedSettings(
            id = DOC_ID,
            userId = ownerUid,
            defaultRepeatMinutes = settings.defaultRepeatMinutes.coerceIn(1, 180),
            quietHoursEnabled = settings.quietHoursEnabled,
            batterySaverEnabled = settings.batterySaverEnabled,
            adaptiveBackoffEnabled = settings.adaptiveBackoffEnabled,
            geminiEnabled = settings.geminiEnabled,
            geminiSkipSensitive = settings.geminiSkipSensitive,
        )
    }
}

private fun safeCategoryName(value: String): String =
    runCatching { AlertCategory.valueOf(value).name }.getOrDefault(AlertCategory.GENERAL.name)

private fun safePriorityName(value: String): String =
    runCatching { AlertPriority.valueOf(value).name }.getOrDefault(AlertPriority.NORMAL.name)

private fun safeStatusName(value: String): String =
    runCatching { AlertStatus.valueOf(value).name }.getOrDefault(AlertStatus.PENDING.name)

fun stableAlertDocId(entity: CapturedAlertEntity): String =
    "alert_${sha256Hex("${entity.sourcePackage}|${entity.title}|${entity.body}|${entity.receivedAt}").take(24)}"

fun stableRuleDocId(keyword: String): String =
    "rule_${sha256Hex(keyword.trim().lowercase()).take(24)}"

fun stableMuteDocId(pattern: String): String =
    "mute_${sha256Hex(pattern.trim().lowercase()).take(24)}"

private fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return buildString(digest.size * 2) {
        for (b in digest) {
            append(((b.toInt() ushr 4) and 0xF).toString(16))
            append((b.toInt() and 0xF).toString(16))
        }
    }
}
