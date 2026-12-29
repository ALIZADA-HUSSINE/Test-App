package com.example.core

/**
 * Core academic domain enumerations shared across all ExamForge engines,
 * database persistence, and Compose UI layers.
 */
enum class SourceType(val displayName: String) {
    PDF("PDF Textbook"),
    IMAGE_OCR("Scanned Page / OCR"),
    TEXT_PASTE("Direct Textbook Text"),
    CORPUS("Built-in Test Corpus"),
}

enum class ScriptLanguage(val code: String, val displayName: String, val isRtl: Boolean) {
    ENGLISH("en", "English", false),
    PERSIAN("fa", "Persian (فارسی)", true),
    DARI("prs", "Dari (دری)", true),
    MIXED_RTL("mix-rtl", "Mixed (Persian/EN)", true),
    MIXED_LTR("mix-ltr", "Mixed (EN/Persian)", false),
}

enum class ConceptCategory(val label: String) {
    DEFINITION("Definition"),
    PRINCIPLE("Principle / Law"),
    FORMULA("Formula / Equation"),
    CLASSIFICATION("Classification"),
    PROCESS("Process / Mechanism"),
    EXCEPTION("Exception / Edge Case"),
    CAUSE_EFFECT("Cause & Effect"),
    TERM("Key Terminology"),
}

enum class RelationType(val label: String) {
    IS_DEFINED_AS("Defined As"),
    CAUSES("Causes"),
    DEPENDS_ON("Depends On"),
    CONTRASTS_WITH("Contrasts"),
    PART_OF("Part Of"),
    CLASSIFIES("Classifies"),
    EXCEPTION_TO("Exception To"),
    FORMULA_RELATES("Formula Link"),
}

enum class QuestionType(val code: String, val displayName: String, val shortLabel: String) {
    MCQ("MCQ", "Multiple Choice", "MCQ"),
    TRUE_FALSE("TF", "True / False", "T/F"),
    FILL_BLANK("FB", "Fill in the Blanks", "Blank"),
    MATCHING("MT", "Matching", "Match"),
    SHORT_ANSWER("SA", "Short Answer", "Short"),
    ANALYTICAL("AN", "Analytical", "Analytical"),
    MULTI_CONCEPT("MC", "Multi-Concept", "Synthesis"),
}

enum class DifficultyLevel(
    val level: Int,
    val label: String,
    val subtitle: String,
) {
    SCHOOL_BASIC(1, "School Basic", "Direct definitions & recall"),
    SCHOOL_ADVANCED(2, "School Advanced", "Classifications & comparisons"),
    UNIVERSITY_PREP(3, "University Prep", "Application & analysis"),
    KONKUR(4, "Konkur / Entrance", "Multi-step reasoning & traps"),
    AAA_ELITE(5, "AAA Elite", "Multi-concept synthesis & exceptions"),
    ;

    companion object {
        fun fromLevel(level: Int): DifficultyLevel =
            entries.find { it.level == level } ?: SCHOOL_ADVANCED
    }
}

enum class ExamMode(val label: String) {
    RANDOM("Random Mode"),
    TARGETED("Targeted Mode"),
}

enum class ValidationGateStatus {
    PASSED,
    WARNING,
    FAILED,
}

enum class QuestionValidationState(val label: String) {
    VERIFIED("Verified"),
    FLAGGED("Conditional"),
    REJECTED("Rejected"),
}

data class ValidationStageResult(
    val stageNumber: Int,
    val stageName: String,
    val status: ValidationGateStatus,
    val detail: String,
    val scoreContribution: Int,
)

data class ValidationReport(
    val stages: List<ValidationStageResult>,
    val confidenceScore: Int,
    val finalState: QuestionValidationState,
    val summary: String,
)

data class MatchingPair(
    val term: String,
    val definition: String,
)

data class ExamConfiguration(
    val title: String,
    val textbookId: Long,
    val selectedChapterIds: Set<Long>,
    val mode: ExamMode,
    val totalQuestions: Int,
    val durationMinutes: Int,
    val typeCounts: Map<QuestionType, Int>,
    val difficultyPercents: Map<DifficultyLevel, Int>,
    val prioritizeHighImportance: Boolean = true,
)

enum class AppLayoutDirectionMode(val label: String) {
    AUTO("Auto (Script)"),
    LTR("Force LTR"),
    RTL("Force RTL"),
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

sealed class UiState<out T> {
    data object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}
