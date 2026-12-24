package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val subject: String,
    val fileSizeBytes: Long,
    val totalPages: Int,
    val localPdfPath: String,
    val topicsJson: String,
    val uploadedAt: Long
) {
    fun toDomain(): UploadedDocument = UploadedDocument(
        id = id,
        fileName = fileName,
        subject = subject,
        fileSizeBytes = fileSizeBytes,
        totalPages = totalPages,
        localPdfPath = localPdfPath,
        topics = parseTopicsJson(topicsJson),
        uploadedAt = uploadedAt
    )
}

@Entity(tableName = "tutor_messages")
data class TutorMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val content: String,
    val documentName: String?,
    val createdAt: Long
) {
    fun toDomain(): TutorMessage = TutorMessage(
        id = id,
        role = role,
        content = content,
        documentName = documentName,
        createdAt = createdAt
    )
}

@Entity(tableName = "exam_attempts")
data class ExamAttemptEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val documentName: String,
    val subject: String,
    val mode: String,
    val questionsJson: String,
    val selectedAnswersJson: String,
    val score: Int,
    val total: Int,
    val percentage: Int,
    val durationSeconds: Int,
    val completedAt: Long
) {
    fun toDomain(): ExamAttempt = ExamAttempt(
        id = id,
        documentId = documentId,
        documentName = documentName,
        subject = subject,
        mode = ExamMode.entries.firstOrNull { it.wireName == mode } ?: ExamMode.TOPIC_QUIZ,
        questions = parseQuestionsJson(questionsJson),
        selectedAnswers = parseAnswersJson(selectedAnswersJson),
        score = score,
        total = total,
        percentage = percentage,
        durationSeconds = durationSeconds,
        completedAt = completedAt
    )
}

@Entity(tableName = "revision_plan_meta")
data class RevisionPlanMetaEntity(
    @PrimaryKey val id: Int = 1,
    val examDate: String,
    val dailyHours: Int,
    val generatedAt: Long
)

@Entity(tableName = "revision_tasks")
data class RevisionTaskEntity(
    @PrimaryKey val id: String,
    val sortOrder: Int,
    val date: String,
    val dayLabel: String,
    val subject: String,
    val topic: String,
    val chapter: String,
    val priority: String,
    val estimatedMinutes: Int,
    val reason: String,
    val completed: Boolean
) {
    fun toDomain(): RevisionTask = RevisionTask(
        id = id,
        date = date,
        dayLabel = dayLabel,
        subject = subject,
        topic = topic,
        chapter = chapter,
        priority = TaskPriority.entries.firstOrNull {
            it.displayName.equals(priority, ignoreCase = true)
        } ?: TaskPriority.MEDIUM,
        estimatedMinutes = estimatedMinutes,
        reason = reason,
        completed = completed
    )
}

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val detail: String,
    val timestamp: Long
) {
    fun toDomain(): LearningActivity = LearningActivity(
        id = id,
        type = type,
        title = title,
        detail = detail,
        timestamp = timestamp
    )
}

fun encodeTopicsJson(topics: List<PdfTopic>): String {
    val array = JSONArray()
    topics.forEach { topic ->
        val terms = JSONArray()
        topic.keyTerms.forEach { terms.put(it) }
        array.put(
            JSONObject()
                .put("order", topic.order)
                .put("chapterTitle", topic.chapterTitle)
                .put("summary", topic.summary)
                .put("keyTerms", terms)
                .put("pageRange", topic.pageRange)
                .put("completed", topic.completed)
        )
    }
    return array.toString()
}

fun parseTopicsJson(raw: String): List<PdfTopic> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val termsArr = obj.optJSONArray("keyTerms") ?: JSONArray()
            val terms = (0 until termsArr.length()).mapNotNull { idx ->
                termsArr.optString(idx).takeIf { it.isNotBlank() }
            }
            PdfTopic(
                order = obj.optInt("order", i + 1),
                chapterTitle = obj.optString("chapterTitle", "Section ${i + 1}"),
                summary = obj.optString("summary", ""),
                keyTerms = terms,
                pageRange = obj.optString("pageRange", "p. 1"),
                completed = obj.optBoolean("completed", false)
            )
        }
    }.getOrDefault(emptyList())
}

fun encodeQuestionsJson(questions: List<ExamQuestion>): String {
    val array = JSONArray()
    questions.forEach { q ->
        val opts = JSONArray()
        q.options.forEach { opts.put(it) }
        array.put(
            JSONObject()
                .put("id", q.id)
                .put("question", q.question)
                .put("options", opts)
                .put("correctIndex", q.correctIndex)
                .put("explanation", q.explanation)
                .put("topic", q.topic)
                .put("chapter", q.chapter)
                .put("sourceReference", q.sourceReference)
        )
    }
    return array.toString()
}

fun parseQuestionsJson(raw: String): List<ExamQuestion> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val optsArr = obj.optJSONArray("options") ?: return@mapNotNull null
            val opts = (0 until optsArr.length()).map { optsArr.optString(it) }
            if (opts.size != 4) return@mapNotNull null
            ExamQuestion(
                id = obj.optString("id", "q-$i"),
                question = obj.optString("question"),
                options = opts,
                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, 3),
                explanation = obj.optString("explanation"),
                topic = obj.optString("topic", "General"),
                chapter = obj.optString("chapter", "Module"),
                sourceReference = obj.optString("sourceReference", "")
            )
        }
    }.getOrDefault(emptyList())
}

fun encodeAnswersJson(answers: Map<String, Int>): String {
    val obj = JSONObject()
    answers.forEach { (key, value) -> obj.put(key, value) }
    return obj.toString()
}

fun parseAnswersJson(raw: String): Map<String, Int> {
    if (raw.isBlank()) return emptyMap()
    return runCatching {
        val obj = JSONObject(raw)
        buildMap {
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                put(key, obj.optInt(key, -1))
            }
        }
    }.getOrDefault(emptyMap())
}
