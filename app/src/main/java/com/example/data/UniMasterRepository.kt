package com.example.data

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class UniMasterRepository(
    private val dao: UniMasterDao,
    private val preferencesStore: PreferencesStore,
    private val pdfStorageManager: PdfStorageManager
) {
    val profileFlow: Flow<StudentProfile?> = preferencesStore.profileFlow
    val themeModeFlow: Flow<ThemeMode> = preferencesStore.themeModeFlow

    val documentsFlow: Flow<List<UploadedDocument>> =
        dao.observeDocuments().map { list -> list.map { it.toDomain() } }

    val tutorMessagesFlow: Flow<List<TutorMessage>> =
        dao.observeTutorMessages().map { list -> list.map { it.toDomain() } }

    val examAttemptsFlow: Flow<List<ExamAttempt>> =
        dao.observeExamAttempts().map { list -> list.map { it.toDomain() } }

    val revisionPlanFlow: Flow<RevisionPlan?> =
        combine(dao.observeRevisionPlanMeta(), dao.observeRevisionTasks()) { meta, tasks ->
            meta?.let {
                RevisionPlan(
                    examDate = it.examDate,
                    dailyHours = it.dailyHours,
                    generatedAt = it.generatedAt,
                    tasks = tasks.map { task -> task.toDomain() }
                )
            }
        }

    val activitiesFlow: Flow<List<LearningActivity>> =
        dao.observeActivities().map { list -> list.map { it.toDomain() } }

    suspend fun saveProfile(profile: StudentProfile?) {
        preferencesStore.saveProfile(profile)
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        preferencesStore.saveThemeMode(mode)
    }

    suspend fun importPdf(uri: Uri, docId: String = UUID.randomUUID().toString()): ImportedPdfFile =
        pdfStorageManager.importPdf(uri, docId)

    suspend fun readPdfBytes(localPath: String): ByteArray =
        pdfStorageManager.readPdfBytes(localPath)

    suspend fun renderPdfPage(localPath: String, pageIndex: Int) =
        pdfStorageManager.renderPageBitmap(localPath, pageIndex)

    suspend fun deleteTempPdf(localPath: String) =
        pdfStorageManager.deletePdfFile(localPath)

    suspend fun saveDocument(doc: UploadedDocument) {
        dao.insertDocument(
            DocumentEntity(
                id = doc.id,
                fileName = doc.fileName,
                subject = doc.subject,
                fileSizeBytes = doc.fileSizeBytes,
                totalPages = doc.totalPages,
                localPdfPath = doc.localPdfPath,
                topicsJson = encodeTopicsJson(doc.topics),
                uploadedAt = doc.uploadedAt
            )
        )
    }

    suspend fun toggleTopicCompleted(doc: UploadedDocument, order: Int) {
        val updatedTopics = doc.topics.map {
            if (it.order == order) it.copy(completed = !it.completed) else it
        }
        dao.updateDocumentTopics(doc.id, encodeTopicsJson(updatedTopics))
    }

    suspend fun deleteDocument(doc: UploadedDocument) {
        dao.deleteDocument(doc.id)
        pdfStorageManager.deletePdfFile(doc.localPdfPath)
    }

    suspend fun addTutorMessage(message: TutorMessage) {
        dao.insertTutorMessage(
            TutorMessageEntity(
                id = message.id,
                role = message.role,
                content = message.content,
                documentName = message.documentName,
                createdAt = message.createdAt
            )
        )
    }

    suspend fun clearTutorMessages() {
        dao.clearTutorMessages()
    }

    suspend fun saveExamAttempt(attempt: ExamAttempt) {
        dao.insertExamAttempt(
            ExamAttemptEntity(
                id = attempt.id,
                documentId = attempt.documentId,
                documentName = attempt.documentName,
                subject = attempt.subject,
                mode = attempt.mode.wireName,
                questionsJson = encodeQuestionsJson(attempt.questions),
                selectedAnswersJson = encodeAnswersJson(attempt.selectedAnswers),
                score = attempt.score,
                total = attempt.total,
                percentage = attempt.percentage,
                durationSeconds = attempt.durationSeconds,
                completedAt = attempt.completedAt
            )
        )
    }

    suspend fun saveRevisionPlan(plan: RevisionPlan) {
        val meta = RevisionPlanMetaEntity(
            id = 1,
            examDate = plan.examDate,
            dailyHours = plan.dailyHours,
            generatedAt = plan.generatedAt
        )
        val entities = plan.tasks.mapIndexed { idx, task ->
            RevisionTaskEntity(
                id = task.id,
                sortOrder = idx,
                date = task.date,
                dayLabel = task.dayLabel,
                subject = task.subject,
                topic = task.topic,
                chapter = task.chapter,
                priority = task.priority.displayName,
                estimatedMinutes = task.estimatedMinutes,
                reason = task.reason,
                completed = task.completed
            )
        }
        dao.replaceRevisionPlan(meta, entities)
    }

    suspend fun setRevisionTaskCompleted(taskId: String, completed: Boolean) {
        dao.setRevisionTaskCompleted(taskId, completed)
    }

    suspend fun logActivity(type: String, title: String, detail: String) {
        dao.insertActivity(
            ActivityEntity(
                id = UUID.randomUUID().toString(),
                type = type,
                title = title,
                detail = detail,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    companion object {
        fun computeTopicPerformance(attempts: List<ExamAttempt>): List<TopicPerformance> {
            data class Acc(
                val topic: String,
                val chapter: String,
                val subject: String,
                var correct: Int = 0,
                var total: Int = 0
            )

            val map = linkedMapOf<String, Acc>()
            for (attempt in attempts) {
                for (q in attempt.questions) {
                    val key = "${attempt.subject}::${q.topic}"
                    val acc = map.getOrPut(key) {
                        Acc(
                            topic = q.topic,
                            chapter = q.chapter.ifBlank { "General" },
                            subject = attempt.subject.ifBlank { attempt.documentName }
                        )
                    }
                    acc.total += 1
                    if (attempt.selectedAnswers[q.id] == q.correctIndex) {
                        acc.correct += 1
                    }
                }
            }

            return map.values.map { entry ->
                val accuracy = if (entry.total > 0) {
                    kotlin.math.round((entry.correct.toDouble() / entry.total) * 100).toInt()
                } else 0
                val status = when {
                    accuracy >= 75 -> TopicStatus.STRONG
                    accuracy >= 50 -> TopicStatus.REVIEW
                    else -> TopicStatus.WEAK
                }
                TopicPerformance(
                    topic = entry.topic,
                    chapter = entry.chapter,
                    subject = entry.subject,
                    correct = entry.correct,
                    total = entry.total,
                    accuracy = accuracy,
                    status = status
                )
            }.sortedBy { it.accuracy }
        }
    }
}
