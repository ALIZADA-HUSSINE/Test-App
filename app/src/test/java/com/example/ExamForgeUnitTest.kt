package com.example

import com.example.core.DifficultyLevel
import com.example.core.ExamConfiguration
import com.example.core.ExamMode
import com.example.core.LanguageUtils
import com.example.core.QuestionType
import com.example.core.QuestionValidationState
import com.example.core.ScriptLanguage
import com.example.engine.analysis.AcademicAnalyzer
import com.example.engine.corpus.AcademicCorpus
import com.example.engine.document.PdfTextExtractor
import com.example.engine.document.StructureRecognizer
import com.example.engine.question.DifficultyCalibrator
import com.example.engine.question.GeneratedQuestionDraft
import com.example.engine.question.QuestionGenerator
import com.example.engine.question.ValidationPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

class ExamForgeUnitTest {

    @Test
    fun `persian and dari normalization converts arabic variants and digits`() {
        val raw = "كيميا و فيزيك - صفحه ۱۲۳"
        val norm = LanguageUtils.normalizeText(raw)
        assertTrue(norm.contains("کیمیا"))
        assertTrue(norm.contains("فیزیک"))
        assertTrue(norm.contains("123"))
        assertTrue(LanguageUtils.isRtlText(norm))
        assertEquals(ScriptLanguage.PERSIAN, LanguageUtils.detectLanguage("شیمی و فیزیک در دانشگاه"))
        assertEquals(ScriptLanguage.DARI, LanguageUtils.detectLanguage("کیمیا و فزیک در پوهنتون و مکتب"))
        assertFalse(LanguageUtils.isRtlText("First Law of Thermodynamics"))
    }

    @Test
    fun `pdf extractor parses flatedecode stream and detects scanned pdf`() {
        val content = "BT /F1 12 Tf (Mitochondria: Produces ATP through oxidative phosphorylation.) Tj ET"
        val deflater = Deflater()
        deflater.setInput(content.toByteArray(Charsets.ISO_8859_1))
        deflater.finish()
        val compressed = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            compressed.write(buf, 0, n)
        }
        deflater.end()

        val pdfHeader = "%PDF-1.4\n1 0 obj << /Length ${compressed.size()} /Filter /FlateDecode >>\nstream\n".toByteArray(Charsets.ISO_8859_1)
        val pdfFooter = "\nendstream\nendobj\n%%EOF".toByteArray(Charsets.ISO_8859_1)
        val fakePdf = pdfHeader + compressed.toByteArray() + pdfFooter

        val result = PdfTextExtractor.extractFromBytes(fakePdf)
        assertFalse(result.isLikelyScanned)
        assertTrue(result.extractedCharCount > 30)
        assertTrue(result.pages.first().rawText.contains("Mitochondria"))

        val scanned = PdfTextExtractor.extractFromBytes("%PDF-1.4\n/Type /Page\n%%EOF".toByteArray())
        assertTrue(scanned.isLikelyScanned)
    }

    @Test
    fun `structure recognizer splits chapters and filters trivial activities`() {
        val doc = AcademicCorpus.biologySample
        val structured = StructureRecognizer.parseDocument(doc.rawText, doc.title)
        assertEquals(2, structured.chapters.size)
        assertTrue(structured.totalFilteredActivities >= 1)
    }

    @Test
    fun `academic analyzer assigns importance scores and builds knowledge graph`() {
        val doc = AcademicCorpus.physicsSample
        val structured = StructureRecognizer.parseDocument(doc.rawText, doc.title)
        val analysis = AcademicAnalyzer.analyze(doc.title, doc.subject, doc.author, "CORPUS", null, structured)
        assertTrue(analysis.concepts.size >= 6)
        assertTrue(analysis.concepts.any { it.importanceScore >= 4 })
        assertTrue(analysis.concepts.all { it.importanceScore in 1..5 })
        assertTrue(analysis.edgeDrafts.isNotEmpty())
    }

    @Test
    fun `question generator produces all types and validates through 10 gates`() {
        val doc = AcademicCorpus.biologySample
        val structured = StructureRecognizer.parseDocument(doc.rawText, doc.title)
        val analysis = AcademicAnalyzer.analyze(doc.title, doc.subject, doc.author, "CORPUS", null, structured)
        val concepts = analysis.concepts.mapIndexed { idx, c -> c.copy(id = (idx + 1).toLong()) }

        val config = ExamConfiguration(
            title = "Unit Test Exam",
            textbookId = 1L,
            selectedChapterIds = emptySet(),
            mode = ExamMode.RANDOM,
            totalQuestions = 10,
            durationMinutes = 20,
            typeCounts = mapOf(
                QuestionType.MCQ to 4,
                QuestionType.TRUE_FALSE to 1,
                QuestionType.FILL_BLANK to 1,
                QuestionType.MATCHING to 1,
                QuestionType.SHORT_ANSWER to 1,
                QuestionType.ANALYTICAL to 1,
                QuestionType.MULTI_CONCEPT to 1,
            ),
            difficultyPercents = mapOf(
                DifficultyLevel.SCHOOL_BASIC to 10,
                DifficultyLevel.SCHOOL_ADVANCED to 20,
                DifficultyLevel.UNIVERSITY_PREP to 30,
                DifficultyLevel.KONKUR to 20,
                DifficultyLevel.AAA_ELITE to 20,
            ),
        )
        val outcome = QuestionGenerator.generateExam(config, concepts, emptyList(), seed = 99L)
        assertTrue(outcome.acceptedQuestions.size >= 7)
        assertTrue(outcome.avgConfidence >= 70)
        outcome.acceptedQuestions.filter { it.type == QuestionType.MCQ.name }.forEach { q ->
            assertTrue(q.validationState != QuestionValidationState.REJECTED.name)
        }
    }

    @Test
    fun `validation pipeline rejects duplicate and forbidden trick mcq options`() {
        val badDraft = GeneratedQuestionDraft(
            chapterId = 1L,
            conceptNames = "Entropy",
            conceptCount = 1,
            type = QuestionType.MCQ,
            targetDifficulty = 3,
            stem = "Which statement about entropy is correct?",
            options = listOf("Disorder metric", "Heat metric", "Disorder metric", "All of the above"),
            correctAnswer = "Disorder metric",
            matchingPairs = emptyList(),
            explanation = "Entropy measures disorder.",
            sourcePage = 3,
            sourceSnippet = "Entropy: A state function quantifying microscopic disorder.",
            languageCode = "en",
        )
        val report = ValidationPipeline.validate(badDraft, emptyList())
        assertEquals(QuestionValidationState.REJECTED, report.finalState)
        assertEquals(10, report.stages.size)

        val sim = ValidationPipeline.similarityScore(
            "According to the textbook, which term is defined as cellular ATP energy?",
            "According to the textbook, which term is defined as cellular ATP energy?",
        )
        assertTrue(sim > 0.95f)
    }

    @Test
    fun `difficulty calibrator allocates exact total count`() {
        val alloc = DifficultyCalibrator.allocateDifficultyTargets(
            total = 50,
            percents = mapOf(
                DifficultyLevel.SCHOOL_ADVANCED to 20,
                DifficultyLevel.UNIVERSITY_PREP to 30,
                DifficultyLevel.KONKUR to 30,
                DifficultyLevel.AAA_ELITE to 20,
            ),
        )
        assertEquals(50, alloc.size)
        assertEquals(10, alloc.count { it == DifficultyLevel.SCHOOL_ADVANCED })
        assertEquals(15, alloc.count { it == DifficultyLevel.UNIVERSITY_PREP })
        assertEquals(15, alloc.count { it == DifficultyLevel.KONKUR })
        assertEquals(10, alloc.count { it == DifficultyLevel.AAA_ELITE })
    }
}
