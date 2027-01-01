package com.example.cloud

import com.example.data.db.CapturedAlertEntity
import com.example.data.db.KeywordRuleEntity
import com.example.data.db.MutedPatternEntity
import com.example.data.prefs.PingHoldSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class CloudSyncSummary(
    val alertsSynced: Int,
    val rulesSynced: Int,
    val mutesSynced: Int,
)

data class CloudRestoreSnapshot(
    val alerts: List<SyncedAlert>,
    val rules: List<SyncedRule>,
    val mutedPatterns: List<SyncedMutedPattern>,
    val settings: SyncedSettings?,
)

class CloudSyncRepository(
    private val firestore: FirebaseFirestore,
) {
    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync.")

    private fun alertsRef(uid: String) =
        firestore.collection("users").document(uid).collection("alerts")

    private fun rulesRef(uid: String) =
        firestore.collection("users").document(uid).collection("rules")

    private fun mutesRef(uid: String) =
        firestore.collection("users").document(uid).collection("muted_patterns")

    private fun settingsRef(uid: String) =
        firestore.collection("users").document(uid).collection("settings")

    fun observeSyncedAlerts(uid: String): Flow<List<SyncedAlert>> =
        alertsRef(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SyncedAlert::class.java, ServerTimestampBehavior.ESTIMATE)
                }
            }

    fun observeSyncedRulesCount(uid: String): Flow<Int> =
        rulesRef(uid)
            .snapshots()
            .map { it.size() }

    suspend fun syncAllFromLocal(
        alerts: List<CapturedAlertEntity>,
        rules: List<KeywordRuleEntity>,
        mutedPatterns: List<MutedPatternEntity>,
        settings: PingHoldSettings,
    ): Result<CloudSyncSummary> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val basePath = "users/$uid"
        return try {
            // Keep cloud backup bounded & fast (most recent 100 alerts + all custom rules/mutes)
            val recentAlerts = alerts.take(100)
            val customRules = rules.filter { !it.isDefault && it.keyword.isNotBlank() }
            val customMutes = mutedPatterns.filter { !it.isDefault && it.pattern.isNotBlank() }

            val existingAlertIds = alertsRef(uid).get().await().documents.map { it.id }.toSet()
            val existingRuleIds = rulesRef(uid).get().await().documents.map { it.id }.toSet()
            val existingMuteIds = mutesRef(uid).get().await().documents.map { it.id }.toSet()
            val settingsDocExists = settingsRef(uid).document(SyncedSettings.DOC_ID).get().await().exists()

            val operations = mutableListOf<Pair<String, (com.google.firebase.firestore.WriteBatch) -> Unit>>()

            for (entity in recentAlerts) {
                val model = SyncedAlert.fromLocal(entity, uid)
                val ref = alertsRef(uid).document(model.id)
                if (model.id in existingAlertIds) {
                    operations.add("update" to { it.update(ref, model.toUpdateMap()) })
                } else {
                    operations.add("create" to { it.set(ref, model.toCreateMap(uid)) })
                }
            }

            for (rule in customRules) {
                val model = SyncedRule.fromLocal(rule, uid)
                val ref = rulesRef(uid).document(model.id)
                if (model.id in existingRuleIds) {
                    operations.add("update" to { it.update(ref, model.toUpdateMap()) })
                } else {
                    operations.add("create" to { it.set(ref, model.toCreateMap(uid)) })
                }
            }

            for (mute in customMutes) {
                val model = SyncedMutedPattern.fromLocal(mute, uid)
                val ref = mutesRef(uid).document(model.id)
                if (model.id in existingMuteIds) {
                    operations.add("update" to { it.update(ref, model.toUpdateMap()) })
                } else {
                    operations.add("create" to { it.set(ref, model.toCreateMap(uid)) })
                }
            }

            val syncedSettings = SyncedSettings.fromLocal(settings, uid)
            val prefsDoc = settingsRef(uid).document(SyncedSettings.DOC_ID)
            if (settingsDocExists) {
                operations.add("update" to { it.update(prefsDoc, syncedSettings.toUpdateMap()) })
            } else {
                operations.add("create" to { it.set(prefsDoc, syncedSettings.toCreateMap(uid)) })
            }

            // Respect Firestore's 500-op batch ceiling with headroom
            for (chunk in operations.chunked(400)) {
                val batch = firestore.batch()
                chunk.forEach { (_, op) -> op(batch) }
                batch.commit().await()
            }

            Result.success(
                CloudSyncSummary(
                    alertsSynced = recentAlerts.size,
                    rulesSynced = customRules.size,
                    mutesSynced = customMutes.size,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(runCatching { handleFirestoreError(e, OperationType.WRITE, basePath) }.exceptionOrNull() ?: e)
        }
    }

    suspend fun pullRestoreSnapshot(): Result<CloudRestoreSnapshot> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val basePath = "users/$uid"
        return try {
            val alertsSnap = alertsRef(uid).orderBy("updatedAt", Query.Direction.DESCENDING).limit(100).get().await()
            val rulesSnap = rulesRef(uid).get().await()
            val mutesSnap = mutesRef(uid).get().await()
            val settingsSnap = settingsRef(uid).document(SyncedSettings.DOC_ID).get().await()

            val alerts = alertsSnap.documents.mapNotNull {
                it.toObject(SyncedAlert::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            val rules = rulesSnap.documents.mapNotNull {
                it.toObject(SyncedRule::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            val mutes = mutesSnap.documents.mapNotNull {
                it.toObject(SyncedMutedPattern::class.java, ServerTimestampBehavior.ESTIMATE)
            }
            val settings = settingsSnap.toObject(SyncedSettings::class.java, ServerTimestampBehavior.ESTIMATE)

            Result.success(
                CloudRestoreSnapshot(
                    alerts = alerts,
                    rules = rules,
                    mutedPatterns = mutes,
                    settings = settings,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(runCatching { handleFirestoreError(e, OperationType.LIST, basePath) }.exceptionOrNull() ?: e)
        }
    }
}
