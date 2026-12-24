package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DocumentEntity::class,
        TutorMessageEntity::class,
        ExamAttemptEntity::class,
        RevisionPlanMetaEntity::class,
        RevisionTaskEntity::class,
        ActivityEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class UniMasterDatabase : RoomDatabase() {
    abstract fun dao(): UniMasterDao

    companion object {
        @Volatile
        private var INSTANCE: UniMasterDatabase? = null

        fun getInstance(context: Context): UniMasterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UniMasterDatabase::class.java,
                    "unimaster_study.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
