package com.example.engine.question

import com.example.core.DifficultyLevel
import com.example.core.QuestionType

/**
 * Calibrates exam difficulty quotas across levels 1..5 and estimates cognitive
 * complexity based on reasoning cues, concept synthesis, and exception handling.
 */
object DifficultyCalibrator {

    fun allocateDifficultyTargets(
        total: Int,
        percents: Map<DifficultyLevel, Int>,
    ): List<DifficultyLevel> {
        if (total <= 0) return emptyList()
        val activeSum = percents.values.sum().coerceAtLeast(1)
        val normalized = DifficultyLevel.entries.map { level ->
            val pct = (percents[level] ?: 0).coerceAtLeast(0)
            val exact = (total * pct).toDouble() / activeSum.toDouble()
            Triple(level, exact.toInt(), exact - exact.toInt())
        }.toMutableList()

        var remainder = total - normalized.sumOf { it.second }
        val sortedRemainders = normalized.indices.sortedByDescending { normalized[it].third }
        var idx = 0
        while (remainder > 0 && sortedRemainders.isNotEmpty()) {
            val targetIdx = sortedRemainders[idx % sortedRemainders.size]
            val item = normalized[targetIdx]
            normalized[targetIdx] = item.copy(second = item.second + 1)
            remainder--
            idx++
        }

        val result = mutableListOf<DifficultyLevel>()
        normalized.forEach { (level, count, _) -> repeat(count) { result.add(level) } }
        return result.ifEmpty { List(total) { DifficultyLevel.SCHOOL_ADVANCED } }
    }

    fun estimateQuestionComplexity(draft: GeneratedQuestionDraft): Int {
        var score = 1
        val stem = draft.stem.lowercase()
        val reasoningCues = listOf(
            "compare", "contrast", "infer", "deduce", "exception", "if ", "consequence",
            "relationship", "combined", "why does", "most likely", "both",
            "مقایسه", "تفاوت", "استنتاج", "استثنا", "چرا", "اگر", "رابطه", "ترکیب", "پیامد",
        )
        if (draft.type in setOf(QuestionType.ANALYTICAL, QuestionType.MULTI_CONCEPT)) score += 2
        if (draft.type == QuestionType.MATCHING || draft.type == QuestionType.SHORT_ANSWER) score += 1
        if (draft.conceptCount >= 2) score += 1
        if (draft.isExceptionBased) score += 1
        if (reasoningCues.any { stem.contains(it) }) score += 1
        if (draft.stem.length > 130) score += 1
        return score.coerceIn(1, 5)
    }
}
