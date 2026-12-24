package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiTaskState
import com.example.data.PdfTopic
import com.example.data.UploadedDocument
import com.example.ui.PdfStudyPanelState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FormattedStudyText
import com.example.ui.components.PdfPageViewerDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.formatFileSize
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun PdfAssistantScreen(
    documents: List<UploadedDocument>,
    panelState: PdfStudyPanelState,
    onUploadPdf: (Uri, String) -> Unit,
    onSelectDocument: (String) -> Unit,
    onExplainTopic: (UploadedDocument, PdfTopic?, String?) -> Unit,
    onToggleTopicCompleted: (UploadedDocument, Int) -> Unit,
    onDeleteDocument: (UploadedDocument) -> Unit,
    onRenderPage: suspend (String, Int) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var subjectInput by remember { mutableStateOf("") }
    var customQuery by remember { mutableStateOf("") }
    var showDocPicker by remember { mutableStateOf(false) }
    var previewDoc by remember { mutableStateOf<UploadedDocument?>(null) }

    val activeDoc = documents.firstOrNull { it.id == panelState.selectedDocId }
        ?: documents.firstOrNull()

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onUploadPdf(uri, subjectInput)
            subjectInput = ""
        }
    }

    val isUploading = panelState.uploadState is AiTaskState.Loading
    val isExplaining = panelState.explainState is AiTaskState.Loading

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Upload card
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
                        text = "PDF Learning Assistant",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Upload lecture PDFs (up to 10 MB). Chapters are indexed in original order and strictly grounded with page references.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = subjectInput,
                        onValueChange = { subjectInput = it },
                        label = { Text("Course / Subject (optional)") },
                        placeholder = { Text("e.g., Linear Algebra, Biology 201") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_subject_input")
                    )
                    Button(
                        onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                        enabled = !isUploading,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("upload_pdf_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Analyzing PDF with Gemini...")
                        } else {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.upload_lecture_pdf))
                        }
                    }
                    if (panelState.uploadState is AiTaskState.Error) {
                        ErrorBanner(message = panelState.uploadState.message)
                    }
                }
            }
        }

        if (documents.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No lecture modules yet",
                    description = "Pick a PDF lecture handout or textbook chapter to browse its structure, preview pages offline, and ask grounded questions.",
                    imageRes = R.drawable.img_empty_lectures_1798057708685
                )
            }
        } else if (activeDoc != null) {
            // Active document bar
            item {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showDocPicker = true },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pdf_module_selector")
                                ) {
                                    Text(
                                        text = "${activeDoc.subject} — ${activeDoc.fileName}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showDocPicker,
                                    onDismissRequest = { showDocPicker = false }
                                ) {
                                    documents.forEach { doc ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(doc.subject, fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        "${doc.fileName} (${doc.totalPages}p)",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            },
                                            onClick = {
                                                onSelectDocument(doc.id)
                                                showDocPicker = false
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { onDeleteDocument(activeDoc) },
                                modifier = Modifier.testTag("delete_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete lecture module",
                                    tint = semantic.danger
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = "${activeDoc.totalPages} pages",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                monospace = true
                            )
                            StatusPill(
                                text = formatFileSize(activeDoc.fileSizeBytes),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                monospace = true
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            OutlinedButton(
                                onClick = { previewDoc = activeDoc },
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.testTag("preview_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Preview")
                            }
                        }
                    }
                }
            }

            // Grounded Explanation panel
            item {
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
                        Text(
                            text = panelState.selectedTopic?.chapterTitle ?: "Ask About This Module",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customQuery,
                                onValueChange = { customQuery = it },
                                placeholder = { Text("Ask a specific question...") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pdf_custom_query_input")
                            )
                            Button(
                                onClick = {
                                    val q = customQuery.trim()
                                    if (q.isNotEmpty()) {
                                        onExplainTopic(activeDoc, panelState.selectedTopic, q)
                                        customQuery = ""
                                    }
                                },
                                enabled = !isExplaining && customQuery.isNotBlank(),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("ask_pdf_button")
                            ) {
                                Text("Ask")
                            }
                        }

                        val displayAnswer = panelState.streamingExplanation.ifBlank { panelState.explanation }
                        if (isExplaining && displayAnswer.isBlank()) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Reading module pages & building grounded explanation...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (panelState.explainState is AiTaskState.Error) {
                            ErrorBanner(message = panelState.explainState.message)
                        } else if (displayAnswer.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.background,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FormattedStudyText(
                                    markdown = displayAnswer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Tap any chapter below to explain it strictly from your lecture notes with page references.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Section list header
            item {
                val doneCount = activeDoc.topics.count { it.completed }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Module Sequence (${activeDoc.topics.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    StatusPill(
                        text = "$doneCount/${activeDoc.topics.size} studied",
                        containerColor = semantic.successContainer,
                        contentColor = semantic.success,
                        monospace = true
                    )
                }
            }

            items(activeDoc.topics, key = { "${activeDoc.id}_${it.order}" }) { topic ->
                val isSelected = panelState.selectedTopic?.order == topic.order
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onExplainTopic(activeDoc, topic, null) }
                        .testTag("pdf_topic_${topic.order}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${topic.order} • ${topic.pageRange}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = topic.chapterTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = topic.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onToggleTopicCompleted(activeDoc, topic.order) },
                                modifier = Modifier.testTag("toggle_topic_${topic.order}")
                            ) {
                                Icon(
                                    imageVector = if (topic.completed) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Outlined.Circle
                                    },
                                    contentDescription = if (topic.completed) "Mark unstudied" else "Mark studied",
                                    tint = if (topic.completed) {
                                        semantic.success
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }

                        if (topic.keyTerms.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                topic.keyTerms.forEach { term ->
                                    StatusPill(
                                        text = term,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Tap to explain with page citations",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (previewDoc != null) {
        PdfPageViewerDialog(
            document = previewDoc!!,
            onRenderPage = onRenderPage,
            onDismiss = { previewDoc = null }
        )
    }
}
