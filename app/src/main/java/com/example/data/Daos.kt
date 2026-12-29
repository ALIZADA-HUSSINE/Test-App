package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TextbookDao {
    @Query("SELECT * FROM textbooks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TextbookEntity>>

    @Query("SELECT * FROM textbooks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TextbookEntity?

    @Query("SELECT COUNT(*) FROM textbooks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(textbook: TextbookEntity): Long

    @Update
    suspend fun update(textbook: TextbookEntity)

    @Query("DELETE FROM textbooks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters WHERE textbookId = :textbookId ORDER BY chapterNumber ASC")
    fun observeByTextbook(textbookId: Long): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE textbookId = :textbookId ORDER BY chapterNumber ASC")
    suspend fun getByTextbook(textbookId: Long): List<ChapterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chapters: List<ChapterEntity>): List<Long>

    @Query("DELETE FROM chapters WHERE textbookId = :textbookId")
    suspend fun deleteByTextbook(textbookId: Long)
}

@Dao
interface PageDao {
    @Query("SELECT * FROM pages WHERE textbookId = :textbookId ORDER BY pageNumber ASC")
    fun observeByTextbook(textbookId: Long): Flow<List<PageContentEntity>>

    @Query("SELECT * FROM pages WHERE textbookId = :textbookId ORDER BY pageNumber ASC")
    suspend fun getByTextbook(textbookId: Long): List<PageContentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pages: List<PageContentEntity>)

    @Query("DELETE FROM pages WHERE textbookId = :textbookId")
    suspend fun deleteByTextbook(textbookId: Long)
}

@Dao
interface ConceptDao {
    @Query("SELECT * FROM concepts WHERE textbookId = :textbookId ORDER BY importanceScore DESC, graphCentrality DESC")
    fun observeByTextbook(textbookId: Long): Flow<List<ConceptEntity>>

    @Query("SELECT * FROM concepts ORDER BY importanceScore DESC, graphCentrality DESC")
    fun observeAll(): Flow<List<ConceptEntity>>

    @Query("SELECT * FROM concepts WHERE textbookId = :textbookId ORDER BY importanceScore DESC, graphCentrality DESC")
    suspend fun getByTextbook(textbookId: Long): List<ConceptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(concepts: List<ConceptEntity>): List<Long>

    @Update
    suspend fun updateAll(concepts: List<ConceptEntity>)

    @Query("DELETE FROM concepts WHERE textbookId = :textbookId")
    suspend fun deleteByTextbook(textbookId: Long)
}

@Dao
interface KnowledgeEdgeDao {
    @Query("SELECT * FROM knowledge_edges WHERE textbookId = :textbookId ORDER BY weight DESC")
    fun observeByTextbook(textbookId: Long): Flow<List<KnowledgeEdgeEntity>>

    @Query("SELECT * FROM knowledge_edges WHERE textbookId = :textbookId")
    suspend fun getByTextbook(textbookId: Long): List<KnowledgeEdgeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(edges: List<KnowledgeEdgeEntity>)

    @Query("DELETE FROM knowledge_edges WHERE textbookId = :textbookId")
    suspend fun deleteByTextbook(textbookId: Long)
}

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE id = :examId LIMIT 1")
    fun observeById(examId: Long): Flow<ExamEntity?>

    @Query("SELECT * FROM exams WHERE id = :examId LIMIT 1")
    suspend fun getById(examId: Long): ExamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exam: ExamEntity): Long

    @Update
    suspend fun update(exam: ExamEntity)

    @Query("DELETE FROM exams WHERE id = :examId")
    suspend fun deleteById(examId: Long)
}

@Dao
interface QuestionDao {
    @Query("SELECT * FROM questions WHERE examId = :examId ORDER BY orderIndex ASC")
    fun observeByExam(examId: Long): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE examId = :examId ORDER BY orderIndex ASC")
    suspend fun getByExam(examId: Long): List<QuestionEntity>

    @Query("SELECT * FROM questions")
    fun observeAll(): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): QuestionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(questions: List<QuestionEntity>)

    @Update
    suspend fun update(question: QuestionEntity)

    @Update
    suspend fun updateAll(questions: List<QuestionEntity>)
}

@Dao
interface ValidationLogDao {
    @Query("SELECT * FROM validation_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<ValidationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<ValidationLogEntity>)
}
