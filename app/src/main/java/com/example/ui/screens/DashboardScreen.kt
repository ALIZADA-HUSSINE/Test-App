package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ExamEntity
import com.example.data.TextbookEntity
import com.example.ui.components.BidiText
import com.example.ui.components.OfflineStatusPill
import com.example.ui.components.ScoreTrendChart
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.DeepNavyDark
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    textbooks: List<TextbookEntity>,
    exams: List<ExamEntity>,
    highValueConceptCount: Int,
    onNavigateToLibrary: () -> Unit,
    onNavigateToBuilder: () -> Unit,
    onNavigateToAnalysis: () -> Unit,
    onOpenEngineHub: () -> Unit,
    onLoadCorpus: () -> Unit,
    onStartExam: (Long) -> Unit,
    onReviewExam: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val completedExams = exams.filter { it.status == "COMPLETED" && it.scorePercent != null }
    val avgScore = if (completedExams.isEmpty()) null else completedExams.mapNotNull { it.scorePercent }.average().toFloat()
    val avgConfidence = if (exams.isEmpty()) null else exams.map { it.avgConfidence }.average().toInt()
    val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(DeepNavyDark),
            ) {
                val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_dashboard_hero) else null
                AsyncImage(
                    model = R.drawable.img_dashboard_hero,
                    contentDescription = "ExamForge academic astrolabe hero banner",
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 8.2f),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(DeepNavyDark.copy(alpha = 0.94f), DeepNavy.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OfflineStatusPill()
                    Text(
                        text = "EXAMFORGE",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                    )
                    Text(
                        text = "Source-grounded academic synthesis.\nPersian · Dari · English — Zero cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.84f),
                    )
                }
            }
        }

        // KPI Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Textbooks",
                        value = textbooks.size.toString(),
                        subtitle = "${textbooks.sumOf { it.totalPages }} pages indexed",
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        accent = AcademicTeal,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        title = "Examinations",
                        value = exams.size.toString(),
                        subtitle = "${completedExams.size} completed",
                        icon = Icons.Outlined.Quiz,
                        accent = BurnishedGold,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Core Concepts",
                        value = highValueConceptCount.toString(),
                        subtitle = "Priority I-4 & I-5",
                        icon = Icons.Outlined.AutoAwesome,
                        accent = BurnishedGold,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        title = "Avg Performance",
                        value = if (avgScore != null) "${avgScore.toInt()}%" else "—",
                        subtitle = if (avgConfidence != null) "Gate conf: $avgConfidence%" else "No graded exams",
                        icon = Icons.Outlined.FactCheck,
                        accent = StatusSuccess,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Quick Action Controls
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Quick Actions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onNavigateToLibrary,
                            modifier = Modifier.weight(1f).testTag("dashboard_import_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import Book", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onNavigateToBuilder,
                            modifier = Modifier.weight(1f).testTag("dashboard_build_exam_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = AcademicTeal),
                        ) {
                            Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Build Exam", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onNavigateToAnalysis,
                            modifier = Modifier.weight(1f).testTag("dashboard_analysis_button"),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Knowledge Map", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenEngineHub,
                            modifier = Modifier.weight(1f).testTag("dashboard_engine_hub_button"),
                        ) {
                            Icon(Icons.Outlined.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Engine & QA", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // First-launch guided corpus loader (only when library is empty)
        if (textbooks.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                    border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(BurnishedGold.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = BurnishedGold)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Start Offline in Seconds", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Load the built-in test dataset (Biology, Physics & Persian/Dari Chemistry) to run the real analyzer, knowledge graph, and 10-stage exam engine.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = onLoadCorpus,
                                modifier = Modifier.testTag("dashboard_load_corpus_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                            ) {
                                Text("Load Test Corpus", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Score Trend Preview
        if (completedExams.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Score Trajectory", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${completedExams.size} graded",
                                style = MaterialTheme.typography.labelSmall,
                                color = AcademicTeal,
                            )
                        }
                        ScoreTrendChart(scores = completedExams.reversed().mapNotNull { it.scorePercent })
                    }
                }
            }
        }

        // Recent Examinations
        item {
            Text(
                "Recent Examinations",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (exams.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                        Text("No examinations generated yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Import a textbook or load the test corpus, then build a calibrated exam.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(exams.take(5), key = { it.id }) { exam ->
                ExamSummaryCard(
                    exam = exam,
                    dateLabel = dateFormat.format(Date(exam.createdAt)),
                    onStart = { onStartExam(exam.id) },
                    onReview = { onReviewExam(exam.id) },
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ExamSummaryCard(
    exam: ExamEntity,
    dateLabel: String,
    onStart: () -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDone = exam.status == "COMPLETED"
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { if (isDone) onReview() else onStart() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BidiText(
                    text = exam.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDone) StatusSuccess.copy(alpha = 0.14f) else AcademicTeal.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = if (isDone) "${exam.scorePercent?.toInt() ?: 0}%" else "${exam.totalQuestions} Q",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDone) StatusSuccess else AcademicTeal,
                    )
                }
            }
            BidiText(
                text = exam.textbookTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$dateLabel · Conf ${exam.avgConfidence}% · ${exam.rejectedCount} rejected",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        if (isDone) "Review" else "Launch",
                        style = MaterialTheme.typography.labelLarge,
                        color = AcademicTeal,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        if (isDone) Icons.AutoMirrored.Outlined.ArrowForward else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = AcademicTeal,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
