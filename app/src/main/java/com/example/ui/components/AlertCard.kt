package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CapturedAlertEntity
import com.example.data.model.AlertPriority
import com.example.data.model.AlertStatus

@Composable
fun AlertCard(
    alert: CapturedAlertEntity,
    onOpenDetail: () -> Unit,
    onGotIt: () -> Unit,
    onSnooze15: () -> Unit,
    onNotImportant: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val visual = alert.category.visual()
    val isSnoozed = alert.status == AlertStatus.SNOOZED
    val countdown = TimeFormatters.countdownUntil(alert.nextReminderAt)
    val keywords = alert.keywordList().take(3)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("alert_card_${alert.id}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpenDetail),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (alert.priority == AlertPriority.CRITICAL && !isSnoozed) 1.5.dp else 1.dp,
            color = if (alert.priority == AlertPriority.CRITICAL && !isSnoozed) {
                visual.accent.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // Semantic accent rail on left edge
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(visual.accent),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
            ) {
                // Top metadata strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        // Category pill
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(visual.tint)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = alert.category.displayName,
                                tint = visual.accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = alert.category.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = visual.accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Text(
                            text = alert.sourceAppName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (alert.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = TimeFormatters.relativeTime(alert.receivedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Title
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                // Body preview with minimal keyword color highlights
                if (alert.body.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    val allKeywords = alert.keywordList()
                    val highlightedBody = androidx.compose.runtime.remember(alert.body, alert.matchedKeywords, visual.accent) {
                        androidx.compose.ui.text.buildAnnotatedString {
                            append(alert.body)
                            allKeywords.filter { it.length >= 2 }.forEach { term ->
                                Regex(Regex.escape(term), RegexOption.IGNORE_CASE).findAll(alert.body).forEach { match ->
                                    addStyle(
                                        style = androidx.compose.ui.text.SpanStyle(
                                            color = visual.accent,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        start = match.range.first,
                                        end = match.range.last + 1,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = highlightedBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Extracted date / keyword tags row
                if (alert.extractedDateText != null || keywords.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (alert.extractedDateText != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Detected date",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = alert.extractedDateText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        keywords.take(if (alert.extractedDateText != null) 2 else 3).forEach { kw ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 7.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = kw,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Persistent ping telemetry + one-tap Got It / Snooze
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSnoozed) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.secondary,
                                ),
                        )
                        Icon(
                            imageVector = if (isSnoozed) Icons.Rounded.Snooze else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (isSnoozed) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(14.dp),
                        )
                        val statusText = buildString {
                            if (isSnoozed) {
                                append("Snoozed")
                                countdown?.let { append(" · $it") }
                            } else {
                                if (alert.remindCount > 0) append("Pinged ${alert.remindCount}× · ")
                                append(countdown ?: "every ${alert.repeatIntervalMinutes}m")
                            }
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSnoozed) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onNotImportant != null) {
                            IconButton(
                                onClick = onNotImportant,
                                modifier = Modifier.testTag("train_junk_button_${alert.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ThumbDownOffAlt,
                                    contentDescription = "Not important — train CatchUp",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSnooze15,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("snooze_button_${alert.id}"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(
                                text = "15m",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        Button(
                            onClick = onGotIt,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("got_it_button_${alert.id}"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Got It",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}
