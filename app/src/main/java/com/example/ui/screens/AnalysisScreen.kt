package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ConceptCategory
import com.example.data.ChapterEntity
import com.example.data.ConceptEntity
import com.example.data.KnowledgeEdgeEntity
import com.example.data.TextbookEntity
import com.example.ui.components.BidiText
import com.example.ui.components.ImportanceBadge
import com.example.ui.components.KnowledgeGraphCanvas
import com.example.ui.components.MetricBarRow
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError

@Composable
fun AnalysisScreen(
    textbooks: List<TextbookEntity>,
    selectedTextbookId: Long?,
    chapters: List<ChapterEntity>,
    concepts: List<ConceptEntity>,
    edges: List<KnowledgeEdgeEntity>,
    onSelectTextbook: (Long) -> Unit,
    onNavigateToLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterMode by remember { mutableStateOf("ALL") }

    val filteredConcepts = remember(concepts, filterMode) {
        when (filterMode) {
            "I5" -> concepts.filter { it.importanceScore == 5 }
            "I4" -> concepts.filter { it.importanceScore == 4 }
            "I3" -> concepts.filter { it.importanceScore <= 3 }
            "FORMULA" -> concepts.filter { !it.formulaExpression.isNullOrBlank() || it.category == ConceptCategory.FORMULA.name }
            "EXCEPTION" -> concepts.filter { !it.exceptionNote.isNullOrBlank() || it.category == ConceptCategory.EXCEPTION.name }
            else -> concepts
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Academic Intelligence", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Interactive knowledge map, importance rankings (1–5), formulas, and chapter coverage.",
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
                        Text("No analyzed textbook selected", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Import a textbook or load the built-in test corpus in Library to build its Knowledge Graph.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onNavigateToLibrary) { Text("Open Library") }
                    }
                }
            }
        } else {
            // Textbook Switcher
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    textbooks.forEach { book ->
                        FilterChip(
                            selected = book.id == selectedTextbookId,
                            onClick = { onSelectTextbook(book.id) },
                            label = { BidiText(book.title.take(26), style = MaterialTheme.typography.labelLarge) },
                        )
                    }
                }
            }

            // Interactive Knowledge Graph
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Knowledge Graph", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${concepts.size} nodes · ${edges.size} edges (pinch/drag)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AcademicTeal,
                        )
                    }
                    KnowledgeGraphCanvas(
                        concepts = concepts,
                        edges = edges,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp),
                    )
                }
            }

            // Chapter Coverage Breakdown
            if (chapters.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Chapter Concept Coverage", style = MaterialTheme.typography.titleMedium)
                            chapters.forEach { ch ->
                                MetricBarRow(
                                    label = "Ch ${ch.chapterNumber}: ${ch.title}",
                                    valueText = "${ch.conceptCount} · ${(ch.coverageScore * 100).toInt()}%",
                                    progress = ch.coverageScore,
                                    color = if (ch.coverageScore >= 0.7f) AcademicTeal else BurnishedGold,
                                )
                            }
                        }
                    }
                }
            }

            // Concept Filter Chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val chips = listOf(
                        "ALL" to "All (${concepts.size})",
                        "I5" to "Essential I-5 (${concepts.count { it.importanceScore == 5 }})",
                        "I4" to "High I-4 (${concepts.count { it.importanceScore == 4 }})",
                        "I3" to "Support I-1..3",
                        "FORMULA" to "Formulas",
                        "EXCEPTION" to "Exceptions",
                    )
                    chips.forEach { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = { filterMode = key },
                            label = { Text(label) },
                        )
                    }
                }
            }

            items(filteredConcepts, key = { it.id }) { concept ->
                ConceptCard(concept = concept)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ConceptCard(concept: ConceptEntity) {
    val categoryLabel = runCatching { ConceptCategory.valueOf(concept.category).label }.getOrDefault(concept.category)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BidiText(
                    text = concept.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                ImportanceBadge(score = concept.importanceScore)
            }
            BidiText(
                text = concept.definition,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            concept.formulaExpression?.let { formula ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = formula,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFamily,
                        color = AcademicTeal,
                    )
                }
            }
            if (concept.exceptionNote != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StatusError.copy(alpha = 0.1f),
                ) {
                    Text(
                        text = "Exception anchor flagged for Level 4–5 synthesis",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusError,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "$categoryLabel · ${concept.importanceReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "p.${concept.pageNumber} · C:${(concept.graphCentrality * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = BurnishedGold,
                )
            }
        }
    }
}
