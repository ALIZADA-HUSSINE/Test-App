package com.example.engine.question

import com.example.core.ConceptCategory
import com.example.core.DifficultyLevel
import com.example.core.ExamConfiguration
import com.example.core.ExamMode
import com.example.core.LanguageUtils
import com.example.core.MatchingPair
import com.example.core.QuestionType
import com.example.core.QuestionValidationState
import com.example.data.ConceptEntity
import com.example.data.JsonCodec
import com.example.data.KnowledgeEdgeEntity
import com.example.data.QuestionEntity
import com.example.data.ValidationLogEntity
import kotlin.random.Random

data class GenerationOutcome(
    val acceptedQuestions: List<QuestionEntity>,
    val rejectedLogs: List<ValidationLogEntity>,
    val avgConfidence: Int,
)

/**
 * AAA Offline Question Generation Engine.
 * Synthesizes rigorous, unambiguous questions strictly from the analyzed textbook's
 * concepts, definitions, formulas, exceptions, and Knowledge Graph edges.
 * Every generated question is immediately routed through the 10-stage ValidationPipeline.
 */
object QuestionGenerator {

    fun generateExam(
        config: ExamConfiguration,
        concepts: List<ConceptEntity>,
        edges: List<KnowledgeEdgeEntity>,
        seed: Long = System.currentTimeMillis(),
    ): GenerationOutcome {
        val rng = Random(seed)
        val filteredConcepts = if (config.mode == ExamMode.TARGETED && config.selectedChapterIds.isNotEmpty()) {
            concepts.filter { it.chapterId in config.selectedChapterIds }.ifEmpty { concepts }
        } else {
            concepts
        }
        if (filteredConcepts.isEmpty()) {
            return GenerationOutcome(emptyList(), emptyList(), 0)
        }

        val orderedPool = if (config.prioritizeHighImportance) {
            filteredConcepts.sortedWith(
                compareByDescending<ConceptEntity> { it.importanceScore }
                    .thenByDescending { it.graphCentrality }
            )
        } else {
            filteredConcepts.shuffled(rng)
        }

        // Build requested queue of (QuestionType, DifficultyLevel)
        val requestedTypes = mutableListOf<QuestionType>()
        config.typeCounts.forEach { (type, count) ->
            repeat(count.coerceAtLeast(0)) { requestedTypes.add(type) }
        }
        if (requestedTypes.isEmpty()) {
            repeat(config.totalQuestions.coerceAtLeast(1)) { requestedTypes.add(QuestionType.MCQ) }
        }
        while (requestedTypes.size < config.totalQuestions) {
            requestedTypes.add(QuestionType.MCQ)
        }
        val trimmedTypes = requestedTypes.take(config.totalQuestions.coerceAtLeast(1))
        val targetLevels = DifficultyCalibrator.allocateDifficultyTargets(
            trimmedTypes.size,
            config.difficultyPercents,
        ).shuffled(rng)

        val conceptById = filteredConcepts.associateBy { it.id }
        val accepted = mutableListOf<QuestionEntity>()
        val acceptedStems = mutableListOf<String>()
        val rejectedLogs = mutableListOf<ValidationLogEntity>()

        for (slot in trimmedTypes.indices) {
            val type = trimmedTypes[slot]
            val difficulty = targetLevels[slot].level
            var produced = false

            // Try up to 6 distinct anchor concepts/variants to satisfy quality gate
            for (attempt in 0 until 6) {
                val anchor = orderedPool[(slot * 3 + attempt) % orderedPool.size]
                val peerEdge = edges.firstOrNull { it.sourceConceptId == anchor.id || it.targetConceptId == anchor.id }
                val linkedConcept = peerEdge?.let { edge ->
                    val otherId = if (edge.sourceConceptId == anchor.id) edge.targetConceptId else edge.sourceConceptId
                    conceptById[otherId]
                }

                val draft = buildDraft(
                    type = type,
                    difficulty = difficulty,
                    anchor = anchor,
                    linked = linkedConcept,
                    pool = orderedPool,
                    attempt = attempt,
                    rng = rng,
                    edgeEvidence = peerEdge?.evidenceSnippet,
                )

                val report = ValidationPipeline.validate(draft, acceptedStems)
                if (report.finalState != QuestionValidationState.REJECTED) {
                    accepted.add(
                        QuestionEntity(
                            examId = 0,
                            textbookId = config.textbookId,
                            chapterId = draft.chapterId,
                            orderIndex = accepted.size,
                            conceptNames = draft.conceptNames,
                            type = draft.type.name,
                            difficultyLevel = draft.targetDifficulty,
                            stem = draft.stem,
                            optionsJson = JsonCodec.encodeStringList(draft.options),
                            correctAnswer = draft.correctAnswer,
                            matchingPairsJson = JsonCodec.encodeMatchingPairs(draft.matchingPairs),
                            explanation = draft.explanation,
                            sourcePage = draft.sourcePage,
                            sourceSnippet = draft.sourceSnippet,
                            languageCode = draft.languageCode,
                            validationState = report.finalState.name,
                            confidenceScore = report.confidenceScore,
                            validationReportJson = JsonCodec.encodeValidationReport(report),
                        )
                    )
                    acceptedStems.add(draft.stem)
                    produced = true
                    break
                } else {
                    val failedStage = report.stages.firstOrNull { it.status.name == "FAILED" }?.stageName ?: "Quality Gate"
                    rejectedLogs.add(
                        ValidationLogEntity(
                            textbookId = config.textbookId,
                            examId = null,
                            questionPreview = draft.stem.take(90),
                            failedStage = failedStage,
                            reason = report.summary,
                            confidenceScore = report.confidenceScore,
                        )
                    )
                }
            }

            if (!produced && orderedPool.size >= 2) {
                // Fallback to verified short-answer analytical item anchored strictly on a unique concept
                val anchor = orderedPool[slot % orderedPool.size]
                val fbDraft = buildShortAnswerDraft(anchor, difficulty, slot + 1)
                val fbReport = ValidationPipeline.validate(fbDraft, acceptedStems)
                if (fbReport.finalState != QuestionValidationState.REJECTED) {
                    accepted.add(
                        QuestionEntity(
                            examId = 0,
                            textbookId = config.textbookId,
                            chapterId = fbDraft.chapterId,
                            orderIndex = accepted.size,
                            conceptNames = fbDraft.conceptNames,
                            type = fbDraft.type.name,
                            difficultyLevel = fbDraft.targetDifficulty,
                            stem = fbDraft.stem,
                            optionsJson = "[]",
                            correctAnswer = fbDraft.correctAnswer,
                            matchingPairsJson = "[]",
                            explanation = fbDraft.explanation,
                            sourcePage = fbDraft.sourcePage,
                            sourceSnippet = fbDraft.sourceSnippet,
                            languageCode = fbDraft.languageCode,
                            validationState = fbReport.finalState.name,
                            confidenceScore = fbReport.confidenceScore,
                            validationReportJson = JsonCodec.encodeValidationReport(fbReport),
                        )
                    )
                    acceptedStems.add(fbDraft.stem)
                }
            }
        }

        val avgConf = if (accepted.isEmpty()) 0 else accepted.map { it.confidenceScore }.average().toInt()
        return GenerationOutcome(accepted, rejectedLogs, avgConf)
    }

    private fun buildDraft(
        type: QuestionType,
        difficulty: Int,
        anchor: ConceptEntity,
        linked: ConceptEntity?,
        pool: List<ConceptEntity>,
        attempt: Int,
        rng: Random,
        edgeEvidence: String?,
    ): GeneratedQuestionDraft {
        return when (type) {
            QuestionType.MCQ -> buildMcqDraft(anchor, linked, pool, difficulty, attempt, rng)
            QuestionType.TRUE_FALSE -> buildTrueFalseDraft(anchor, pool, difficulty, attempt)
            QuestionType.FILL_BLANK -> buildFillBlankDraft(anchor, difficulty, attempt)
            QuestionType.MATCHING -> buildMatchingDraft(anchor, pool, difficulty, rng)
            QuestionType.SHORT_ANSWER -> buildShortAnswerDraft(anchor, difficulty, attempt)
            QuestionType.ANALYTICAL -> buildAnalyticalDraft(anchor, linked, difficulty, edgeEvidence)
            QuestionType.MULTI_CONCEPT -> buildMultiConceptDraft(anchor, linked ?: pool.firstOrNull { it.id != anchor.id } ?: anchor, difficulty, edgeEvidence)
        }
    }

    private fun buildMcqDraft(
        anchor: ConceptEntity,
        linked: ConceptEntity?,
        pool: List<ConceptEntity>,
        difficulty: Int,
        attempt: Int,
        rng: Random,
    ): GeneratedQuestionDraft {
        val isRtl = LanguageUtils.isRtlText(anchor.name + anchor.definition)
        val sameCat = pool.filter { it.id != anchor.id && it.category == anchor.category }
        val otherPeers = pool.filter { it.id != anchor.id && it.name != anchor.name }
        val distractorPool = (sameCat + otherPeers).distinctBy { LanguageUtils.normalizeForComparison(it.name) }

        val askForTerm = difficulty <= 2 || attempt % 2 == 0
        val distractors: List<String>
        val correct: String
        val stem: String

        if (askForTerm) {
            correct = anchor.name
            val snippet = anchor.definition.take(155).trimEnd('.', '،', ';')
            stem = if (isRtl) {
                when {
                    difficulty >= 5 && linked != null ->
                        "بر اساس متن کتاب و در مقایسه با «${linked.name}»، کدام مفهوم دقیقاً این ویژگی یا تعریف را بیان می‌کند: «$snippet»؟"
                    difficulty == 4 ->
                        "در تحلیل علمی فصل، کدام اصطلاح به‌درستی با توصیف زیر مطابقت دارد و جایگزین مفاهیم مشابه نمی‌شود: «$snippet»؟"
                    difficulty == 3 ->
                        "کدام مفهوم در متن آموزشی توضیح زیر را در بردارد: «$snippet»؟"
                    else ->
                        "بر اساس صفحه ${anchor.pageNumber} کتاب، «$snippet» تعریف کدام مفهوم است؟"
                }
            } else {
                when {
                    difficulty >= 5 && linked != null ->
                        "Synthesizing the source definition alongside ${linked.name}, which concept strictly satisfies the condition: \"$snippet\"?"
                    difficulty == 4 ->
                        "Carefully distinguishing related academic terms on page ${anchor.pageNumber}, which concept precisely matches: \"$snippet\"?"
                    difficulty == 3 ->
                        "Applying the chapter framework, which concept is best represented by: \"$snippet\"?"
                    else ->
                        "According to the textbook, which term is defined as: \"$snippet\"?"
                }
            }
            val rawD = distractorPool.map { it.name }.take(3).toMutableList()
            while (rawD.size < 3) {
                rawD.add(if (isRtl) "مفهوم تکمیلی ${rawD.size + 1}" else "Alternative Mechanism ${rawD.size + 1}")
            }
            distractors = rawD
        } else {
            correct = anchor.definition.take(120).trimEnd('.', '،')
            stem = if (isRtl) {
                when {
                    difficulty >= 4 -> "کدام گزینه تحلیل صحیح‌تری از «${anchor.name}» بر مبنای متن کتاب ارائه می‌دهد؟"
                    else -> "بر اساس متن کتاب درسی، تعریف دقیق «${anchor.name}» کدام است؟"
                }
            } else {
                when {
                    difficulty >= 5 -> "Deduce which statement accurately characterizes ${anchor.name} without contradicting the chapter principles:"
                    difficulty == 4 -> "Which statement best captures the precise academic role of ${anchor.name} as stated in the source?"
                    else -> "Which of the following correctly describes ${anchor.name}?"
                }
            }
            val rawD = distractorPool.map { it.definition.take(120).trimEnd('.', '،') }.distinct().take(3).toMutableList()
            while (rawD.size < 3) {
                rawD.add(if (isRtl) "توصیف جایگزین علمی شماره ${rawD.size + 1}" else "Distinct textbook definition variant ${rawD.size + 1}")
            }
            distractors = rawD
        }

        val options = (distractors + correct).shuffled(rng)
        val explanation = if (isRtl) {
            "بر اساس صفحه ${anchor.pageNumber}: «${anchor.sourceSnippet}» (${anchor.importanceReason})."
        } else {
            "Verified on page ${anchor.pageNumber}: \"${anchor.sourceSnippet}\" [Importance ${anchor.importanceScore}/5: ${anchor.importanceReason}]."
        }

        return GeneratedQuestionDraft(
            chapterId = anchor.chapterId,
            conceptNames = listOfNotNull(anchor.name, linked?.name?.takeIf { difficulty >= 5 }).joinToString(" • "),
            conceptCount = if (difficulty >= 5 && linked != null) 2 else 1,
            type = QuestionType.MCQ,
            targetDifficulty = difficulty,
            stem = stem,
            options = options,
            correctAnswer = correct,
            matchingPairs = emptyList(),
            explanation = explanation,
            sourcePage = anchor.pageNumber,
            sourceSnippet = anchor.sourceSnippet,
            languageCode = anchor.languageCode,
            isExceptionBased = anchor.exceptionNote != null,
        )
    }

    private fun buildTrueFalseDraft(
        anchor: ConceptEntity,
        pool: List<ConceptEntity>,
        difficulty: Int,
        attempt: Int,
    ): GeneratedQuestionDraft {
        val isRtl = LanguageUtils.isRtlText(anchor.name + anchor.definition)
        val makeFalse = attempt % 2 == 1 && pool.size >= 2
        val swap = if (makeFalse) pool.firstOrNull { it.id != anchor.id && it.name != anchor.name } else null
        val defPart = if (makeFalse && swap != null) swap.definition.take(135) else anchor.definition.take(135)

        val stem = if (isRtl) {
            val prefix = if (difficulty >= 4) "درستی یا نادرستی این گزاره تحلیلی را تعیین کنید: " else "آیا عبارت زیر بر اساس کتاب درست است؟ "
            "$prefix«${anchor.name}» عبارت است از: $defPart"
        } else {
            val prefix = if (difficulty >= 4) "Evaluate this conceptual claim from the source: " else "Determine whether the following statement is true or false: "
            "$prefix${anchor.name} refers to $defPart."
        }
        val correct = if (isRtl) {
            if (makeFalse) "نادرست" else "درست"
        } else {
            if (makeFalse) "False" else "True"
        }
        val options = if (isRtl) listOf("درست", "نادرست") else listOf("True", "False")
        val explanation = if (makeFalse && swap != null) {
            if (isRtl) "نادرست است؛ این تعریف متعلق به «${swap.name}» است. در صفحه ${anchor.pageNumber} آمده: ${anchor.sourceSnippet}"
            else "False. That statement describes ${swap.name}, not ${anchor.name}. Page ${anchor.pageNumber} states: \"${anchor.sourceSnippet}\"."
        } else {
            if (isRtl) "درست است. منبع در صفحه ${anchor.pageNumber}: ${anchor.sourceSnippet}"
            else "True. Directly supported by page ${anchor.pageNumber}: \"${anchor.sourceSnippet}\"."
        }

        return GeneratedQuestionDraft(
            chapterId = anchor.chapterId,
            conceptNames = listOfNotNull(anchor.name, swap?.name).joinToString(" • "),
            conceptCount = if (swap != null) 2 else 1,
            type = QuestionType.TRUE_FALSE,
            targetDifficulty = difficulty,
            stem = stem,
            options = options,
            correctAnswer = correct,
            matchingPairs = emptyList(),
            explanation = explanation,
            sourcePage = anchor.pageNumber,
            sourceSnippet = anchor.sourceSnippet,
            languageCode = anchor.languageCode,
        )
    }

    private fun buildFillBlankDraft(
        anchor: ConceptEntity,
        difficulty: Int,
        attempt: Int,
    ): GeneratedQuestionDraft {
        val isRtl = LanguageUtils.isRtlText(anchor.name + anchor.definition)
        val maskedSource = if (anchor.sourceSnippet.contains(anchor.name, ignoreCase = true)) {
            anchor.sourceSnippet.replace(Regex(Regex.escape(anchor.name), RegexOption.IGNORE_CASE), "__________")
        } else {
            if (isRtl) "__________ عبارت است از ${anchor.definition.take(140)}"
            else "__________ is defined as ${anchor.definition.take(140)}"
        }
        val stem = if (isRtl) {
            "جای خالی را با اصطلاح دقیق علمی پر کنید (صفحه ${anchor.pageNumber}):\n$maskedSource"
        } else {
            "Complete the academic statement with the exact source concept:\n$maskedSource"
        }
        val explanation = if (isRtl) {
            "پاسخ دقیق «${anchor.name}» است. منبع صفحه ${anchor.pageNumber}: ${anchor.sourceSnippet}"
        } else {
            "The exact concept is \"${anchor.name}\" (page ${anchor.pageNumber}): \"${anchor.sourceSnippet}\"."
        }

        return GeneratedQuestionDraft(
            chapterId = anchor.chapterId,
            conceptNames = anchor.name,
            conceptCount = 1,
            type = QuestionType.FILL_BLANK,
            targetDifficulty = difficulty.coerceAtLeast(1),
            stem = stem,
            options = emptyList(),
            correctAnswer = anchor.name,
            matchingPairs = emptyList(),
            explanation = explanation,
            sourcePage = anchor.pageNumber,
            sourceSnippet = anchor.sourceSnippet,
            languageCode = anchor.languageCode,
        )
    }

    private fun buildMatchingDraft(
        anchor: ConceptEntity,
        pool: List<ConceptEntity>,
        difficulty: Int,
        rng: Random,
    ): GeneratedQuestionDraft {
        val isRtl = LanguageUtils.isRtlText(anchor.name + anchor.definition)
        val chosen = (listOf(anchor) + pool.filter { it.id != anchor.id })
            .distinctBy { it.normalizedName }
            .take(4)
        val pairs = chosen.map {
            MatchingPair(
                term = it.name,
                definition = it.definition.take(92).trimEnd('.', '،'),
            )
        }
        val stem = if (isRtl) {
            "هر مفهوم را با تعریف یا نقش علمی دقیق آن در کتاب مطابقت دهید:"
        } else {
            "Match each core academic concept with its corresponding textbook definition or mechanism:"
        }
        val answerKey = pairs.joinToString("; ") { "${it.term} → ${it.definition.take(28)}" }
        val explanation = if (isRtl) {
            "مفاهیم بر اساس صفحات منبع (${chosen.joinToString(", ") { "ص ${it.pageNumber}" }}) تطبیق داده شده‌اند."
        } else {
            "All pairs verified directly against textbook pages ${chosen.joinToString(", ") { "p.${it.pageNumber}" }}."
        }

        return GeneratedQuestionDraft(
            chapterId = anchor.chapterId,
            conceptNames = chosen.joinToString(" • ") { it.name },
            conceptCount = chosen.size,
            type = QuestionType.MATCHING,
            targetDifficulty = difficulty.coerceAtLeast(2),
            stem = stem,
            options = pairs.map { it.definition }.shuffled(rng),
            correctAnswer = answerKey,
            matchingPairs = pairs,
            explanation = explanation,
            sourcePage = anchor.pageNumber,
            sourceSnippet = chosen.joinToString(" | ") { it.sourceSnippet.take(80) },
            languageCode = anchor.languageCode,
        )
    }

    private fun buildShortAnswerDraft(
        anchor: ConceptEntity,
        difficulty: Int,
        attempt: Int,
    ): GeneratedQuestionDraft {
        val isRtl = LanguageUtils.isRtlText(anchor.name + anchor.definition)
        val stem = if (isRtl) {
            "مفهوم «${anchor.name}» را به‌صورت دقیق و علمی توضیح دهید و به نقش آن در متن اشاره کنید (بخش ${attempt + 1})."
        } else {
            "State the precise definition of ${anchor.name} and explain its significance according to the textbook (item ${attempt + 1})."
        }
        val keyAnswer = anchor.definition.take(150)
        val explanation = if (isRtl) {
            "معیار نمره‌دهی بر اساس صفحه ${anchor.pageNumber}: ${anchor.sourceSnippet}"
        } else {
            "Grading rubric anchored to page ${anchor.pageNumber}: \"${anchor.sourceSnippet}\"."
        }

        return GeneratedQuestionDraft(
            chapterId = anchor.chapterId,
            conceptNames = anchor.name,
            conceptCount = 1,
            type = QuestionType.SHORT_ANSWER,
            targetDifficulty = difficulty,
            stem = stem,
            options = emptyList(),
            correctAnswer = keyAnswer,
            matchingPairs = emptyList(),
            explanation = explanation,
            sourcePage = anchor.pageNumber,
            sourceSnippet = anchor.sourceSnippet,
            languageCode = anchor.languageCode,
        )
    }

    private fun buildAnalyticalDraft(
        anchor: ConceptEntity,
        linked: ConceptEntity?,
        difficulty: Int,
        edgeEvidence: String?,
    ): GeneratedQuestionDraft {
        val isRtl = LanguageUtils.isRtlText(anchor.name + anchor.definition)
        val isExc = anchor.exceptionNote != null
        val stem = if (isRtl) {
            when {
                isExc -> "با توجه به استثنا و شرط ذکرشده در صفحه ${anchor.pageNumber}، چرا «${anchor.name}» در تمامی شرایط به‌صورت یکسان عمل نمی‌کند؟"
                linked != null -> "رابطه علت و معلولی یا وابستگی علمی میان «${anchor.name}» و «${linked.name}» را بر اساس متن تحلیل کنید."
                else -> "چگونه تغییر در شرایط «${anchor.name}» پیامد سیستماتیک ایجاد می‌کند؟ با تکیه بر متن استدلال کنید."
            }
        } else {
            when {
                isExc -> "Analyze the exception noted on page ${anchor.pageNumber}: why does ${anchor.name} deviate under specific conditions?"
                linked != null -> "Using textbook evidence, analyze the causal or structural relationship between ${anchor.name} and ${linked.name}."
                else -> "Explain why ${anchor.name} represents a high-importance principle in this chapter and deduce its practical consequence."
            }
        }
        val source = edgeEvidence ?: anchor.exceptionNote ?: anchor.sourceSnippet
        val explanation = if (isRtl) {
            "تحلیل مرجع (صفحه ${anchor.pageNumber}): $source"
        } else {
            "Model analytical rationale (page ${anchor.pageNumber}): \"$source\"."
        }

        return GeneratedQuestionDraft(
            chapterId = anchor.chapterId,
            conceptNames = listOfNotNull(anchor.name, linked?.name).joinToString(" • "),
            conceptCount = if (linked != null) 2 else 1,
            type = QuestionType.ANALYTICAL,
            targetDifficulty = difficulty.coerceAtLeast(3),
            stem = stem,
            options = emptyList(),
            correctAnswer = anchor.definition.take(160),
            matchingPairs = emptyList(),
            explanation = explanation,
            sourcePage = anchor.pageNumber,
            sourceSnippet = source,
            languageCode = anchor.languageCode,
            isExceptionBased = isExc,
        )
    }

    private fun buildMultiConceptDraft(
        a: ConceptEntity,
        b: ConceptEntity,
        difficulty: Int,
        edgeEvidence: String?,
    ): GeneratedQuestionDraft {
        val isRtl = LanguageUtils.isRtlText(a.name + b.name)
        val stem = if (isRtl) {
            "با ترکیب دو مفهوم «${a.name}» و «${b.name}»، مقایسه کنید که چگونه این دو در چهارچوب فصل به یکدیگر وابسته‌اند یا تمایز دارند."
        } else {
            "Synthesizing ${a.name} and ${b.name}, compare their core mechanisms and deduce how they interact or constrain each other in the chapter."
        }
        val combinedSnippet = (edgeEvidence ?: (a.sourceSnippet + " " + b.sourceSnippet)).take(280)
        val explanation = if (isRtl) {
            "پاسخ ترکیبی باید به هر دو مفهوم اشاره کند. ${a.name} (ص ${a.pageNumber}): ${a.definition.take(90)}؛ ${b.name} (ص ${b.pageNumber}): ${b.definition.take(90)}."
        } else {
            "Synthesis rubric: ${a.name} (p.${a.pageNumber}) — ${a.definition.take(85)}; linked with ${b.name} (p.${b.pageNumber}) — ${b.definition.take(85)}."
        }

        return GeneratedQuestionDraft(
            chapterId = a.chapterId,
            conceptNames = "${a.name} • ${b.name}",
            conceptCount = if (a.id != b.id) 2 else 1,
            type = QuestionType.MULTI_CONCEPT,
            targetDifficulty = difficulty.coerceAtLeast(4),
            stem = stem,
            options = emptyList(),
            correctAnswer = "${a.name}: ${a.definition.take(70)} | ${b.name}: ${b.definition.take(70)}",
            matchingPairs = emptyList(),
            explanation = explanation,
            sourcePage = a.pageNumber,
            sourceSnippet = combinedSnippet,
            languageCode = a.languageCode,
            isExceptionBased = a.exceptionNote != null || b.exceptionNote != null,
        )
    }
}
