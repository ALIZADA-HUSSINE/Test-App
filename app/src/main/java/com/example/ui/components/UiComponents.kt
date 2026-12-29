package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OfflineBolt
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DifficultyLevel
import com.example.core.LanguageUtils
import com.example.core.QuestionValidationState
import com.example.data.ConceptEntity
import com.example.data.KnowledgeEdgeEntity
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.fontForText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Automatically chooses RTL layout direction and Vazirmatn font for Persian/Dari text,
 * keeping Latin/English/formulas left-aligned and razor crisp.
 */
@Composable
fun BidiText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = Int.MAX_VALUE,
    fontWeight: FontWeight? = null,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val isRtl = remember(text) { LanguageUtils.isRtlText(text) }
    val dir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val align = if (isRtl) TextAlign.End else TextAlign.Start
    val family = remember(text) { fontForText(text) }
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        Text(
            text = text,
            modifier = modifier,
            style = style.copy(fontFamily = family, fontWeight = fontWeight ?: style.fontWeight),
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = align,
        )
    }
}

@Composable
fun OfflineStatusPill(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = AcademicTeal.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, AcademicTeal.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.OfflineBolt,
                contentDescription = "Offline active",
                tint = AcademicTeal,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "100% OFFLINE",
                style = MaterialTheme.typography.labelSmall,
                color = AcademicTeal,
            )
        }
    }
}

@Composable
fun ImportanceBadge(score: Int, modifier: Modifier = Modifier) {
    val color = when {
        score >= 5 -> BurnishedGold
        score == 4 -> AcademicTeal
        score == 3 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Star,
                contentDescription = "Importance score $score out of 5",
                tint = color,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "I-$score",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontFamily = JetBrainsMonoFamily,
            )
        }
    }
}

@Composable
fun DifficultyBadge(level: Int, modifier: Modifier = Modifier) {
    val info = DifficultyLevel.fromLevel(level)
    val tint = when (level) {
        5 -> BurnishedGold
        4 -> StatusError
        3 -> AcademicTeal
        2 -> Color(0xFF3E7CB1)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.40f)),
    ) {
        Text(
            text = "L${info.level} · ${info.label}",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
fun ValidationChip(state: String, confidence: Int, modifier: Modifier = Modifier) {
    val parsed = runCatching { QuestionValidationState.valueOf(state) }.getOrDefault(QuestionValidationState.VERIFIED)
    val (color, icon) = when (parsed) {
        QuestionValidationState.VERIFIED -> StatusSuccess to Icons.Outlined.CheckCircle
        QuestionValidationState.FLAGGED -> StatusWarning to Icons.Outlined.WarningAmber
        QuestionValidationState.REJECTED -> StatusError to Icons.Outlined.ErrorOutline
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = parsed.label, tint = color, modifier = Modifier.size(13.dp))
            Text(
                text = "${parsed.label} $confidence%",
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}

/**
 * Interactive zoomable & pannable Academic Knowledge Graph rendered natively on Compose Canvas.
 */
@Composable
fun KnowledgeGraphCanvas(
    concepts: List<ConceptEntity>,
    edges: List<KnowledgeEdgeEntity>,
    modifier: Modifier = Modifier,
) {
    val displayConcepts = remember(concepts) { concepts.take(18) }
    val measurer = rememberTextMeasurer()
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val outlineColor = MaterialTheme.colorScheme.outline
    val labelBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    val labelFg = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, outlineColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.65f, 2.6f)
                    panOffset += pan
                }
            },
    ) {
        if (displayConcepts.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No concepts mapped yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f + panOffset.x
                val cy = size.height / 2f + panOffset.y
                val outerR = min(size.width, size.height) * 0.36f * scale
                val innerR = outerR * 0.44f

                val positions = mutableMapOf<Long, Offset>()
                val highNodes = displayConcepts.filter { it.importanceScore >= 4 }
                val supportNodes = displayConcepts.filter { it.importanceScore < 4 }

                highNodes.forEachIndexed { idx, c ->
                    val angle = (2.0 * PI * idx / highNodes.size.coerceAtLeast(1)) - PI / 2
                    val r = if (highNodes.size <= 3) innerR * 0.65f else innerR
                    positions[c.id] = Offset(cx + (r * cos(angle)).toFloat(), cy + (r * sin(angle)).toFloat())
                }
                supportNodes.forEachIndexed { idx, c ->
                    val angle = (2.0 * PI * idx / supportNodes.size.coerceAtLeast(1)) - PI / 4
                    positions[c.id] = Offset(cx + (outerR * cos(angle)).toFloat(), cy + (outerR * sin(angle)).toFloat())
                }

                // Draw faint orbital guide circles
                drawCircle(
                    color = outlineColor.copy(alpha = 0.25f),
                    radius = innerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = outlineColor.copy(alpha = 0.2f),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )

                // Draw edges
                edges.forEach { edge ->
                    val p1 = positions[edge.sourceConceptId]
                    val p2 = positions[edge.targetConceptId]
                    if (p1 != null && p2 != null) {
                        val edgeColor = when (edge.relationType) {
                            "EXCEPTION_TO" -> StatusError.copy(alpha = 0.65f)
                            "CAUSES", "FORMULA_RELATES" -> BurnishedGold.copy(alpha = 0.72f)
                            else -> AcademicTeal.copy(alpha = 0.55f)
                        }
                        drawLine(
                            color = edgeColor,
                            start = p1,
                            end = p2,
                            strokeWidth = (1.3f + edge.weight * 0.5f).dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Draw concept nodes and labels
                displayConcepts.forEach { c ->
                    val pos = positions[c.id] ?: return@forEach
                    val radius = (7f + c.importanceScore * 2.2f).dp.toPx() * scale.coerceAtMost(1.25f)
                    val nodeColor = when {
                        c.importanceScore >= 5 -> BurnishedGold
                        c.importanceScore == 4 -> AcademicTeal
                        else -> Color(0xFF45668E)
                    }
                    drawCircle(color = nodeColor.copy(alpha = 0.24f), radius = radius + 4.dp.toPx(), center = pos)
                    drawCircle(color = nodeColor, radius = radius, center = pos)
                    drawCircle(color = labelBg, radius = radius * 0.34f, center = pos)

                    val shortLabel = c.name.take(15)
                    val measured = measurer.measure(
                        text = shortLabel,
                        style = TextStyle(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontForText(shortLabel),
                            color = labelFg,
                        ),
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            pos.x - measured.size.width / 2f,
                            pos.y + radius + 3.dp.toPx(),
                        ),
                    )
                }
            }
        }

        // Legend overlay
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(BurnishedGold, "I-5")
            LegendDot(AcademicTeal, "I-4")
            LegendDot(Color(0xFF45668E), "I-1..3")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MetricBarRow(
    label: String,
    valueText: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BidiText(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
    }
}

@Composable
fun ScoreTrendChart(
    scores: List<Float>,
    modifier: Modifier = Modifier,
) {
    val lineColor = AcademicTeal
    val dotColor = BurnishedGold
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Canvas(modifier = modifier.fillMaxWidth().height(120.dp)) {
        val padX = 16.dp.toPx()
        val padY = 14.dp.toPx()
        val w = (size.width - padX * 2).coerceAtLeast(1f)
        val h = (size.height - padY * 2).coerceAtLeast(1f)

        // Horizontal grid lines at 0, 50, 100
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = padY + h * frac
            drawLine(gridColor, Offset(padX, y), Offset(padX + w, y), strokeWidth = 1.dp.toPx())
        }

        if (scores.isEmpty()) return@Canvas
        val path = Path()
        val pts = scores.mapIndexed { idx, s ->
            val x = if (scores.size == 1) padX + w / 2f else padX + (w * idx / (scores.size - 1))
            val y = padY + h * (1f - (s / 100f).coerceIn(0f, 1f))
            Offset(x, y)
        }
        pts.forEachIndexed { idx, p ->
            if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color = lineColor, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
        pts.forEach { p ->
            drawCircle(color = dotColor, radius = 5.dp.toPx(), center = p)
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = p)
        }
    }
}
