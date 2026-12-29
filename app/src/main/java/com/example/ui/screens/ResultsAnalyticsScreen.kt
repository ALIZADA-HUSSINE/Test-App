package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.DifficultyLevel
import com.example.data.ExamEntity
import com.example.data.QuestionEntity
import com.example.data.ValidationLogEntity
import com.example.ui.components.MetricBarRow
import com.example.ui.components.ScoreTrendChart
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ResultsAnalyticsScreen(
    exams: List<ExamEntity>,
    allQuestions: List<QuestionEntity>,
    validationLogs: List<ValidationLogEntity>,
    onOpenExam: (Long) -> Unit,
    onReviewExam: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val completed = exams.filter { it.status == "COMPLETED" }
    val gradedQs = allQuestions.filter { it.isCorrect != null }
    val overallAcc = if (gradedQs.isEmpty()) 0f else gradedQs.count { it.isCorrect == true }.toFloat() / gradedQs.size
    val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Performance Analytics", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Topic mastery, difficulty calibration accuracy, and 10-stage validation audit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Headline Stats Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SummaryMetric("Overall Accuracy", "${(overallAcc * 100).toInt()}%", AcademicTeal)
                    SummaryMetric("Graded Items", gradedQs.size.toString(), BurnishedGold)
                    SummaryMetric("Gate Rejects", validationLogs.size.toString(), StatusError)
                }
            }
        }

        // Trend Chart
        if (completed.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Examination Score Trend", style = MaterialTheme.typography.titleMedium)
                        ScoreTrendChart(scores = completed.reversed().mapNotNull { it.scorePercent })
                    }
                }
            }
        }

        // Difficulty-Based Performance
        if (gradedQs.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Difficulty-Level Mastery (L1–L5)", style = MaterialTheme.typography.titleMedium)
                        DifficultyLevel.entries.forEach { lvl ->
                            val subset = gradedQs.filter { it.difficultyLevel == lvl.level }
                            if (subset.isNotEmpty()) {
                                val acc = subset.count { it.isCorrect == true }.toFloat() / subset.size
                                MetricBarRow(
                                    label = "L${lvl.level} · ${lvl.label}",
                                    valueText = "${(acc * 100).toInt()}% (${subset.size} Q)",
                                    progress = acc,
                                    color = if (acc >= 0.7f) StatusSuccess else if (acc >= 0.45f) BurnishedGold else StatusError,
                                )
                            }
                        }
                    }
                }
            }

            // Topic/Textbook Performance
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Topic & Textbook Performance", style = MaterialTheme.typography.titleMedium)
                        completed.groupBy { it.textbookTitle }.forEach { (title, list) ->
                            val avg = list.mapNotNull { it.scorePercent }.average().toFloat() / 100f
                            MetricBarRow(
                                label = title,
                                valueText = "${(avg * 100).toInt()}%",
                                progress = avg,
                                color = AcademicTeal,
                            )
                        }
                    }
                }
            }
        }

        // Exam History
        item {
            Text("Examination History", style = MaterialTheme.typography.titleLarge)
        }
        if (exams.isEmpty()) {
            item {
                Text(
                    "Generate and complete an examination to unlock full topic and difficulty analytics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(exams, key = { it.id }) { exam ->
                ExamSummaryCard(
                    exam = exam,
                    dateLabel = dateFormat.format(Date(exam.createdAt)),
                    onStart = { onOpenExam(exam.id) },
                    onReview = { onReviewExam(exam.id) },
                )
            }
        }

        // Validation Gate Audit Logs
        if (validationLogs.isNotEmpty()) {
            item {
                Text("Validation Rejection & Report Log", style = MaterialTheme.typography.titleMedium)
            }
            items(validationLogs.take(10), key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.failedStage, style = MaterialTheme.typography.labelLarge, color = StatusError)
                            Text("Conf ${log.confidenceScore}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(log.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontFamily = JetBrainsMonoFamily, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
