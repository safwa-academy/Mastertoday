package com.example.data

enum class NavTab(val label: String, val shortLabel: String) {
    DASHBOARD("Dashboard", "Home"),
    TUTOR("AI Tutor", "Tutor"),
    PDF("Lecture PDFs", "PDFs"),
    EXAM("Exam Generator", "Exams"),
    PERFORMANCE("My Performance", "Stats"),
    PLANNER("Revision Planner", "Plan")
}

enum class AcademicLevel(val displayName: String, val shortLabel: String) {
    FIRST_YEAR("First-Year Undergraduate", "Year 1"),
    INTERMEDIATE("Intermediate Undergraduate", "Intermediate"),
    FINAL_YEAR("Final-Year / Honours Exam Prep", "Final Year")
}

enum class ExamMode(val wireName: String, val displayName: String) {
    TOPIC_QUIZ("topic_quiz", "Topic Quiz"),
    FULL_EXAM("full_exam", "Timed Full Exam"),
    WEAK_AREA_DRILL("weak_area_drill", "Weak-Area Drill")
}

enum class TopicStatus {
    STRONG,
    REVIEW,
    WEAK
}

enum class TaskPriority(val displayName: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    REVIEW("Review")
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class StudentProfile(
    val id: String,
    val name: String,
    val email: String,
    val program: String,
    val level: AcademicLevel,
    val createdAt: Long
)

data class PdfTopic(
    val order: Int,
    val chapterTitle: String,
    val summary: String,
    val keyTerms: List<String>,
    val pageRange: String,
    val completed: Boolean = false
)

data class UploadedDocument(
    val id: String,
    val fileName: String,
    val subject: String,
    val fileSizeBytes: Long,
    val totalPages: Int,
    val localPdfPath: String,
    val topics: List<PdfTopic>,
    val uploadedAt: Long
)

data class TutorMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val documentName: String? = null,
    val createdAt: Long
)

data class ExamQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val topic: String,
    val chapter: String,
    val sourceReference: String
)

data class ExamAttempt(
    val id: String,
    val documentId: String,
    val documentName: String,
    val subject: String,
    val mode: ExamMode,
    val questions: List<ExamQuestion>,
    val selectedAnswers: Map<String, Int>,
    val score: Int,
    val total: Int,
    val percentage: Int,
    val durationSeconds: Int,
    val completedAt: Long
)

data class TopicPerformance(
    val topic: String,
    val chapter: String,
    val subject: String,
    val correct: Int,
    val total: Int,
    val accuracy: Int,
    val status: TopicStatus
)

data class RevisionTask(
    val id: String,
    val date: String,
    val dayLabel: String,
    val subject: String,
    val topic: String,
    val chapter: String,
    val priority: TaskPriority,
    val estimatedMinutes: Int,
    val reason: String,
    val completed: Boolean = false
)

data class RevisionPlan(
    val examDate: String,
    val dailyHours: Int,
    val generatedAt: Long,
    val tasks: List<RevisionTask>
)

data class LearningActivity(
    val id: String,
    val type: String, // "pdf", "tutor", "exam", "planner"
    val title: String,
    val detail: String,
    val timestamp: Long
)

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val label: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}
