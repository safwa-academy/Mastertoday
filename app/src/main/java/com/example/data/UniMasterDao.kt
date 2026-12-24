package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface UniMasterDao {
    @Query("SELECT * FROM documents ORDER BY uploadedAt DESC")
    fun observeDocuments(): Flow<List<DocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(doc: DocumentEntity)

    @Query("UPDATE documents SET topicsJson = :topicsJson WHERE id = :docId")
    suspend fun updateDocumentTopics(docId: String, topicsJson: String)

    @Query("DELETE FROM documents WHERE id = :docId")
    suspend fun deleteDocument(docId: String)

    @Query("SELECT * FROM tutor_messages ORDER BY createdAt ASC")
    fun observeTutorMessages(): Flow<List<TutorMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTutorMessage(msg: TutorMessageEntity)

    @Query("DELETE FROM tutor_messages")
    suspend fun clearTutorMessages()

    @Query("SELECT * FROM exam_attempts ORDER BY completedAt DESC")
    fun observeExamAttempts(): Flow<List<ExamAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamAttempt(attempt: ExamAttemptEntity)

    @Query("SELECT * FROM revision_plan_meta WHERE id = 1")
    fun observeRevisionPlanMeta(): Flow<RevisionPlanMetaEntity?>

    @Query("SELECT * FROM revision_tasks ORDER BY sortOrder ASC")
    fun observeRevisionTasks(): Flow<List<RevisionTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevisionPlanMeta(meta: RevisionPlanMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevisionTasks(tasks: List<RevisionTaskEntity>)

    @Query("DELETE FROM revision_tasks")
    suspend fun clearRevisionTasks()

    @Query("UPDATE revision_tasks SET completed = :completed WHERE id = :taskId")
    suspend fun setRevisionTaskCompleted(taskId: String, completed: Boolean)

    @Transaction
    suspend fun replaceRevisionPlan(meta: RevisionPlanMetaEntity, tasks: List<RevisionTaskEntity>) {
        clearRevisionTasks()
        insertRevisionPlanMeta(meta)
        insertRevisionTasks(tasks)
    }

    @Query("SELECT * FROM activities ORDER BY timestamp DESC LIMIT 25")
    fun observeActivities(): Flow<List<ActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: ActivityEntity)
}
