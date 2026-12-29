package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.DifficultyLevel
import com.example.core.ExamConfiguration
import com.example.core.ExamMode
import com.example.core.QuestionType
import com.example.data.ExamEntity
import com.example.data.ExamForgeDatabase
import com.example.data.ExamForgeRepository
import com.example.data.JsonCodec
import com.example.data.KnowledgeEdgeEntity
import com.example.engine.analysis.AcademicAnalyzer
import com.example.engine.corpus.AcademicCorpus
import com.example.engine.document.StructureRecognizer
import com.example.engine.question.QuestionGenerator
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExamForgeRobolectricTest {

    private lateinit var db: ExamForgeDatabase
    private lateinit var repo: ExamForgeRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ExamForgeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ExamForgeRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `persian dari textbook end to end room persistence and exam generation`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ExamForge", context.getString(R.string.app_name))

        val doc = AcademicCorpus.dariChemistrySample
        val structured = StructureRecognizer.parseDocument(doc.rawText, doc.title)
        val analyzed = AcademicAnalyzer.analyze(doc.title, doc.subject, doc.author, "CORPUS", null, structured)

        val textbookId = repo.saveAnalyzedTextbook(
            textbook = analyzed.textbook,
            chapters = analyzed.chapters,
            pages = analyzed.pages,
            concepts = analyzed.concepts,
            edgesBuilder = { idMap ->
                analyzed.edgeDrafts.mapNotNull { d ->
                    val s = idMap[d.sourceNormalized] ?: return@mapNotNull null
                    val t = idMap[d.targetNormalized] ?: return@mapNotNull null
                    KnowledgeEdgeEntity(
                        textbookId = 0,
                        sourceConceptId = s,
                        targetConceptId = t,
                        relationType = d.relationType.name,
                        evidenceSnippet = d.evidenceSnippet,
                        pageNumber = d.pageNumber,
                        weight = d.weight,
                    )
                }
            },
        )

        val savedConcepts = repo.getConcepts(textbookId)
        val savedEdges = repo.getEdges(textbookId)
        assertTrue(savedConcepts.size >= 5)

        val outcome = QuestionGenerator.generateExam(
            config = ExamConfiguration(
                title = "آزمون کیمیا",
                textbookId = textbookId,
                selectedChapterIds = emptySet(),
                mode = ExamMode.RANDOM,
                totalQuestions = 6,
                durationMinutes = 15,
                typeCounts = mapOf(QuestionType.MCQ to 4, QuestionType.TRUE_FALSE to 2),
                difficultyPercents = mapOf(
                    DifficultyLevel.SCHOOL_ADVANCED to 50,
                    DifficultyLevel.KONKUR to 50,
                ),
            ),
            concepts = savedConcepts,
            edges = savedEdges,
            seed = 7L,
        )
        assertTrue(outcome.acceptedQuestions.isNotEmpty())

        val examId = repo.saveGeneratedExam(
            exam = ExamEntity(
                title = "آزمون کیمیا",
                textbookId = textbookId,
                textbookTitle = doc.title,
                mode = ExamMode.RANDOM.name,
                totalQuestions = outcome.acceptedQuestions.size,
                rejectedCount = outcome.rejectedLogs.size,
                avgConfidence = outcome.avgConfidence,
                durationMinutes = 15,
                typeDistributionJson = JsonCodec.encodeMap(mapOf("MCQ" to 4)),
                difficultyDistributionJson = JsonCodec.encodeMap(mapOf("L2" to 3, "L4" to 3)),
            ),
            questions = outcome.acceptedQuestions,
            rejectionLogs = outcome.rejectedLogs,
        )

        val persistedQs = repo.getQuestions(examId)
        assertEquals(outcome.acceptedQuestions.size, persistedQs.size)

        // Verify question report audit persists
        repo.reportQuestion(persistedQs.first().id, "Test wording review")
        val updatedQ = repo.getQuestion(persistedQs.first().id)
        assertEquals(true, updatedQ?.isReported)
    }
}
