package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.CapturedAlertEntity
import com.example.data.model.AlertCategory
import com.example.ui.MainUiState
import com.example.ui.components.AlertCard
import com.example.ui.components.visual

@Composable
fun InboxScreen(
    uiState: MainUiState,
    onSelectCategory: (AlertCategory?) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onGotIt: (Long) -> Unit,
    onSnooze15: (Long) -> Unit,
    onNotImportant: (Long) -> Unit,
    onEnableListener: () -> Unit,
    onRequestPostPermission: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onSendTestAlert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        // Branded Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    // Live Listener Status Pill
                    val isListening = uiState.permissions.allReady
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isListening) MaterialTheme.colorScheme.tertiaryContainer
                                else MaterialTheme.colorScheme.secondaryContainer,
                            )
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isListening) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.secondary,
                                ),
                        )
                        Text(
                            text = if (isListening) "Listening" else "Setup needed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isListening) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    text = if (uiState.pendingAlerts.isEmpty()) {
                        "Zero missed updates"
                    } else {
                        "${uiState.pendingAlerts.size} active · repeating until Got It"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(
                onClick = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) onSearchChange("")
                },
                modifier = Modifier.testTag("toggle_search_button"),
            ) {
                Icon(
                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (searchExpanded) {
                        stringResource(R.string.cd_close_search)
                    } else {
                        stringResource(R.string.cd_search)
                    },
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Expandable search bar
        AnimatedVisibility(visible = searchExpanded) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search exams, offers, postponed, sender…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 10.dp)
                    .testTag("inbox_search_input"),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Permission setup hero card when access isn't complete yet
            if (!uiState.permissions.allReady) {
                item(key = "permission_hero") {
                    PermissionHeroCard(
                        listenerEnabled = uiState.permissions.listenerEnabled,
                        postNotificationsGranted = uiState.permissions.postNotificationsGranted,
                        onEnableListener = onEnableListener,
                        onRequestPostPermission = onRequestPostPermission,
                    )
                }
            }

            // Summary strip when active alerts exist
            if (uiState.pendingAlerts.isNotEmpty()) {
                item(key = "active_summary") {
                    ActivePulseStrip(
                        totalPending = uiState.pendingAlerts.size,
                        urgentCount = uiState.urgentPendingCount,
                        offersCount = uiState.offersPendingCount,
                        repeatMinutes = uiState.settings.defaultRepeatMinutes,
                    )
                }
            }

            // Category Filter Chips
            item(key = "category_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategoryFilter == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text("All (${uiState.pendingAlerts.size})") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("filter_chip_all"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                    items(AlertCategory.entries) { category ->
                        val count = uiState.pendingAlerts.count { it.category == category }
                        if (count > 0 || category == AlertCategory.EXAM || category == AlertCategory.CLASS_UPDATE || category == AlertCategory.OFFER || category == AlertCategory.MEETING) {
                            val visual = category.visual()
                            FilterChip(
                                selected = uiState.selectedCategoryFilter == category,
                                onClick = {
                                    onSelectCategory(
                                        if (uiState.selectedCategoryFilter == category) null else category,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = visual.icon,
                                        contentDescription = null,
                                        tint = if (uiState.selectedCategoryFilter == category) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            visual.accent
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(if (count > 0) "${category.shortLabel} ($count)" else category.shortLabel)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("filter_chip_${category.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }
            }

            // Alert cards or empty state
            val alerts: List<CapturedAlertEntity> = uiState.filteredInboxAlerts
            if (alerts.isEmpty()) {
                item(key = "empty_state") {
                    InboxEmptyState(
                        hasFilter = uiState.selectedCategoryFilter != null || uiState.searchQuery.isNotBlank(),
                        onClearFilter = {
                            onSelectCategory(null)
                            onSearchChange("")
                        },
                        onAddManual = onOpenAddDialog,
                        onSendTestAlert = onSendTestAlert,
                    )
                }
            } else {
                items(
                    items = alerts,
                    key = { it.id },
                ) { alert ->
                    AlertCard(
                        alert = alert,
                        onOpenDetail = { onOpenDetail(alert.id) },
                        onGotIt = { onGotIt(alert.id) },
                        onSnooze15 = { onSnooze15(alert.id) },
                        onNotImportant = { onNotImportant(alert.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionHeroCard(
    listenerEnabled: Boolean,
    postNotificationsGranted: Boolean,
    onEnableListener: () -> Unit,
    onRequestPostPermission: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_listener_hero)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primary,
        tonalElevation = 2.dp,
    ) {
        Column {
            AsyncImage(
                model = R.drawable.img_listener_hero,
                contentDescription = stringResource(R.string.cd_hero_banner),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f),
            )

            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "100% private · stays on your phone",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Never miss an exam, meeting, or offer",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Allow CatchUp to read incoming notifications and send persistent reminders until you tap Got It.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!listenerEnabled) {
                        Button(
                            onClick = onEnableListener,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("enable_listener_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Enable Access", maxLines = 1)
                        }
                    }

                    if (!postNotificationsGranted) {
                        OutlinedButton(
                            onClick = onRequestPostPermission,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("allow_notifications_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Allow Alerts", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivePulseStrip(
    totalPending: Int,
    urgentCount: Int,
    offersCount: Int,
    repeatMinutes: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StripMetric(label = "Holding", value = "$totalPending")
                StripMetric(label = "Urgent", value = "$urgentCount")
                StripMetric(label = "Offers", value = "$offersCount")
                StripMetric(label = "Repeat", value = "${repeatMinutes}m")
            }
        }
    }
}

@Composable
private fun StripMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InboxEmptyState(
    hasFilter: Boolean,
    onClearFilter: () -> Unit,
    onAddManual: () -> Unit,
    onSendTestAlert: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_all_caught_up)
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = R.drawable.img_all_caught_up,
            contentDescription = stringResource(R.string.cd_empty_illustration),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(28.dp)),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (hasFilter) "No matching alerts" else "You're all caught up",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (hasFilter) {
                "Try another category or clear your search filter."
            } else {
                "Incoming exam updates, postponed classes, meetings, deadlines, and beneficial offers will appear here and repeat until you tap Got It."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(20.dp))

        if (hasFilter) {
            OutlinedButton(
                onClick = onClearFilter,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Clear Filter")
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onSendTestAlert,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_send_test_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Ping")
                }

                Button(
                    onClick = onAddManual,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_add_manual_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Alert")
                }
            }
        }
    }
}
