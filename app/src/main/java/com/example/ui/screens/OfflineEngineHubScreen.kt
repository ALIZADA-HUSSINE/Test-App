package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppLayoutDirectionMode
import com.example.core.AppThemeMode
import com.example.engine.hardware.HardwareProfile
import com.example.engine.hardware.SelfTestSummary
import com.example.ui.components.OfflineStatusPill
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

@Composable
fun OfflineEngineHubScreen(
    hardware: HardwareProfile,
    themeMode: AppThemeMode,
    directionMode: AppLayoutDirectionMode,
    localModelName: String?,
    selfTest: SelfTestSummary?,
    logs: List<String>,
    onChangeTheme: (AppThemeMode) -> Unit,
    onChangeDirection: (AppLayoutDirectionMode) -> Unit,
    onRegisterModelUri: (android.net.Uri) -> Unit,
    onClearModel: () -> Unit,
    onRunSelfTest: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    val modelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onRegisterModelUri)
    }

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
            Text("Offline Engine & Model Hub", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Engine Status Banner
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, AcademicTeal.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_offline_shield) else null
                        AsyncImage(
                            model = R.drawable.img_offline_shield,
                            contentDescription = "Offline vault shield emblem",
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                            OfflineStatusPill()
                            Text("Symbolic + Graph NLP Engine v1.0", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Zero internet permission in AndroidManifest. All extraction, knowledge graphing, generation, validation & grading run locally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Hardware Profile & GGUF Tier
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Device Hardware Telemetry", style = MaterialTheme.typography.titleMedium)
                        HardwareRow("Total / Free RAM", "${hardware.totalRamMb} MB / ${hardware.availableRamMb} MB")
                        HardwareRow("CPU Cores / ABI", "${hardware.cpuCores} cores · ${hardware.primaryAbi}")
                        HardwareRow("Free Local Storage", "${hardware.freeStorageMb} MB")
                        HardwareRow("Recommended Tier", hardware.recommendedModelTier)
                        HardwareRow("Quantization Target", hardware.quantizationAdvice)

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            OutlinedButton(
                                onClick = { modelPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Register Local GGUF", maxLines = 1)
                            }
                            if (localModelName != null) {
                                OutlinedButton(onClick = onClearModel) { Text("Clear") }
                            }
                        }
                        if (localModelName != null) {
                            Text(
                                "Registered metadata: $localModelName (native llama.cpp runtime optional plugin required for neural inference; deterministic engine stays active).",
                                style = MaterialTheme.typography.labelSmall,
                                color = BurnishedGold,
                            )
                        }
                    }
                }
            }

            // Appearance & RTL Settings
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme & Script Direction", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onChangeTheme(mode) },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLayoutDirectionMode.entries.forEach { dir ->
                                FilterChip(
                                    selected = directionMode == dir,
                                    onClick = { onChangeDirection(dir) },
                                    label = { Text(dir.label) },
                                )
                            }
                        }
                    }
                }
            }

            // In-App Offline QA Suite
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Automated Offline QA Suite", style = MaterialTheme.typography.titleMedium)
                            selfTest?.let {
                                Text(
                                    "${it.passedCount}/${it.totalCount} PASS",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (it.passedCount == it.totalCount) StatusSuccess else BurnishedGold,
                                )
                            }
                        }
                        Button(
                            onClick = onRunSelfTest,
                            modifier = Modifier.fillMaxWidth().testTag("engine_run_qa_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = AcademicTeal),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Run Full Pipeline Self-Test")
                        }
                        selfTest?.let { summary ->
                            Text(
                                "Source Faithfulness: ${summary.sourceFaithfulnessPct}% · Duplicate Rate: ${summary.duplicateRatePct}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = AcademicTeal,
                            )
                            summary.checks.forEach { check ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (check.passed) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                        contentDescription = if (check.passed) "Passed" else "Failed",
                                        tint = if (check.passed) StatusSuccess else StatusError,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Column {
                                        Text(check.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(check.metric, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Diagnostic Logs
            if (logs.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Local Diagnostic Ring Log", style = MaterialTheme.typography.titleMedium)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    logs.take(8).forEach { line ->
                                        Text(line, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HardwareRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurface)
    }
}
