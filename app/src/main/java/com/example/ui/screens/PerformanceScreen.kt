package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExamAttempt
import com.example.data.TopicStatus
import com.example.data.UniMasterRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun PerformanceScreen(
    attempts: List<ExamAttempt>,
    onPracticeWeakTopics: (List<String>) -> Unit,
    onNavigateToExams: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current

    if (attempts.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            EmptyStateCard(
                title = "No Quiz Analytics Yet",
                description = "Complete a practice quiz or timed exam simulation to detect your strongest and weakest chapters automatically.",
                icon = Icons.Outlined.BarChart,
                action = {
                    Button(
                        onClick = onNavigateToExams,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("perf_go_to_exams_button")
                    ) {
                        Text("Open Exam Generator")
                    }
                }
            )
        }
        return
    }

    val topicStats = UniMasterRepository.computeTopicPerformance(attempts)
    val weakTopics = topicStats.filter { it.status == TopicStatus.WEAK }
    val reviewTopics = topicStats.filter { it.status == TopicStatus.REVIEW }
    val strongTopics = topicStats.filter { it.status == TopicStatus.STRONG }
    val overallAvg = kotlin.math.round(attempts.map { it.percentage }.average()).toInt()
    val recommended = (weakTopics + reviewTopics).take(5)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // KPI tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricSummaryTile(
                    label = "Average",
                    value = "$overallAvg%",
                    subtitle = "${attempts.size} quiz${if (attempts.size == 1) "" else "zes"}",
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricSummaryTile(
                    label = "Weak",
                    value = "${weakTopics.size}",
                    subtitle = "< 50%",
                    valueColor = semantic.danger,
                    modifier = Modifier.weight(1f)
                )
                MetricSummaryTile(
                    label = "Mastered",
                    value = "${strongTopics.size}",
                    subtitle = "≥ 75%",
                    valueColor = semantic.success,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Action banner
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Knowledge Gap Detector",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Topics ranked from lowest to highest accuracy across all your completed assessments.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (recommended.isNotEmpty()) {
                        Button(
                            onClick = { onPracticeWeakTopics(recommended.map { it.topic }) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("practice_weak_topics_button")
                        ) {
                            Icon(Icons.Rounded.TrackChanges, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.practice_weak_topics))
                        }
                    }
                }
            }
        }

        items(topicStats, key = { "${it.subject}_${it.topic}" }) { stat ->
            val accent = when (stat.status) {
                TopicStatus.STRONG -> semantic.success
                TopicStatus.REVIEW -> semantic.warning
                TopicStatus.WEAK -> semantic.danger
            }
            val bg = when (stat.status) {
                TopicStatus.STRONG -> semantic.successContainer
                TopicStatus.REVIEW -> semantic.warningContainer
                TopicStatus.WEAK -> semantic.dangerContainer
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stat.topic,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${stat.subject} • ${stat.chapter} (${stat.correct}/${stat.total})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            text = "${stat.accuracy}%",
                            containerColor = bg,
                            contentColor = accent,
                            icon = if (stat.status == TopicStatus.STRONG) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.WarningAmber
                            },
                            monospace = true
                        )
                    }
                    LinearProgressIndicator(
                        progress = { stat.accuracy / 100f },
                        color = accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricSummaryTile(
    label: String,
    value: String,
    subtitle: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
