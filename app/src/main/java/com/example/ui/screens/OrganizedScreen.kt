package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.CapturedAlertEntity
import com.example.data.model.AlertCategory
import com.example.data.model.AlertStatus
import com.example.ui.AgendaGrouping
import com.example.ui.MainUiState
import com.example.ui.components.AlertCard
import com.example.ui.components.TimeFormatters
import com.example.ui.components.visual

@Composable
fun OrganizedScreen(
    uiState: MainUiState,
    onGroupingChange: (AgendaGrouping) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onGotIt: (Long) -> Unit,
    onSnooze15: (Long) -> Unit,
    onNotImportant: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = uiState.pendingAlerts
    val academicCount = active.count { it.category == AlertCategory.EXAM || it.category == AlertCategory.CLASS_UPDATE }
    val offersCount = active.count { it.category == AlertCategory.OFFER }
    val resolvedCount = uiState.alerts.count { it.status == AlertStatus.ACKNOWLEDGED }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = "Organized",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "All important pings grouped by date or category",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth(),
            ) {
                SegmentedButton(
                    selected = uiState.agendaGrouping == AgendaGrouping.TIMELINE,
                    onClick = { onGroupingChange(AgendaGrouping.TIMELINE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("agenda_toggle_timeline"),
                ) {
                    Text("Timeline")
                }
                SegmentedButton(
                    selected = uiState.agendaGrouping == AgendaGrouping.TOPIC,
                    onClick = { onGroupingChange(AgendaGrouping.TOPIC) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("agenda_toggle_topic"),
                ) {
                    Text("By Topic")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Bento Overview Row
            item(key = "overview_tiles") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OverviewTile(
                        title = "Pending",
                        value = "${active.size}",
                        icon = Icons.Rounded.Schedule,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    OverviewTile(
                        title = "Study",
                        value = "$academicCount",
                        icon = Icons.Rounded.School,
                        accent = AlertCategory.EXAM.visual().accent,
                        modifier = Modifier.weight(1f),
                    )
                    OverviewTile(
                        title = "Offers",
                        value = "$offersCount",
                        icon = Icons.Rounded.LocalOffer,
                        accent = AlertCategory.OFFER.visual().accent,
                        modifier = Modifier.weight(1f),
                    )
                    OverviewTile(
                        title = "Got It",
                        value = "$resolvedCount",
                        icon = Icons.Rounded.CheckCircle,
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (active.isEmpty()) {
                item(key = "agenda_empty") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Nothing scheduled yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "When notifications mention dates, postponed classes, exams, meetings, or beneficial offers, CatchUp organizes them automatically here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (uiState.agendaGrouping == AgendaGrouping.TIMELINE) {
                val bucketOrder = listOf("Today", "Tomorrow", "Earlier / Due Soon", "This Week", "Upcoming", "No Date Detected")
                val grouped: Map<String, List<CapturedAlertEntity>> = active.groupBy {
                    TimeFormatters.timelineBucket(it.extractedEventMillis, it.receivedAt)
                }
                for (bucket in bucketOrder) {
                    val itemsInBucket = grouped[bucket].orEmpty()
                    if (itemsInBucket.isNotEmpty()) {
                        item(key = "hdr_time_$bucket") {
                            SectionHeader(
                                title = bucket,
                                count = itemsInBucket.size,
                                accent = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(itemsInBucket, key = { "tl_${it.id}" }) { alert ->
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
            } else {
                val topicOrder = listOf(
                    AlertCategory.EXAM,
                    AlertCategory.CLASS_UPDATE,
                    AlertCategory.DEADLINE,
                    AlertCategory.MEETING,
                    AlertCategory.OFFER,
                    AlertCategory.URGENT,
                    AlertCategory.GENERAL,
                )
                val grouped = active.groupBy { it.category }
                for (category in topicOrder) {
                    val itemsInCat = grouped[category].orEmpty()
                    if (itemsInCat.isNotEmpty()) {
                        item(key = "hdr_cat_${category.name}") {
                            val visual = category.visual()
                            SectionHeader(
                                title = category.displayName,
                                count = itemsInCat.size,
                                accent = visual.accent,
                                icon = visual.icon,
                            )
                        }
                        items(itemsInCat, key = { "tp_${it.id}" }) { alert ->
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
    }
}

@Composable
private fun OverviewTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    accent: Color,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.14f))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
