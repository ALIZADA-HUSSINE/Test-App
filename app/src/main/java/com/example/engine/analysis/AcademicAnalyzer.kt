package com.example.engine.analysis

import com.example.core.ConceptCategory
import com.example.core.ExamForgeLogger
import com.example.core.LanguageUtils
import com.example.core.RelationType
import com.example.data.ChapterEntity
import com.example.data.ConceptEntity
import com.example.data.KnowledgeEdgeEntity
import com.example.data.PageContentEntity
import com.example.data.TextbookEntity
import com.example.engine.document.StructuredChapter
import com.example.engine.document.StructuredDocument
import kotlin.math.min

data class AnalyzedEdgeDraft(
    val sourceNormalized: String,
    val targetNormalized: String,
    val relationType: RelationType,
    val evidenceSnippet: String,
    val pageNumber: Int,
    val weight: Float,
)

data class TextbookAnalysisResult(
    val textbook: TextbookEntity,
    val chapters: List<ChapterEntity>,
    val pages: List<PageContentEntity>,
    val concepts: List<ConceptEntity>,
    val edgeDrafts: List<AnalyzedEdgeDraft>,
)

/**
 * Offline Semantic Analysis, Academic Importance Ranking (1..5), and Knowledge Graph Generator.
 * Assigns importance from structural & semantic salience (definitions, laws, formulas,
 * exceptions, causal links, graph centrality) — never raw repetition frequency alone.
 */
object AcademicAnalyzer {

    private val EN_DEF_PATTERNS = listOf(
        Regex("""^([A-Z][A-Za-z0-9\- ]{2,42}?)\s+(?:is defined as|refers to|is the process of|is the law that|is a principle stating that|is characterized by|is)\s+(.{18,220})$"""),
        Regex("""^([A-Za-z][A-Za-z0-9\- ]{2,38}?)\s*:\s+(.{18,220})$"""),
    )
    private val FA_DEF_PATTERNS = listOf(
        Regex("""^([\u0600-\u06FF\u200C A-Za-z]{2,42}?)\s+(?:عبارت است از|به معنای|تعریف می‌شود به|قانونی است که|فرایندی است که|واحد|شامل)\s+(.{14,240})$"""),
        Regex("""^([\u0600-\u06FF\u200C A-Za-z]{2,38}?)\s*[:：]\s*(.{14,240})$"""),
    )

    private val CAUSE_MARKERS = listOf(
        "causes", "leads to", "results in", "drives", "produces", "induces", "triggers", "increases", "decreases",
        "باعث", "منجر به", "موجب", "سبب", "تولید می", "افزایش می", "کاهش می",
    )
    private val EXCEPTION_MARKERS = listOf(
        "however", "except", "unless", "unlike", "anomaly", "deviation", "only when", "never", "contradicts",
        "استثنا", "مگر", "اما", "برخلاف", "تنها زمانی", "تفاوت دارد", "نقض می",
    )
    private val CLASSIFY_MARKERS = listOf(
        "classified into", "divided into", "types of", "consists of", "composed of", "categories",
        "طبقه بندی", "تقسیم می", "شامل", "انواع", "تشکیل شده", "دسته",
    )

    private data class ConceptCandidate(
        val name: String,
        val normalized: String,
        var definition: String,
        var category: ConceptCategory,
        var chapterNumber: Int,
        var pageNumber: Int,
        var sourceSnippet: String,
        var formula: String? = null,
        var exceptionNote: String? = null,
        var frequency: Int = 1,
        var hasDefinitionForm: Boolean = false,
        var hasCausalSignal: Boolean = false,
        var hasExceptionSignal: Boolean = false,
        var hasClassificationSignal: Boolean = false,
        var inHeading: Boolean = false,
        val languageCode: String,
    )

    fun analyze(
        title: String,
        subject: String,
        author: String,
        sourceType: String,
        filePath: String?,
        structured: StructuredDocument,
    ): TextbookAnalysisResult {
        val candidates = linkedMapOf<String, ConceptCandidate>()
        val edgeDrafts = mutableListOf<AnalyzedEdgeDraft>()
        val chapterEntities = mutableListOf<ChapterEntity>()
        val pageEntities = mutableListOf<PageContentEntity>()

        for (chapter in structured.chapters) {
            val headingTokens = chapter.title.lowercase()
            var chapterConceptCount = 0

            for (page in chapter.pages) {
                pageEntities.add(
                    PageContentEntity(
                        textbookId = 0,
                        chapterId = chapter.chapterNumber.toLong(),
                        pageNumber = page.pageNumber,
                        rawText = page.rawText,
                        cleanedText = page.academicSentences.joinToString("\n"),
                        languageCode = page.language.code,
                        hasFormula = page.hasFormula,
                        hasTable = page.hasTable,
                        filteredActivityCount = page.filteredActivityCount,
                    )
                )

                for (sentence in page.academicSentences) {
                    val extracted = extractConceptFromSentence(sentence, chapter, page.pageNumber, page.language.code, headingTokens)
                    if (extracted != null) {
                        val existing = candidates[extracted.normalized]
                        if (existing == null) {
                            candidates[extracted.normalized] = extracted
                            chapterConceptCount++
                        } else {
                            existing.frequency++
                            if (extracted.definition.length > existing.definition.length && extracted.hasDefinitionForm) {
                                existing.definition = extracted.definition
                                existing.hasDefinitionForm = true
                            }
                            if (existing.formula == null && extracted.formula != null) existing.formula = extracted.formula
                            if (existing.exceptionNote == null && extracted.exceptionNote != null) existing.exceptionNote = extracted.exceptionNote
                            existing.hasCausalSignal = existing.hasCausalSignal || extracted.hasCausalSignal
                            existing.hasExceptionSignal = existing.hasExceptionSignal || extracted.hasExceptionSignal
                            existing.hasClassificationSignal = existing.hasClassificationSignal || extracted.hasClassificationSignal
                        }
                    }
                }
            }

            // Secondary pass: extract key scientific/formula terms inside sentences if few definitions found
            if (chapterConceptCount < 3) {
                extractKeyTermFallbacks(chapter, candidates)
            }

            val updatedCount = candidates.values.count { it.chapterNumber == chapter.chapterNumber }
            val coverage = (updatedCount.toFloat() / (chapter.pages.size * 3.5f)).coerceIn(0.15f, 1.0f)
            chapterEntities.add(
                ChapterEntity(
                    textbookId = 0,
                    chapterNumber = chapter.chapterNumber,
                    title = chapter.title,
                    startPage = chapter.startPage,
                    endPage = chapter.endPage,
                    summary = chapter.summary,
                    conceptCount = updatedCount,
                    coverageScore = coverage,
                )
            )
        }

        // Build typed Knowledge Graph edges from co-occurrence & explicit semantic cues
        val allConcepts = candidates.values.toList()
        for (chapter in structured.chapters) {
            for (page in chapter.pages) {
                for (sentence in page.academicSentences) {
                    val normSentence = LanguageUtils.normalizeForComparison(sentence)
                    val matched = allConcepts.filter { c ->
                        c.normalized.length >= 3 && normSentence.contains(c.normalized)
                    }
                    if (matched.size >= 2) {
                        val relation = inferRelation(sentence, matched[0], matched[1])
                        for (i in 0 until matched.size - 1) {
                            val src = matched[i]
                            val dst = matched[i + 1]
                            if (src.normalized != dst.normalized &&
                                edgeDrafts.none { it.sourceNormalized == src.normalized && it.targetNormalized == dst.normalized }
                            ) {
                                edgeDrafts.add(
                                    AnalyzedEdgeDraft(
                                        sourceNormalized = src.normalized,
                                        targetNormalized = dst.normalized,
                                        relationType = relation,
                                        evidenceSnippet = sentence.take(220),
                                        pageNumber = page.pageNumber,
                                        weight = if (relation in listOf(RelationType.CAUSES, RelationType.EXCEPTION_TO, RelationType.FORMULA_RELATES)) 1.6f else 1.0f,
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compute graph centrality (degree normalized)
        val degreeMap = mutableMapOf<String, Float>()
        edgeDrafts.forEach { edge ->
            degreeMap[edge.sourceNormalized] = (degreeMap[edge.sourceNormalized] ?: 0f) + edge.weight
            degreeMap[edge.targetNormalized] = (degreeMap[edge.targetNormalized] ?: 0f) + edge.weight
        }
        val maxDegree = degreeMap.values.maxOrNull()?.coerceAtLeast(1f) ?: 1f

        val conceptEntities = allConcepts.map { c ->
            val centrality = (degreeMap[c.normalized] ?: 0f) / maxDegree
            val (score, reason) = computeAcademicImportance(c, centrality)
            ConceptEntity(
                textbookId = 0,
                chapterId = c.chapterNumber.toLong(),
                name = c.name,
                normalizedName = c.normalized,
                definition = c.definition,
                category = c.category.name,
                importanceScore = score,
                importanceReason = reason,
                pageNumber = c.pageNumber,
                sourceSnippet = c.sourceSnippet,
                formulaExpression = c.formula,
                exceptionNote = c.exceptionNote,
                frequency = c.frequency,
                graphCentrality = centrality,
                languageCode = c.languageCode,
            )
        }.sortedWith(compareByDescending<ConceptEntity> { it.importanceScore }.thenByDescending { it.graphCentrality })

        val highCount = conceptEntities.count { it.importanceScore >= 4 }
        val avgImp = if (conceptEntities.isEmpty()) 0f else conceptEntities.map { it.importanceScore }.average().toFloat()
        val summary = "${structured.chapters.size} chapters, ${conceptEntities.size} academic concepts ($highCount core L4–L5), " +
            "${edgeDrafts.size} knowledge edges. Filtered ${structured.totalFilteredActivities} low-value activity/filler lines."

        ExamForgeLogger.log("AcademicAnalyzer", summary)

        return TextbookAnalysisResult(
            textbook = TextbookEntity(
                title = title,
                subject = subject,
                author = author,
                sourceType = sourceType,
                languageCode = structured.detectedLanguage.code,
                totalPages = structured.totalPages,
                filePath = filePath,
                conceptCount = conceptEntities.size,
                edgeCount = edgeDrafts.size,
                highImportanceCount = highCount,
                avgImportance = avgImp,
                analysisSummary = summary,
            ),
            chapters = chapterEntities,
            pages = pageEntities,
            concepts = conceptEntities,
            edgeDrafts = edgeDrafts,
        )
    }

    private fun extractConceptFromSentence(
        sentence: String,
        chapter: StructuredChapter,
        pageNumber: Int,
        langCode: String,
        headingLower: String,
    ): ConceptCandidate? {
        val isRtl = LanguageUtils.isRtlText(sentence)
        val patterns = if (isRtl) FA_DEF_PATTERNS else EN_DEF_PATTERNS
        var term: String? = null
        var def: String? = null
        var isDef = false

        for (p in patterns) {
            val m = p.matchEntire(sentence.trim())
            if (m != null) {
                val candTerm = m.groupValues[1].trim().trim('"', '«', '»', '-', '•')
                val candDef = m.groupValues[2].trim()
                val wordCount = candTerm.split(Regex("\\s+")).size
                if (wordCount in 1..6 && candTerm.length >= 2 && candDef.length >= 14 &&
                    !LanguageUtils.isTrivialStopword(candTerm.lowercase())
                ) {
                    term = candTerm
                    def = candDef
                    isDef = true
                    break
                }
            }
        }

        if (term == null || def == null) return null

        val norm = LanguageUtils.normalizeForComparison(term)
        if (norm.length < 2) return null

        val hasFormula = LanguageUtils.containsFormulaMarkers(sentence)
        val hasCause = CAUSE_MARKERS.any { sentence.contains(it, ignoreCase = true) }
        val hasExc = EXCEPTION_MARKERS.any { sentence.contains(it, ignoreCase = true) }
        val hasClass = CLASSIFY_MARKERS.any { sentence.contains(it, ignoreCase = true) }
        val category = when {
            hasFormula -> ConceptCategory.FORMULA
            hasExc -> ConceptCategory.EXCEPTION
            hasCause -> ConceptCategory.CAUSE_EFFECT
            hasClass -> ConceptCategory.CLASSIFICATION
            sentence.contains("law", true) || sentence.contains("principle", true) ||
                sentence.contains("قانون") || sentence.contains("اصل") -> ConceptCategory.PRINCIPLE
            sentence.contains("process", true) || sentence.contains("cycle", true) ||
                sentence.contains("فرایند") || sentence.contains("چرخه") -> ConceptCategory.PROCESS
            isDef -> ConceptCategory.DEFINITION
            else -> ConceptCategory.TERM
        }
        val formulaExpr = if (hasFormula) extractFormula(sentence) else null
        val excNote = if (hasExc) sentence else null

        return ConceptCandidate(
            name = term,
            normalized = norm,
            definition = def,
            category = category,
            chapterNumber = chapter.chapterNumber,
            pageNumber = pageNumber,
            sourceSnippet = sentence,
            formula = formulaExpr,
            exceptionNote = excNote,
            hasDefinitionForm = isDef,
            hasCausalSignal = hasCause,
            hasExceptionSignal = hasExc,
            hasClassificationSignal = hasClass,
            inHeading = headingLower.contains(norm),
            languageCode = langCode,
        )
    }

    private fun extractKeyTermFallbacks(
        chapter: StructuredChapter,
        candidates: MutableMap<String, ConceptCandidate>,
    ) {
        val termRegex = Regex("""\b([A-Z][a-zA-Z]{4,}(?:\s+[A-Z][a-zA-Z]{3,})?)\b""")
        for (page in chapter.pages) {
            for (sentence in page.academicSentences) {
                val match = termRegex.find(sentence) ?: continue
                val term = match.groupValues[1].trim()
                val norm = LanguageUtils.normalizeForComparison(term)
                if (norm.length < 4 || LanguageUtils.isTrivialStopword(norm) || candidates.containsKey(norm)) continue
                candidates[norm] = ConceptCandidate(
                    name = term,
                    normalized = norm,
                    definition = sentence,
                    category = if (LanguageUtils.containsFormulaMarkers(sentence)) ConceptCategory.FORMULA else ConceptCategory.TERM,
                    chapterNumber = chapter.chapterNumber,
                    pageNumber = page.pageNumber,
                    sourceSnippet = sentence,
                    hasCausalSignal = CAUSE_MARKERS.any { sentence.contains(it, ignoreCase = true) },
                    hasExceptionSignal = EXCEPTION_MARKERS.any { sentence.contains(it, ignoreCase = true) },
                    languageCode = page.language.code,
                )
            }
        }
    }

    private fun inferRelation(sentence: String, a: ConceptCandidate, b: ConceptCandidate): RelationType {
        return when {
            EXCEPTION_MARKERS.any { sentence.contains(it, ignoreCase = true) } -> RelationType.EXCEPTION_TO
            CAUSE_MARKERS.any { sentence.contains(it, ignoreCase = true) } -> RelationType.CAUSES
            LanguageUtils.containsFormulaMarkers(sentence) -> RelationType.FORMULA_RELATES
            CLASSIFY_MARKERS.any { sentence.contains(it, ignoreCase = true) } -> RelationType.CLASSIFIES
            a.category == ConceptCategory.DEFINITION || b.category == ConceptCategory.DEFINITION -> RelationType.IS_DEFINED_AS
            else -> RelationType.DEPENDS_ON
        }
    }

    /**
     * Multi-factor salience ranking (1..5):
     * Repetition receives at most +0.35 bonus so rare essential principles/formulas
     * still outrank repeated minor terms.
     */
    private fun computeAcademicImportance(c: ConceptCandidate, centrality: Float): Pair<Int, String> {
        var score = 1.6f
        val reasons = mutableListOf<String>()

        if (c.category == ConceptCategory.PRINCIPLE || c.category == ConceptCategory.FORMULA) {
            score += 1.45f
            reasons.add("core law/formula")
        } else if (c.hasDefinitionForm) {
            score += 1.0f
            reasons.add("explicit definition")
        }
        if (c.hasCausalSignal) {
            score += 0.7f
            reasons.add("causal mechanism")
        }
        if (c.hasExceptionSignal) {
            score += 0.8f
            reasons.add("exam-critical exception")
        }
        if (c.hasClassificationSignal) {
            score += 0.5f
            reasons.add("classification anchor")
        }
        if (c.inHeading) {
            score += 0.65f
            reasons.add("section headline")
        }
        if (centrality >= 0.4f) {
            score += 0.75f
            reasons.add("high graph centrality")
        } else if (centrality >= 0.15f) {
            score += 0.35f
            reasons.add("linked concept")
        }
        // Repetition capped tightly to avoid confusing repetition with importance
        score += min(0.35f, (c.frequency - 1) * 0.1f)

        val finalInt = when {
            score >= 4.2f -> 5
            score >= 3.3f -> 4
            score >= 2.5f -> 3
            score >= 1.9f -> 2
            else -> 1
        }
        val label = if (reasons.isEmpty()) "Supplementary context" else reasons.joinToString(" • ")
        return finalInt to label
    }

    private fun extractFormula(sentence: String): String? {
        return Regex("""([A-Za-zΔπαβμλ][A-Za-z0-9_]*\s*[=→⇌]\s*[^.,;]{2,48})""").find(sentence)?.groupValues?.get(1)?.trim()
    }
}
