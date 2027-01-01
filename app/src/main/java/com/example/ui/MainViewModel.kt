package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.PingHoldApplication
import com.example.cloud.CloudSyncRepository
import com.example.data.AlertRepository
import com.example.data.db.CapturedAlertEntity
import com.example.data.db.KeywordRuleEntity
import com.example.data.db.MutedPatternEntity
import com.example.data.db.WatchedAppEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.model.AlertStatus
import com.example.data.model.AppWatchMode
import com.example.data.model.DefaultMutedSeeds
import com.example.data.prefs.PingHoldSettings
import com.example.data.prefs.UserPreferencesRepository
import com.example.domain.ParsedAlertResult
import com.example.domain.SmartNotificationParser
import com.example.ai.GeminiClassifyResult
import com.example.ai.GeminiNotificationClassifier
import com.example.ai.GeminiRoutingPolicy
import com.example.ai.GeminiVerdict
import com.example.notifications.PermissionUtils
import com.example.updater.AppUpdater
import com.example.updater.UpdateCheckResult
import com.example.updater.UpdateReleaseInfo
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppDestination {
    INBOX,
    ORGANIZED,
    RULES,
    SETTINGS,
}

enum class AgendaGrouping {
    TIMELINE,
    TOPIC,
}

data class PermissionSnapshot(
    val listenerEnabled: Boolean = false,
    val postNotificationsGranted: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val canInstallUnknownApps: Boolean = false,
) {
    val allReady: Boolean get() = listenerEnabled && postNotificationsGranted
}

data class UpdateUiState(
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val availableRelease: UpdateReleaseInfo? = null,
    val downloadedApkPath: String? = null,
    val downloadedSha256: String? = null,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val isUpToDate: Boolean = false,
)

data class CloudSyncUiState(
    val syncedAlertsCount: Int = 0,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
)

sealed interface GeminiTestUiState {
    data object Idle : GeminiTestUiState
    data object Loading : GeminiTestUiState
    data class Success(val verdict: GeminiVerdict, val fromCache: Boolean) : GeminiTestUiState
    data class Error(val message: String) : GeminiTestUiState
}

data class MainUiState(
    val alerts: List<CapturedAlertEntity> = emptyList(),
    val rules: List<KeywordRuleEntity> = emptyList(),
    val watchedApps: List<WatchedAppEntity> = emptyList(),
    val mutedPatterns: List<MutedPatternEntity> = emptyList(),
    val installedApps: List<WatchedAppEntity> = emptyList(),
    val settings: PingHoldSettings = PingHoldSettings(),
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val updateState: UpdateUiState = UpdateUiState(),
    val cloudState: CloudSyncUiState = CloudSyncUiState(),
    val geminiTestState: GeminiTestUiState = GeminiTestUiState.Idle,
    val selectedCategoryFilter: AlertCategory? = null,
    val searchQuery: String = "",
    val agendaGrouping: AgendaGrouping = AgendaGrouping.TIMELINE,
    val activeDetailAlertId: Long? = null,
    val activeTrainAlertId: Long? = null,
    val isLoading: Boolean = true,
) {
    val effectiveUpdateRepo: String
        get() = AppUpdater.normalizeRepo(settings.updateRepo) ?: AppUpdater.defaultRepo()

    val hasUpdateAvailable: Boolean
        get() = updateState.availableRelease != null

    val totalBlockedHits: Int
        get() = mutedPatterns.sumOf { it.hitCount }

    val activeTrainAlert: CapturedAlertEntity?
        get() = activeTrainAlertId?.let { id -> alerts.firstOrNull { it.id == id } }
    val pendingAlerts: List<CapturedAlertEntity>
        get() = alerts.filter { it.status == AlertStatus.PENDING || it.status == AlertStatus.SNOOZED }

    val resolvedAlerts: List<CapturedAlertEntity>
        get() = alerts.filter { it.status == AlertStatus.ACKNOWLEDGED || it.status == AlertStatus.IGNORED }

    val urgentPendingCount: Int
        get() = pendingAlerts.count {
            it.priority == AlertPriority.CRITICAL || it.category == AlertCategory.EXAM || it.category == AlertCategory.CLASS_UPDATE
        }

    val offersPendingCount: Int
        get() = pendingAlerts.count { it.category == AlertCategory.OFFER }

    val filteredInboxAlerts: List<CapturedAlertEntity>
        get() = pendingAlerts
            .filter { selectedCategoryFilter == null || it.category == selectedCategoryFilter }
            .filter { alert ->
                if (searchQuery.isBlank()) true
                else {
                    val q = searchQuery.trim().lowercase()
                    alert.title.lowercase().contains(q) ||
                        alert.body.lowercase().contains(q) ||
                        alert.sourceAppName.lowercase().contains(q) ||
                        alert.matchedKeywords.lowercase().contains(q)
                }
            }
            .sortedWith(
                compareByDescending<CapturedAlertEntity> { it.isPinned }
                    .thenByDescending { if (it.status == AlertStatus.PENDING) 1 else 0 }
                    .thenByDescending { it.priority.weight }
                    .thenByDescending { it.receivedAt },
            )

    val activeDetailAlert: CapturedAlertEntity?
        get() = activeDetailAlertId?.let { id -> alerts.firstOrNull { it.id == id } }
}

private data class LocalUiFilterState(
    val selectedCategory: AlertCategory? = null,
    val searchQuery: String = "",
    val agendaGrouping: AgendaGrouping = AgendaGrouping.TIMELINE,
    val activeDetailAlertId: Long? = null,
    val activeTrainAlertId: Long? = null,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val installedApps: List<WatchedAppEntity> = emptyList(),
    val updateState: UpdateUiState = UpdateUiState(),
    val cloudState: CloudSyncUiState = CloudSyncUiState(),
    val geminiTestState: GeminiTestUiState = GeminiTestUiState.Idle,
)

private data class DataSnapshot(
    val alerts: List<CapturedAlertEntity>,
    val rules: List<KeywordRuleEntity>,
    val watchedApps: List<WatchedAppEntity>,
    val mutedPatterns: List<MutedPatternEntity>,
)

class MainViewModel(
    application: Application,
    private val repository: AlertRepository,
    private val preferences: UserPreferencesRepository,
    private val cloudSyncRepository: CloudSyncRepository,
) : AndroidViewModel(application) {

    private val _filters = MutableStateFlow(LocalUiFilterState())
    private val _currentTab = MutableStateFlow(AppDestination.INBOX)
    val currentTab: StateFlow<AppDestination> = _currentTab.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val dataSnapshot = combine(
        repository.allAlerts,
        repository.allRules,
        repository.watchedApps,
        repository.mutedPatterns,
    ) { alerts, rules, watchedApps, mutedPatterns ->
        DataSnapshot(alerts, rules, watchedApps, mutedPatterns)
    }

    val uiState: StateFlow<MainUiState> = combine(
        dataSnapshot,
        preferences.settings,
        _filters,
    ) { data, settings, filter ->
        MainUiState(
            alerts = data.alerts,
            rules = data.rules,
            watchedApps = data.watchedApps,
            mutedPatterns = data.mutedPatterns,
            installedApps = filter.installedApps,
            settings = settings,
            permissions = filter.permissions,
            updateState = filter.updateState,
            cloudState = filter.cloudState,
            geminiTestState = filter.geminiTestState,
            selectedCategoryFilter = filter.selectedCategory,
            searchQuery = filter.searchQuery,
            agendaGrouping = filter.agendaGrouping,
            activeDetailAlertId = filter.activeDetailAlertId,
            activeTrainAlertId = filter.activeTrainAlertId,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    @Volatile
    private var installedAppsLoaded = false

    init {
        refreshPermissions()
        maybeAutoCheckUpdates()
        observeCloudAlertsCount()
    }

    private fun observeCloudAlertsCount() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        viewModelScope.launch {
            cloudSyncRepository.observeSyncedAlerts(uid)
                .catch { err ->
                    if (err is CancellationException) throw err
                    _filters.value = _filters.value.copy(
                        cloudState = _filters.value.cloudState.copy(
                            statusMessage = err.message ?: "Unable to connect to cloud backup.",
                            isError = true,
                        ),
                    )
                }
                .collect { synced ->
                    _filters.value = _filters.value.copy(
                        cloudState = _filters.value.cloudState.copy(
                            syncedAlertsCount = synced.size,
                        ),
                    )
                }
        }
    }

    fun syncNowToCloud() {
        if (_filters.value.cloudState.isSyncing) return
        viewModelScope.launch(Dispatchers.IO) {
            _filters.value = _filters.value.copy(
                cloudState = _filters.value.cloudState.copy(
                    isSyncing = true,
                    statusMessage = "Backing up to cloud...",
                    isError = false,
                ),
            )
            val snap = uiState.value
            val result = cloudSyncRepository.syncAllFromLocal(
                alerts = snap.alerts,
                rules = snap.rules,
                mutedPatterns = snap.mutedPatterns,
                settings = snap.settings,
            )
            result.fold(
                onSuccess = { summary ->
                    val msg = "Backed up ${summary.alertsSynced} alert(s), ${summary.rulesSynced} rule(s) & ${summary.mutesSynced} mute(s)."
                    _filters.value = _filters.value.copy(
                        cloudState = _filters.value.cloudState.copy(
                            isSyncing = false,
                            statusMessage = msg,
                            isError = false,
                        ),
                    )
                    _snackbarEvents.tryEmit(msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Backup failed. Check your connection and try again."
                    _filters.value = _filters.value.copy(
                        cloudState = _filters.value.cloudState.copy(
                            isSyncing = false,
                            statusMessage = msg,
                            isError = true,
                        ),
                    )
                    _snackbarEvents.tryEmit(msg)
                },
            )
        }
    }

    fun restoreFromCloud() {
        if (_filters.value.cloudState.isSyncing) return
        viewModelScope.launch(Dispatchers.IO) {
            _filters.value = _filters.value.copy(
                cloudState = _filters.value.cloudState.copy(
                    isSyncing = true,
                    statusMessage = "Restoring from cloud...",
                    isError = false,
                ),
            )
            val result = cloudSyncRepository.pullRestoreSnapshot()
            result.fold(
                onSuccess = { snapshot ->
                    val addedAlerts = repository.restoreFromCloudSnapshot(
                        alerts = snapshot.alerts,
                        rules = snapshot.rules,
                        mutedPatterns = snapshot.mutedPatterns,
                        settings = snapshot.settings,
                    )
                    val msg = "Restored $addedAlerts new alert(s), ${snapshot.rules.size} rule(s) & ${snapshot.mutedPatterns.size} mute(s)."
                    _filters.value = _filters.value.copy(
                        cloudState = _filters.value.cloudState.copy(
                            isSyncing = false,
                            syncedAlertsCount = snapshot.alerts.size,
                            statusMessage = msg,
                            isError = false,
                        ),
                    )
                    _snackbarEvents.tryEmit(msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Restore failed. Check your connection and try again."
                    _filters.value = _filters.value.copy(
                        cloudState = _filters.value.cloudState.copy(
                            isSyncing = false,
                            statusMessage = msg,
                            isError = true,
                        ),
                    )
                    _snackbarEvents.tryEmit(msg)
                },
            )
        }
    }

    fun selectTab(tab: AppDestination) {
        _currentTab.value = tab
        if (tab == AppDestination.RULES) {
            ensureInstalledAppsLoaded()
        }
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        val snapshot = PermissionSnapshot(
            listenerEnabled = PermissionUtils.isNotificationListenerEnabled(ctx),
            postNotificationsGranted = PermissionUtils.isPostNotificationsGranted(ctx),
            ignoringBatteryOptimizations = PermissionUtils.isIgnoringBatteryOptimizations(ctx),
            canInstallUnknownApps = AppUpdater.canRequestPackageInstalls(ctx),
        )
        _filters.value = _filters.value.copy(permissions = snapshot)
    }

    private fun ensureInstalledAppsLoaded() {
        if (installedAppsLoaded) return
        installedAppsLoaded = true
        viewModelScope.launch(Dispatchers.IO) {
            val apps = PermissionUtils.queryLauncherApps(getApplication())
            _filters.value = _filters.value.copy(installedApps = apps)
        }
    }

    private fun maybeAutoCheckUpdates() {
        viewModelScope.launch(Dispatchers.IO) {
            val current = preferences.current()
            if (!current.autoCheckUpdates) return@launch
            val now = System.currentTimeMillis()
            val oneDayMs = 24L * 60L * 60L * 1000L
            if (now - current.lastUpdateCheckMillis < oneDayMs) return@launch
            val repo = AppUpdater.normalizeRepo(current.updateRepo) ?: AppUpdater.defaultRepo()
            if (repo.isBlank()) return@launch
            checkForUpdatesInternal(repo = repo, includePrereleases = current.includePrereleaseUpdates, silentIfCurrent = true)
        }
    }

    fun setCategoryFilter(category: AlertCategory?) {
        _filters.value = _filters.value.copy(selectedCategory = category)
    }

    fun setSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun setAgendaGrouping(grouping: AgendaGrouping) {
        _filters.value = _filters.value.copy(agendaGrouping = grouping)
    }

    fun openAlertDetail(alertId: Long?) {
        _filters.value = _filters.value.copy(activeDetailAlertId = alertId)
    }

    fun handleIncomingAlertIntent(alertId: Long) {
        if (alertId > 0L) {
            _currentTab.value = AppDestination.INBOX
            _filters.value = _filters.value.copy(activeDetailAlertId = alertId)
        }
    }

    fun acknowledgeAlert(alertId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.acknowledgeAlert(alertId)
            _snackbarEvents.tryEmit("Marked Got It — reminders stopped")
        }
    }

    fun snoozeAlert(alertId: Long, minutes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.snoozeAlert(alertId, minutes)
            val label = if (minutes >= 60) "${minutes / 60}h" else "${minutes}m"
            _snackbarEvents.tryEmit("Snoozed for $label")
        }
    }

    fun repingNow(alertId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.repingNow(alertId)
            _snackbarEvents.tryEmit("Reminder notification sent")
        }
    }

    fun ignoreAlert(alertId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ignoreAlert(alertId)
            _snackbarEvents.tryEmit("Moved to ignored history")
        }
    }

    fun restoreAlert(alertId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.restoreAndTrackAlert(alertId)
            _snackbarEvents.tryEmit("Alert restored to active reminders")
        }
    }

    fun togglePin(alert: CapturedAlertEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.togglePin(alert)
        }
    }

    fun updateAlertDetails(
        alert: CapturedAlertEntity,
        category: AlertCategory,
        priority: AlertPriority,
        repeatMinutes: Int,
        extractedDateText: String?,
        userNote: String?,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAlertDetails(
                alert = alert,
                category = category,
                priority = priority,
                repeatMinutes = repeatMinutes,
                extractedDateText = extractedDateText,
                userNote = userNote,
            )
            _snackbarEvents.tryEmit("Reminder updated")
        }
    }

    fun deleteAlert(alertId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAlert(alertId)
            if (_filters.value.activeDetailAlertId == alertId) {
                _filters.value = _filters.value.copy(activeDetailAlertId = null)
            }
            _snackbarEvents.tryEmit("Alert deleted")
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHistory()
            _snackbarEvents.tryEmit("Resolved history cleared")
        }
    }

    fun createManualAlert(
        title: String,
        body: String,
        sourceName: String = "Manual Reminder",
        explicitCategory: AlertCategory? = null,
        explicitPriority: AlertPriority? = null,
        repeatMinutes: Int? = null,
        fireImmediately: Boolean = true,
    ) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val safeTitle = title.trim().ifEmpty { body.trim().take(48) }
            repository.createManualAlert(
                title = safeTitle,
                body = body.trim(),
                sourceName = sourceName.trim().ifEmpty { "Manual Reminder" },
                explicitCategory = explicitCategory,
                explicitPriority = explicitPriority,
                repeatMinutes = repeatMinutes,
                fireImmediately = fireImmediately,
            )
            _snackbarEvents.tryEmit("Persistent reminder activated")
        }
    }

    fun sendTestPersistentAlert() {
        viewModelScope.launch(Dispatchers.IO) {
            val settings = preferences.current()
            repository.createManualAlert(
                title = "Exam Update: Test Ping",
                body = "CS301 midterm rescheduled to Tomorrow 10:30 AM. Tap Got It on the notification to stop repeats.",
                sourceName = "CatchUp Self-Test",
                explicitCategory = AlertCategory.EXAM,
                explicitPriority = AlertPriority.CRITICAL,
                repeatMinutes = settings.defaultRepeatMinutes,
                fireImmediately = true,
            )
            _snackbarEvents.tryEmit("Test reminder sent — check your notification tray")
        }
    }

    fun scanCurrentTray() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = com.example.notifications.PingHoldListenerService.scanCurrentTray()
            val message = when (count) {
                null -> "Enable Notification Access first to scan active notifications"
                0 -> "No new notifications found in your current tray"
                else -> "Scanned $count active notification(s) from your tray"
            }
            _snackbarEvents.tryEmit(message)
        }
    }

    fun previewParse(text: String): ParsedAlertResult {
        val currentRules = uiState.value.rules.ifEmpty { null }
        val currentMutes = uiState.value.mutedPatterns.ifEmpty { null }
        return SmartNotificationParser.parse(
            title = "",
            body = text,
            activeRules = currentRules,
            mutedPatterns = currentMutes,
        )
    }

    fun openTrainerForAlert(alertId: Long?) {
        _filters.value = _filters.value.copy(activeTrainAlertId = alertId)
    }

    fun trainMarkJunk(
        alert: CapturedAlertEntity,
        phraseToMute: String?,
        muteEntireApp: Boolean,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.trainMarkJunk(alert, phraseToMute, muteEntireApp)
            val msg = when {
                muteEntireApp && !phraseToMute.isNullOrBlank() -> "Muted ${alert.sourceAppName} & \"$phraseToMute\""
                muteEntireApp -> "Muted all alerts from ${alert.sourceAppName}"
                !phraseToMute.isNullOrBlank() -> "Blocked similar messages (\"$phraseToMute\")"
                else -> "Marked as junk"
            }
            _snackbarEvents.tryEmit(msg)
        }
    }

    fun trainKeepImportant(
        alert: CapturedAlertEntity,
        category: AlertCategory,
        phraseToKeep: String?,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.trainKeepImportant(alert, category, phraseToKeep)
            val msg = if (!phraseToKeep.isNullOrBlank()) {
                "Keeping \"${phraseToKeep}\" as ${category.shortLabel}"
            } else {
                "Kept as ${category.shortLabel}"
            }
            _snackbarEvents.tryEmit(msg)
        }
    }

    // Muted noise patterns
    fun addMutedPattern(pattern: String, groupLabel: String = DefaultMutedSeeds.GROUP_CUSTOM) {
        if (pattern.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val added = repository.addMutedPattern(pattern, groupLabel)
            _snackbarEvents.tryEmit(if (added) "Muting \"$pattern\"" else "Already muted")
        }
    }

    fun toggleMutedPattern(entity: MutedPatternEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleMutedPattern(entity)
        }
    }

    fun deleteMutedPattern(entity: MutedPatternEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteMutedPattern(entity)
            _snackbarEvents.tryEmit("Removed mute \"${entity.pattern}\"")
        }
    }

    fun setMutedGroupEnabled(groupLabel: String, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setMutedGroupEnabled(groupLabel, enabled)
            _snackbarEvents.tryEmit(if (enabled) "$groupLabel filter ON" else "$groupLabel filter OFF")
        }
    }

    // Keyword rules
    fun addKeywordRule(keyword: String, category: AlertCategory, priority: AlertPriority) {
        if (keyword.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val added = repository.addKeywordRule(keyword, category, priority)
            _snackbarEvents.tryEmit(if (added) "Added keyword \"$keyword\"" else "Keyword already exists")
        }
    }

    fun toggleRule(rule: KeywordRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleRule(rule)
        }
    }

    fun deleteRule(rule: KeywordRuleEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteRule(rule)
            _snackbarEvents.tryEmit("Removed \"${rule.keyword}\"")
        }
    }

    // Watched apps
    fun setAppMode(packageName: String, appName: String, mode: AppWatchMode) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setAppMode(packageName, appName, mode)
            if (mode == AppWatchMode.IGNORE) {
                _snackbarEvents.tryEmit("Muted $appName")
            }
        }
    }

    // Preferences
    fun setDefaultRepeatMinutes(minutes: Int) {
        viewModelScope.launch { preferences.setDefaultRepeatMinutes(minutes) }
    }

    fun setPinPersistentNotification(enabled: Boolean) {
        viewModelScope.launch { preferences.setPinPersistentNotification(enabled) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setSoundEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setVibrationEnabled(enabled) }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setQuietHoursEnabled(enabled) }
    }

    fun setQuietHoursRange(startHour: Int, endHour: Int) {
        viewModelScope.launch { preferences.setQuietHoursRange(startHour, endHour) }
    }

    fun setOverrideQuietForCritical(enabled: Boolean) {
        viewModelScope.launch { preferences.setOverrideQuietForCritical(enabled) }
    }

    fun toggleAutoTrackCategory(category: AlertCategory, enabled: Boolean) {
        viewModelScope.launch { preferences.toggleAutoTrackCategory(category, enabled) }
    }

    fun setCaptureUnmatchedMessages(enabled: Boolean) {
        viewModelScope.launch { preferences.setCaptureUnmatchedMessages(enabled) }
    }

    fun setBatterySaverEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setBatterySaverEnabled(enabled)
            repository.rescheduleAllPendingReminders()
        }
    }

    fun setAdaptiveBackoffEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAdaptiveBackoffEnabled(enabled) }
    }

    // Hybrid Gemini classifier controls
    fun setGeminiEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setGeminiEnabled(enabled) }
    }

    fun setGeminiSkipSensitive(enabled: Boolean) {
        viewModelScope.launch { preferences.setGeminiSkipSensitive(enabled) }
    }

    fun testGeminiClassifier(sampleText: String) {
        val text = sampleText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            _filters.value = _filters.value.copy(geminiTestState = GeminiTestUiState.Loading)
            when (val result = GeminiNotificationClassifier.classify(
                sourceAppName = "CatchUp Tester",
                title = "Sample Notification",
                body = text,
                useCache = false,
            )) {
                is GeminiClassifyResult.Success -> {
                    val v = result.verdict
                    preferences.recordGeminiCall(
                        dayKey = GeminiRoutingPolicy.todayKey(),
                        status = "Test OK (${v.modelUsed}): ${if (v.keep) "KEEP ${v.category.shortLabel}" else "IGNORE"}",
                    )
                    _filters.value = _filters.value.copy(
                        geminiTestState = GeminiTestUiState.Success(v, result.fromCache),
                    )
                }
                is GeminiClassifyResult.Error -> {
                    preferences.recordGeminiCall(
                        dayKey = GeminiRoutingPolicy.todayKey(),
                        status = "Error: ${result.message}",
                    )
                    _filters.value = _filters.value.copy(
                        geminiTestState = GeminiTestUiState.Error(result.message),
                    )
                }
            }
        }
    }

    // In-app updater
    fun saveUpdateRepo(rawInput: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val normalized = AppUpdater.normalizeRepo(rawInput)
            if (rawInput.isNotBlank() && normalized == null) {
                _snackbarEvents.tryEmit("Use format owner/repo or a GitHub repo URL")
                return@launch
            }
            preferences.setUpdateRepo(normalized.orEmpty())
            _filters.value = _filters.value.copy(updateState = UpdateUiState())
            if (!normalized.isNullOrBlank()) {
                checkForUpdatesInternal(
                    repo = normalized,
                    includePrereleases = preferences.current().includePrereleaseUpdates,
                    silentIfCurrent = false,
                )
            }
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoCheckUpdates(enabled) }
    }

    fun setIncludePrereleaseUpdates(enabled: Boolean) {
        viewModelScope.launch { preferences.setIncludePrereleaseUpdates(enabled) }
    }

    fun checkForUpdates() {
        viewModelScope.launch(Dispatchers.IO) {
            val current = preferences.current()
            val repo = AppUpdater.normalizeRepo(current.updateRepo) ?: AppUpdater.defaultRepo()
            if (repo.isBlank()) {
                _filters.value = _filters.value.copy(
                    updateState = UpdateUiState(
                        statusMessage = "Set your GitHub repository (owner/repo) first.",
                        isError = true,
                    ),
                )
                return@launch
            }
            checkForUpdatesInternal(
                repo = repo,
                includePrereleases = current.includePrereleaseUpdates,
                silentIfCurrent = false,
            )
        }
    }

    private suspend fun checkForUpdatesInternal(
        repo: String,
        includePrereleases: Boolean,
        silentIfCurrent: Boolean,
    ) {
        _filters.value = _filters.value.copy(
            updateState = _filters.value.updateState.copy(
                isChecking = true,
                statusMessage = null,
                isError = false,
                isUpToDate = false,
            ),
        )
        preferences.setLastUpdateCheckMillis(System.currentTimeMillis())

        when (val result = AppUpdater.checkForUpdate(repoInput = repo, includePrereleases = includePrereleases)) {
            is UpdateCheckResult.UpdateAvailable -> {
                _filters.value = _filters.value.copy(
                    updateState = UpdateUiState(
                        availableRelease = result.release,
                        statusMessage = "Version ${result.release.versionName} is ready to download.",
                    ),
                )
                if (silentIfCurrent) {
                    _snackbarEvents.tryEmit("CatchUp ${result.release.versionName} available in Settings")
                }
            }
            is UpdateCheckResult.UpToDate -> {
                _filters.value = _filters.value.copy(
                    updateState = UpdateUiState(
                        statusMessage = if (silentIfCurrent) null else "You're on the latest version (v${result.currentVersion}).",
                        isUpToDate = !silentIfCurrent,
                    ),
                )
            }
            is UpdateCheckResult.Error -> {
                _filters.value = _filters.value.copy(
                    updateState = UpdateUiState(
                        statusMessage = if (silentIfCurrent) null else result.message,
                        isError = !silentIfCurrent,
                    ),
                )
            }
        }
    }

    fun downloadAvailableUpdate() {
        val release = _filters.value.updateState.availableRelease ?: return
        if (_filters.value.updateState.isDownloading) return

        viewModelScope.launch(Dispatchers.IO) {
            _filters.value = _filters.value.copy(
                updateState = _filters.value.updateState.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    downloadedApkPath = null,
                    downloadedSha256 = null,
                    statusMessage = "Downloading ${release.apkName}...",
                    isError = false,
                ),
            )
            val result = AppUpdater.downloadApk(
                context = getApplication(),
                release = release,
                onProgress = { progress ->
                    val current = _filters.value.updateState
                    _filters.value = _filters.value.copy(
                        updateState = current.copy(downloadProgress = progress),
                    )
                },
            )
            result.fold(
                onSuccess = { downloaded ->
                    _filters.value = _filters.value.copy(
                        updateState = _filters.value.updateState.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            downloadedApkPath = downloaded.apkFile.absolutePath,
                            downloadedSha256 = downloaded.sha256,
                            statusMessage = "Download verified. Tap Install Update to finish.",
                            isError = false,
                        ),
                    )
                    refreshPermissions()
                    if (AppUpdater.canRequestPackageInstalls(getApplication())) {
                        AppUpdater.launchApkInstaller(getApplication(), downloaded.apkFile)
                    }
                },
                onFailure = { error ->
                    _filters.value = _filters.value.copy(
                        updateState = _filters.value.updateState.copy(
                            isDownloading = false,
                            downloadProgress = 0f,
                            statusMessage = error.message ?: "Download failed.",
                            isError = true,
                        ),
                    )
                },
            )
        }
    }

    fun installDownloadedUpdate() {
        val path = _filters.value.updateState.downloadedApkPath ?: return
        val file = File(path)
        val launched = AppUpdater.launchApkInstaller(getApplication(), file)
        if (!launched) {
            _snackbarEvents.tryEmit("Could not open installer — please allow app installs in Settings")
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PingHoldApplication)
                MainViewModel(
                    application = app,
                    repository = app.container.alertRepository,
                    preferences = app.container.preferences,
                    cloudSyncRepository = app.container.cloudSyncRepository,
                )
            }
        }
    }
}
