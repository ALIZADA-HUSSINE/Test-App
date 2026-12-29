package com.example.data

import com.example.core.ExamForgeLogger
import com.example.core.MatchingPair
import com.example.core.ValidationReport
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

object JsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val stringIntMapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Integer::class.java,
    )
    private val pairListType = Types.newParameterizedType(List::class.java, MatchingPair::class.java)

    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)
    private val stringIntMapAdapter = moshi.adapter<Map<String, Int>>(stringIntMapType)
    private val pairListAdapter = moshi.adapter<List<MatchingPair>>(pairListType)
    private val reportAdapter = moshi.adapter(ValidationReport::class.java)

    fun encodeStringList(list: List<String>): String = stringListAdapter.toJson(list)
    fun decodeStringList(json: String): List<String> =
        runCatching { stringListAdapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())

    fun encodeMap(map: Map<String, Int>): String = stringIntMapAdapter.toJson(map)
    fun decodeMap(json: String): Map<String, Int> =
        runCatching { stringIntMapAdapter.fromJson(json) ?: emptyMap() }.getOrDefault(emptyMap())

    fun encodeMatchingPairs(pairs: List<MatchingPair>): String = pairListAdapter.toJson(pairs)
    fun decodeMatchingPairs(json: String): List<MatchingPair> =
        runCatching { pairListAdapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())

    fun encodeValidationReport(report: ValidationReport): String = reportAdapter.toJson(report)
    fun decodeValidationReport(json: String): ValidationReport? =
        runCatching { reportAdapter.fromJson(json) }.getOrNull()
}

class ExamForgeRepository(private val db: ExamForgeDatabase) {
    val textbooks: Flow<List<TextbookEntity>> = db.textbookDao().observeAll()
    val exams: Flow<List<ExamEntity>> = db.examDao().observeAll()
    val allConcepts: Flow<List<ConceptEntity>> = db.conceptDao().observeAll()
    val allQuestions: Flow<List<QuestionEntity>> = db.questionDao().observeAll()
    val validationLogs: Flow<List<ValidationLogEntity>> = db.validationLogDao().observeRecent()

    fun observeChapters(textbookId: Long) = db.chapterDao().observeByTextbook(textbookId)
    fun observePages(textbookId: Long) = db.pageDao().observeByTextbook(textbookId)
    fun observeConcepts(textbookId: Long) = db.conceptDao().observeByTextbook(textbookId)
    fun observeEdges(textbookId: Long) = db.knowledgeEdgeDao().observeByTextbook(textbookId)
    fun observeExam(examId: Long) = db.examDao().observeById(examId)
    fun observeQuestions(examId: Long) = db.questionDao().observeByExam(examId)

    suspend fun getTextbook(id: Long) = db.textbookDao().getById(id)
    suspend fun getChapters(textbookId: Long) = db.chapterDao().getByTextbook(textbookId)
    suspend fun getPages(textbookId: Long) = db.pageDao().getByTextbook(textbookId)
    suspend fun getConcepts(textbookId: Long) = db.conceptDao().getByTextbook(textbookId)
    suspend fun getEdges(textbookId: Long) = db.knowledgeEdgeDao().getByTextbook(textbookId)
    suspend fun getExam(examId: Long) = db.examDao().getById(examId)
    suspend fun getQuestions(examId: Long) = db.questionDao().getByExam(examId)
    suspend fun getQuestion(id: Long) = db.questionDao().getById(id)

    suspend fun saveAnalyzedTextbook(
        textbook: TextbookEntity,
        chapters: List<ChapterEntity>,
        pages: List<PageContentEntity>,
        concepts: List<ConceptEntity>,
        edgesBuilder: (Map<String, Long>) -> List<KnowledgeEdgeEntity>,
    ): Long {
        val textbookId = db.textbookDao().insert(textbook)
        val savedChapters = chapters.map { it.copy(textbookId = textbookId) }
        val chapterIds = db.chapterDao().insertAll(savedChapters)
        val chapterMap = savedChapters.indices.associate { idx -> savedChapters[idx].chapterNumber to chapterIds[idx] }

        val mappedPages = pages.map { page ->
            val chNum = page.chapterId.toInt()
            page.copy(
                id = 0,
                textbookId = textbookId,
                chapterId = chapterMap[chNum] ?: chapterIds.firstOrNull() ?: 0L,
            )
        }
        db.pageDao().insertAll(mappedPages)

        val mappedConcepts = concepts.map { c ->
            val chNum = c.chapterId.toInt()
            c.copy(
                id = 0,
                textbookId = textbookId,
                chapterId = chapterMap[chNum] ?: chapterIds.firstOrNull() ?: 0L,
            )
        }
        val conceptIds = db.conceptDao().insertAll(mappedConcepts)
        val conceptIdMap = mappedConcepts.indices.associate { idx -> mappedConcepts[idx].normalizedName to conceptIds[idx] }

        val edges = edgesBuilder(conceptIdMap).map { it.copy(id = 0, textbookId = textbookId) }
        if (edges.isNotEmpty()) db.knowledgeEdgeDao().insertAll(edges)

        val updatedTextbook = textbook.copy(
            id = textbookId,
            conceptCount = mappedConcepts.size,
            edgeCount = edges.size,
            highImportanceCount = mappedConcepts.count { it.importanceScore >= 4 },
            avgImportance = if (mappedConcepts.isEmpty()) 0f else mappedConcepts.map { it.importanceScore }.average().toFloat(),
        )
        db.textbookDao().update(updatedTextbook)
        ExamForgeLogger.log("Repository", "Saved '${textbook.title}': ${mappedConcepts.size} concepts, ${edges.size} edges")
        return textbookId
    }

    suspend fun deleteTextbook(id: Long) = db.textbookDao().deleteById(id)

    suspend fun saveGeneratedExam(
        exam: ExamEntity,
        questions: List<QuestionEntity>,
        rejectionLogs: List<ValidationLogEntity>,
    ): Long {
        val examId = db.examDao().insert(exam)
        db.questionDao().insertAll(questions.map { it.copy(examId = examId) })
        if (rejectionLogs.isNotEmpty()) {
            db.validationLogDao().insertAll(rejectionLogs.map { it.copy(examId = examId) })
        }
        ExamForgeLogger.log("Repository", "Saved exam '${exam.title}' with ${questions.size} verified questions (${rejectionLogs.size} rejected)")
        return examId
    }

    suspend fun updateQuestion(question: QuestionEntity) = db.questionDao().update(question)
    suspend fun updateQuestions(questions: List<QuestionEntity>) = db.questionDao().updateAll(questions)
    suspend fun updateExam(exam: ExamEntity) = db.examDao().update(exam)
    suspend fun deleteExam(examId: Long) = db.examDao().deleteById(examId)

    suspend fun reportQuestion(questionId: Long, reason: String) {
        val q = db.questionDao().getById(questionId) ?: return
        db.questionDao().update(
            q.copy(
                isReported = true,
                reportReason = reason,
                reportedAt = System.currentTimeMillis(),
            )
        )
        db.validationLogDao().insertAll(
            listOf(
                ValidationLogEntity(
                    textbookId = q.textbookId,
                    examId = q.examId,
                    questionPreview = q.stem.take(90),
                    failedStage = "User Audit Report",
                    reason = reason,
                    confidenceScore = q.confidenceScore,
                )
            )
        )
    }
}
