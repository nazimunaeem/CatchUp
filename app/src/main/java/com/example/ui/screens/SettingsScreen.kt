package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertCategory
import com.example.data.model.AlertStatus
import com.example.ui.MainUiState
import com.example.ui.components.TimeFormatters
import com.example.ui.components.visual

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    userEmail: String?,
    onSyncNow: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onSignOut: () -> Unit,
    onEnableListener: () -> Unit,
    onRequestPostPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSetRepeatMinutes: (Int) -> Unit,
    onSetPinPersistent: (Boolean) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    onSetOverrideCritical: (Boolean) -> Unit,
    onToggleAutoTrackCategory: (AlertCategory, Boolean) -> Unit,
    onSetCaptureUnmatched: (Boolean) -> Unit,
    onSetBatterySaver: (Boolean) -> Unit,
    onSetAdaptiveBackoff: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onSetGeminiEnabled: (Boolean) -> Unit,
    onSetGeminiSkipSensitive: (Boolean) -> Unit,
    onTestGemini: (String) -> Unit,
    onSaveUpdateRepo: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallDownloadedUpdate: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onSetIncludePrereleases: (Boolean) -> Unit,
    onSendTestAlert: () -> Unit,
    onScanTray: () -> Unit,
    onRestoreAlert: (Long) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Permissions, repeat behavior & resolved history",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Cloud Account & Backup
        item {
            CloudAccountCard(
                cloudState = uiState.cloudState,
                userEmail = userEmail,
                onSyncNow = onSyncNow,
                onRestoreFromCloud = onRestoreFromCloud,
                onSignOut = onSignOut,
            )
        }

        // Permissions Health
        item {
            SettingsCard(title = "Permissions & Capture") {
                PermissionRow(
                    title = "Notification Access",
                    subtitle = if (uiState.permissions.listenerEnabled) {
                        "Active — reading incoming notifications locally"
                    } else {
                        "Required to detect exams, classes, meetings & offers"
                    },
                    granted = uiState.permissions.listenerEnabled,
                    actionLabel = if (uiState.permissions.listenerEnabled) "Manage" else "Enable",
                    onAction = onEnableListener,
                    testTag = "settings_listener_button",
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                PermissionRow(
                    title = "Alert Notifications",
                    subtitle = if (uiState.permissions.postNotificationsGranted) {
                        "Allowed — can post repeating reminders"
                    } else {
                        "Allow posting so CatchUp can remind you"
                    },
                    granted = uiState.permissions.postNotificationsGranted,
                    actionLabel = if (uiState.permissions.postNotificationsGranted) "Settings" else "Allow",
                    onAction = if (uiState.permissions.postNotificationsGranted) onOpenAppSettings else onRequestPostPermission,
                    testTag = "settings_post_notif_button",
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onSendTestAlert,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_send_test_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Test Persistent Alert")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onScanTray,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_scan_tray_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Current Notification Tray")
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Reads notifications still in your tray (including earlier today). Cleared notifications cannot be recovered due to Android privacy limits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Repeat Behavior
        item {
            SettingsCard(title = "Repeat Until \"Got It\"") {
                Text(
                    text = "How often should CatchUp re-send unacknowledged alerts?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1, 5, 10, 15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = settings.defaultRepeatMinutes == mins,
                            onClick = { onSetRepeatMinutes(mins) },
                            label = { Text(if (mins == 60) "1h" else "${mins}m") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("repeat_chip_$mins"),
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)

                ToggleRow(
                    title = "Pin alert in notification tray",
                    subtitle = "Prevents accidental swipe-away until you tap Got It",
                    checked = settings.pinPersistentNotification,
                    onCheckedChange = onSetPinPersistent,
                )
                ToggleRow(
                    title = "Sound on repeat ping",
                    subtitle = "Play notification tone each time an alert repeats",
                    checked = settings.soundEnabled,
                    onCheckedChange = onSetSoundEnabled,
                )
                ToggleRow(
                    title = "Vibration on repeat ping",
                    subtitle = "Double-pulse vibration for persistent alerts",
                    checked = settings.vibrationEnabled,
                    onCheckedChange = onSetVibrationEnabled,
                )
            }
        }

        // Auto-Track Categories
        item {
            SettingsCard(title = "Auto-Track Categories") {
                Text(
                    text = "Automatically start persistent reminders for:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                AlertCategory.entries.filter { it != AlertCategory.GENERAL }.forEach { category ->
                    val visual = category.visual()
                    val enabled = settings.shouldAutoTrack(category)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(visual.tint),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = visual.icon,
                                    contentDescription = null,
                                    tint = visual.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = category.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { onToggleAutoTrackCategory(category, it) },
                            modifier = Modifier.testTag("autotrack_${category.name.lowercase()}"),
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    title = "Log unmatched notifications in history",
                    subtitle = "Keeps non-priority notices silently without reminding",
                    checked = settings.captureUnmatchedMessages,
                    onCheckedChange = onSetCaptureUnmatched,
                )
            }
        }

        // Quiet Hours
        item {
            SettingsCard(title = "Quiet Hours") {
                ToggleRow(
                    title = "Pause repeats overnight",
                    subtitle = "${TimeFormatters.formatHour(settings.quietStartHour)} – ${TimeFormatters.formatHour(settings.quietEndHour)}",
                    checked = settings.quietHoursEnabled,
                    onCheckedChange = onSetQuietHoursEnabled,
                )
                if (settings.quietHoursEnabled) {
                    ToggleRow(
                        title = "Allow Critical alerts during quiet hours",
                        subtitle = "Postponed exams & same-day urgent notices break through",
                        checked = settings.overrideQuietForCritical,
                        onCheckedChange = onSetOverrideCritical,
                    )
                }
            }
        }

        // Battery Efficiency
        item {
            BatteryEfficiencyCard(
                settings = settings,
                ignoringBatteryOptimizations = uiState.permissions.ignoringBatteryOptimizations,
                onSetBatterySaver = onSetBatterySaver,
                onSetAdaptiveBackoff = onSetAdaptiveBackoff,
                onOpenBatterySettings = onOpenBatterySettings,
            )
        }

        // Hybrid Gemini AI Filter
        item {
            GeminiMiddleCard(
                settings = settings,
                testState = uiState.geminiTestState,
                onSetGeminiEnabled = onSetGeminiEnabled,
                onSetSkipSensitive = onSetGeminiSkipSensitive,
                onTestGemini = onTestGemini,
            )
        }

        // In-App Updates
        item {
            AppUpdatesCard(
                settings = settings,
                effectiveRepo = uiState.effectiveUpdateRepo,
                updateState = uiState.updateState,
                canInstallUnknownApps = uiState.permissions.canInstallUnknownApps,
                onSaveRepo = onSaveUpdateRepo,
                onCheckForUpdates = onCheckForUpdates,
                onDownloadUpdate = onDownloadUpdate,
                onInstallDownloaded = onInstallDownloadedUpdate,
                onOpenInstallPermission = onOpenInstallPermission,
                onSetAutoCheckUpdates = onSetAutoCheckUpdates,
                onSetIncludePrereleases = onSetIncludePrereleases,
            )
        }

        // Resolved History
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Resolved & Ignored (${uiState.resolvedAlerts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (uiState.resolvedAlerts.isNotEmpty()) {
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }

        if (uiState.resolvedAlerts.isEmpty()) {
            item {
                Text(
                    text = "Acknowledged and ignored notifications will be archived here so you can always look back or re-enable reminders.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        } else {
            items(uiState.resolvedAlerts.take(25), key = { "hist_${it.id}" }) { item ->
                val visual = item.category.visual()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenDetail(item.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.category.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = visual.accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (item.status == AlertStatus.ACKNOWLEDGED) "• Got It" else "• Logged",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.sourceAppName + " · " + TimeFormatters.relativeTime(item.receivedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onRestoreAlert(item.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = "Re-enable persistent reminders",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = if (granted) "Granted" else "Needs permission",
            tint = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(
            onClick = onAction,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
