package com.example.engine.document

import com.example.core.LanguageUtils
import com.example.core.ScriptLanguage

data class StructuredPage(
    val chapterNumber: Int,
    val chapterTitle: String,
    val pageNumber: Int,
    val rawText: String,
    val academicSentences: List<String>,
    val filteredActivityCount: Int,
    val hasFormula: Boolean,
    val hasTable: Boolean,
    val language: ScriptLanguage,
)

data class StructuredChapter(
    val chapterNumber: Int,
    val title: String,
    val startPage: Int,
    val endPage: Int,
    val summary: String,
    val pages: List<StructuredPage>,
)

data class StructuredDocument(
    val detectedLanguage: ScriptLanguage,
    val chapters: List<StructuredChapter>,
    val totalPages: Int,
    val totalFilteredActivities: Int,
)

/**
 * Recognizes chapters, headings, page boundaries, formulas, tables,
 * and filters trivial textbook activities/decorative filler while preserving
 * academically dense educational passages.
 */
object StructureRecognizer {

    private val CHAPTER_PATTERN = Regex(
        """^\s*(?:chapter|unit|lesson|section|فصل|بخش|درس)\s*([0-9۰-۹]+)?\s*[:.\-–—]?\s*(.*)$""",
        setOf(RegexOption.IGNORE_CASE),
    )
    private val PAGE_MARKER_PATTERN = Regex(
        """^\s*(?:---+\s*)?(?:page|صفحه|ص)\s*([0-9۰-۹]+)(?:\s*---+)?\s*$""",
        setOf(RegexOption.IGNORE_CASE),
    )
    private val ACTIVITY_NOISE_PATTERNS = listOf(
        Regex("""^\s*(?:activity|exercise|try this|warm[- ]up|discussion|homework|color the|draw a|pair work|group work|فعالیت|تمرین|کار در کلاس|خودآزمایی|فکر کنید|بنویسید|رنگ کنید)\b""", RegexOption.IGNORE_CASE),
    )
    private val HIGH_VALUE_INDICATORS = listOf(
        "is defined as", "refers to", "consists of", "law of", "principle", "equation", "formula",
        "because", "causes", "results in", "leads to", "therefore", "however", "except", "unless",
        "تعریف", "عبارت است از", "قانون", "اصل", "فرمول", "معادله", "باعث", "منجر به",
        "نتیجه", "استثنا", "اما", "برخلاف", "تفاوت", "طبقه بندی", "دسته‌بندی", "ساختار",
        "=", "→", "Δ", "±",
    )

    fun parseDocument(rawInput: String, defaultTitle: String): StructuredDocument {
        val normalized = LanguageUtils.normalizeText(rawInput)
        val overallLang = LanguageUtils.detectLanguage(normalized)
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var currentChapterNum = 1
        var currentChapterTitle = "Chapter 1: Core Concepts"
        var currentPageNum = 1
        val pageBuffers = mutableListOf<Triple<Int, String, MutableList<String>>>()
        val pageNumbers = mutableListOf<Int>()

        fun ensurePageBuffer() {
            if (pageBuffers.isEmpty()) {
                pageBuffers.add(Triple(currentChapterNum, currentChapterTitle, mutableListOf()))
                pageNumbers.add(currentPageNum)
            }
        }

        for (line in lines) {
            val pageMatch = PAGE_MARKER_PATTERN.matchEntire(line)
            if (pageMatch != null) {
                val parsed = pageMatch.groupValues[1].toIntOrNull()
                currentPageNum = parsed ?: (currentPageNum + 1)
                pageBuffers.add(Triple(currentChapterNum, currentChapterTitle, mutableListOf()))
                pageNumbers.add(currentPageNum)
                continue
            }

            val chapMatch = CHAPTER_PATTERN.matchEntire(line)
            if (chapMatch != null && line.length <= 120) {
                val num = chapMatch.groupValues[1].toIntOrNull()
                val tail = chapMatch.groupValues[2].trim()
                val nextNum = num ?: if (pageBuffers.isEmpty()) 1 else currentChapterNum + 1
                val cleanTitle = if (tail.isNotBlank()) tail else line
                if (pageBuffers.isNotEmpty() && pageBuffers.last().third.isNotEmpty()) {
                    currentPageNum++
                }
                currentChapterNum = nextNum
                currentChapterTitle = cleanTitle
                pageBuffers.add(Triple(currentChapterNum, currentChapterTitle, mutableListOf()))
                pageNumbers.add(currentPageNum)
                continue
            }

            ensurePageBuffer()
            // Automatically paginate very long pastes cleanly
            if (pageBuffers.last().third.joinToString(" ").length > 1400) {
                currentPageNum++
                pageBuffers.add(Triple(currentChapterNum, currentChapterTitle, mutableListOf()))
                pageNumbers.add(currentPageNum)
            }
            pageBuffers.last().third.add(line)
        }

        if (pageBuffers.isEmpty()) {
            pageBuffers.add(Triple(1, defaultTitle, mutableListOf(normalized)))
            pageNumbers.add(1)
        }

        val structuredPages = mutableListOf<StructuredPage>()
        var totalFiltered = 0
        pageBuffers.forEachIndexed { idx, (chNum, chTitle, contentLines) ->
            if (contentLines.isEmpty()) return@forEachIndexed
            val pageRaw = contentLines.joinToString("\n")
            val hasTable = contentLines.count { it.contains('|') || it.contains('\t') || Regex("""\s{3,}""").containsMatchIn(it) } >= 2
            val hasFormula = LanguageUtils.containsFormulaMarkers(pageRaw)
            val sentences = splitAcademicSentences(pageRaw)
            var filteredCount = 0
            val kept = mutableListOf<String>()
            for (s in sentences) {
                val isActivity = ACTIVITY_NOISE_PATTERNS.any { it.containsMatchIn(s) }
                val hasValue = HIGH_VALUE_INDICATORS.any { s.contains(it, ignoreCase = true) }
                when {
                    s.length < 18 -> filteredCount++
                    isActivity && !hasValue -> filteredCount++
                    else -> kept.add(s)
                }
            }
            totalFiltered += filteredCount
            structuredPages.add(
                StructuredPage(
                    chapterNumber = chNum,
                    chapterTitle = chTitle,
                    pageNumber = pageNumbers[idx],
                    rawText = pageRaw,
                    academicSentences = kept.ifEmpty { sentences.filter { it.length >= 16 } },
                    filteredActivityCount = filteredCount,
                    hasFormula = hasFormula,
                    hasTable = hasTable,
                    language = LanguageUtils.detectLanguage(pageRaw),
                )
            )
        }

        val chapters = structuredPages
            .groupBy { it.chapterNumber }
            .toSortedMap()
            .map { (chNum, pages) ->
                val title = pages.first().chapterTitle
                val summarySource = pages.flatMap { it.academicSentences }.take(2).joinToString(" ")
                StructuredChapter(
                    chapterNumber = chNum,
                    title = title,
                    startPage = pages.minOf { it.pageNumber },
                    endPage = pages.maxOf { it.pageNumber },
                    summary = summarySource.take(220),
                    pages = pages,
                )
            }

        return StructuredDocument(
            detectedLanguage = overallLang,
            chapters = chapters,
            totalPages = structuredPages.size.coerceAtLeast(1),
            totalFilteredActivities = totalFiltered,
        )
    }

    fun splitAcademicSentences(text: String): List<String> {
        return text
            .replace("\n", " . ")
            .split(Regex("""(?<=[.!?؟؛])\s+|\s+\.\s+"""))
            .map { it.trim().trimEnd('.') }
            .filter { it.length >= 14 && it.any { ch -> ch.isLetter() } }
            .distinct()
    }
}
