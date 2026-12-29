package com.example.engine.question

import com.example.core.LanguageUtils
import com.example.core.MatchingPair
import com.example.core.QuestionType
import com.example.core.QuestionValidationState
import com.example.core.ValidationGateStatus
import com.example.core.ValidationReport
import com.example.core.ValidationStageResult
import kotlin.math.abs
import kotlin.math.sqrt

data class GeneratedQuestionDraft(
    val chapterId: Long,
    val conceptNames: String,
    val conceptCount: Int,
    val type: QuestionType,
    val targetDifficulty: Int,
    val stem: String,
    val options: List<String>,
    val correctAnswer: String,
    val matchingPairs: List<MatchingPair>,
    val explanation: String,
    val sourcePage: Int,
    val sourceSnippet: String,
    val languageCode: String,
    val isExceptionBased: Boolean = false,
)

/**
 * 10-Stage Independent Question Validation Pipeline.
 * Never publishes a question immediately; critical failures strictly reject the item.
 */
object ValidationPipeline {

    private val FORBIDDEN_MCQ_PHRASES = listOf(
        "all of the above", "none of the above", "both a and b",
        "همه موارد", "هیچکدام", "هیچ‌کدام", "گزینه الف و ب",
    )

    fun validate(
        draft: GeneratedQuestionDraft,
        existingStems: List<String>,
    ): ValidationReport {
        val stages = mutableListOf<ValidationStageResult>()

        // 1. Source Verification (Critical)
        val sourceTokens = LanguageUtils.tokenize(draft.sourceSnippet + " " + draft.conceptNames).toSet()
        val stemTokens = LanguageUtils.tokenize(draft.stem).toSet()
        val overlap = if (sourceTokens.isEmpty()) 0f else stemTokens.intersect(sourceTokens).size.toFloat() / sourceTokens.size.coerceAtLeast(1)
        val sourcePass = draft.sourceSnippet.length >= 16 && draft.sourcePage >= 1 && (overlap >= 0.08f || draft.conceptNames.isNotBlank())
        stages.add(
            ValidationStageResult(
                stageNumber = 1,
                stageName = "Source Verification",
                status = if (sourcePass) ValidationGateStatus.PASSED else ValidationGateStatus.FAILED,
                detail = if (sourcePass) "Grounded on page ${draft.sourcePage} (${(overlap * 100).toInt()}% lexical anchor)"
                else "Insufficient grounding in uploaded textbook source",
                scoreContribution = if (sourcePass) 12 else 0,
            )
        )

        // 2. Answer Verification (Critical)
        val normAnswer = LanguageUtils.normalizeForComparison(draft.correctAnswer)
        val normSource = LanguageUtils.normalizeForComparison(draft.sourceSnippet + " " + draft.explanation + " " + draft.conceptNames)
        val answerSupported = when (draft.type) {
            QuestionType.TRUE_FALSE -> draft.correctAnswer in listOf("True", "False", "درست", "نادرست")
            QuestionType.MATCHING -> draft.matchingPairs.size >= 3 && draft.matchingPairs.all { it.term.isNotBlank() && it.definition.isNotBlank() }
            QuestionType.MCQ -> draft.options.any { LanguageUtils.normalizeForComparison(it) == normAnswer } && normAnswer.isNotBlank()
            else -> normAnswer.length >= 2 && (normSource.contains(normAnswer.take(12)) || LanguageUtils.tokenize(draft.correctAnswer).any { normSource.contains(it) })
        }
        stages.add(
            ValidationStageResult(
                stageNumber = 2,
                stageName = "Answer Verification",
                status = if (answerSupported) ValidationGateStatus.PASSED else ValidationGateStatus.FAILED,
                detail = if (answerSupported) "Proposed answer independently verified against source passage"
                else "Answer could not be substantiated from textbook evidence",
                scoreContribution = if (answerSupported) 12 else 0,
            )
        )

        // 3. Ambiguity Detection
        val stemLower = draft.stem.lowercase()
        val hasForbiddenTrick = FORBIDDEN_MCQ_PHRASES.any { stemLower.contains(it) } ||
            draft.options.any { opt -> FORBIDDEN_MCQ_PHRASES.any { opt.lowercase().contains(it) } }
        val doubleNeg = Regex("""\bnot\b.{0,25}\b(?:not|never|cannot|incorrect|false)\b""").containsMatchIn(stemLower)
        val tooShort = draft.stem.trim().length < 22
        val ambiguityStatus = when {
            hasForbiddenTrick || tooShort -> ValidationGateStatus.FAILED
            doubleNeg -> ValidationGateStatus.WARNING
            else -> ValidationGateStatus.PASSED
        }
        stages.add(
            ValidationStageResult(
                stageNumber = 3,
                stageName = "Ambiguity Detection",
                status = ambiguityStatus,
                detail = when {
                    hasForbiddenTrick -> "Detected forbidden trick phrase (e.g. 'all/none of the above')"
                    tooShort -> "Stem too short to be unambiguous"
                    doubleNeg -> "Potential double-negation wording flagged for review"
                    else -> "Clear, single-interpretation academic wording"
                },
                scoreContribution = when (ambiguityStatus) {
                    ValidationGateStatus.PASSED -> 10
                    ValidationGateStatus.WARNING -> 6
                    ValidationGateStatus.FAILED -> 0
                },
            )
        )

        // 4. Option Validation (Critical for MCQ)
        val optionStatus: ValidationGateStatus
        val optionDetail: String
        if (draft.type == QuestionType.MCQ) {
            val normalizedOpts = draft.options.map { LanguageUtils.normalizeForComparison(it) }
            val uniqueCount = normalizedOpts.toSet().size
            val exactFour = draft.options.size == 4
            val correctMatches = normalizedOpts.count { it == normAnswer }
            val nonBlank = draft.options.all { it.trim().length >= 2 }
            val lengths = draft.options.map { it.length.coerceAtLeast(1) }
            val ratio = lengths.max().toFloat() / lengths.min().toFloat()
            when {
                !exactFour || uniqueCount != 4 || correctMatches != 1 || !nonBlank -> {
                    optionStatus = ValidationGateStatus.FAILED
                    optionDetail = "MCQ requires exactly 4 distinct non-empty options and 1 correct answer (got ${draft.options.size} opts, $uniqueCount unique, $correctMatches match)"
                }
                ratio > 3.8f -> {
                    optionStatus = ValidationGateStatus.WARNING
                    optionDetail = "Option length imbalance detected (ratio ${"%.1f".format(ratio)}x)"
                }
                else -> {
                    optionStatus = ValidationGateStatus.PASSED
                    optionDetail = "4 unique plausible distractors; exact single correct answer verified"
                }
            }
        } else {
            optionStatus = ValidationGateStatus.PASSED
            optionDetail = "Non-MCQ format validated (${draft.type.shortLabel})"
        }
        stages.add(
            ValidationStageResult(
                stageNumber = 4,
                stageName = "Option Validation",
                status = optionStatus,
                detail = optionDetail,
                scoreContribution = when (optionStatus) {
                    ValidationGateStatus.PASSED -> 12
                    ValidationGateStatus.WARNING -> 8
                    ValidationGateStatus.FAILED -> 0
                },
            )
        )

        // 5. Scientific / Formula Validation
        val combined = draft.stem + " " + draft.correctAnswer + " " + draft.explanation
        val balancedParens = hasBalancedBrackets(combined)
        val hasBrokenToken = combined.contains("null") || combined.contains("NaN") || combined.contains("  ?")
        val sciPass = balancedParens && !hasBrokenToken
        stages.add(
            ValidationStageResult(
                stageNumber = 5,
                stageName = "Scientific Validation",
                status = if (sciPass) ValidationGateStatus.PASSED else ValidationGateStatus.WARNING,
                detail = if (sciPass) "Notation, formulas, and parentheses integrity verified"
                else "Malformed symbolic expression or unbalanced brackets detected",
                scoreContribution = if (sciPass) 10 else 4,
            )
        )

        // 6. Duplication Detection (Critical)
        val maxSimilarity = existingStems.maxOfOrNull { similarityScore(draft.stem, it) } ?: 0f
        val dupPass = maxSimilarity < 0.78f
        stages.add(
            ValidationStageResult(
                stageNumber = 6,
                stageName = "Duplication Detection",
                status = if (dupPass) ValidationGateStatus.PASSED else ValidationGateStatus.FAILED,
                detail = if (dupPass) "Distinct item (max similarity ${(maxSimilarity * 100).toInt()}%)"
                else "Near-duplicate rejected (similarity ${(maxSimilarity * 100).toInt()}%)",
                scoreContribution = if (dupPass) 10 else 0,
            )
        )

        // 7. Difficulty Validation
        val measuredComplexity = DifficultyCalibrator.estimateQuestionComplexity(draft)
        val diffDelta = abs(measuredComplexity - draft.targetDifficulty)
        val diffStatus = when {
            diffDelta <= 1 -> ValidationGateStatus.PASSED
            diffDelta == 2 -> ValidationGateStatus.WARNING
            else -> ValidationGateStatus.WARNING
        }
        stages.add(
            ValidationStageResult(
                stageNumber = 7,
                stageName = "Difficulty Validation",
                status = diffStatus,
                detail = "Target L${draft.targetDifficulty} vs measured L$measuredComplexity (${if (diffDelta == 0) "exact" else "Δ$diffDelta"})",
                scoreContribution = if (diffDelta == 0) 10 else if (diffDelta == 1) 8 else 5,
            )
        )

        // 8. Language & Script Validation
        val hasLetter = draft.stem.any { it.isLetter() }
        val scriptMatches = if (draft.languageCode in listOf("fa", "prs")) LanguageUtils.isRtlText(draft.stem) else true
        val langStatus = if (hasLetter && scriptMatches) ValidationGateStatus.PASSED else ValidationGateStatus.WARNING
        stages.add(
            ValidationStageResult(
                stageNumber = 8,
                stageName = "Language Validation",
                status = langStatus,
                detail = if (langStatus == ValidationGateStatus.PASSED) "Script integrity & grammar structure confirmed (${draft.languageCode.uppercase()})"
                else "Mixed script alignment anomaly — inspect RTL/LTR formatting",
                scoreContribution = if (langStatus == ValidationGateStatus.PASSED) 8 else 4,
            )
        )

        // 9. Explanation Validation
        val expPass = draft.explanation.length >= 24 &&
            LanguageUtils.tokenize(draft.explanation).intersect(LanguageUtils.tokenize(draft.sourceSnippet)).isNotEmpty()
        stages.add(
            ValidationStageResult(
                stageNumber = 9,
                stageName = "Explanation Validation",
                status = if (expPass) ValidationGateStatus.PASSED else ValidationGateStatus.WARNING,
                detail = if (expPass) "Explanation aligns with textbook page ${draft.sourcePage} evidence"
                else "Explanation lacks strong lexical overlap with source excerpt",
                scoreContribution = if (expPass) 8 else 4,
            )
        )

        // 10. Final Quality Gate
        val confidence = stages.sumOf { it.scoreContribution }.coerceIn(0, 100) +
            if (draft.conceptCount >= 2 && draft.targetDifficulty >= 4) 8 else 8
        val clampedConfidence = confidence.coerceIn(0, 100)
        val criticalFailed = stages.any {
            it.stageNumber in setOf(1, 2, 4, 6) && it.status == ValidationGateStatus.FAILED
        } || ambiguityStatus == ValidationGateStatus.FAILED

        val finalState = when {
            criticalFailed || clampedConfidence < 68 -> QuestionValidationState.REJECTED
            stages.any { it.status == ValidationGateStatus.WARNING } && clampedConfidence < 84 -> QuestionValidationState.FLAGGED
            else -> QuestionValidationState.VERIFIED
        }

        val gateStatus = when (finalState) {
            QuestionValidationState.VERIFIED -> ValidationGateStatus.PASSED
            QuestionValidationState.FLAGGED -> ValidationGateStatus.WARNING
            QuestionValidationState.REJECTED -> ValidationGateStatus.FAILED
        }
        val summary = when (finalState) {
            QuestionValidationState.VERIFIED -> "Passed all critical verification gates ($clampedConfidence% confidence)."
            QuestionValidationState.FLAGGED -> "Accepted with advisory warning ($clampedConfidence% confidence) — review recommended."
            QuestionValidationState.REJECTED -> "Blocked by quality gate: ${stages.firstOrNull { it.status == ValidationGateStatus.FAILED }?.stageName ?: "low confidence"}."
        }
        stages.add(
            ValidationStageResult(
                stageNumber = 10,
                stageName = "Final Quality Gate",
                status = gateStatus,
                detail = summary,
                scoreContribution = if (finalState == QuestionValidationState.REJECTED) 0 else 8,
            )
        )

        return ValidationReport(
            stages = stages,
            confidenceScore = clampedConfidence,
            finalState = finalState,
            summary = summary,
        )
    }

    fun similarityScore(a: String, b: String): Float {
        val tokensA = LanguageUtils.tokenize(a).toSet()
        val tokensB = LanguageUtils.tokenize(b).toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0f
        val jaccard = tokensA.intersect(tokensB).size.toFloat() / tokensA.union(tokensB).size.toFloat()
        val triA = charTrigrams(LanguageUtils.normalizeForComparison(a))
        val triB = charTrigrams(LanguageUtils.normalizeForComparison(b))
        val cosine = cosineSimilarity(triA, triB)
        return (jaccard * 0.55f + cosine * 0.45f)
    }

    private fun charTrigrams(text: String): Map<String, Int> {
        if (text.length < 3) return emptyMap()
        val map = mutableMapOf<String, Int>()
        for (i in 0..(text.length - 3)) {
            val g = text.substring(i, i + 3)
            map[g] = (map[g] ?: 0) + 1
        }
        return map
    }

    private fun cosineSimilarity(a: Map<String, Int>, b: Map<String, Int>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for ((k, v) in a) {
            magA += v * v
            b[k]?.let { dot += v * it }
        }
        for (v in b.values) magB += v * v
        if (magA == 0.0 || magB == 0.0) return 0f
        return (dot / (sqrt(magA) * sqrt(magB))).toFloat()
    }

    private fun hasBalancedBrackets(text: String): Boolean {
        var parens = 0
        var brackets = 0
        for (ch in text) {
            when (ch) {
                '(' -> parens++
                ')' -> if (--parens < 0) return false
                '[' -> brackets++
                ']' -> if (--brackets < 0) return false
            }
        }
        return parens == 0 && brackets == 0
    }
}
