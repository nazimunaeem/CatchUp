package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertCategory
import com.example.data.model.AlertPriority
import com.example.domain.ParsedAlertResult
import com.example.ui.components.visual

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddAlertDialog(
    defaultRepeatMinutes: Int,
    onPreviewParse: (String) -> ParsedAlertResult,
    onDismiss: () -> Unit,
    onCreate: (title: String, body: String, category: AlertCategory?, priority: AlertPriority?, repeatMinutes: Int) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var manualCategory by remember { mutableStateOf<AlertCategory?>(null) }
    var repeatMins by remember { mutableIntStateOf(defaultRepeatMinutes) }

    val autoResult = remember(title, body) {
        if (title.isBlank() && body.isBlank()) null else onPreviewParse("$title $body")
    }
    val effectiveCategory = manualCategory ?: autoResult?.category ?: AlertCategory.GENERAL

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Persistent Alert") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text("e.g., Physics Exam or 50% Off Voucher") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_alert_title_input"),
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message / details") },
                    placeholder = { Text("e.g., Postponed to Friday 10 AM in Hall 2") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_alert_body_input"),
                )

                if (autoResult != null && (autoResult.extractedDateText != null || autoResult.matchedKeywords.isNotEmpty())) {
                    val visual = effectiveCategory.visual()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(visual.tint)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val parts = buildList {
                            add("Detected: ${effectiveCategory.shortLabel}")
                            autoResult.extractedDateText?.let { add(it) }
                        }
                        Text(
                            text = parts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = visual.accent,
                        )
                    }
                }

                Column {
                    Text(
                        text = "Category (auto-detected if unset)",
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
                                selected = manualCategory == cat,
                                onClick = { manualCategory = if (manualCategory == cat) null else cat },
                                label = { Text(cat.shortLabel) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = "Repeat every",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 5, 10, 15, 30, 60).forEach { mins ->
                            FilterChip(
                                selected = repeatMins == mins,
                                onClick = { repeatMins = mins },
                                label = { Text(if (mins == 60) "1h" else "${mins}m") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        title,
                        body,
                        manualCategory,
                        autoResult?.priority,
                        repeatMins,
                    )
                },
                enabled = title.isNotBlank() || body.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_alert_confirm_button"),
            ) {
                Text("Start Pinging")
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
