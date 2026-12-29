package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.QuestionType
import com.example.data.ExamEntity
import com.example.data.JsonCodec
import com.example.data.QuestionEntity
import com.example.ui.components.BidiText
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.ValidationChip
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamRunnerScreen(
    exam: ExamEntity?,
    questions: List<QuestionEntity>,
    onMarkInProgress: (Long) -> Unit,
    onSaveAnswer: (QuestionEntity, String) -> Unit,
    onToggleReviewFlag: (QuestionEntity) -> Unit,
    onSubmitExam: (examId: Long, timeSpentSeconds: Int) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    var showNavigator by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    val totalSeconds = ((exam?.durationMinutes ?: 30) * 60).coerceAtLeast(60)
    var remainingSeconds by remember(exam?.id) { mutableIntStateOf(totalSeconds) }

    BackHandler { showExitDialog = true }

    LaunchedEffect(exam?.id) {
        exam?.id?.let(onMarkInProgress)
        while (remainingSeconds > 0 && exam != null) {
            delay(1000L)
            remainingSeconds--
        }
        if (remainingSeconds == 0 && exam != null) {
            onSubmitExam(exam.id, totalSeconds)
        }
    }

    if (exam == null || questions.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Preparing examination...", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val safeIndex = currentIndex.coerceIn(0, questions.lastIndex)
    val q = questions[safeIndex]
    val qType = runCatching { QuestionType.valueOf(q.type) }.getOrDefault(QuestionType.MCQ)
    val options = remember(q.id, q.optionsJson) { JsonCodec.decodeStringList(q.optionsJson) }
    val matchingPairs = remember(q.id, q.matchingPairsJson) { JsonCodec.decodeMatchingPairs(q.matchingPairsJson) }
    val answeredCount = questions.count { it.userAnswer.isNotBlank() }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val timerText = "%02d:%02d".format(mins, secs)

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { showExitDialog = true }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Leave exam")
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (remainingSeconds < 120) StatusError.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        Icons.Outlined.Timer,
                        contentDescription = "Remaining time",
                        tint = if (remainingSeconds < 120) StatusError else AcademicTeal,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        timerText,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (remainingSeconds < 120) StatusError else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            IconButton(onClick = { showNavigator = true }, modifier = Modifier.testTag("exam_navigator_button")) {
                Icon(Icons.Outlined.GridView, contentDescription = "Question navigator")
            }
        }

        // Progress Indicator
        LinearProgressIndicator(
            progress = { answeredCount.toFloat() / questions.size.coerceAtLeast(1) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = AcademicTeal,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Question ${safeIndex + 1} of ${questions.size} · $answeredCount answered",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "p.${q.sourcePage} · ${qType.shortLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = AcademicTeal,
            )
        }

        Spacer(Modifier.height(10.dp))

        // Question Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DifficultyBadge(level = q.difficultyLevel)
                            ValidationChip(q.validationState, q.confidenceScore)
                        }
                        IconButton(
                            onClick = { onToggleReviewFlag(q) },
                            modifier = Modifier.testTag("exam_flag_button"),
                        ) {
                            Icon(
                                imageVector = if (q.isMarkedForReview) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Mark for review",
                                tint = if (q.isMarkedForReview) BurnishedGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    BidiText(
                        text = q.stem,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Answer Input Control by Question Type
            when (qType) {
                QuestionType.MCQ, QuestionType.TRUE_FALSE -> {
                    options.forEachIndexed { idx, opt ->
                        val isSelected = q.userAnswer == opt
                        val letter = listOf("A", "B", "C", "D").getOrElse(idx) { "${idx + 1}" }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSaveAnswer(q, opt) }
                                .testTag("option_$idx"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) AcademicTeal.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) AcademicTeal else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) AcademicTeal else MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        letter,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                BidiText(
                                    text = opt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = AcademicTeal, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                QuestionType.MATCHING -> {
                    val savedMap = remember(q.id, q.userAnswer) {
                        q.userAnswer.split("||").mapNotNull { entry ->
                            val parts = entry.split("::")
                            if (parts.size == 2) parts[0] to parts[1] else null
                        }.toMap()
                    }
                    val localSelections = remember(q.id) { mutableStateMapOf<String, String>().apply { putAll(savedMap) } }
                    val choices = remember(q.id, options) { options.ifEmpty { matchingPairs.map { it.definition } } }

                    matchingPairs.forEach { pair ->
                        var expanded by remember(pair.term) { mutableStateOf(false) }
                        val picked = localSelections[pair.term] ?: ""
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                BidiText(pair.term, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Box {
                                    OutlinedButton(
                                        onClick = { expanded = true },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        BidiText(
                                            text = picked.ifBlank { "Select matching definition..." },
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                        choices.forEach { defOption ->
                                            DropdownMenuItem(
                                                text = { BidiText(defOption, style = MaterialTheme.typography.bodySmall) },
                                                onClick = {
                                                    localSelections[pair.term] = defOption
                                                    val serialized = localSelections.entries.joinToString("||") { "${it.key}::${it.value}" }
                                                    onSaveAnswer(q, serialized)
                                                    expanded = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                QuestionType.FILL_BLANK,
                QuestionType.SHORT_ANSWER,
                QuestionType.ANALYTICAL,
                QuestionType.MULTI_CONCEPT,
                -> {
                    var draftText by remember(q.id) { mutableStateOf(q.userAnswer) }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = {
                            draftText = it
                            onSaveAnswer(q, it)
                        },
                        label = { Text(if (qType == QuestionType.FILL_BLANK) "Exact term" else "Your analytical response") },
                        minLines = if (qType == QuestionType.FILL_BLANK) 1 else 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("exam_text_answer_input"),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Navigation Footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                enabled = safeIndex > 0,
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Previous")
            }
            if (safeIndex < questions.lastIndex) {
                Button(
                    onClick = { currentIndex = safeIndex + 1 },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("exam_next_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Next")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            } else {
                Button(
                    onClick = { showSubmitDialog = true },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("exam_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AcademicTeal),
                ) {
                    Text("Finish & Grade")
                }
            }
        }
    }

    if (showNavigator) {
        ModalBottomSheet(onDismissRequest = { showNavigator = false }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Question Navigator", style = MaterialTheme.typography.titleLarge)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 52.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(260.dp),
                ) {
                    itemsIndexed(questions) { idx, item ->
                        val bg = when {
                            idx == safeIndex -> MaterialTheme.colorScheme.primary
                            item.isMarkedForReview -> BurnishedGold.copy(alpha = 0.35f)
                            item.userAnswer.isNotBlank() -> AcademicTeal.copy(alpha = 0.25f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = if (idx == safeIndex) Color.White else MaterialTheme.colorScheme.onSurface
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .clickable {
                                    currentIndex = idx
                                    showNavigator = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${idx + 1}", fontFamily = JetBrainsMonoFamily, color = fg, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Button(
                    onClick = {
                        showNavigator = false
                        showSubmitDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AcademicTeal),
                ) {
                    Text("Submit Examination ($answeredCount/${questions.size})")
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showSubmitDialog) {
        val unanswered = questions.size - answeredCount
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            title = { Text("Submit Examination?") },
            text = {
                Text(
                    if (unanswered > 0) "You have $unanswered unanswered question(s). Submit now for instant offline grading?"
                    else "All ${questions.size} questions answered. Ready for offline grading and explanation review?",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitDialog = false
                        onSubmitExam(exam.id, totalSeconds - remainingSeconds)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AcademicTeal),
                ) { Text("Submit Now") }
            },
            dismissButton = { TextButton(onClick = { showSubmitDialog = false }) { Text("Continue Exam") } },
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Pause Examination?") },
            text = { Text("Your progress is saved locally in the offline database. You can resume anytime.") },
            confirmButton = {
                Button(onClick = {
                    showExitDialog = false
                    onExit()
                }) { Text("Save & Exit") }
            },
            dismissButton = { TextButton(onClick = { showExitDialog = false }) { Text("Keep Going") } },
        )
    }
}
