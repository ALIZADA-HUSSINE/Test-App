package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.QuestionType
import com.example.core.ValidationGateStatus
import com.example.data.ExamEntity
import com.example.data.JsonCodec
import com.example.data.QuestionEntity
import com.example.ui.components.BidiText
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.ValidationChip
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun QuestionReviewScreen(
    exam: ExamEntity?,
    questions: List<QuestionEntity>,
    onReportQuestion: (questionId: Long, reason: String) -> Unit,
    onRetakeExam: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    var reportingQuestion by remember { mutableStateOf<QuestionEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Question Review & Audit", style = MaterialTheme.typography.titleLarge)
                exam?.let {
                    Text(
                        "${it.title} · Score ${it.scorePercent?.toInt() ?: 0}% (${it.correctCount}/${it.totalQuestions})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            exam?.let {
                TextButton(onClick = { onRetakeExam(it.id) }) { Text("Retake", color = AcademicTeal) }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(questions, key = { _, q -> q.id }) { idx, q ->
                ReviewQuestionCard(
                    index = idx,
                    question = q,
                    onReport = { reportingQuestion = q },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    reportingQuestion?.let { q ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportingQuestion = null },
            title = { Text("Report Questionable Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Flag this item in the local Validation Audit trail for review (e.g., ambiguous distractor, inaccurate source link, wording issue).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason for report") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("report_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReportQuestion(q.id, reason.ifBlank { "Flagged by user for wording/source check" })
                        reportingQuestion = null
                    },
                    modifier = Modifier.testTag("report_confirm_button"),
                ) { Text("Save Report") }
            },
            dismissButton = { TextButton(onClick = { reportingQuestion = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ReviewQuestionCard(
    index: Int,
    question: QuestionEntity,
    onReport: () -> Unit,
) {
    var showValidation by remember { mutableStateOf(false) }
    val report = remember(question.validationReportJson) { JsonCodec.decodeValidationReport(question.validationReportJson) }
    val qType = runCatching { QuestionType.valueOf(question.type) }.getOrDefault(QuestionType.MCQ)
    val correctTint = when (question.isCorrect) {
        true -> StatusSuccess
        false -> StatusError
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Q${index + 1} · ${qType.shortLabel}", style = MaterialTheme.typography.labelLarge, color = AcademicTeal)
                    DifficultyBadge(question.difficultyLevel)
                }
                Text("Source p.${question.sourcePage}", style = MaterialTheme.typography.labelSmall, color = BurnishedGold)
            }

            BidiText(question.stem, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = correctTint.copy(alpha = 0.1f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "Your answer: ${question.userAnswer.ifBlank { "(Skipped)" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = correctTint,
                    )
                    BidiText(
                        "Verified answer: ${question.correctAnswer}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusSuccess,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            BidiText(
                text = "Explanation: ${question.explanation}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BidiText(
                    text = "Source excerpt (p.${question.sourcePage}): ${question.sourceSnippet}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ValidationChip(question.validationState, question.confidenceScore)
                Row {
                    TextButton(onClick = { showValidation = !showValidation }) {
                        Text(if (showValidation) "Hide 10 Gates" else "10 Gates")
                        Icon(
                            if (showValidation) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    TextButton(onClick = onReport) {
                        Icon(Icons.Outlined.Flag, contentDescription = "Report issue", modifier = Modifier.size(16.dp), tint = if (question.isReported) StatusError else MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text(if (question.isReported) "Reported" else "Report")
                    }
                }
            }

            AnimatedVisibility(visible = showValidation && report != null) {
                report?.let { r ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("10-Stage Independent Validation Report", style = MaterialTheme.typography.labelLarge)
                        r.stages.forEach { st ->
                            val (color, icon) = when (st.status) {
                                ValidationGateStatus.PASSED -> StatusSuccess to Icons.Outlined.CheckCircle
                                ValidationGateStatus.WARNING -> StatusWarning to Icons.Outlined.WarningAmber
                                ValidationGateStatus.FAILED -> StatusError to Icons.Outlined.ErrorOutline
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(icon, contentDescription = st.status.name, tint = color, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${st.stageNumber}. ${st.stageName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    Text(st.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
