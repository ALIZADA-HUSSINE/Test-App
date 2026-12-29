package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TextbookEntity::class,
        ChapterEntity::class,
        PageContentEntity::class,
        ConceptEntity::class,
        KnowledgeEdgeEntity::class,
        ExamEntity::class,
        QuestionEntity::class,
        ValidationLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ExamForgeDatabase : RoomDatabase() {
    abstract fun textbookDao(): TextbookDao
    abstract fun chapterDao(): ChapterDao
    abstract fun pageDao(): PageDao
    abstract fun conceptDao(): ConceptDao
    abstract fun knowledgeEdgeDao(): KnowledgeEdgeDao
    abstract fun examDao(): ExamDao
    abstract fun questionDao(): QuestionDao
    abstract fun validationLogDao(): ValidationLogDao

    companion object {
        @Volatile
        private var instance: ExamForgeDatabase? = null

        fun getInstance(context: Context): ExamForgeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExamForgeDatabase::class.java,
                    "examforge_offline.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
