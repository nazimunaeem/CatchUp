package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CapturedAlertEntity
import com.example.data.db.KeywordRuleEntity
import com.example.data.db.MutedPatternEntity
import com.example.data.db.WatchedAppEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.data.model.AppWatchMode
import com.example.domain.ParsedAlertResult
import com.example.ui.MainUiState
import com.example.ui.components.badgeLabel
import com.example.ui.components.visual

@Composable
fun RulesScreen(
    uiState: MainUiState,
    onAddRule: (String, AlertCategory, AlertPriority) -> Unit,
    onToggleRule: (KeywordRuleEntity) -> Unit,
    onDeleteRule: (KeywordRuleEntity) -> Unit,
    onAddMutePhrase: (String) -> Unit,
    onToggleMutePattern: (MutedPatternEntity) -> Unit,
    onDeleteMutePattern: (MutedPatternEntity) -> Unit,
    onToggleGroupMute: (String, Boolean) -> Unit,
    onOpenQuickTrain: (Long) -> Unit,
    onKeepQuick: (CapturedAlertEntity) -> Unit,
    onSetAppMode: (String, String, AppWatchMode) -> Unit,
    onPreviewParse: (String) -> ParsedAlertResult,
    onTrackParsedMessage: (String, ParsedAlertResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 0 = Train, 1 = Keep, 2 = Mute, 3 = Apps
    var selectedSection by remember { mutableIntStateOf(0) }
    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showAddMuteDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trainer & Rules",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Teach CatchUp what to keep or ignore",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (selectedSection == 1) {
                    Button(
                        onClick = { showAddRuleDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_keyword_rule_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Keep")
                    }
                } else if (selectedSection == 2) {
                    Button(
                        onClick = { showAddMuteDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_mute_rule_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mute")
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf("Train", "Keep", "Mute", "Apps")
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedSection == index,
                        onClick = { selectedSection = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rules_tab_${label.lowercase()}"),
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> EasyTrainerSection(
                uiState = uiState,
                onOpenQuickTrain = onOpenQuickTrain,
                onKeepQuick = onKeepQuick,
                onToggleGroupMute = onToggleGroupMute,
                onPreviewParse = onPreviewParse,
                onTrackParsedMessage = onTrackParsedMessage,
                onAddMutePhrase = onAddMutePhrase,
            )
            1 -> KeywordsSection(
                rules = uiState.rules,
                onToggleRule = onToggleRule,
                onDeleteRule = onDeleteRule,
            )
            2 -> MutedPatternsSection(
                patterns = uiState.mutedPatterns,
                onToggle = onToggleMutePattern,
                onDelete = onDeleteMutePattern,
            )
            3 -> WatchedAppsSection(
                watchedApps = uiState.watchedApps,
                installedApps = uiState.installedApps,
                onSetAppMode = onSetAppMode,
            )
        }
    }

    if (showAddRuleDialog) {
        AddKeywordRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onAdd = { kw, cat, prio ->
                onAddRule(kw, cat, prio)
                showAddRuleDialog = false
            },
        )
    }

    if (showAddMuteDialog) {
        AddMutePhraseDialog(
            onDismiss = { showAddMuteDialog = false },
            onAdd = { phrase ->
                onAddMutePhrase(phrase)
                showAddMuteDialog = false
            },
        )
    }
}

@Composable
private fun KeywordsSection(
    rules: List<KeywordRuleEntity>,
    onToggleRule: (KeywordRuleEntity) -> Unit,
    onDeleteRule: (KeywordRuleEntity) -> Unit,
) {
    var categoryFilter by remember { mutableStateOf<AlertCategory?>(null) }
    val filtered = remember(rules, categoryFilter) {
        rules.filter { categoryFilter == null || it.targetCategory == categoryFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { categoryFilter = null },
                    label = { Text("All (${rules.size})") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                AlertCategory.entries.filter { it != AlertCategory.GENERAL }.forEach { cat ->
                    val count = rules.count { it.targetCategory == cat }
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                        label = { Text("${cat.shortLabel} ($count)") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { rule ->
            val visual = rule.targetCategory.visual()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.keyword,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(visual.tint)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = rule.targetCategory.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = visual.accent,
                                )
                            }
                            Text(
                                text = rule.priority.badgeLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onToggleRule(rule) },
                            modifier = Modifier.testTag("toggle_rule_${rule.id}"),
                        )
                        IconButton(
                            onClick = { onDeleteRule(rule) },
                            modifier = Modifier.testTag("delete_rule_${rule.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete keyword rule",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchedAppsSection(
    watchedApps: List<WatchedAppEntity>,
    installedApps: List<WatchedAppEntity>,
    onSetAppMode: (String, String, AppWatchMode) -> Unit,
) {
    val mergedApps = remember(watchedApps, installedApps) {
        val byPkg = watchedApps.associateBy { it.packageName }.toMutableMap()
        installedApps.forEach { app ->
            if (!byPkg.containsKey(app.packageName)) {
                byPkg[app.packageName] = app
            }
        }
        byPkg.values.sortedWith(
            compareBy<WatchedAppEntity> {
                when (it.mode) {
                    AppWatchMode.ALWAYS_TRACK -> 0
                    AppWatchMode.SMART_FILTER -> 1
                    AppWatchMode.IGNORE -> 2
                }
            }.thenBy { it.appName.lowercase() },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = "Set an app to Ignore to stop all alerts from it (like Weather or Facebook), or Smart Filter to catch only important updates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }

        items(mergedApps, key = { it.packageName }) { app ->
            var menuExpanded by remember { mutableStateOf(false) }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.mode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box {
                        OutlinedButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(app.mode.displayName, style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            AppWatchMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(mode.displayName, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                mode.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSetAppMode(app.packageName, app.appName, mode)
                                        menuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddKeywordRuleDialog(
    onDismiss: () -> Unit,
    onAdd: (String, AlertCategory, AlertPriority) -> Unit,
) {
    var keyword by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(AlertCategory.OFFER) }
    var selectedPriority by remember { mutableStateOf(AlertPriority.HIGH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Keep Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    label = { Text("Keyword or phrase") },
                    placeholder = { Text("e.g., voucher, lab quiz, britti") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_rule_keyword_input"),
                )

                Column {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AlertCategory.entries.filter { it != AlertCategory.GENERAL }.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.shortLabel) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = "Priority",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AlertPriority.CRITICAL, AlertPriority.HIGH, AlertPriority.NORMAL).forEach { prio ->
                            FilterChip(
                                selected = selectedPriority == prio,
                                onClick = { selectedPriority = prio },
                                label = { Text(prio.displayName) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(keyword, selectedCategory, selectedPriority) },
                enabled = keyword.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_rule_button"),
            ) {
                Text("Save Rule")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}
