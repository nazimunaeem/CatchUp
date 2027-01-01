package com.example.data

import android.content.Context
import com.example.data.db.AlertDao
import com.example.data.db.CapturedAlertEntity
import com.example.data.db.KeywordRuleEntity
import com.example.data.db.MutedPatternEntity
import com.example.data.db.WatchedAppEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.model.AlertStatus
import com.example.data.model.AppWatchMode
import com.example.data.model.DefaultMutedSeeds
import com.example.ai.GeminiClassifyResult
import com.example.ai.GeminiNotificationClassifier
import com.example.ai.GeminiRoutingPolicy
import com.example.data.prefs.PingHoldSettings
import com.example.data.prefs.UserPreferencesRepository
import com.example.domain.SmartNotificationParser
import com.example.notifications.ReminderNotifier
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AlertRepository(
    private val context: Context,
    private val dao: AlertDao,
    private val prefs: UserPreferencesRepository,
) {
    val allAlerts: Flow<List<CapturedAlertEntity>> = dao.observeAllAlerts()
    val allRules: Flow<List<KeywordRuleEntity>> = dao.observeAllRules()
    val watchedApps: Flow<List<WatchedAppEntity>> = dao.observeWatchedApps()
    val mutedPatterns: Flow<List<MutedPatternEntity>> = dao.observeMutedPatterns()

    // In-memory filter caches dramatically reduce SQLite reads & flash I/O per incoming notification
    private val cacheMutex = Mutex()
    @Volatile
    private var cachedRules: List<KeywordRuleEntity>? = null
    @Volatile
    private var cachedMutes: List<MutedPatternEntity>? = null
    @Volatile
    private var cachedApps: MutableMap<String, WatchedAppEntity>? = null
    @Volatile
    private var ignoredPackages: Set<String> = emptySet()

    fun isPackageIgnoredFast(packageName: String): Boolean = packageName in ignoredPackages

    fun invalidateRuleCache() {
        cachedRules = null
    }

    fun invalidateMuteCache() {
        cachedMutes = null
    }

    fun invalidateAppCache() {
        cachedApps = null
    }

    private suspend fun getEnabledRulesCached(): List<KeywordRuleEntity> {
        cachedRules?.let { return it }
        return cacheMutex.withLock {
            cachedRules ?: dao.getEnabledRules().also { cachedRules = it }
        }
    }

    private suspend fun getEnabledMutesCached(): List<MutedPatternEntity> {
        cachedMutes?.let { return it }
        return cacheMutex.withLock {
            cachedMutes ?: dao.getEnabledMutedPatterns().also { cachedMutes = it }
        }
    }

    private suspend fun getWatchedAppCached(packageName: String): WatchedAppEntity? {
        val map = cachedApps
        if (map != null) return map[packageName]
        return cacheMutex.withLock {
            val loaded = cachedApps ?: run {
                val existing = dao.getWatchedApp(packageName)
                val seedMap = mutableMapOf<String, WatchedAppEntity>()
                if (existing != null) seedMap[existing.packageName] = existing
                cachedApps = seedMap
                seedMap
            }
            loaded[packageName] ?: dao.getWatchedApp(packageName)?.also {
                loaded[packageName] = it
                if (it.mode == AppWatchMode.IGNORE) {
                    ignoredPackages = ignoredPackages + packageName
                }
            }
        }
    }

    suspend fun warmIgnoredPackagesCache(apps: List<WatchedAppEntity>) {
        cacheMutex.withLock {
            val map = mutableMapOf<String, WatchedAppEntity>()
            val ignored = mutableSetOf<String>()
            for (app in apps) {
                map[app.packageName] = app
                if (app.mode == AppWatchMode.IGNORE) {
                    ignored.add(app.packageName)
                }
            }
            cachedApps = map
            ignoredPackages = ignored
        }
    }

    fun observeAlert(id: Long): Flow<CapturedAlertEntity?> = dao.observeAlertById(id)

    suspend fun ingestNotification(
        notificationKey: String,
        sourcePackage: String,
        sourceAppName: String,
        title: String,
        body: String,
        postedAt: Long,
    ): Long? {
        if (isPackageIgnoredFast(sourcePackage)) return null

        val watchEntry = getWatchedAppCached(sourcePackage)
        if (watchEntry?.mode == AppWatchMode.IGNORE) {
            ignoredPackages = ignoredPackages + sourcePackage
            return null
        }

        // Deduplicate identical alerts received within 2 minutes
        val recentDup = dao.findRecentDuplicate(
            sourcePackage = sourcePackage,
            title = title,
            body = body,
            sinceMillis = postedAt - 120_000L,
        )
        if (recentDup != null) return recentDup.id

        val settings = prefs.current()
        val enabledRules = getEnabledRulesCached()
        val enabledMutes = getEnabledMutesCached()
        val parsed = SmartNotificationParser.parse(
            title = title,
            body = body,
            activeRules = enabledRules,
            mutedPatterns = enabledMutes,
            referenceTimeMillis = postedAt,
        )

        val forceTrack = watchEntry?.mode == AppWatchMode.ALWAYS_TRACK
        if (parsed.isMutedNoise && !forceTrack) {
            parsed.matchedMuteId?.let { dao.incrementMutedHitCount(it) }
            return null
        }

        // Hybrid "Gemini in the middle": only borderline non-muted alerts are sent to Gemini
        var resolvedCategory = parsed.category
        var resolvedPriority = if (forceTrack && parsed.priority == AlertPriority.LOW) AlertPriority.HIGH else parsed.priority
        var resolvedDateText = parsed.extractedDateText
        var resolvedKeywords = parsed.matchedKeywords
        var resolvedImportant = parsed.isImportant
        var geminiNote: String? = null

        val todayKey = GeminiRoutingPolicy.todayKey()
        val usedToday = if (settings.geminiCountDayKey == todayKey) settings.geminiCallsToday else 0
        val hasQuota = usedToday < settings.geminiDailyLimit

        if (settings.geminiEnabled && !forceTrack && GeminiRoutingPolicy.shouldEscalateToGemini(
                localResult = parsed,
                title = title,
                body = body,
                skipSensitive = settings.geminiSkipSensitive,
                hasRemainingQuota = hasQuota,
            )
        ) {
            when (val aiResult = GeminiNotificationClassifier.classify(sourceAppName, title, body)) {
                is GeminiClassifyResult.Success -> {
                    val v = aiResult.verdict
                    if (!aiResult.fromCache) {
                        prefs.recordGeminiCall(
                            dayKey = todayKey,
                            status = "OK (${v.modelUsed}): ${if (v.keep) "KEEP ${v.category.shortLabel}" else "IGNORE"}",
                        )
                    }
                    if (!v.keep) {
                        if (!settings.captureUnmatchedMessages) {
                            return null
                        }
                        resolvedImportant = false
                        resolvedCategory = v.category
                        resolvedPriority = AlertPriority.LOW
                        geminiNote = if (v.reason.isNotBlank()) "Gemini: ${v.reason}" else "Gemini: Filtered as low-priority"
                    } else {
                        resolvedImportant = true
                        resolvedCategory = v.category
                        resolvedPriority = v.priority
                        resolvedDateText = v.extractedDateText ?: resolvedDateText
                        resolvedKeywords = (v.keywords + resolvedKeywords).distinctBy { it.lowercase() }.take(6)
                        geminiNote = if (v.reason.isNotBlank()) "Gemini: ${v.reason}" else "Classified by Gemini"
                    }
                }
                is GeminiClassifyResult.Error -> {
                    // Surface real error in Settings and fall back to local parser so important alerts aren't lost
                    prefs.recordGeminiCall(dayKey = todayKey, status = "Error: ${aiResult.message}")
                }
            }
        }

        val shouldTrack = forceTrack || (resolvedImportant && settings.shouldAutoTrack(resolvedCategory))

        if (!shouldTrack && !settings.captureUnmatchedMessages) {
            return null
        }

        val intervalMins = settings.defaultRepeatMinutes.coerceAtLeast(1)
        val firstReminderAt = if (shouldTrack) {
            computeNextTriggerMillis(
                nowMillis = postedAt,
                baseIntervalMinutes = intervalMins,
                remindCount = 0,
                priority = resolvedPriority,
                settings = settings,
                respectQuietHours = true,
            )
        } else {
            null
        }

        val entity = CapturedAlertEntity(
            notificationKey = notificationKey,
            sourcePackage = sourcePackage,
            sourceAppName = sourceAppName,
            title = title,
            body = body,
            category = resolvedCategory,
            priority = resolvedPriority,
            extractedDateText = resolvedDateText,
            extractedEventMillis = parsed.extractedEventMillis,
            matchedKeywords = resolvedKeywords.joinToString(", "),
            receivedAt = postedAt,
            status = if (shouldTrack) AlertStatus.PENDING else AlertStatus.IGNORED,
            isTracked = shouldTrack,
            repeatIntervalMinutes = intervalMins,
            nextReminderAt = firstReminderAt,
            remindCount = 0,
            userNote = geminiNote,
        )

        val newId = dao.insertAlert(entity)

        if (watchEntry == null) {
            val newApp = WatchedAppEntity(
                packageName = sourcePackage,
                appName = sourceAppName,
                mode = AppWatchMode.SMART_FILTER,
            )
            dao.upsertWatchedApp(newApp)
            cachedApps?.put(sourcePackage, newApp)
        }

        if (shouldTrack && firstReminderAt != null) {
            ReminderScheduler.scheduleReminder(
                context = context,
                alertId = newId,
                triggerAtMillis = firstReminderAt,
                useBatteryFriendlyWindow = settings.batterySaverEnabled && resolvedPriority != AlertPriority.CRITICAL,
            )
        }
        return newId
    }

    suspend fun createManualAlert(
        title: String,
        body: String,
        sourceName: String = "Manual Reminder",
        explicitCategory: AlertCategory? = null,
        explicitPriority: AlertPriority? = null,
        repeatMinutes: Int? = null,
        fireImmediately: Boolean = true,
    ): Long {
        val now = System.currentTimeMillis()
        val settings = prefs.current()
        val enabledRules = getEnabledRulesCached()
        val parsed = SmartNotificationParser.parse(
            title = title,
            body = body,
            activeRules = enabledRules,
            referenceTimeMillis = now,
        )
        val interval = (repeatMinutes ?: settings.defaultRepeatMinutes).coerceIn(1, 180)
        val priority = explicitPriority ?: if (parsed.priority == AlertPriority.LOW) AlertPriority.HIGH else parsed.priority
        val nextAt = computeNextTriggerMillis(
            nowMillis = now,
            baseIntervalMinutes = interval,
            remindCount = if (fireImmediately) 1 else 0,
            priority = priority,
            settings = settings,
            respectQuietHours = false,
        )

        val entity = CapturedAlertEntity(
            notificationKey = "manual:$now",
            sourcePackage = context.packageName,
            sourceAppName = sourceName.ifBlank { "Manual Reminder" },
            title = title.trim(),
            body = body.trim(),
            category = explicitCategory ?: parsed.category,
            priority = priority,
            extractedDateText = parsed.extractedDateText,
            extractedEventMillis = parsed.extractedEventMillis,
            matchedKeywords = parsed.matchedKeywords.joinToString(", "),
            receivedAt = now,
            status = AlertStatus.PENDING,
            isTracked = true,
            repeatIntervalMinutes = interval,
            nextReminderAt = nextAt,
            remindCount = if (fireImmediately) 1 else 0,
        )
        val id = dao.insertAlert(entity)
        val saved = entity.copy(id = id)
        if (fireImmediately) {
            ReminderNotifier.postPersistentAlert(context, saved, settings, forceNotify = true)
        }
        ReminderScheduler.scheduleReminder(
            context = context,
            alertId = id,
            triggerAtMillis = nextAt,
            useBatteryFriendlyWindow = settings.batterySaverEnabled && priority != AlertPriority.CRITICAL,
        )
        return id
    }

    suspend fun handleReminderTick(alertId: Long) {
        val alert = dao.getAlertById(alertId) ?: return
        if (!alert.isTracked) return
        if (alert.status == AlertStatus.ACKNOWLEDGED || alert.status == AlertStatus.IGNORED) {
            ReminderScheduler.cancelReminder(context, alertId)
            return
        }

        val now = System.currentTimeMillis()
        val settings = prefs.current()
        val isCritical = alert.priority == AlertPriority.CRITICAL

        // Sleep directly until quiet hours end instead of waking the CPU every few minutes all night
        if (ReminderNotifier.isInQuietHours(settings, alert.priority)) {
            val wakeAt = ReminderNotifier.nextQuietHoursEndMillis(settings, now)
            dao.updateAlert(alert.copy(status = AlertStatus.PENDING, snoozedUntil = null, nextReminderAt = wakeAt))
            ReminderScheduler.scheduleReminder(
                context = context,
                alertId = alertId,
                triggerAtMillis = wakeAt,
                useBatteryFriendlyWindow = settings.batterySaverEnabled && !isCritical,
            )
            return
        }

        val nextCount = alert.remindCount + 1
        val nextAt = computeNextTriggerMillis(
            nowMillis = now,
            baseIntervalMinutes = alert.repeatIntervalMinutes,
            remindCount = nextCount,
            priority = alert.priority,
            settings = settings,
            respectQuietHours = true,
        )

        val updated = alert.copy(
            status = AlertStatus.PENDING,
            snoozedUntil = null,
            nextReminderAt = nextAt,
            remindCount = nextCount,
        )
        dao.updateAlert(updated)

        ReminderNotifier.postPersistentAlert(context, updated, settings, forceNotify = false)
        ReminderScheduler.scheduleReminder(
            context = context,
            alertId = alertId,
            triggerAtMillis = nextAt,
            useBatteryFriendlyWindow = settings.batterySaverEnabled && !isCritical,
        )
    }

    private fun computeNextTriggerMillis(
        nowMillis: Long,
        baseIntervalMinutes: Int,
        remindCount: Int,
        priority: AlertPriority,
        settings: PingHoldSettings,
        respectQuietHours: Boolean,
    ): Long {
        val isCritical = priority == AlertPriority.CRITICAL
        val adaptedMinutes = ReminderScheduler.computeAdaptiveIntervalMinutes(
            baseIntervalMinutes = baseIntervalMinutes,
            remindCount = remindCount,
            isCritical = isCritical,
            adaptiveBackoffEnabled = settings.adaptiveBackoffEnabled,
        )
        val rawTrigger = nowMillis + adaptedMinutes * 60_000L
        val coalesced = ReminderScheduler.alignTriggerMillis(
            rawTriggerAtMillis = rawTrigger,
            intervalMinutes = adaptedMinutes,
            batterySaverEnabled = settings.batterySaverEnabled,
            isCritical = isCritical,
        )
        return if (respectQuietHours && ReminderNotifier.isInQuietHours(settings, priority)) {
            maxOf(coalesced, ReminderNotifier.nextQuietHoursEndMillis(settings, nowMillis))
        } else {
            coalesced
        }
    }

    suspend fun acknowledgeAlert(alertId: Long) {
        ReminderScheduler.cancelReminder(context, alertId)
        ReminderNotifier.cancelAlertNotification(context, alertId)
        dao.updateStatus(
            id = alertId,
            status = AlertStatus.ACKNOWLEDGED,
            acknowledgedAt = System.currentTimeMillis(),
        )
    }

    suspend fun ignoreAlert(alertId: Long) {
        ReminderScheduler.cancelReminder(context, alertId)
        ReminderNotifier.cancelAlertNotification(context, alertId)
        val existing = dao.getAlertById(alertId) ?: return
        dao.updateAlert(
            existing.copy(
                isTracked = false,
                status = AlertStatus.IGNORED,
                nextReminderAt = null,
                snoozedUntil = null,
            ),
        )
    }

    suspend fun restoreAndTrackAlert(alertId: Long) {
        val existing = dao.getAlertById(alertId) ?: return
        val settings = prefs.current()
        val now = System.currentTimeMillis()
        val nextAt = computeNextTriggerMillis(
            nowMillis = now,
            baseIntervalMinutes = existing.repeatIntervalMinutes,
            remindCount = 0,
            priority = existing.priority,
            settings = settings,
            respectQuietHours = false,
        )
        dao.updateAlert(
            existing.copy(
                isTracked = true,
                status = AlertStatus.PENDING,
                acknowledgedAt = null,
                snoozedUntil = null,
                nextReminderAt = nextAt,
            ),
        )
        ReminderScheduler.scheduleReminder(
            context = context,
            alertId = alertId,
            triggerAtMillis = nextAt,
            useBatteryFriendlyWindow = settings.batterySaverEnabled && existing.priority != AlertPriority.CRITICAL,
        )
    }

    suspend fun snoozeAlert(alertId: Long, minutes: Int) {
        val existing = dao.getAlertById(alertId) ?: return
        val settings = prefs.current()
        ReminderNotifier.cancelAlertNotification(context, alertId)
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        dao.updateAlert(
            existing.copy(
                isTracked = true,
                status = AlertStatus.SNOOZED,
                snoozedUntil = triggerAt,
                nextReminderAt = triggerAt,
            ),
        )
        ReminderScheduler.scheduleReminder(
            context = context,
            alertId = alertId,
            triggerAtMillis = triggerAt,
            useBatteryFriendlyWindow = settings.batterySaverEnabled && existing.priority != AlertPriority.CRITICAL,
        )
    }

    suspend fun repingNow(alertId: Long) {
        val existing = dao.getAlertById(alertId) ?: return
        val settings = prefs.current()
        val now = System.currentTimeMillis()
        val nextAt = computeNextTriggerMillis(
            nowMillis = now,
            baseIntervalMinutes = existing.repeatIntervalMinutes,
            remindCount = 0,
            priority = existing.priority,
            settings = settings,
            respectQuietHours = false,
        )
        val updated = existing.copy(
            isTracked = true,
            status = AlertStatus.PENDING,
            snoozedUntil = null,
            nextReminderAt = nextAt,
            remindCount = existing.remindCount + 1,
        )
        dao.updateAlert(updated)
        ReminderNotifier.postPersistentAlert(context, updated, settings, forceNotify = true)
        ReminderScheduler.scheduleReminder(
            context = context,
            alertId = alertId,
            triggerAtMillis = nextAt,
            useBatteryFriendlyWindow = settings.batterySaverEnabled && existing.priority != AlertPriority.CRITICAL,
        )
    }

    suspend fun togglePin(alert: CapturedAlertEntity) {
        dao.updateAlert(alert.copy(isPinned = !alert.isPinned))
    }

    suspend fun updateAlertDetails(
        alert: CapturedAlertEntity,
        category: AlertCategory,
        priority: AlertPriority,
        repeatMinutes: Int,
        extractedDateText: String?,
        userNote: String?,
    ) {
        val settings = prefs.current()
        val interval = repeatMinutes.coerceIn(1, 180)
        val nextAt = if (alert.isTracked && alert.status == AlertStatus.PENDING) {
            computeNextTriggerMillis(
                nowMillis = System.currentTimeMillis(),
                baseIntervalMinutes = interval,
                remindCount = 0,
                priority = priority,
                settings = settings,
                respectQuietHours = true,
            )
        } else {
            alert.nextReminderAt
        }
        dao.updateAlert(
            alert.copy(
                category = category,
                priority = priority,
                repeatIntervalMinutes = interval,
                extractedDateText = extractedDateText?.trim()?.ifEmpty { null },
                userNote = userNote?.trim()?.ifEmpty { null },
                nextReminderAt = nextAt,
            ),
        )
        if (alert.isTracked && alert.status == AlertStatus.PENDING && nextAt != null) {
            ReminderScheduler.scheduleReminder(
                context = context,
                alertId = alert.id,
                triggerAtMillis = nextAt,
                useBatteryFriendlyWindow = settings.batterySaverEnabled && priority != AlertPriority.CRITICAL,
            )
        }
    }

    suspend fun deleteAlert(alertId: Long) {
        ReminderScheduler.cancelReminder(context, alertId)
        ReminderNotifier.cancelAlertNotification(context, alertId)
        dao.deleteAlertById(alertId)
    }

    suspend fun clearHistory() {
        dao.clearResolvedHistory()
    }

    suspend fun rescheduleAllPendingReminders() {
        val active = dao.getActiveTrackedAlerts()
        val settings = prefs.current()
        val now = System.currentTimeMillis()
        for (alert in active) {
            val isCritical = alert.priority == AlertPriority.CRITICAL
            val triggerAt = alert.nextReminderAt?.takeIf { it > now }
                ?: computeNextTriggerMillis(
                    nowMillis = now,
                    baseIntervalMinutes = alert.repeatIntervalMinutes,
                    remindCount = alert.remindCount,
                    priority = alert.priority,
                    settings = settings,
                    respectQuietHours = true,
                )
            ReminderScheduler.scheduleReminder(
                context = context,
                alertId = alert.id,
                triggerAtMillis = triggerAt,
                useBatteryFriendlyWindow = settings.batterySaverEnabled && !isCritical,
            )
        }
    }

    // Keyword Rules
    suspend fun addKeywordRule(
        keyword: String,
        category: AlertCategory,
        priority: AlertPriority,
    ): Boolean {
        val clean = keyword.trim().lowercase()
        if (clean.isEmpty()) return false
        val id = dao.insertRule(
            KeywordRuleEntity(
                keyword = clean,
                targetCategory = category,
                priority = priority,
                enabled = true,
                isDefault = false,
            ),
        )
        if (id > 0L) invalidateRuleCache()
        return id > 0L
    }

    suspend fun toggleRule(rule: KeywordRuleEntity) {
        dao.updateRule(rule.copy(enabled = !rule.enabled))
        invalidateRuleCache()
    }

    suspend fun deleteRule(rule: KeywordRuleEntity) {
        dao.deleteRule(rule)
        invalidateRuleCache()
    }

    // Watched Apps
    suspend fun setAppMode(packageName: String, appName: String, mode: AppWatchMode) {
        val entry = WatchedAppEntity(packageName = packageName, appName = appName, mode = mode)
        dao.upsertWatchedApp(entry)
        cacheMutex.withLock {
            cachedApps?.put(packageName, entry)
            ignoredPackages = if (mode == AppWatchMode.IGNORE) {
                ignoredPackages + packageName
            } else {
                ignoredPackages - packageName
            }
        }
        if (mode == AppWatchMode.IGNORE) {
            // Cancel alarms & tray notifications before removing rows so no ghost alarms wake the CPU
            val ids = dao.getActiveAlertIdsFromPackage(packageName)
            for (id in ids) {
                ReminderScheduler.cancelReminder(context, id)
                ReminderNotifier.cancelAlertNotification(context, id)
            }
            dao.deleteActiveAlertsFromPackage(packageName)
        }
    }

    // Muted Noise Patterns & Easy Trainer
    suspend fun addMutedPattern(
        pattern: String,
        groupLabel: String = DefaultMutedSeeds.GROUP_CUSTOM,
    ): Boolean {
        val clean = pattern.trim().lowercase()
        if (clean.isEmpty()) return false
        val id = dao.insertMutedPattern(
            MutedPatternEntity(
                pattern = clean,
                groupLabel = groupLabel,
                enabled = true,
                isDefault = false,
                hitCount = 0,
            ),
        )
        if (id > 0L) invalidateMuteCache()
        return id > 0L
    }

    suspend fun toggleMutedPattern(entity: MutedPatternEntity) {
        dao.updateMutedPattern(entity.copy(enabled = !entity.enabled))
        invalidateMuteCache()
    }

    suspend fun deleteMutedPattern(entity: MutedPatternEntity) {
        dao.deleteMutedPattern(entity)
        invalidateMuteCache()
    }

    suspend fun setMutedGroupEnabled(groupLabel: String, enabled: Boolean) {
        dao.setGroupMutedEnabled(groupLabel, enabled)
        invalidateMuteCache()
    }

    suspend fun trainMarkJunk(
        alert: CapturedAlertEntity,
        phraseToMute: String?,
        muteEntireApp: Boolean,
    ) {
        ignoreAlert(alert.id)
        if (!phraseToMute.isNullOrBlank()) {
            addMutedPattern(phraseToMute, DefaultMutedSeeds.GROUP_CUSTOM)
        }
        if (muteEntireApp && alert.sourcePackage != context.packageName) {
            setAppMode(alert.sourcePackage, alert.sourceAppName, AppWatchMode.IGNORE)
        }
    }

    suspend fun trainKeepImportant(
        alert: CapturedAlertEntity,
        category: AlertCategory,
        phraseToKeep: String?,
    ) {
        if (!phraseToKeep.isNullOrBlank()) {
            addKeywordRule(phraseToKeep, category, AlertPriority.HIGH)
        }
        val settings = prefs.current()
        val now = System.currentTimeMillis()
        val nextAt = computeNextTriggerMillis(
            nowMillis = now,
            baseIntervalMinutes = alert.repeatIntervalMinutes,
            remindCount = 0,
            priority = if (alert.priority == AlertPriority.LOW) AlertPriority.HIGH else alert.priority,
            settings = settings,
            respectQuietHours = false,
        )
        val priority = if (alert.priority == AlertPriority.LOW) AlertPriority.HIGH else alert.priority
        dao.updateAlert(
            alert.copy(
                category = category,
                priority = priority,
                isTracked = true,
                status = AlertStatus.PENDING,
                nextReminderAt = nextAt,
                acknowledgedAt = null,
            ),
        )
        ReminderScheduler.scheduleReminder(
            context = context,
            alertId = alert.id,
            triggerAtMillis = nextAt,
            useBatteryFriendlyWindow = settings.batterySaverEnabled && priority != AlertPriority.CRITICAL,
        )
    }

    suspend fun restoreFromCloudSnapshot(
        alerts: List<com.example.cloud.SyncedAlert>,
        rules: List<com.example.cloud.SyncedRule>,
        mutedPatterns: List<com.example.cloud.SyncedMutedPattern>,
        settings: com.example.cloud.SyncedSettings?,
    ): Int {
        var restoredAlerts = 0
        for (item in alerts) {
            val entity = item.toLocalEntity()
            val dup = dao.findRecentDuplicate(
                sourcePackage = entity.sourcePackage,
                title = entity.title,
                body = entity.body,
                sinceMillis = entity.receivedAt - 60_000L,
            )
            if (dup == null) {
                dao.insertAlert(entity)
                restoredAlerts++
            }
        }
        var rulesChanged = false
        for (rule in rules) {
            val clean = rule.keyword.trim().lowercase()
            if (clean.isEmpty()) continue
            val cat = runCatching { AlertCategory.valueOf(rule.targetCategory) }.getOrDefault(AlertCategory.GENERAL)
            val prio = runCatching { AlertPriority.valueOf(rule.priority) }.getOrDefault(AlertPriority.NORMAL)
            val inserted = dao.insertRule(
                KeywordRuleEntity(
                    keyword = clean,
                    targetCategory = cat,
                    priority = prio,
                    enabled = rule.enabled,
                    isDefault = false,
                ),
            )
            if (inserted > 0L) rulesChanged = true
        }
        if (rulesChanged) invalidateRuleCache()

        var mutesChanged = false
        for (mute in mutedPatterns) {
            val clean = mute.pattern.trim().lowercase()
            if (clean.isEmpty()) continue
            val inserted = dao.insertMutedPattern(
                MutedPatternEntity(
                    pattern = clean,
                    groupLabel = mute.groupLabel.ifBlank { DefaultMutedSeeds.GROUP_CUSTOM },
                    enabled = mute.enabled,
                    isDefault = false,
                    hitCount = 0,
                ),
            )
            if (inserted > 0L) mutesChanged = true
        }
        if (mutesChanged) invalidateMuteCache()

        if (settings != null) {
            prefs.setDefaultRepeatMinutes(settings.defaultRepeatMinutes)
            prefs.setQuietHoursEnabled(settings.quietHoursEnabled)
            prefs.setBatterySaverEnabled(settings.batterySaverEnabled)
            prefs.setAdaptiveBackoffEnabled(settings.adaptiveBackoffEnabled)
            prefs.setGeminiEnabled(settings.geminiEnabled)
            prefs.setGeminiSkipSensitive(settings.geminiSkipSensitive)
        }
        return restoredAlerts
    }
}
