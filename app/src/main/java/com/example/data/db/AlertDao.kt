package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AlertStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {

    // Alerts
    @Query("SELECT * FROM captured_alerts ORDER BY isPinned DESC, receivedAt DESC")
    fun observeAllAlerts(): Flow<List<CapturedAlertEntity>>

    @Query("SELECT * FROM captured_alerts WHERE id = :id LIMIT 1")
    fun observeAlertById(id: Long): Flow<CapturedAlertEntity?>

    @Query("SELECT * FROM captured_alerts WHERE id = :id LIMIT 1")
    suspend fun getAlertById(id: Long): CapturedAlertEntity?

    @Query(
        "SELECT * FROM captured_alerts WHERE isTracked = 1 AND status IN ('PENDING', 'SNOOZED') ORDER BY nextReminderAt ASC",
    )
    suspend fun getActiveTrackedAlerts(): List<CapturedAlertEntity>

    @Query(
        """
        SELECT * FROM captured_alerts 
        WHERE sourcePackage = :sourcePackage 
          AND title = :title 
          AND body = :body 
          AND receivedAt >= :sinceMillis
        LIMIT 1
        """,
    )
    suspend fun findRecentDuplicate(
        sourcePackage: String,
        title: String,
        body: String,
        sinceMillis: Long,
    ): CapturedAlertEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: CapturedAlertEntity): Long

    @Update
    suspend fun updateAlert(alert: CapturedAlertEntity)

    @Delete
    suspend fun deleteAlert(alert: CapturedAlertEntity)

    @Query("DELETE FROM captured_alerts WHERE id = :id")
    suspend fun deleteAlertById(id: Long)

    @Query("DELETE FROM captured_alerts WHERE status IN ('ACKNOWLEDGED', 'IGNORED')")
    suspend fun clearResolvedHistory()

    @Query(
        """
        UPDATE captured_alerts 
        SET status = :status, acknowledgedAt = :acknowledgedAt, nextReminderAt = NULL, snoozedUntil = NULL 
        WHERE id = :id
        """,
    )
    suspend fun updateStatus(
        id: Long,
        status: AlertStatus,
        acknowledgedAt: Long?,
    )

    // Keyword rules
    @Query("SELECT * FROM keyword_rules ORDER BY enabled DESC, isDefault ASC, keyword ASC")
    fun observeAllRules(): Flow<List<KeywordRuleEntity>>

    @Query("SELECT * FROM keyword_rules WHERE enabled = 1")
    suspend fun getEnabledRules(): List<KeywordRuleEntity>

    @Query("SELECT COUNT(*) FROM keyword_rules")
    suspend fun countRules(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRule(rule: KeywordRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRules(rules: List<KeywordRuleEntity>)

    @Update
    suspend fun updateRule(rule: KeywordRuleEntity)

    @Delete
    suspend fun deleteRule(rule: KeywordRuleEntity)

    // Watched apps
    @Query("SELECT * FROM watched_apps ORDER BY appName ASC")
    fun observeWatchedApps(): Flow<List<WatchedAppEntity>>

    @Query("SELECT * FROM watched_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getWatchedApp(packageName: String): WatchedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchedApp(app: WatchedAppEntity)

    // Muted noise patterns
    @Query("SELECT * FROM muted_patterns ORDER BY enabled DESC, isDefault ASC, hitCount DESC, pattern ASC")
    fun observeMutedPatterns(): Flow<List<MutedPatternEntity>>

    @Query("SELECT * FROM muted_patterns WHERE enabled = 1")
    suspend fun getEnabledMutedPatterns(): List<MutedPatternEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMutedPattern(pattern: MutedPatternEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMutedPatterns(patterns: List<MutedPatternEntity>)

    @Update
    suspend fun updateMutedPattern(pattern: MutedPatternEntity)

    @Delete
    suspend fun deleteMutedPattern(pattern: MutedPatternEntity)

    @Query("UPDATE muted_patterns SET hitCount = hitCount + 1 WHERE id = :id")
    suspend fun incrementMutedHitCount(id: Long)

    @Query("UPDATE muted_patterns SET enabled = :enabled WHERE groupLabel = :groupLabel")
    suspend fun setGroupMutedEnabled(groupLabel: String, enabled: Boolean)

    @Query("SELECT id FROM captured_alerts WHERE sourcePackage = :sourcePackage AND status IN ('PENDING', 'SNOOZED')")
    suspend fun getActiveAlertIdsFromPackage(sourcePackage: String): List<Long>

    @Query("DELETE FROM captured_alerts WHERE sourcePackage = :sourcePackage AND status IN ('PENDING', 'SNOOZED')")
    suspend fun deleteActiveAlertsFromPackage(sourcePackage: String)
}
