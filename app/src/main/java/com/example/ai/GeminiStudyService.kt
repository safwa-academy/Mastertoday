package com.example.ai

import android.util.Log
import com.example.data.AcademicLevel
import com.example.data.ExamMode
import com.example.data.ExamQuestion
import com.example.data.PdfTopic
import com.example.data.RevisionPlan
import com.example.data.RevisionTask
import com.example.data.TaskPriority
import com.example.data.TopicPerformance
import com.example.data.TutorMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiStudyService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ParsedPdfOutline(
    val detectedSubject: String,
    val topics: List<PdfTopic>
)

class GeminiStudyService {

    private val outlineSchema = Schema.obj(
        properties = mapOf(
            "detectedSubject" to Schema.string(description = "Course or subject title inferred from the document"),
            "topics" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "order" to Schema.integer(description = "Sequential chapter/section order starting from 1"),
                        "chapterTitle" to Schema.string(description = "Original heading/title preserved from the document"),
                        "summary" to Schema.string(description = "Concise 1-2 sentence academic summary"),
                        "keyTerms" to Schema.array(
                            items = Schema.string(),
                            description = "Up to 5 exact technical terms from the section"
                        ),
                        "pageRange" to Schema.string(description = "Page range such as 'p. 1-3'")
                    )
                ),
                description = "Sequential chapters and sections extracted strictly from the PDF"
            )
        )
    )

    private val examSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Rigorous university-level MCQ prompt"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 distinct answer choices"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the correct option"),
                        "explanation" to Schema.string(description = "Clear explanation citing the underlying concept"),
                        "topic" to Schema.string(description = "Specific topic label"),
                        "chapter" to Schema.string(description = "Chapter or section title"),
                        "sourceReference" to Schema.string(description = "Page reference such as 'Page 4'")
                    )
                )
            )
        )
    )

    private val plannerSchema = Schema.obj(
        properties = mapOf(
            "tasks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "date" to Schema.string(description = "ISO date YYYY-MM-DD between today and exam date"),
                        "dayLabel" to Schema.string(description = "Short friendly day label such as 'Day 1 - Wed'"),
                        "subject" to Schema.string(description = "Course or subject name"),
                        "topic" to Schema.string(description = "Specific topic to study"),
                        "chapter" to Schema.string(description = "Chapter or section label"),
                        "priority" to Schema.enumeration(
                            values = listOf("High", "Medium", "Review"),
                            description = "Priority level"
                        ),
                        "estimatedMinutes" to Schema.integer(description = "Estimated study block length in minutes"),
                        "reason" to Schema.string(description = "Why this task is scheduled here")
                    )
                )
            )
        )
    )

    private val outlineSystemInstruction = content {
        text(
            "You are an academic document indexer. Extract sequential topics/chapters strictly from the supplied PDF lecture module. Preserve original headings, technical terminology, and order. Never invent topics not present in the PDF."
        )
    }

    private val examSystemInstruction = content {
        text(
            "You are a university examination setter. Generate rigorous 4-option multiple-choice questions strictly grounded in the lecture PDF, preserving original terminology. Each question must have exactly 4 options, a valid correctIndex (0-3), an explanation, topic, chapter, and page sourceReference."
        )
    }

    private val plannerSystemInstruction = content {
        text(
            "You are an academic study coach. Build a realistic, balanced daily exam revision schedule prioritizing weak areas (<50% quiz accuracy) and unfinished chapters early, spacing out mastered topics for review."
        )
    }

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstructionText) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryOutlineModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, outlineSchema, outlineSystemInstruction, 4096)
    }
    private val fallbackOutlineModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, outlineSchema, outlineSystemInstruction, 4096)
    }

    private val primaryExamModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, examSchema, examSystemInstruction, 8192)
    }
    private val fallbackExamModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, examSchema, examSystemInstruction, 8192)
    }

    private val primaryPlannerModel by lazy {
        createJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, plannerSchema, plannerSystemInstruction, 8192)
    }
    private val fallbackPlannerModel by lazy {
        createJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, plannerSchema, plannerSystemInstruction, 8192)
    }

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        instruction: Content,
        tokenBudget: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = instruction,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = tokenBudget
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamTutorReply(
        question: String,
        level: AcademicLevel,
        history: List<TutorMessage>,
        pdfBytes: ByteArray? = null,
        pdfFileName: String? = null,
        selectedTopic: String? = null,
        onPartial: (String) -> Unit
    ): String {
        val baseInstruction = buildString {
            append(
                """
                You are UniMaster AI Academic Tutor, helping a university student (${level.displayName}) deeply understand concepts for final examinations rather than memorizing answers.

                Teaching guidelines:
                - Explain in clear, simple English, broken down step by step.
                - Adapt depth appropriately to "${level.displayName}".
                - Include practical examples, intuitive analogies, and at least one real-life case study when explaining a core concept.
                - Keep formatting clean with concise headings and bullet points. Do not use excessive markdown symbols.
                - End with one short check-for-understanding question.
                """.trimIndent()
            )
            if (pdfBytes != null && !pdfFileName.isNullOrBlank()) {
                append("\n\n")
                append(
                    """
                    STRICT DOCUMENT GROUNDING MODE (Active Lecture Module: "$pdfFileName"):
                    - Preserve original terminology, symbols, definitions, and sequence from the uploaded PDF.
                    - NEVER invent facts, formulas, dates, or claims and attribute them to the document if not present in the PDF.
                    - Structure your response into TWO clearly separated sections:
                      1. **From Your Lecture Module** — Cite page numbers like [Page 3]. If the PDF does not cover part of the question, state that explicitly.
                      2. **Additional Explanations & Practical Intuition** — Clearly labeled supplementary intuition, analogies, and real-world case studies.
                    """.trimIndent()
                )
            }
        }

        val primary = buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, baseInstruction)
        val fallback = buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, baseInstruction)

        val chatHistory = history.takeLast(8).map { msg ->
            content(role = if (msg.role == "assistant") "model" else "user") {
                text(msg.content)
            }
        }

        val promptContent = content("user") {
            if (pdfBytes != null) {
                inlineData(pdfBytes, "application/pdf")
            }
            val header = if (!selectedTopic.isNullOrBlank()) "Focus Topic: $selectedTopic\n" else ""
            text("${header}Student Question: $question")
        }

        val reply = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString().trim()
        }

        if (reply.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }
        return reply
    }

    suspend fun extractPdfOutline(
        pdfBytes: ByteArray,
        fileName: String,
        subjectOverride: String?
    ): ParsedPdfOutline {
        val prompt = content("user") {
            inlineData(pdfBytes, "application/pdf")
            text(
                "Analyze this university lecture PDF (\"$fileName\") and extract its chapters/topics strictly in original sequence using exact terminology from the document. Include page ranges like 'p. 1-3'.${if (!subjectOverride.isNullOrBlank()) " Known subject: $subjectOverride." else ""}"
            )
        }

        val jsonText = runWithFallback(primaryOutlineModel, fallbackOutlineModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned empty outline data.")
        }

        val json = JSONObject(jsonText)
        val detectedSubject = subjectOverride?.takeIf { it.isNotBlank() }
            ?: json.optString("detectedSubject").ifBlank { "General Course" }
        val topicsArr = json.optJSONArray("topics") ?: JSONArray()
        val topics = (0 until topicsArr.length()).mapNotNull { i ->
            val obj = topicsArr.optJSONObject(i) ?: return@mapNotNull null
            val termsArr = obj.optJSONArray("keyTerms") ?: JSONArray()
            val terms = (0 until termsArr.length()).mapNotNull { idx ->
                termsArr.optString(idx).takeIf { it.isNotBlank() }
            }.take(5)
            PdfTopic(
                order = obj.optInt("order", i + 1),
                chapterTitle = obj.optString("chapterTitle", "Section ${i + 1}"),
                summary = obj.optString("summary", ""),
                keyTerms = terms,
                pageRange = obj.optString("pageRange", "p. 1"),
                completed = false
            )
        }
        return ParsedPdfOutline(detectedSubject = detectedSubject, topics = topics)
    }

    suspend fun generateExamQuestions(
        pdfBytes: ByteArray,
        documentName: String,
        subject: String,
        mode: ExamMode,
        questionCount: Int,
        focusTopics: List<String>
    ): List<ExamQuestion> {
        val safeCount = questionCount.coerceIn(3, 20)
        val focusText = focusTopics.filter { it.isNotBlank() }.joinToString(", ")
        val modeDescription = when (mode) {
            ExamMode.FULL_EXAM -> "a comprehensive final examination covering all major chapters proportionally"
            ExamMode.WEAK_AREA_DRILL -> "a targeted remedial practice drill focusing on: $focusText"
            ExamMode.TOPIC_QUIZ -> if (focusText.isNotBlank()) "a focused topic quiz on: $focusText" else "a balanced topic quiz"
        }

        val prompt = content("user") {
            inlineData(pdfBytes, "application/pdf")
            text(
                "Generate exactly $safeCount multiple-choice university exam questions for $modeDescription.\nCourse/Subject: $subject\nSource Document: $documentName\nEvery question must have exactly 4 options and a valid correctIndex (0-3) grounded directly in the PDF."
            )
        }

        val jsonText = runWithFallback(primaryExamModel, fallbackExamModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned empty examination JSON.")
        }

        val json = JSONObject(jsonText)
        val arr = json.optJSONArray("questions") ?: JSONArray()
        val now = System.currentTimeMillis()
        val questions = (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val optsArr = obj.optJSONArray("options") ?: return@mapNotNull null
            val options = (0 until optsArr.length()).map { optsArr.optString(it) }
            if (options.size != 4) return@mapNotNull null
            ExamQuestion(
                id = "q-$now-$i",
                question = obj.optString("question").ifBlank { return@mapNotNull null },
                options = options,
                correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, 3),
                explanation = obj.optString("explanation", "Review the cited lecture page for details."),
                topic = obj.optString("topic", "General"),
                chapter = obj.optString("chapter", subject),
                sourceReference = obj.optString("sourceReference", "Lecture PDF")
            )
        }

        if (questions.isEmpty()) {
            throw IllegalStateException("Could not generate valid questions from this lecture module.")
        }
        return questions
    }

    suspend fun generateRevisionPlan(
        examDateIso: String,
        dailyHours: Int,
        unfinishedTopics: List<Triple<String, String, String>>, // subject, chapterTitle, summary
        performance: List<TopicPerformance>
    ): RevisionPlan {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val targetDate = runCatching { sdf.parse(examDateIso.trim()) }.getOrNull()
            ?: throw IllegalArgumentException("Please select a valid examination date (YYYY-MM-DD).")
        val targetCal = Calendar.getInstance().apply {
            time = targetDate
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffDays = TimeUnit.MILLISECONDS.toDays(targetCal.timeInMillis - todayCal.timeInMillis).toInt()
        val today = sdf.format(todayCal.time)
        val target = sdf.format(targetCal.time)
        if (diffDays < 1) {
            throw IllegalArgumentException("Examination date must be at least 1 day in the future.")
        }
        if (unfinishedTopics.isEmpty() && performance.isEmpty()) {
            throw IllegalArgumentException("Upload a lecture PDF or complete a quiz first so the planner has topics to schedule.")
        }

        val scheduleDays = diffDays.coerceAtMost(21)
        val perfJson = JSONArray().apply {
            performance.forEach { p ->
                put(
                    JSONObject()
                        .put("subject", p.subject)
                        .put("topic", p.topic)
                        .put("chapter", p.chapter)
                        .put("accuracy", p.accuracy)
                        .put("status", p.status.name)
                )
            }
        }
        val unfinishedJson = JSONArray().apply {
            unfinishedTopics.forEach { (subject, title, summary) ->
                put(
                    JSONObject()
                        .put("subject", subject)
                        .put("chapterTitle", title)
                        .put("summary", summary)
                )
            }
        }

        val prompt = """
            Create a realistic daily university exam revision schedule.
            Today: $today
            Exam Date: $target (plan up to $scheduleDays days ending on or before $target)
            Daily Budget: $dailyHours hours (${dailyHours * 60} mins/day)

            Quiz Performance:
            $perfJson

            Unfinished Chapters:
            $unfinishedJson

            Rules:
            - Prioritize weak (<50% accuracy) and unfinished topics early.
            - Use ISO dates (YYYY-MM-DD) strictly between $today and $target.
            - Keep each task between 25 and 90 minutes.
        """.trimIndent()

        val jsonText = runWithFallback(primaryPlannerModel, fallbackPlannerModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model returned empty revision schedule JSON.")
        }

        val json = JSONObject(jsonText)
        val arr = json.optJSONArray("tasks") ?: JSONArray()
        val now = System.currentTimeMillis()
        val tasks = (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val priority = when (obj.optString("priority").lowercase()) {
                "high" -> TaskPriority.HIGH
                "review" -> TaskPriority.REVIEW
                else -> TaskPriority.MEDIUM
            }
            RevisionTask(
                id = "rev-$now-$i",
                date = obj.optString("date", today.toString()),
                dayLabel = obj.optString("dayLabel", "Day ${i + 1}"),
                subject = obj.optString("subject", "General Course"),
                topic = obj.optString("topic", "Review Chapter"),
                chapter = obj.optString("chapter", "Core Material"),
                priority = priority,
                estimatedMinutes = obj.optInt("estimatedMinutes", 45).coerceIn(15, 180),
                reason = obj.optString("reason", "Targeted revision block"),
                completed = false
            )
        }

        if (tasks.isEmpty()) {
            throw IllegalStateException("Planner returned no study blocks. Try adding a lecture module or quiz first.")
        }

        return RevisionPlan(
            examDate = target.toString(),
            dailyHours = dailyHours,
            generatedAt = now,
            tasks = tasks
        )
    }
}
