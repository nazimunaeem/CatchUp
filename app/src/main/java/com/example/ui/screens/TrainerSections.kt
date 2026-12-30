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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CapturedAlertEntity
import com.example.data.db.MutedPatternEntity
import com.example.data.model.AlertCategory
import com.example.data.model.DefaultMutedSeeds
import com.example.domain.ParsedAlertResult
import com.example.ui.MainUiState
import com.example.ui.components.TimeFormatters
import com.example.ui.components.visual

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EasyTrainerSection(
    uiState: MainUiState,
    onOpenQuickTrain: (Long) -> Unit,
    onKeepQuick: (CapturedAlertEntity) -> Unit,
    onToggleGroupMute: (String, Boolean) -> Unit,
    onPreviewParse: (String) -> ParsedAlertResult,
    onTrackParsedMessage: (String, ParsedAlertResult) -> Unit,
    onAddMutePhrase: (String) -> Unit,
) {
    var skippedIds by remember { mutableStateOf(setOf<Long>()) }
    val reviewQueue = remember(uiState.pendingAlerts, skippedIds) {
        uiState.pendingAlerts.filter { it.id !in skippedIds }
    }
    val currentCard = reviewQueue.firstOrNull()

    val socialEnabled = remember(uiState.mutedPatterns) {
        uiState.mutedPatterns.filter { it.groupLabel == DefaultMutedSeeds.GROUP_SOCIAL }.any { it.enabled }
    }
    val weatherEnabled = remember(uiState.mutedPatterns) {
        uiState.mutedPatterns.filter { it.groupLabel == DefaultMutedSeeds.GROUP_WEATHER }.any { it.enabled }
    }
    val systemEnabled = remember(uiState.mutedPatterns) {
        uiState.mutedPatterns.filter { it.groupLabel == DefaultMutedSeeds.GROUP_SYSTEM }.any { it.enabled }
    }

    var testText by remember { mutableStateOf("") }
    val parsedPreview = remember(testText, uiState.rules, uiState.mutedPatterns) {
        if (testText.isBlank()) null else onPreviewParse(testText)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Blocked counter strip
        item(key = "noise_stats") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.totalBlockedHits == 0) {
                                "Noise Shield is active"
                            } else {
                                "Blocked ${uiState.totalBlockedHits} junk notification(s)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            text = "${uiState.mutedPatterns.count { it.enabled }} muted phrases · weather & reactions filtered",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }

        // One-tap Trainer Card for real pending notifications
        item(key = "trainer_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                if (currentCard != null) {
                    val visual = currentCard.category.visual()
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Should CatchUp remind you?",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${reviewQueue.size} left",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(visual.tint)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = currentCard.category.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = visual.accent,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Text(
                                        text = "${currentCard.sourceAppName} · ${TimeFormatters.relativeTime(currentCard.receivedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = currentCard.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (currentCard.body.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = currentCard.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onOpenQuickTrain(currentCard.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("trainer_junk_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                            ) {
                                Icon(Icons.Rounded.ThumbDownOffAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Junk")
                            }

                            OutlinedButton(
                                onClick = { skippedIds = skippedIds + currentCard.id },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("trainer_skip_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Skip", modifier = Modifier.size(18.dp))
                            }

                            Button(
                                onClick = {
                                    onKeepQuick(currentCard)
                                    skippedIds = skippedIds + currentCard.id
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("trainer_keep_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary,
                                ),
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Keep")
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (skippedIds.isNotEmpty()) "All reviewed for now" else "Easy Trainer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap the thumbs-down icon on any alert in Inbox to mute similar noise or the whole app in one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (skippedIds.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = { skippedIds = emptySet() },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Review Skipped")
                            }
                        }
                    }
                }
            }
        }

        // One-tap noise blocker switches
        item(key = "quick_blockers") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Quick Noise Blockers",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NoiseGroupToggleRow(
                        icon = Icons.Rounded.Forum,
                        title = "Facebook & Social Reactions",
                        subtitle = "Likes, reacts, comments, stories, live alerts",
                        checked = socialEnabled,
                        onCheckedChange = { onToggleGroupMute(DefaultMutedSeeds.GROUP_SOCIAL, it) },
                    )
                    NoiseGroupToggleRow(
                        icon = Icons.Rounded.Cloud,
                        title = "Weather & Forecast",
                        subtitle = "Temp, rain, humidity, আবহাওয়া, তাপমাত্রা",
                        checked = weatherEnabled,
                        onCheckedChange = { onToggleGroupMute(DefaultMutedSeeds.GROUP_WEATHER, it) },
                    )
                    NoiseGroupToggleRow(
                        icon = Icons.Rounded.SettingsSuggest,
                        title = "System & App Updates",
                        subtitle = "Downloads, charging, backup, screenshots",
                        checked = systemEnabled,
                        onCheckedChange = { onToggleGroupMute(DefaultMutedSeeds.GROUP_SYSTEM, it) },
                    )
                }
            }
        }

        // Live Message Tester (checks keep vs blocked!)
        item(key = "trainer_tester") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Test Any Message",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = testText,
                        onValueChange = { testText = it },
                        placeholder = { Text("Paste a message to check Keep vs Blocked…") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("message_tester_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val presets = listOf(
                            "FB React" to "Someone reacted to your photo on Facebook",
                            "Weather" to "Weather forecast: Mostly cloudy today, rain tomorrow",
                            "Banglish" to "Kal sokal 10 tay exam pichano hoyeche",
                            "বাংলা" to "কাল বিকাল ৪ টায় মিটিং আছে",
                        )
                        presets.forEach { (label, msg) ->
                            OutlinedButton(
                                onClick = { testText = msg },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (parsedPreview != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        if (parsedPreview.isMutedNoise) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Blocked as noise (\"${parsedPreview.matchedMutePattern}\")",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        } else if (!parsedPreview.isImportant) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Ignored quietly — no important keyword or scheduled time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = {
                                        onAddMutePhrase(testText.trim().take(28))
                                        testText = ""
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text("Mute this phrase too")
                                }
                            }
                        } else {
                            val visual = parsedPreview.category.visual()
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(visual.tint)
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(visual.icon, contentDescription = null, tint = visual.accent, modifier = Modifier.size(18.dp))
                                    val dateSuffix = parsedPreview.extractedDateText?.let { " · $it" } ?: ""
                                    Text(
                                        text = "Kept: ${parsedPreview.category.displayName}$dateSuffix",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = visual.accent,
                                    )
                                }
                                Button(
                                    onClick = {
                                        onTrackParsedMessage(testText, parsedPreview)
                                        testText = ""
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("track_parsed_button"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Track & Start Reminders")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoiseGroupToggleRow(
    icon: ImageVector,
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
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MutedPatternsSection(
    patterns: List<MutedPatternEntity>,
    onToggle: (MutedPatternEntity) -> Unit,
    onDelete: (MutedPatternEntity) -> Unit,
) {
    var groupFilter by remember { mutableStateOf<String?>(null) }
    val groups = listOf(
        DefaultMutedSeeds.GROUP_CUSTOM,
        DefaultMutedSeeds.GROUP_SOCIAL,
        DefaultMutedSeeds.GROUP_WEATHER,
        DefaultMutedSeeds.GROUP_SYSTEM,
    )
    val filtered = remember(patterns, groupFilter) {
        patterns.filter { groupFilter == null || it.groupLabel == groupFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                FilterChip(
                    selected = groupFilter == null,
                    onClick = { groupFilter = null },
                    label = { Text("All (${patterns.size})") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                groups.forEach { grp ->
                    val count = patterns.count { it.groupLabel == grp }
                    if (count > 0 || grp == DefaultMutedSeeds.GROUP_CUSTOM) {
                        FilterChip(
                            selected = groupFilter == grp,
                            onClick = { groupFilter = if (groupFilter == grp) null else grp },
                            label = { Text("$grp ($count)") },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        }

        items(filtered, key = { "mute_${it.id}" }) { entity ->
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
                            text = entity.pattern,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = entity.groupLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (entity.hitCount > 0) {
                                Text(
                                    text = "blocked ${entity.hitCount}×",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = entity.enabled,
                            onCheckedChange = { onToggle(entity) },
                        )
                        IconButton(onClick = { onDelete(entity) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete muted phrase",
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
fun AddMutePhraseDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var phrase by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mute Phrase") },
        text = {
            OutlinedTextField(
                value = phrase,
                onValueChange = { phrase = it },
                label = { Text("Phrase to ignore") },
                placeholder = { Text("e.g., reacted to, weather, লাইক") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_mute_phrase_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onAdd(phrase) },
                enabled = phrase.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_mute_phrase_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Mute")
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
