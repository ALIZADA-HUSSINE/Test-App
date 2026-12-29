package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "textbooks")
data class TextbookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subject: String,
    val author: String = "",
    val sourceType: String,
    val languageCode: String,
    val totalPages: Int,
    val filePath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val conceptCount: Int = 0,
    val edgeCount: Int = 0,
    val highImportanceCount: Int = 0,
    val avgImportance: Float = 0f,
    val analysisSummary: String = "",
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = TextbookEntity::class,
            parentColumns = ["id"],
            childColumns = ["textbookId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("textbookId")],
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val textbookId: Long,
    val chapterNumber: Int,
    val title: String,
    val startPage: Int,
    val endPage: Int,
    val summary: String,
    val conceptCount: Int = 0,
    val coverageScore: Float = 0f,
)

@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = TextbookEntity::class,
            parentColumns = ["id"],
            childColumns = ["textbookId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("textbookId"), Index("chapterId")],
)
data class PageContentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val textbookId: Long,
    val chapterId: Long,
    val pageNumber: Int,
    val rawText: String,
    val cleanedText: String,
    val languageCode: String,
    val hasFormula: Boolean,
    val hasTable: Boolean,
    val filteredActivityCount: Int = 0,
    val imagePath: String? = null,
)

@Entity(
    tableName = "concepts",
    foreignKeys = [
        ForeignKey(
            entity = TextbookEntity::class,
            parentColumns = ["id"],
            childColumns = ["textbookId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("textbookId"), Index("chapterId"), Index("importanceScore")],
)
data class ConceptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val textbookId: Long,
    val chapterId: Long,
    val name: String,
    val normalizedName: String,
    val definition: String,
    val category: String,
    val importanceScore: Int,
    val importanceReason: String,
    val pageNumber: Int,
    val sourceSnippet: String,
    val formulaExpression: String? = null,
    val exceptionNote: String? = null,
    val frequency: Int = 1,
    val graphCentrality: Float = 0f,
    val languageCode: String = "en",
)

@Entity(
    tableName = "knowledge_edges",
    foreignKeys = [
        ForeignKey(
            entity = TextbookEntity::class,
            parentColumns = ["id"],
            childColumns = ["textbookId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("textbookId"), Index("sourceConceptId"), Index("targetConceptId")],
)
data class KnowledgeEdgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val textbookId: Long,
    val sourceConceptId: Long,
    val targetConceptId: Long,
    val relationType: String,
    val evidenceSnippet: String,
    val pageNumber: Int,
    val weight: Float = 1f,
)

@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(
            entity = TextbookEntity::class,
            parentColumns = ["id"],
            childColumns = ["textbookId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("textbookId")],
)
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val textbookId: Long,
    val textbookTitle: String,
    val mode: String,
    val totalQuestions: Int,
    val rejectedCount: Int = 0,
    val avgConfidence: Int = 0,
    val durationMinutes: Int,
    val typeDistributionJson: String,
    val difficultyDistributionJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "READY", // READY, IN_PROGRESS, COMPLETED
    val scorePercent: Float? = null,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val skippedCount: Int = 0,
    val completedAt: Long? = null,
    val timeSpentSeconds: Int = 0,
)

@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("examId"), Index("textbookId"), Index("chapterId"), Index("difficultyLevel")],
)
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val examId: Long,
    val textbookId: Long,
    val chapterId: Long,
    val orderIndex: Int,
    val conceptNames: String,
    val type: String,
    val difficultyLevel: Int,
    val stem: String,
    val optionsJson: String,
    val correctAnswer: String,
    val matchingPairsJson: String = "[]",
    val explanation: String,
    val sourcePage: Int,
    val sourceSnippet: String,
    val languageCode: String,
    val validationState: String,
    val confidenceScore: Int,
    val validationReportJson: String,
    val userAnswer: String = "",
    val isMarkedForReview: Boolean = false,
    val isCorrect: Boolean? = null,
    val isReported: Boolean = false,
    val reportReason: String = "",
    val reportedAt: Long? = null,
)

@Entity(tableName = "validation_logs")
data class ValidationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val textbookId: Long,
    val examId: Long?,
    val questionPreview: String,
    val failedStage: String,
    val reason: String,
    val confidenceScore: Int,
    val timestamp: Long = System.currentTimeMillis(),
)
