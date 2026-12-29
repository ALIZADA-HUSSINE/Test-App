package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DifficultyLevel
import com.example.core.ExamConfiguration
import com.example.core.ExamMode
import com.example.core.QuestionType
import com.example.data.ChapterEntity
import com.example.data.TextbookEntity
import com.example.ui.components.BidiText
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamBuilderScreen(
    textbooks: List<TextbookEntity>,
    selectedTextbookId: Long?,
    chapters: List<ChapterEntity>,
    onSelectTextbook: (Long) -> Unit,
    onGenerateExam: (ExamConfiguration) -> Unit,
    onNavigateToLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var title by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(ExamMode.RANDOM) }
    var selectedChapters by remember(selectedTextbookId) { mutableStateOf<Set<Long>>(emptySet()) }
    var durationMinutes by remember { mutableIntStateOf(30) }
    var prioritizeHigh by remember { mutableStateOf(true) }

    val typeCounts = remember {
        mutableStateMapOf(
            QuestionType.MCQ to 10,
            QuestionType.TRUE_FALSE to 4,
            QuestionType.FILL_BLANK to 2,
            QuestionType.MATCHING to 2,
            QuestionType.SHORT_ANSWER to 1,
            QuestionType.ANALYTICAL to 1,
            QuestionType.MULTI_CONCEPT to 0,
        )
    }

    val diffPercents = remember {
        mutableStateMapOf(
            DifficultyLevel.SCHOOL_BASIC to 0,
            DifficultyLevel.SCHOOL_ADVANCED to 20,
            DifficultyLevel.UNIVERSITY_PREP to 30,
            DifficultyLevel.KONKUR to 30,
            DifficultyLevel.AAA_ELITE to 20,
        )
    }

    val totalQuestions = typeCounts.values.sum()
    val diffSum = diffPercents.values.sum()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Examination Builder", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Calibrate exact question distributions across 7 types and 5 difficulty tiers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (textbooks.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Import a textbook first", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onNavigateToLibrary) { Text("Go to Document Library") }
                    }
                }
            }
        } else {
            // Source & Exam Metadata
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("1. Source Textbook & Mode", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Examination Title (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("builder_title_input"),
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            textbooks.forEach { book ->
                                FilterChip(
                                    selected = book.id == selectedTextbookId,
                                    onClick = { onSelectTextbook(book.id) },
                                    label = { BidiText(book.title.take(24), style = MaterialTheme.typography.labelLarge) },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExamMode.entries.forEach { m ->
                                FilterChip(
                                    selected = mode == m,
                                    onClick = { mode = m },
                                    label = { Text(m.label) },
                                )
                            }
                        }
                        if (mode == ExamMode.TARGETED && chapters.isNotEmpty()) {
                            Text("Target Chapters", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                chapters.forEach { ch ->
                                    val checked = ch.id in selectedChapters
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            selectedChapters = if (checked) selectedChapters - ch.id else selectedChapters + ch.id
                                        },
                                        label = { BidiText("Ch ${ch.chapterNumber}: ${ch.title.take(20)}", style = MaterialTheme.typography.labelMedium) },
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Prioritize Core Concepts (I-4 & I-5)", style = MaterialTheme.typography.bodyMedium)
                                Text("Focus on essential laws, definitions & exceptions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = prioritizeHigh, onCheckedChange = { prioritizeHigh = it })
                        }
                    }
                }
            }

            // Question Type Distribution (All 7 types)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("2. Question Distribution", style = MaterialTheme.typography.titleMedium)
                            Text("Total: $totalQuestions", style = MaterialTheme.typography.labelSmall, color = AcademicTeal, fontFamily = JetBrainsMonoFamily)
                        }
                        QuestionType.entries.forEach { qType ->
                            val count = typeCounts[qType] ?: 0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(qType.displayName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { if (count > 0) typeCounts[qType] = count - 1 },
                                        modifier = Modifier.testTag("dec_${qType.code}"),
                                    ) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease ${qType.displayName}")
                                    }
                                    Text(
                                        count.toString().padStart(2, ' '),
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                    IconButton(
                                        onClick = { if (totalQuestions < 60) typeCounts[qType] = count + 1 },
                                        modifier = Modifier.testTag("inc_${qType.code}"),
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Increase ${qType.displayName}")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Difficulty Calibration (All 5 levels)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("3. Difficulty Calibration", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Weights: $diffSum%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (diffSum == 100) AcademicTeal else BurnishedGold,
                            )
                        }
                        DifficultyLevel.entries.forEach { level ->
                            val pct = diffPercents[level] ?: 0
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("L${level.level} · ${level.label}", style = MaterialTheme.typography.bodyMedium)
                                    Text("$pct%", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelLarge, color = AcademicTeal)
                                }
                                Slider(
                                    value = pct.toFloat(),
                                    onValueChange = { v -> diffPercents[level] = ((v / 5f).roundToInt() * 5).coerceIn(0, 100) },
                                    valueRange = 0f..100f,
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Exam Duration", style = MaterialTheme.typography.bodyMedium)
                            Text("$durationMinutes min", fontFamily = JetBrainsMonoFamily, color = AcademicTeal)
                        }
                        Slider(
                            value = durationMinutes.toFloat(),
                            onValueChange = { durationMinutes = (it / 5f).roundToInt() * 5 },
                            valueRange = 5f..120f,
                        )
                    }
                }
            }

            // Generate & Validate CTA
            item {
                Button(
                    onClick = {
                        val tbId = selectedTextbookId ?: return@Button
                        onGenerateExam(
                            ExamConfiguration(
                                title = title.trim(),
                                textbookId = tbId,
                                selectedChapterIds = selectedChapters,
                                mode = mode,
                                totalQuestions = totalQuestions.coerceAtLeast(1),
                                durationMinutes = durationMinutes.coerceAtLeast(5),
                                typeCounts = typeCounts.toMap(),
                                difficultyPercents = diffPercents.toMap(),
                                prioritizeHighImportance = prioritizeHigh,
                            )
                        )
                    },
                    enabled = selectedTextbookId != null && totalQuestions >= 1 && diffSum > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("builder_generate_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AcademicTeal),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate & Validate $totalQuestions Questions", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
