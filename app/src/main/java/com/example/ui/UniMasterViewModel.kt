package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiStudyService
import com.example.data.AcademicLevel
import com.example.data.AiTaskState
import com.example.data.ExamAttempt
import com.example.data.ExamMode
import com.example.data.ExamQuestion
import com.example.data.LearningActivity
import com.example.data.NavTab
import com.example.data.NetworkMonitor
import com.example.data.PdfStorageManager
import com.example.data.PdfTopic
import com.example.data.PreferencesStore
import com.example.data.RevisionPlan
import com.example.data.RevisionTask
import com.example.data.StudentProfile
import com.example.data.ThemeMode
import com.example.data.TopicPerformance
import com.example.data.TutorMessage
import com.example.data.UniMasterDatabase
import com.example.data.UniMasterRepository
import com.example.data.UploadedDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "UniMasterViewModel"

data class ExamSessionState(
    val documentId: String = "",
    val documentName: String = "",
    val subject: String = "",
    val mode: ExamMode = ExamMode.TOPIC_QUIZ,
    val questions: List<ExamQuestion> = emptyList(),
    val selectedAnswers: Map<String, Int> = emptyMap(),
    val submitted: Boolean = false,
    val secondsLeft: Int = 0,
    val startedAtMs: Long = 0L,
    val lastScore: Int = 0,
    val lastPercentage: Int = 0
)

data class PdfStudyPanelState(
    val selectedDocId: String = "",
    val selectedTopic: PdfTopic? = null,
    val explanation: String = "",
    val streamingExplanation: String = "",
    val uploadState: AiTaskState = AiTaskState.Idle,
    val explainState: AiTaskState = AiTaskState.Idle
)

class UniMasterViewModel(application: Application) : AndroidViewModel(application) {
    private val database = UniMasterDatabase.getInstance(application)
    private val repository = UniMasterRepository(
        dao = database.dao(),
        preferencesStore = PreferencesStore(application),
        pdfStorageManager = PdfStorageManager(application)
    )
    private val networkMonitor = NetworkMonitor(application)
    private val aiService = GeminiStudyService()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val profile: StateFlow<StudentProfile?> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val themeMode: StateFlow<ThemeMode> = repository.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    val documents: StateFlow<List<UploadedDocument>> = repository.documentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tutorMessages: StateFlow<List<TutorMessage>> = repository.tutorMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val examAttempts: StateFlow<List<ExamAttempt>> = repository.examAttemptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val revisionPlan: StateFlow<RevisionPlan?> = repository.revisionPlanFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val activities: StateFlow<List<LearningActivity>> = repository.activitiesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _hydrated = MutableStateFlow(false)
    val hydrated: StateFlow<Boolean> = _hydrated.asStateFlow()

    private val _activeTab = MutableStateFlow(NavTab.DASHBOARD)
    val activeTab: StateFlow<NavTab> = _activeTab.asStateFlow()

    // Tutor transient state
    private val _tutorStreamingText = MutableStateFlow("")
    val tutorStreamingText: StateFlow<String> = _tutorStreamingText.asStateFlow()

    private val _tutorState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val tutorState: StateFlow<AiTaskState> = _tutorState.asStateFlow()

    // PDF assistant transient state
    private val _pdfPanel = MutableStateFlow(PdfStudyPanelState())
    val pdfPanel: StateFlow<PdfStudyPanelState> = _pdfPanel.asStateFlow()

    // Exam transient state
    private val _examState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val examState: StateFlow<AiTaskState> = _examState.asStateFlow()

    private val _examSession = MutableStateFlow(ExamSessionState())
    val examSession: StateFlow<ExamSessionState> = _examSession.asStateFlow()

    private val _presetWeakTopics = MutableStateFlow<List<String>>(emptyList())
    val presetWeakTopics: StateFlow<List<String>> = _presetWeakTopics.asStateFlow()

    // Planner transient state
    private val _plannerState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val plannerState: StateFlow<AiTaskState> = _plannerState.asStateFlow()

    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.profileFlow.collect {
                _hydrated.value = true
            }
        }
    }

    fun selectTab(tab: NavTab) {
        _activeTab.value = tab
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            repository.saveThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }

    fun createProfile(name: String, email: String, program: String, level: AcademicLevel) {
        viewModelScope.launch {
            val profile = StudentProfile(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                email = email.trim(),
                program = program.trim().ifBlank { "General Studies" },
                level = level,
                createdAt = System.currentTimeMillis()
            )
            repository.saveProfile(profile)
            repository.logActivity("tutor", "Workspace Ready", "${profile.name} • ${profile.program}")
        }
    }

    fun switchProfile() {
        viewModelScope.launch {
            repository.saveProfile(null)
            _activeTab.value = NavTab.DASHBOARD
        }
    }

    fun askTutor(
        question: String,
        level: AcademicLevel,
        document: UploadedDocument?
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _tutorState.value is AiTaskState.Loading) return

        viewModelScope.launch {
            val historySnapshot = tutorMessages.value
            val userMsg = TutorMessage(
                id = UUID.randomUUID().toString(),
                role = "user",
                content = trimmed,
                documentName = document?.fileName,
                createdAt = System.currentTimeMillis()
            )
            repository.addTutorMessage(userMsg)
            _tutorStreamingText.value = ""
            _tutorState.value = AiTaskState.Loading("Preparing explanation...")

            try {
                val pdfBytes = document?.let { repository.readPdfBytes(it.localPdfPath) }
                val answer = aiService.streamTutorReply(
                    question = trimmed,
                    level = level,
                    history = historySnapshot,
                    pdfBytes = pdfBytes,
                    pdfFileName = document?.fileName,
                    onPartial = { partial ->
                        _tutorStreamingText.value = partial
                    }
                )
                repository.addTutorMessage(
                    TutorMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = answer,
                        documentName = document?.fileName,
                        createdAt = System.currentTimeMillis()
                    )
                )
                _tutorStreamingText.value = ""
                _tutorState.value = AiTaskState.Idle
                val detail = if (document != null) {
                    "Asked about \"${trimmed.take(55)}\" (${document.fileName})"
                } else {
                    "Asked \"${trimmed.take(65)}\""
                }
                repository.logActivity("tutor", "AI Tutor Session", detail)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor stream timed out", e)
                _tutorStreamingText.value = ""
                _tutorState.value = AiTaskState.Error("Response timed out. Please check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor error", e)
                _tutorStreamingText.value = ""
                _tutorState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Could not reach AI Tutor. Please try again."
                )
            }
        }
    }

    fun clearTutorChat() {
        viewModelScope.launch {
            repository.clearTutorMessages()
            _tutorStreamingText.value = ""
            _tutorState.value = AiTaskState.Idle
        }
    }

    fun selectPdfDocument(docId: String) {
        _pdfPanel.update {
            it.copy(
                selectedDocId = docId,
                selectedTopic = null,
                explanation = "",
                streamingExplanation = "",
                explainState = AiTaskState.Idle
            )
        }
    }

    fun uploadLecturePdf(uri: Uri, subjectInput: String) {
        if (_pdfPanel.value.uploadState is AiTaskState.Loading) return
        viewModelScope.launch {
            _pdfPanel.update { it.copy(uploadState = AiTaskState.Loading("Reading & indexing lecture PDF...")) }
            var tempPath: String? = null
            try {
                val imported = repository.importPdf(uri)
                tempPath = imported.localPath
                val outline = aiService.extractPdfOutline(
                    pdfBytes = imported.bytes,
                    fileName = imported.fileName,
                    subjectOverride = subjectInput.trim().ifBlank { null }
                )
                val doc = UploadedDocument(
                    id = imported.id,
                    fileName = imported.fileName,
                    subject = outline.detectedSubject,
                    fileSizeBytes = imported.fileSizeBytes,
                    totalPages = imported.totalPages,
                    localPdfPath = imported.localPath,
                    topics = outline.topics,
                    uploadedAt = System.currentTimeMillis()
                )
                repository.saveDocument(doc)
                tempPath = null // now owned by DB
                _pdfPanel.update {
                    it.copy(
                        selectedDocId = doc.id,
                        selectedTopic = doc.topics.firstOrNull(),
                        explanation = "",
                        streamingExplanation = "",
                        uploadState = AiTaskState.Idle
                    )
                }
                repository.logActivity(
                    "pdf",
                    "Uploaded Lecture Module",
                    "${doc.fileName} (${doc.totalPages}p, ${doc.topics.size} sections)"
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "PDF outline extraction timed out", e)
                tempPath?.let { repository.deleteTempPdf(it) }
                _pdfPanel.update {
                    it.copy(uploadState = AiTaskState.Error("PDF analysis timed out. Please try a shorter module or retry."))
                }
            } catch (e: CancellationException) {
                tempPath?.let { repository.deleteTempPdf(it) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF upload/parse failed", e)
                tempPath?.let { repository.deleteTempPdf(it) }
                _pdfPanel.update {
                    it.copy(uploadState = AiTaskState.Error(e.localizedMessage ?: "Failed to analyze PDF."))
                }
            }
        }
    }

    fun explainPdfTopic(doc: UploadedDocument, topic: PdfTopic?, customQuery: String? = null) {
        if (_pdfPanel.value.explainState is AiTaskState.Loading) return
        val activeLevel = profile.value?.level ?: AcademicLevel.FINAL_YEAR
        val prompt = customQuery?.trim()?.takeIf { it.isNotEmpty() }
            ?: topic?.let {
                "Explain the section \"${it.chapterTitle}\" (${it.pageRange}) thoroughly using the lecture module's exact sequence and terminology."
            }
            ?: return

        viewModelScope.launch {
            _pdfPanel.update {
                it.copy(
                    selectedTopic = topic ?: it.selectedTopic,
                    explanation = "",
                    streamingExplanation = "",
                    explainState = AiTaskState.Loading("Reading module pages...")
                )
            }
            try {
                val pdfBytes = repository.readPdfBytes(doc.localPdfPath)
                val reply = aiService.streamTutorReply(
                    question = prompt,
                    level = activeLevel,
                    history = emptyList(),
                    pdfBytes = pdfBytes,
                    pdfFileName = doc.fileName,
                    selectedTopic = topic?.chapterTitle,
                    onPartial = { partial ->
                        _pdfPanel.update { it.copy(streamingExplanation = partial) }
                    }
                )
                _pdfPanel.update {
                    it.copy(
                        explanation = reply,
                        streamingExplanation = "",
                        explainState = AiTaskState.Idle
                    )
                }
                repository.logActivity(
                    "pdf",
                    "PDF Topic Studied",
                    "${topic?.chapterTitle ?: doc.subject} in ${doc.fileName}"
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "PDF explanation timed out", e)
                _pdfPanel.update {
                    it.copy(
                        streamingExplanation = "",
                        explainState = AiTaskState.Error("Explanation timed out. Please retry.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF explanation failed", e)
                _pdfPanel.update {
                    it.copy(
                        streamingExplanation = "",
                        explainState = AiTaskState.Error(e.localizedMessage ?: "Failed to explain topic.")
                    )
                }
            }
        }
    }

    fun toggleTopicCompleted(doc: UploadedDocument, order: Int) {
        viewModelScope.launch {
            repository.toggleTopicCompleted(doc, order)
        }
    }

    fun deleteDocument(doc: UploadedDocument) {
        viewModelScope.launch {
            repository.deleteDocument(doc)
            _pdfPanel.update {
                if (it.selectedDocId == doc.id) {
                    it.copy(
                        selectedDocId = "",
                        selectedTopic = null,
                        explanation = "",
                        streamingExplanation = "",
                        explainState = AiTaskState.Idle
                    )
                } else it
            }
        }
    }

    suspend fun renderPdfPage(localPath: String, pageIndex: Int): Bitmap? =
        repository.renderPdfPage(localPath, pageIndex)

    fun startExam(
        document: UploadedDocument,
        mode: ExamMode,
        questionCount: Int,
        examMinutes: Int,
        focusTopics: List<String>
    ) {
        if (_examState.value is AiTaskState.Loading) return
        viewModelScope.launch {
            timerJob?.cancel()
            _examState.value = AiTaskState.Loading("Generating exam questions from ${document.fileName}...")
            try {
                val pdfBytes = repository.readPdfBytes(document.localPdfPath)
                val targetCount = if (mode == ExamMode.FULL_EXAM) maxOf(questionCount, 10) else questionCount
                val questions = aiService.generateExamQuestions(
                    pdfBytes = pdfBytes,
                    documentName = document.fileName,
                    subject = document.subject,
                    mode = mode,
                    questionCount = targetCount,
                    focusTopics = focusTopics
                )
                val seconds = if (mode == ExamMode.FULL_EXAM) examMinutes * 60 else 0
                _examSession.value = ExamSessionState(
                    documentId = document.id,
                    documentName = document.fileName,
                    subject = document.subject,
                    mode = mode,
                    questions = questions,
                    selectedAnswers = emptyMap(),
                    submitted = false,
                    secondsLeft = seconds,
                    startedAtMs = System.currentTimeMillis()
                )
                _examState.value = AiTaskState.Idle
                if (mode == ExamMode.FULL_EXAM && seconds > 0) {
                    startCountdownTimer()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Exam generation timed out", e)
                _examState.value = AiTaskState.Error("Exam generation timed out. Try fewer questions or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Exam generation failed", e)
                _examState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate examination.")
            }
        }
    }

    private fun startCountdownTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val current = _examSession.value
                if (current.submitted || current.questions.isEmpty()) break
                if (current.secondsLeft <= 1) {
                    _examSession.update { it.copy(secondsLeft = 0) }
                    submitExam()
                    break
                } else {
                    _examSession.update { it.copy(secondsLeft = it.secondsLeft - 1) }
                }
            }
        }
    }

    fun selectExamAnswer(questionId: String, optionIndex: Int) {
        if (_examSession.value.submitted) return
        _examSession.update { session ->
            session.copy(selectedAnswers = session.selectedAnswers + (questionId to optionIndex))
        }
    }

    fun submitExam() {
        val session = _examSession.value
        if (session.submitted || session.questions.isEmpty()) return
        timerJob?.cancel()
        val correctCount = session.questions.count { q ->
            session.selectedAnswers[q.id] == q.correctIndex
        }
        val pct = kotlin.math.round((correctCount.toDouble() / session.questions.size) * 100).toInt()
        val elapsedSec = ((System.currentTimeMillis() - session.startedAtMs) / 1000L).toInt().coerceAtLeast(1)

        _examSession.update {
            it.copy(submitted = true, lastScore = correctCount, lastPercentage = pct)
        }
        _presetWeakTopics.value = emptyList()

        viewModelScope.launch {
            val attempt = ExamAttempt(
                id = UUID.randomUUID().toString(),
                documentId = session.documentId,
                documentName = session.documentName,
                subject = session.subject,
                mode = session.mode,
                questions = session.questions,
                selectedAnswers = session.selectedAnswers,
                score = correctCount,
                total = session.questions.size,
                percentage = pct,
                durationSeconds = elapsedSec,
                completedAt = System.currentTimeMillis()
            )
            repository.saveExamAttempt(attempt)
            val label = if (session.mode == ExamMode.FULL_EXAM) "Exam Simulation" else "Practice Quiz"
            repository.logActivity(
                "exam",
                "Completed $label",
                "${session.subject}: $correctCount/${session.questions.size} ($pct%)"
            )
        }
    }

    fun resetExamSession() {
        timerJob?.cancel()
        _examSession.value = ExamSessionState()
        _examState.value = AiTaskState.Idle
    }

    fun practiceWeakTopics(topics: List<String>) {
        _presetWeakTopics.value = topics
        resetExamSession()
        _activeTab.value = NavTab.EXAM
    }

    fun clearPresetWeakTopics() {
        _presetWeakTopics.value = emptyList()
    }

    fun computeTopicPerformance(attempts: List<ExamAttempt>): List<TopicPerformance> =
        UniMasterRepository.computeTopicPerformance(attempts)

    fun generateRevisionPlan(examDateIso: String, dailyHours: Int) {
        if (_plannerState.value is AiTaskState.Loading) return
        viewModelScope.launch {
            _plannerState.value = AiTaskState.Loading("Building your revision schedule...")
            try {
                val unfinished = documents.value.flatMap { doc ->
                    doc.topics
                        .filter { !it.completed }
                        .map { Triple(doc.subject, it.chapterTitle, it.summary) }
                }
                val perf = UniMasterRepository.computeTopicPerformance(examAttempts.value)
                val plan = aiService.generateRevisionPlan(
                    examDateIso = examDateIso,
                    dailyHours = dailyHours,
                    unfinishedTopics = unfinished,
                    performance = perf
                )
                repository.saveRevisionPlan(plan)
                _plannerState.value = AiTaskState.Idle
                repository.logActivity(
                    "planner",
                    "Generated Revision Plan",
                    "Exam target ${plan.examDate} (${plan.tasks.size} study blocks)"
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Planner generation timed out", e)
                _plannerState.value = AiTaskState.Error("Schedule generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Planner generation failed", e)
                _plannerState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to build revision schedule.")
            }
        }
    }

    fun toggleRevisionTask(task: RevisionTask) {
        viewModelScope.launch {
            val next = !task.completed
            repository.setRevisionTaskCompleted(task.id, next)
            if (next) {
                repository.logActivity("planner", "Completed Revision Task", "${task.topic} (${task.subject})")
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
