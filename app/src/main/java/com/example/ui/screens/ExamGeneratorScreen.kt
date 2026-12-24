package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiTaskState
import com.example.data.ExamMode
import com.example.data.UploadedDocument
import com.example.ui.ExamSessionState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimer
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun ExamGeneratorScreen(
    documents: List<UploadedDocument>,
    presetWeakTopics: List<String>,
    examState: AiTaskState,
    session: ExamSessionState,
    onStartExam: (UploadedDocument, ExamMode, Int, Int, List<String>) -> Unit,
    onSelectAnswer: (String, Int) -> Unit,
    onSubmitExam: () -> Unit,
    onResetExam: () -> Unit,
    onNavigateToPdfs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var selectedDocId by remember(documents) { mutableStateOf(documents.firstOrNull()?.id.orEmpty()) }
    var mode by remember {
        mutableStateOf(if (presetWeakTopics.isNotEmpty()) ExamMode.WEAK_AREA_DRILL else ExamMode.TOPIC_QUIZ)
    }
    var selectedTopic by remember { mutableStateOf("") }
    var questionCount by remember { mutableIntStateOf(5) }
    var examMinutes by remember { mutableIntStateOf(15) }
    var showDocMenu by remember { mutableStateOf(false) }
    var showTopicMenu by remember { mutableStateOf(false) }

    LaunchedEffect(presetWeakTopics) {
        if (presetWeakTopics.isNotEmpty()) {
            mode = ExamMode.WEAK_AREA_DRILL
        }
    }

    val activeDoc = documents.firstOrNull { it.id == selectedDocId } ?: documents.firstOrNull()
    val isGenerating = examState is AiTaskState.Loading

    if (documents.isEmpty() && session.questions.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            EmptyStateCard(
                title = "Upload a Lecture PDF First",
                description = "The Smart Exam Generator crafts 4-option university MCQs strictly grounded in your uploaded modules.",
                icon = Icons.Outlined.FactCheck,
                action = {
                    Button(
                        onClick = onNavigateToPdfs,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("exam_go_to_pdfs_button")
                    ) {
                        Text("Go to Lecture PDFs")
                    }
                }
            )
        }
        return
    }

    if (session.questions.isEmpty()) {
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
                                text = "Smart Exam Generator",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Test deep conceptual mastery with topic quizzes or timed full exam simulations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (presetWeakTopics.isNotEmpty()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = semantic.warningContainer,
                                border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Weak-Area Drill: ${presetWeakTopics.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = semantic.warning,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Module picker
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Source Lecture Module", style = MaterialTheme.typography.labelLarge)
                            Box {
                                OutlinedButton(
                                    onClick = { showDocMenu = true },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("exam_doc_selector")
                                ) {
                                    Text(
                                        text = activeDoc?.let { "${it.subject} — ${it.fileName}" }
                                            ?: "Select module",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showDocMenu,
                                    onDismissRequest = { showDocMenu = false }
                                ) {
                                    documents.forEach { doc ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(doc.subject, fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        doc.fileName,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            },
                                            onClick = {
                                                selectedDocId = doc.id
                                                selectedTopic = ""
                                                showDocMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Mode selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Assessment Mode", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = mode == ExamMode.TOPIC_QUIZ,
                                    onClick = { mode = ExamMode.TOPIC_QUIZ },
                                    label = { Text("Topic Quiz") },
                                    modifier = Modifier.testTag("exam_mode_quiz")
                                )
                                FilterChip(
                                    selected = mode == ExamMode.FULL_EXAM,
                                    onClick = { mode = ExamMode.FULL_EXAM },
                                    label = { Text("Timed Full Exam") },
                                    modifier = Modifier.testTag("exam_mode_full")
                                )
                                if (presetWeakTopics.isNotEmpty()) {
                                    FilterChip(
                                        selected = mode == ExamMode.WEAK_AREA_DRILL,
                                        onClick = { mode = ExamMode.WEAK_AREA_DRILL },
                                        label = { Text("Weak-Area Drill") },
                                        modifier = Modifier.testTag("exam_mode_drill")
                                    )
                                }
                            }
                        }

                        // Topic selector (only for topic quiz)
                        if (mode == ExamMode.TOPIC_QUIZ && activeDoc != null && activeDoc.topics.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Chapter / Topic Focus", style = MaterialTheme.typography.labelLarge)
                                Box {
                                    OutlinedButton(
                                        onClick = { showTopicMenu = true },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("exam_topic_selector")
                                    ) {
                                        Text(
                                            text = selectedTopic.ifBlank { "All Topics in Module" },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showTopicMenu,
                                        onDismissRequest = { showTopicMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("All Topics in Module") },
                                            onClick = {
                                                selectedTopic = ""
                                                showTopicMenu = false
                                            }
                                        )
                                        activeDoc.topics.forEach { topic ->
                                            DropdownMenuItem(
                                                text = { Text("#${topic.order} ${topic.chapterTitle}") },
                                                onClick = {
                                                    selectedTopic = topic.chapterTitle
                                                    showTopicMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Question count
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Number of Questions", style = MaterialTheme.typography.labelLarge)
                            val options = if (mode == ExamMode.FULL_EXAM) listOf(10, 15, 20) else listOf(5, 10, 15)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                options.forEach { count ->
                                    val effectiveSelected = if (mode == ExamMode.FULL_EXAM && questionCount < 10) {
                                        count == 10
                                    } else {
                                        questionCount == count
                                    }
                                    FilterChip(
                                        selected = effectiveSelected,
                                        onClick = { questionCount = count },
                                        label = {
                                            Text(
                                                text = "$count Qs",
                                                fontFamily = MonoFontFamily
                                            )
                                        },
                                        modifier = Modifier.testTag("exam_count_$count")
                                    )
                                }
                            }
                        }

                        // Timer selection
                        if (mode == ExamMode.FULL_EXAM) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Countdown Timer", style = MaterialTheme.typography.labelLarge)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(10, 15, 25, 40).forEach { mins ->
                                        FilterChip(
                                            selected = examMinutes == mins,
                                            onClick = { examMinutes = mins },
                                            label = {
                                                Text(
                                                    text = "${mins}m",
                                                    fontFamily = MonoFontFamily
                                                )
                                            },
                                            modifier = Modifier.testTag("exam_timer_$mins")
                                        )
                                    }
                                }
                            }
                        }

                        if (examState is AiTaskState.Error) {
                            ErrorBanner(message = examState.message)
                        }

                        Button(
                            onClick = {
                                val doc = activeDoc ?: return@Button
                                val focus = when {
                                    mode == ExamMode.WEAK_AREA_DRILL && presetWeakTopics.isNotEmpty() -> presetWeakTopics
                                    mode == ExamMode.TOPIC_QUIZ && selectedTopic.isNotBlank() -> listOf(selectedTopic)
                                    else -> emptyList()
                                }
                                onStartExam(doc, mode, questionCount, examMinutes, focus)
                            },
                            enabled = activeDoc != null && !isGenerating,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("start_exam_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Generating Questions...")
                            } else {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (mode == ExamMode.FULL_EXAM) "Start Timed Exam" else "Start Practice Quiz"
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Active quiz / graded review
        Column(modifier = modifier.fillMaxSize()) {
            // Sticky status header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.subject,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Answered ${session.selectedAnswers.size} of ${session.questions.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (session.mode == ExamMode.FULL_EXAM && !session.submitted) {
                            val urgent = session.secondsLeft < 60
                            StatusPill(
                                text = formatTimer(session.secondsLeft),
                                containerColor = if (urgent) semantic.dangerContainer else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (urgent) semantic.danger else MaterialTheme.colorScheme.primary,
                                icon = Icons.Outlined.Timer,
                                monospace = true
                            )
                        } else if (session.submitted) {
                            StatusPill(
                                text = "${session.lastScore}/${session.questions.size} (${session.lastPercentage}%)",
                                containerColor = when {
                                    session.lastPercentage >= 75 -> semantic.successContainer
                                    session.lastPercentage >= 50 -> semantic.warningContainer
                                    else -> semantic.dangerContainer
                                },
                                contentColor = when {
                                    session.lastPercentage >= 75 -> semantic.success
                                    session.lastPercentage >= 50 -> semantic.warning
                                    else -> semantic.danger
                                },
                                monospace = true
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = {
                            if (session.questions.isNotEmpty()) {
                                session.selectedAnswers.size.toFloat() / session.questions.size
                            } else 0f
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    if (session.submitted) {
                        OutlinedButton(
                            onClick = onResetExam,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("new_assessment_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start New Assessment")
                        }
                    } else {
                        Button(
                            onClick = onSubmitExam,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_exam_button")
                        ) {
                            Text(stringResource(R.string.submit_answers))
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(session.questions, key = { _, q -> q.id }) { idx, q ->
                    val chosen = session.selectedAnswers[q.id]
                    Surface(
                        shape = MaterialTheme.shapes.large,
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
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Q${idx + 1} • ${q.topic}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    text = q.sourceReference.ifBlank { q.chapter },
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    monospace = true
                                )
                            }

                            Text(
                                text = q.question,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                q.options.forEachIndexed { optIdx, optionText ->
                                    val isChosen = chosen == optIdx
                                    val isCorrect = q.correctIndex == optIdx
                                    val bgColor = when {
                                        !session.submitted && isChosen -> MaterialTheme.colorScheme.primaryContainer
                                        session.submitted && isCorrect -> semantic.successContainer
                                        session.submitted && isChosen && !isCorrect -> semantic.dangerContainer
                                        else -> MaterialTheme.colorScheme.background
                                    }
                                    val borderColor = when {
                                        !session.submitted && isChosen -> MaterialTheme.colorScheme.primary
                                        session.submitted && isCorrect -> semantic.success
                                        session.submitted && isChosen && !isCorrect -> semantic.danger
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                    val label = ('A' + optIdx).toString()

                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = bgColor,
                                        border = BorderStroke(
                                            width = if (isChosen || (session.submitted && isCorrect)) 1.5.dp else 1.dp,
                                            color = borderColor
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable(enabled = !session.submitted) {
                                                onSelectAnswer(q.id, optIdx)
                                            }
                                            .testTag("exam_q${idx}_opt_$optIdx")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "$label.",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = optionText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (session.submitted && isCorrect) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Correct answer",
                                                    tint = semantic.success,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else if (session.submitted && isChosen) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Cancel,
                                                    contentDescription = "Incorrect answer",
                                                    tint = semantic.danger,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (session.submitted) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Explanation: ${q.explanation}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
