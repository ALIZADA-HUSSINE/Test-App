package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLayoutDirectionMode
import com.example.core.AppThemeMode
import com.example.core.DifficultyLevel
import com.example.core.ExamConfiguration
import com.example.core.ExamForgeLogger
import com.example.core.ExamMode
import com.example.core.LanguageUtils
import com.example.core.QuestionType
import com.example.core.SourceType
import com.example.data.AppPreferences
import com.example.data.ChapterEntity
import com.example.data.ConceptEntity
import com.example.data.ExamEntity
import com.example.data.ExamForgeDatabase
import com.example.data.ExamForgeRepository
import com.example.data.JsonCodec
import com.example.data.KnowledgeEdgeEntity
import com.example.data.PageContentEntity
import com.example.data.QuestionEntity
import com.example.data.TextbookEntity
import com.example.data.ValidationLogEntity
import com.example.engine.analysis.AcademicAnalyzer
import com.example.engine.corpus.AcademicCorpus
import com.example.engine.document.OcrEngine
import com.example.engine.document.OcrLayoutReport
import com.example.engine.document.PdfTextExtractor
import com.example.engine.document.StructureRecognizer
import com.example.engine.hardware.HardwareProfile
import com.example.engine.hardware.LocalEngineManager
import com.example.engine.hardware.SelfTestSummary
import com.example.engine.question.QuestionGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ActiveProcessingState(
    val isBusy: Boolean = false,
    val title: String = "",
    val detail: String = "",
)

data class PendingOcrImport(
    val imagePath: String,
    val displayName: String,
    val report: OcrLayoutReport,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExamForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ExamForgeDatabase.getInstance(application)
    private val repo = ExamForgeRepository(db)
    private val prefs = AppPreferences(application)

    val themeMode: StateFlow<AppThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.SYSTEM)
    val directionMode: StateFlow<AppLayoutDirectionMode> = prefs.directionMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLayoutDirectionMode.AUTO)
    val localModelName: StateFlow<String?> = prefs.localModelName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val textbooks: StateFlow<List<TextbookEntity>> = repo.textbooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val exams: StateFlow<List<ExamEntity>> = repo.exams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allConcepts: StateFlow<List<ConceptEntity>> = repo.allConcepts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val allQuestions: StateFlow<List<QuestionEntity>> = repo.allQuestions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val validationLogs: StateFlow<List<ValidationLogEntity>> = repo.validationLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTextbookId = MutableStateFlow<Long?>(null)
    val selectedTextbookId: StateFlow<Long?> = _selectedTextbookId.asStateFlow()

    val selectedChapters: StateFlow<List<ChapterEntity>> = _selectedTextbookId
        .flatMapLatest { id -> if (id != null) repo.observeChapters(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedPages: StateFlow<List<PageContentEntity>> = _selectedTextbookId
        .flatMapLatest { id -> if (id != null) repo.observePages(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedConcepts: StateFlow<List<ConceptEntity>> = _selectedTextbookId
        .flatMapLatest { id -> if (id != null) repo.observeConcepts(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedEdges: StateFlow<List<KnowledgeEdgeEntity>> = _selectedTextbookId
        .flatMapLatest { id -> if (id != null) repo.observeEdges(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeExamId = MutableStateFlow<Long?>(null)
    val activeExamId: StateFlow<Long?> = _activeExamId.asStateFlow()

    val activeExam: StateFlow<ExamEntity?> = _activeExamId
        .flatMapLatest { id -> if (id != null) repo.observeExam(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeQuestions: StateFlow<List<QuestionEntity>> = _activeExamId
        .flatMapLatest { id -> if (id != null) repo.observeQuestions(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _processing = MutableStateFlow(ActiveProcessingState())
    val processing: StateFlow<ActiveProcessingState> = _processing.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _pendingOcr = MutableStateFlow<PendingOcrImport?>(null)
    val pendingOcr: StateFlow<PendingOcrImport?> = _pendingOcr.asStateFlow()

    private val _hardwareProfile = MutableStateFlow(LocalEngineManager.inspectHardware(application))
    val hardwareProfile: StateFlow<HardwareProfile> = _hardwareProfile.asStateFlow()

    private val _selfTestSummary = MutableStateFlow<SelfTestSummary?>(null)
    val selfTestSummary: StateFlow<SelfTestSummary?> = _selfTestSummary.asStateFlow()

    private val _diagnosticLogs = MutableStateFlow<List<String>>(emptyList())
    val diagnosticLogs: StateFlow<List<String>> = _diagnosticLogs.asStateFlow()

    init {
        viewModelScope.launch {
            textbooks.collect { list ->
                if (_selectedTextbookId.value == null && list.isNotEmpty()) {
                    _selectedTextbookId.value = list.first().id
                } else if (_selectedTextbookId.value != null && list.none { it.id == _selectedTextbookId.value }) {
                    _selectedTextbookId.value = list.firstOrNull()?.id
                }
            }
        }
        refreshDiagnostics()
    }

    fun selectTextbook(id: Long) {
        _selectedTextbookId.value = id
    }

    fun openExam(examId: Long) {
        _activeExamId.value = examId
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun dismissPendingOcr() {
        _pendingOcr.value = null
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setDirectionMode(mode: AppLayoutDirectionMode) {
        viewModelScope.launch { prefs.setDirectionMode(mode) }
    }

    fun registerLocalModelUri(uri: Uri) {
        val name = queryDisplayName(uri) ?: "local-model.gguf"
        viewModelScope.launch {
            prefs.setLocalModelName(name)
            _bannerMessage.value = "Registered local GGUF metadata: $name (Symbolic + Graph NLP engine remains active for guaranteed offline stability)."
        }
    }

    fun clearLocalModel() {
        viewModelScope.launch { prefs.setLocalModelName(null) }
    }

    fun loadTestCorpus() {
        viewModelScope.launch {
            _processing.value = ActiveProcessingState(true, "Loading Academic Corpus", "Analyzing English & Persian/Dari textbooks offline...")
            withContext(Dispatchers.IO) {
                var firstId: Long? = null
                val existingTitles = textbooks.value.map { it.title }.toSet()
                for (doc in AcademicCorpus.allSamples) {
                    if (doc.title in existingTitles) continue
                    val structured = StructureRecognizer.parseDocument(doc.rawText, doc.title)
                    val analyzed = AcademicAnalyzer.analyze(
                        title = doc.title,
                        subject = doc.subject,
                        author = doc.author,
                        sourceType = SourceType.CORPUS.name,
                        filePath = null,
                        structured = structured,
                    )
                    val id = repo.saveAnalyzedTextbook(
                        textbook = analyzed.textbook,
                        chapters = analyzed.chapters,
                        pages = analyzed.pages,
                        concepts = analyzed.concepts,
                        edgesBuilder = { idMap ->
                            analyzed.edgeDrafts.mapNotNull { draft ->
                                val s = idMap[draft.sourceNormalized] ?: return@mapNotNull null
                                val t = idMap[draft.targetNormalized] ?: return@mapNotNull null
                                KnowledgeEdgeEntity(
                                    textbookId = 0,
                                    sourceConceptId = s,
                                    targetConceptId = t,
                                    relationType = draft.relationType.name,
                                    evidenceSnippet = draft.evidenceSnippet,
                                    pageNumber = draft.pageNumber,
                                    weight = draft.weight,
                                )
                            }
                        },
                    )
                    if (firstId == null) firstId = id
                }
                if (firstId != null) _selectedTextbookId.value = firstId
            }
            refreshDiagnostics()
            _processing.value = ActiveProcessingState()
            _bannerMessage.value = "Built-in multilingual test corpus analyzed offline (Biology, Physics, Dari/Persian Chemistry)."
        }
    }

    fun importTextDocument(title: String, subject: String, author: String, content: String, sourceType: SourceType = SourceType.TEXT_PASTE) {
        if (title.isBlank() || content.trim().length < 80) {
            _bannerMessage.value = "Enter a title and at least 80 characters of academic content."
            return
        }
        viewModelScope.launch {
            _processing.value = ActiveProcessingState(true, "Analyzing Textbook", "Building structure, importance ranks & knowledge graph...")
            val newId = withContext(Dispatchers.IO) {
                val structured = StructureRecognizer.parseDocument(content, title.trim())
                val analyzed = AcademicAnalyzer.analyze(
                    title = title.trim(),
                    subject = subject.trim().ifBlank { "General Studies" },
                    author = author.trim(),
                    sourceType = sourceType.name,
                    filePath = null,
                    structured = structured,
                )
                repo.saveAnalyzedTextbook(
                    textbook = analyzed.textbook,
                    chapters = analyzed.chapters,
                    pages = analyzed.pages,
                    concepts = analyzed.concepts,
                    edgesBuilder = { idMap ->
                        analyzed.edgeDrafts.mapNotNull { draft ->
                            val s = idMap[draft.sourceNormalized] ?: return@mapNotNull null
                            val t = idMap[draft.targetNormalized] ?: return@mapNotNull null
                            KnowledgeEdgeEntity(
                                textbookId = 0,
                                sourceConceptId = s,
                                targetConceptId = t,
                                relationType = draft.relationType.name,
                                evidenceSnippet = draft.evidenceSnippet,
                                pageNumber = draft.pageNumber,
                                weight = draft.weight,
                            )
                        }
                    },
                )
            }
            _selectedTextbookId.value = newId
            refreshDiagnostics()
            _processing.value = ActiveProcessingState()
            _bannerMessage.value = "Imported & analyzed \"$title\" offline."
        }
    }

    fun importPdfFromUri(uri: Uri) {
        viewModelScope.launch {
            val fileName = queryDisplayName(uri) ?: "imported_textbook.pdf"
            _processing.value = ActiveProcessingState(true, "Extracting PDF Offline", "Parsing streams, CMaps & chapters in $fileName...")
            val resultMessage = withContext(Dispatchers.IO) {
                try {
                    val outDir = File(getApplication<Application>().filesDir, "textbooks").apply { mkdirs() }
                    val localFile = File(outDir, "${System.currentTimeMillis()}_${fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}")
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(localFile).use { output -> input.copyTo(output) }
                    } ?: return@withContext "Unable to open selected PDF file."

                    val bytes = localFile.readBytes()
                    val extraction = PdfTextExtractor.extractFromBytes(bytes)
                    if (extraction.isLikelyScanned) {
                        return@withContext extraction.engineNotes
                    }
                    val combinedText = extraction.pages.joinToString("\n\n") { page ->
                        "--- Page ${page.pageNumber} ---\n${page.rawText}"
                    }
                    val cleanTitle = fileName.removeSuffix(".pdf").replace('_', ' ').replace('-', ' ')
                    val structured = StructureRecognizer.parseDocument(combinedText, cleanTitle)
                    val analyzed = AcademicAnalyzer.analyze(
                        title = cleanTitle,
                        subject = "PDF Textbook",
                        author = "Local PDF",
                        sourceType = SourceType.PDF.name,
                        filePath = localFile.absolutePath,
                        structured = structured,
                    )
                    val savedId = repo.saveAnalyzedTextbook(
                        textbook = analyzed.textbook,
                        chapters = analyzed.chapters,
                        pages = analyzed.pages,
                        concepts = analyzed.concepts,
                        edgesBuilder = { idMap ->
                            analyzed.edgeDrafts.mapNotNull { draft ->
                                val s = idMap[draft.sourceNormalized] ?: return@mapNotNull null
                                val t = idMap[draft.targetNormalized] ?: return@mapNotNull null
                                KnowledgeEdgeEntity(
                                    textbookId = 0,
                                    sourceConceptId = s,
                                    targetConceptId = t,
                                    relationType = draft.relationType.name,
                                    evidenceSnippet = draft.evidenceSnippet,
                                    pageNumber = draft.pageNumber,
                                    weight = draft.weight,
                                )
                            }
                        },
                    )
                    _selectedTextbookId.value = savedId
                    "Imported $cleanTitle (${extraction.totalPages} pages, ${analyzed.concepts.size} concepts extracted offline)."
                } catch (e: Exception) {
                    ExamForgeLogger.error("PDFImport", "Failed to import PDF", e)
                    "PDF import error: ${e.message ?: "unknown error"}"
                }
            }
            refreshDiagnostics()
            _processing.value = ActiveProcessingState()
            _bannerMessage.value = resultMessage
        }
    }

    fun importPageImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val fileName = queryDisplayName(uri) ?: "page_scan.jpg"
            _processing.value = ActiveProcessingState(true, "OCR Preprocessing", "Analyzing contrast, line bands & table zones offline...")
            val ocr = withContext(Dispatchers.IO) {
                val outDir = File(getApplication<Application>().filesDir, "scans").apply { mkdirs() }
                val localFile = File(outDir, "${System.currentTimeMillis()}_scan.jpg")
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(localFile).use { output -> input.copyTo(output) }
                }
                if (localFile.exists()) {
                    PendingOcrImport(localFile.absolutePath, fileName, OcrEngine.analyzePageImage(localFile.absolutePath))
                } else null
            }
            _processing.value = ActiveProcessingState()
            if (ocr != null) _pendingOcr.value = ocr
            else _bannerMessage.value = "Could not load selected page image."
        }
    }

    fun deleteTextbook(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteTextbook(id)
        }
    }

    fun deleteExam(examId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteExam(examId)
        }
    }

    fun generateAndSaveExam(config: ExamConfiguration, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            _processing.value = ActiveProcessingState(
                isBusy = true,
                title = "Generating & Validating Exam",
                detail = "Running 10-stage offline verification pipeline...",
            )
            val createdId = withContext(Dispatchers.IO) {
                val tb = repo.getTextbook(config.textbookId) ?: return@withContext null
                val concepts = repo.getConcepts(config.textbookId)
                val edges = repo.getEdges(config.textbookId)
                val outcome = QuestionGenerator.generateExam(config, concepts, edges)
                if (outcome.acceptedQuestions.isEmpty()) return@withContext null

                val typeDist = outcome.acceptedQuestions.groupingBy { it.type }.eachCount()
                val diffDist = outcome.acceptedQuestions.groupingBy { "L${it.difficultyLevel}" }.eachCount()
                val exam = ExamEntity(
                    title = config.title.ifBlank { "${tb.subject} Examination" },
                    textbookId = tb.id,
                    textbookTitle = tb.title,
                    mode = config.mode.name,
                    totalQuestions = outcome.acceptedQuestions.size,
                    rejectedCount = outcome.rejectedLogs.size,
                    avgConfidence = outcome.avgConfidence,
                    durationMinutes = config.durationMinutes,
                    typeDistributionJson = JsonCodec.encodeMap(typeDist),
                    difficultyDistributionJson = JsonCodec.encodeMap(diffDist),
                    status = "READY",
                )
                repo.saveGeneratedExam(exam, outcome.acceptedQuestions, outcome.rejectedLogs)
            }
            refreshDiagnostics()
            _processing.value = ActiveProcessingState()
            if (createdId != null) {
                _activeExamId.value = createdId
                onCreated(createdId)
            } else {
                _bannerMessage.value = "Could not generate valid questions from this textbook. Add richer definitions or more pages."
            }
        }
    }

    fun saveAnswer(question: QuestionEntity, answer: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateQuestion(question.copy(userAnswer = answer))
        }
    }

    fun toggleMarkForReview(question: QuestionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.updateQuestion(question.copy(isMarkedForReview = !question.isMarkedForReview))
        }
    }

    fun markExamInProgress(examId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val e = repo.getExam(examId) ?: return@launch
            if (e.status == "READY") repo.updateExam(e.copy(status = "IN_PROGRESS"))
        }
    }

    fun submitExam(examId: Long, timeSpentSeconds: Int, onCompleted: () -> Unit) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val exam = repo.getExam(examId) ?: return@withContext
                val qs = repo.getQuestions(examId)
                var correct = 0
                var incorrect = 0
                var skipped = 0
                val graded = qs.map { q ->
                    val ans = q.userAnswer.trim()
                    if (ans.isBlank()) {
                        skipped++
                        q.copy(isCorrect = false)
                    } else {
                        val isRight = evaluateAnswer(q, ans)
                        if (isRight) correct++ else incorrect++
                        q.copy(isCorrect = isRight)
                    }
                }
                val total = graded.size.coerceAtLeast(1)
                val pct = (correct.toFloat() / total) * 100f
                repo.updateQuestions(graded)
                repo.updateExam(
                    exam.copy(
                        status = "COMPLETED",
                        scorePercent = pct,
                        correctCount = correct,
                        incorrectCount = incorrect,
                        skippedCount = skipped,
                        completedAt = System.currentTimeMillis(),
                        timeSpentSeconds = timeSpentSeconds,
                    )
                )
            }
            onCompleted()
        }
    }

    private fun evaluateAnswer(q: QuestionEntity, userAnswer: String): Boolean {
        val type = runCatching { QuestionType.valueOf(q.type) }.getOrDefault(QuestionType.MCQ)
        val normUser = LanguageUtils.normalizeForComparison(userAnswer)
        val normCorrect = LanguageUtils.normalizeForComparison(q.correctAnswer)
        return when (type) {
            QuestionType.MCQ, QuestionType.TRUE_FALSE -> normUser == normCorrect
            QuestionType.FILL_BLANK -> {
                normUser == normCorrect || normCorrect.contains(normUser) && normUser.length >= 3
            }
            QuestionType.MATCHING -> {
                val pairs = JsonCodec.decodeMatchingPairs(q.matchingPairsJson)
                if (pairs.isEmpty()) false
                else {
                    val selections = userAnswer.split("||").mapNotNull { entry ->
                        val parts = entry.split("::")
                        if (parts.size == 2) parts[0] to parts[1] else null
                    }.toMap()
                    val matched = pairs.count { pair ->
                        LanguageUtils.normalizeForComparison(selections[pair.term] ?: "") ==
                            LanguageUtils.normalizeForComparison(pair.definition)
                    }
                    matched >= (pairs.size * 0.75f).toInt().coerceAtLeast(1)
                }
            }
            QuestionType.SHORT_ANSWER, QuestionType.ANALYTICAL, QuestionType.MULTI_CONCEPT -> {
                val keywords = LanguageUtils.tokenize(q.correctAnswer + " " + q.conceptNames)
                    .filter { !LanguageUtils.isTrivialStopword(it) }
                    .distinct()
                if (keywords.isEmpty()) normUser.length >= 10
                else {
                    val hits = keywords.count { normUser.contains(it) }
                    hits.toFloat() / keywords.size.coerceAtMost(6).coerceAtLeast(1) >= 0.33f
                }
            }
        }
    }

    fun reportQuestion(questionId: Long, reason: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.reportQuestion(questionId, reason)
            refreshDiagnostics()
        }
        _bannerMessage.value = "Question flagged locally and logged in the Validation Audit trail."
    }

    fun runSelfTest() {
        viewModelScope.launch {
            _processing.value = ActiveProcessingState(true, "Running Offline QA Suite", "Testing Persian/Dari extraction, ranking, validation & duplicates...")
            val result = withContext(Dispatchers.IO) { LocalEngineManager.runOfflineQaSuite() }
            _selfTestSummary.value = result
            _hardwareProfile.value = LocalEngineManager.inspectHardware(getApplication())
            refreshDiagnostics()
            _processing.value = ActiveProcessingState()
        }
    }

    fun refreshDiagnostics() {
        _diagnosticLogs.value = ExamForgeLogger.recentLogs()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx != -1 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()
    }
}
