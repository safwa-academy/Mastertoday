package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiTaskState
import com.example.data.RevisionPlan
import com.example.data.RevisionTask
import com.example.data.TaskPriority
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionPlannerScreen(
    plan: RevisionPlan?,
    plannerState: AiTaskState,
    onGeneratePlan: (examDateIso: String, dailyHours: Int) -> Unit,
    onToggleTask: (RevisionTask) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var examDateIso by remember(plan?.examDate) { mutableStateOf(plan?.examDate.orEmpty()) }
    var dailyHours by remember(plan?.dailyHours) { mutableIntStateOf(plan?.dailyHours ?: 2) }
    var showDatePicker by remember { mutableStateOf(false) }

    val isLoading = plannerState is AiTaskState.Loading

    if (showDatePicker) {
        val defaultMillis = System.currentTimeMillis() + 14L * 24L * 60L * 60L * 1000L
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = defaultMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            examDateIso = sdf.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Revision Planner",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Builds a realistic daily plan prioritizing weak quiz topics and unfinished lecture chapters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Final Examination Date", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pick_exam_date_button")
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = examDateIso.ifBlank { "Select target exam date" },
                                fontFamily = if (examDateIso.isNotBlank()) MonoFontFamily else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Daily Study Budget", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(1, 2, 3, 4, 6).forEach { hrs ->
                                FilterChip(
                                    selected = dailyHours == hrs,
                                    onClick = { dailyHours = hrs },
                                    label = { Text("${hrs}h / day") },
                                    modifier = Modifier.testTag("planner_hours_$hrs")
                                )
                            }
                        }
                    }

                    if (plannerState is AiTaskState.Error) {
                        ErrorBanner(message = plannerState.message)
                    }

                    Button(
                        onClick = { onGeneratePlan(examDateIso, dailyHours) },
                        enabled = !isLoading && examDateIso.isNotBlank(),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("build_plan_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Scheduling...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.build_revision_plan))
                        }
                    }
                }
            }
        }

        if (plan == null) {
            item {
                EmptyStateCard(
                    title = "No schedule yet",
                    description = "Pick your exam date above after uploading a PDF or completing a quiz, and Gemini will prioritize your highest-impact chapters.",
                    icon = Icons.Outlined.CalendarMonth
                )
            }
        } else {
            val doneCount = plan.tasks.count { it.completed }
            val progress = if (plan.tasks.isNotEmpty()) doneCount.toFloat() / plan.tasks.size else 0f

            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Schedule Through ${plan.examDate}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "$doneCount of ${plan.tasks.size} study blocks completed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${(progress * 100).toInt()}%",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                                monospace = true
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }

            items(plan.tasks, key = { it.id }) { task ->
                val priorityColor = when (task.priority) {
                    TaskPriority.HIGH -> semantic.danger
                    TaskPriority.MEDIUM -> semantic.warning
                    TaskPriority.REVIEW -> MaterialTheme.colorScheme.primary
                }
                val priorityBg = when (task.priority) {
                    TaskPriority.HIGH -> semantic.dangerContainer
                    TaskPriority.MEDIUM -> semantic.warningContainer
                    TaskPriority.REVIEW -> MaterialTheme.colorScheme.primaryContainer
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (task.completed) {
                        semantic.successContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (task.completed) semantic.success.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onToggleTask(task) }
                        .testTag("planner_task_${task.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (task.completed) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Outlined.Circle
                            },
                            contentDescription = if (task.completed) "Completed" else "Mark complete",
                            tint = if (task.completed) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(24.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${task.date} • ${task.estimatedMinutes}m",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatusPill(
                                    text = task.priority.displayName,
                                    containerColor = priorityBg,
                                    contentColor = priorityColor
                                )
                            }
                            Text(
                                text = task.topic,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else null
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${task.subject} — ${task.chapter} • ${task.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
