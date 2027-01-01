package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.notifications.PermissionUtils
import com.example.notifications.ReminderNotifier
import com.example.updater.AppUpdater
import com.example.ui.AppDestination
import com.example.ui.MainViewModel
import com.example.ui.screens.AddAlertDialog
import com.example.ui.screens.AlertDetailSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.OrganizedScreen
import com.example.ui.screens.QuickTrainSheet
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.signOutGoogleAccount
import com.example.ui.theme.PingHoldTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var pendingAlertIntentId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI, ViewModel, or Firebase call.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleIntentAlertId(intent)

        setContent {
            PingHoldTheme {
                val auth = remember { Firebase.auth }
                var currentUser by remember { mutableStateOf(auth.currentUser) }
                val scope = rememberCoroutineScope()
                val context = LocalContext.current

                DisposableEffect(auth) {
                    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                        currentUser = firebaseAuth.currentUser
                    }
                    auth.addAuthStateListener(listener)
                    onDispose { auth.removeAuthStateListener(listener) }
                }

                val signedInUser = currentUser
                if (signedInUser == null) {
                    AuthScreen(
                        onSignedIn = { currentUser = auth.currentUser },
                    )
                } else {
                    val uid = signedInUser.uid
                    key(uid) {
                        val scopedViewModel: MainViewModel = viewModel(
                            key = uid,
                            factory = MainViewModel.Factory,
                        )
                        val incomingId = pendingAlertIntentId.value
                        LaunchedEffect(incomingId) {
                            if (incomingId != null && incomingId > 0L) {
                                scopedViewModel.handleIncomingAlertIntent(incomingId)
                                pendingAlertIntentId.value = null
                            }
                        }
                        PingHoldApp(
                            viewModel = scopedViewModel,
                            userEmail = signedInUser.email,
                            onSignOut = {
                                scope.launch {
                                    signOutGoogleAccount(context)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentAlertId(intent)
    }

    private fun handleIntentAlertId(intent: Intent?) {
        val alertId = intent?.getLongExtra(ReminderNotifier.EXTRA_ALERT_ID, -1L) ?: -1L
        if (alertId > 0L) {
            pendingAlertIntentId.value = alertId
        }
    }
}

@Composable
private fun PingHoldApp(
    viewModel: MainViewModel,
    userEmail: String?,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddDialog by remember { mutableStateOf(false) }

    // Refresh permission states whenever returning from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back from secondary tabs returns to Inbox
    BackHandler(enabled = currentTab != AppDestination.INBOX && uiState.activeDetailAlert == null) {
        viewModel.selectTab(AppDestination.INBOX)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ -> viewModel.refreshPermissions() },
    )

    val requestPostNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshPermissions()
        }
    }

    val openListenerSettings = {
        PermissionUtils.openNotificationListenerSettings(context)
    }

    val navItems = listOf(
        NavItem(
            destination = AppDestination.INBOX,
            label = stringResource(R.string.nav_inbox),
            selectedIcon = Icons.Rounded.Inbox,
            unselectedIcon = Icons.Outlined.Inbox,
            badgeCount = uiState.pendingAlerts.size,
        ),
        NavItem(
            destination = AppDestination.ORGANIZED,
            label = stringResource(R.string.nav_agenda),
            selectedIcon = Icons.Rounded.EventNote,
            unselectedIcon = Icons.Outlined.EventNote,
        ),
        NavItem(
            destination = AppDestination.RULES,
            label = stringResource(R.string.nav_rules),
            selectedIcon = Icons.Rounded.Rule,
            unselectedIcon = Icons.Outlined.Rule,
        ),
        NavItem(
            destination = AppDestination.SETTINGS,
            label = stringResource(R.string.nav_settings),
            selectedIcon = Icons.Rounded.Tune,
            unselectedIcon = Icons.Outlined.Tune,
            showDot = uiState.hasUpdateAvailable,
        ),
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentTab == AppDestination.INBOX || currentTab == AppDestination.ORGANIZED) {
                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_alert"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_add_alert),
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        navItems.forEach { item ->
                            val selected = currentTab == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.destination) },
                                icon = {
                                    if (item.badgeCount > 0 || item.showDot) {
                                        BadgedBox(
                                            badge = {
                                                if (item.badgeCount > 0) {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.secondary,
                                                        contentColor = MaterialTheme.colorScheme.onSecondary,
                                                    ) {
                                                        Text(if (item.badgeCount > 99) "99+" else "${item.badgeCount}")
                                                    }
                                                } else {
                                                    Badge(containerColor = MaterialTheme.colorScheme.tertiary)
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.destination.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        navItems.forEach { item ->
                            val selected = currentTab == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.destination) },
                                icon = {
                                    if (item.badgeCount > 0 || item.showDot) {
                                        BadgedBox(
                                            badge = {
                                                if (item.badgeCount > 0) {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.secondary,
                                                        contentColor = MaterialTheme.colorScheme.onSecondary,
                                                    ) {
                                                        Text("${item.badgeCount}")
                                                    }
                                                } else {
                                                    Badge(containerColor = MaterialTheme.colorScheme.tertiary)
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    }
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("rail_${item.destination.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)

                    when (currentTab) {
                        AppDestination.INBOX -> InboxScreen(
                            uiState = uiState,
                            onSelectCategory = viewModel::setCategoryFilter,
                            onSearchChange = viewModel::setSearchQuery,
                            onOpenDetail = viewModel::openAlertDetail,
                            onGotIt = viewModel::acknowledgeAlert,
                            onSnooze15 = { viewModel.snoozeAlert(it, 15) },
                            onNotImportant = viewModel::openTrainerForAlert,
                            onEnableListener = openListenerSettings,
                            onRequestPostPermission = requestPostNotifications,
                            onOpenAddDialog = { showAddDialog = true },
                            onSendTestAlert = {
                                if (!uiState.permissions.postNotificationsGranted) {
                                    requestPostNotifications()
                                }
                                viewModel.sendTestPersistentAlert()
                            },
                            modifier = contentModifier,
                        )
                        AppDestination.ORGANIZED -> OrganizedScreen(
                            uiState = uiState,
                            onGroupingChange = viewModel::setAgendaGrouping,
                            onOpenDetail = viewModel::openAlertDetail,
                            onGotIt = viewModel::acknowledgeAlert,
                            onSnooze15 = { viewModel.snoozeAlert(it, 15) },
                            onNotImportant = viewModel::openTrainerForAlert,
                            modifier = contentModifier,
                        )
                        AppDestination.RULES -> RulesScreen(
                            uiState = uiState,
                            onAddRule = viewModel::addKeywordRule,
                            onToggleRule = viewModel::toggleRule,
                            onDeleteRule = viewModel::deleteRule,
                            onAddMutePhrase = viewModel::addMutedPattern,
                            onToggleMutePattern = viewModel::toggleMutedPattern,
                            onDeleteMutePattern = viewModel::deleteMutedPattern,
                            onToggleGroupMute = viewModel::setMutedGroupEnabled,
                            onOpenQuickTrain = viewModel::openTrainerForAlert,
                            onKeepQuick = { alert ->
                                viewModel.trainKeepImportant(alert, alert.category, null)
                            },
                            onSetAppMode = viewModel::setAppMode,
                            onPreviewParse = viewModel::previewParse,
                            onTrackParsedMessage = { text, parsed ->
                                viewModel.createManualAlert(
                                    title = "${parsed.category.displayName}: ${text.take(40)}",
                                    body = text,
                                    sourceName = "Rule Tester",
                                    explicitCategory = parsed.category,
                                    explicitPriority = parsed.priority,
                                    fireImmediately = true,
                                )
                                viewModel.selectTab(AppDestination.INBOX)
                            },
                            modifier = contentModifier,
                        )
                        AppDestination.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            userEmail = userEmail,
                            onSyncNow = viewModel::syncNowToCloud,
                            onRestoreFromCloud = viewModel::restoreFromCloud,
                            onSignOut = onSignOut,
                            onEnableListener = openListenerSettings,
                            onRequestPostPermission = requestPostNotifications,
                            onOpenAppSettings = { PermissionUtils.openAppDetailsSettings(context) },
                            onSetRepeatMinutes = viewModel::setDefaultRepeatMinutes,
                            onSetPinPersistent = viewModel::setPinPersistentNotification,
                            onSetSoundEnabled = viewModel::setSoundEnabled,
                            onSetVibrationEnabled = viewModel::setVibrationEnabled,
                            onSetQuietHoursEnabled = viewModel::setQuietHoursEnabled,
                            onSetOverrideCritical = viewModel::setOverrideQuietForCritical,
                            onToggleAutoTrackCategory = viewModel::toggleAutoTrackCategory,
                            onSetCaptureUnmatched = viewModel::setCaptureUnmatchedMessages,
                            onSetBatterySaver = viewModel::setBatterySaverEnabled,
                            onSetAdaptiveBackoff = viewModel::setAdaptiveBackoffEnabled,
                            onOpenBatterySettings = { PermissionUtils.openBatteryOptimizationSettings(context) },
                            onSetGeminiEnabled = viewModel::setGeminiEnabled,
                            onSetGeminiSkipSensitive = viewModel::setGeminiSkipSensitive,
                            onTestGemini = viewModel::testGeminiClassifier,
                            onSaveUpdateRepo = viewModel::saveUpdateRepo,
                            onCheckForUpdates = viewModel::checkForUpdates,
                            onDownloadUpdate = viewModel::downloadAvailableUpdate,
                            onInstallDownloadedUpdate = viewModel::installDownloadedUpdate,
                            onOpenInstallPermission = { AppUpdater.openInstallUnknownAppsSettings(context) },
                            onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                            onSetIncludePrereleases = viewModel::setIncludePrereleaseUpdates,
                            onSendTestAlert = {
                                if (!uiState.permissions.postNotificationsGranted) {
                                    requestPostNotifications()
                                }
                                viewModel.sendTestPersistentAlert()
                            },
                            onScanTray = viewModel::scanCurrentTray,
                            onRestoreAlert = viewModel::restoreAlert,
                            onOpenDetail = viewModel::openAlertDetail,
                            onClearHistory = viewModel::clearHistory,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    val trainAlert = uiState.activeTrainAlert
    if (trainAlert != null) {
        QuickTrainSheet(
            alert = trainAlert,
            onDismiss = { viewModel.openTrainerForAlert(null) },
            onMarkJunk = { phrase, muteApp ->
                viewModel.trainMarkJunk(trainAlert, phrase, muteApp)
            },
            onKeepImportant = { category, phrase ->
                viewModel.trainKeepImportant(trainAlert, category, phrase)
            },
        )
    }

    val detailAlert = uiState.activeDetailAlert
    if (detailAlert != null) {
        AlertDetailSheet(
            alert = detailAlert,
            onDismiss = { viewModel.openAlertDetail(null) },
            onGotIt = { viewModel.acknowledgeAlert(detailAlert.id) },
            onSnooze = { mins -> viewModel.snoozeAlert(detailAlert.id, mins) },
            onRepingNow = { viewModel.repingNow(detailAlert.id) },
            onRestore = { viewModel.restoreAlert(detailAlert.id) },
            onTogglePin = { viewModel.togglePin(detailAlert) },
            onSaveChanges = { cat, prio, repeat, dateText, note ->
                viewModel.updateAlertDetails(
                    alert = detailAlert,
                    category = cat,
                    priority = prio,
                    repeatMinutes = repeat,
                    extractedDateText = dateText,
                    userNote = note,
                )
            },
            onDelete = { viewModel.deleteAlert(detailAlert.id) },
        )
    }

    if (showAddDialog) {
        AddAlertDialog(
            defaultRepeatMinutes = uiState.settings.defaultRepeatMinutes,
            onPreviewParse = viewModel::previewParse,
            onDismiss = { showAddDialog = false },
            onCreate = { title, body, cat, prio, repeatMins ->
                if (!uiState.permissions.postNotificationsGranted) {
                    requestPostNotifications()
                }
                viewModel.createManualAlert(
                    title = title,
                    body = body,
                    sourceName = "Manual Reminder",
                    explicitCategory = cat,
                    explicitPriority = prio,
                    repeatMinutes = repeatMins,
                    fireImmediately = true,
                )
                showAddDialog = false
            },
        )
    }
}

private data class NavItem(
    val destination: AppDestination,
    val label: String,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val badgeCount: Int = 0,
    val showDot: Boolean = false,
)
