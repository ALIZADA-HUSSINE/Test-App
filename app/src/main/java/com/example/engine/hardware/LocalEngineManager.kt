package com.example.engine.hardware

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.core.ExamConfiguration
import com.example.core.ExamMode
import com.example.core.DifficultyLevel
import com.example.core.LanguageUtils
import com.example.core.QuestionType
import com.example.core.ScriptLanguage
import com.example.engine.analysis.AcademicAnalyzer
import com.example.engine.corpus.AcademicCorpus
import com.example.engine.document.StructureRecognizer
import com.example.engine.question.QuestionGenerator
import com.example.engine.question.ValidationPipeline

data class HardwareProfile(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val cpuCores: Int,
    val freeStorageMb: Long,
    val primaryAbi: String,
    val recommendedModelTier: String,
    val quantizationAdvice: String,
)

data class SelfTestCheck(
    val name: String,
    val passed: Boolean,
    val metric: String,
)

data class SelfTestSummary(
    val checks: List<SelfTestCheck>,
    val passedCount: Int,
    val totalCount: Int,
    val sourceFaithfulnessPct: Int,
    val duplicateRatePct: Int,
    val executedAt: Long = System.currentTimeMillis(),
)

/**
 * Inspects real device hardware to advise local quantized GGUF model tiers
 * and executes an honest in-app offline QA suite validating every engine stage.
 */
object LocalEngineManager {

    fun inspectHardware(context: Context): HardwareProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1024L)
        val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(256L)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val freeStorageMb = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
        }.getOrDefault(1024L)
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

        val (tier, quant) = when {
            totalRamMb >= 10240 -> "Tier 3: 7B–8B Parameter Local GGUF" to "Q4_K_M (~4.6 GB disk, ~5.5 GB RAM)"
            totalRamMb >= 6144 -> "Tier 2: 3B–4B Parameter Local GGUF" to "Q4_K_M (~2.2 GB disk, ~2.8 GB RAM)"
            else -> "Tier 1: 1.5B–2B Compact Local GGUF" to "Q4_0 / Q3_K_M (~1.0 GB disk, ~1.5 GB RAM)"
        }

        return HardwareProfile(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            cpuCores = cores,
            freeStorageMb = freeStorageMb,
            primaryAbi = abi,
            recommendedModelTier = tier,
            quantizationAdvice = quant,
        )
    }

    fun runOfflineQaSuite(): SelfTestSummary {
        val checks = mutableListOf<SelfTestCheck>()

        // 1. Persian/Dari Normalization & Script Detection
        val rawFa = "كيميا و فيزيك — صفحه ۱۲"
        val normFa = LanguageUtils.normalizeText(rawFa)
        val langFa = LanguageUtils.detectLanguage(normFa)
        val faOk = normFa.contains("کیمیا") && normFa.contains("12") && langFa != ScriptLanguage.ENGLISH
        checks.add(SelfTestCheck("Persian / Dari Script Normalization", faOk, "Detected ${langFa.displayName}"))

        // 2. RTL Detection Integrity
        val rtlOk = LanguageUtils.isRtlText("ساختار اتم و معادله انرژی") && !LanguageUtils.isRtlText("Thermodynamics Laws")
        checks.add(SelfTestCheck("RTL / LTR Script Direction Router", rtlOk, if (rtlOk) "Accurate bidi split" else "Mismatch"))

        // 3. Structure Recognition & Activity Filtering
        val bioDoc = AcademicCorpus.biologySample
        val structured = StructureRecognizer.parseDocument(bioDoc.rawText, bioDoc.title)
        val structOk = structured.chapters.size >= 2 && structured.totalFilteredActivities >= 1
        checks.add(
            SelfTestCheck(
                "Chapter Structure & Activity Filter",
                structOk,
                "${structured.chapters.size} chapters, ${structured.totalFilteredActivities} noise lines filtered",
            )
        )

        // 4. Academic Importance Ranking & Knowledge Graph
        val analysis = AcademicAnalyzer.analyze(
            title = bioDoc.title,
            subject = bioDoc.subject,
            author = bioDoc.author,
            sourceType = "CORPUS",
            filePath = null,
            structured = structured,
        )
        val rankOk = analysis.concepts.size >= 6 && analysis.concepts.any { it.importanceScore >= 4 } && analysis.edgeDrafts.isNotEmpty()
        checks.add(
            SelfTestCheck(
                "Importance Ranking (1–5) & Graph",
                rankOk,
                "${analysis.concepts.size} concepts, ${analysis.edgeDrafts.size} edges",
            )
        )

        // 5. Question Generation & 10-Stage Validation
        val conceptsWithIds = analysis.concepts.mapIndexed { idx, c -> c.copy(id = (idx + 1).toLong()) }
        val gen = QuestionGenerator.generateExam(
            config = ExamConfiguration(
                title = "QA Self-Test",
                textbookId = 1L,
                selectedChapterIds = emptySet(),
                mode = ExamMode.RANDOM,
                totalQuestions = 10,
                durationMinutes = 15,
                typeCounts = mapOf(
                    QuestionType.MCQ to 5,
                    QuestionType.TRUE_FALSE to 2,
                    QuestionType.FILL_BLANK to 1,
                    QuestionType.MATCHING to 1,
                    QuestionType.ANALYTICAL to 1,
                ),
                difficultyPercents = mapOf(
                    DifficultyLevel.SCHOOL_BASIC to 10,
                    DifficultyLevel.SCHOOL_ADVANCED to 20,
                    DifficultyLevel.UNIVERSITY_PREP to 30,
                    DifficultyLevel.KONKUR to 20,
                    DifficultyLevel.AAA_ELITE to 20,
                ),
            ),
            concepts = conceptsWithIds,
            edges = emptyList(),
            seed = 42L,
        )
        val genOk = gen.acceptedQuestions.size >= 6 && gen.avgConfidence >= 72
        checks.add(
            SelfTestCheck(
                "Question Engine & 10-Stage Gate",
                genOk,
                "${gen.acceptedQuestions.size} passed, avg ${gen.avgConfidence}% conf",
            )
        )

        // 6. Duplicate Detection Precision
        val simHigh = ValidationPipeline.similarityScore(
            "According to the textbook, which term is defined as the powerhouse of the cell?",
            "According to the textbook, which term is defined as the powerhouse of a cell?",
        )
        val simLow = ValidationPipeline.similarityScore(
            "What law governs entropy increase in isolated thermodynamic systems?",
            "How does meiosis halve chromosome count during gamete formation?",
        )
        val dupOk = simHigh > 0.78f && simLow < 0.45f
        checks.add(
            SelfTestCheck(
                "Duplicate Detection Accuracy",
                dupOk,
                "Near-dup ${(simHigh * 100).toInt()}% vs unrelated ${(simLow * 100).toInt()}%",
            )
        )

        // 7. Persian/Dari End-to-End Pipeline
        val faDoc = AcademicCorpus.dariChemistrySample
        val faStructured = StructureRecognizer.parseDocument(faDoc.rawText, faDoc.title)
        val faAnalysis = AcademicAnalyzer.analyze(faDoc.title, faDoc.subject, faDoc.author, "CORPUS", null, faStructured)
        val faPipeOk = faAnalysis.concepts.size >= 4
        checks.add(
            SelfTestCheck(
                "Persian / Dari End-to-End Analysis",
                faPipeOk,
                "${faAnalysis.concepts.size} RTL concepts extracted",
            )
        )

        val duplicateCount = computeDuplicatePairs(gen.acceptedQuestions.map { it.stem })
        val totalQ = gen.acceptedQuestions.size.coerceAtLeast(1)
        val dupPct = (duplicateCount * 100) / totalQ

        return SelfTestSummary(
            checks = checks,
            passedCount = checks.count { it.passed },
            totalCount = checks.size,
            sourceFaithfulnessPct = gen.avgConfidence,
            duplicateRatePct = dupPct,
        )
    }

    private fun computeDuplicatePairs(stems: List<String>): Int {
        var dups = 0
        for (i in stems.indices) {
            for (j in i + 1 until stems.size) {
                if (ValidationPipeline.similarityScore(stems[i], stems[j]) >= 0.78f) dups++
            }
        }
        return dups
    }
}
