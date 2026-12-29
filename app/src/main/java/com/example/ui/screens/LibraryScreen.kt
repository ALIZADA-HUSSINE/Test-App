package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.SourceType
import com.example.data.ChapterEntity
import com.example.data.PageContentEntity
import com.example.data.TextbookEntity
import com.example.engine.document.PdfTextExtractor
import com.example.ui.components.BidiText
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.DeepNavy
import com.example.ui.viewmodel.PendingOcrImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    textbooks: List<TextbookEntity>,
    selectedTextbookId: Long?,
    chapters: List<ChapterEntity>,
    pages: List<PageContentEntity>,
    pendingOcr: PendingOcrImport?,
    onSelectTextbook: (Long) -> Unit,
    onImportPdf: (android.net.Uri) -> Unit,
    onImportImage: (android.net.Uri) -> Unit,
    onPasteTextbook: (title: String, subject: String, author: String, content: String, sourceType: SourceType) -> Unit,
    onLoadCorpus: () -> Unit,
    onDeleteTextbook: (Long) -> Unit,
    onDismissOcr: () -> Unit,
    onNavigateToAnalysis: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPasteDialog by remember { mutableStateOf(false) }
    var pdfPreviewBook by remember { mutableStateOf<TextbookEntity?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportPdf)
    }
    // Zero-permission Android Photo Picker for scanned page images
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onImportImage)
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
                Text("Document Library", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Import PDFs, scanned page images, or direct Persian, Dari & English textbook chapters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Import Actions Bar
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.weight(1f).testTag("library_import_pdf_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF File", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).testTag("library_import_image_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = AcademicTeal),
                        ) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Page Scan", maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showPasteDialog = true },
                            modifier = Modifier.weight(1f).testTag("library_paste_text_button"),
                        ) {
                            Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Paste Text", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onLoadCorpus,
                            modifier = Modifier.weight(1f).testTag("library_load_corpus_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Corpus", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (textbooks.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_library) else null
                        AsyncImage(
                            model = R.drawable.img_empty_library,
                            contentDescription = "Stacked academic textbooks blueprint illustration",
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Text("Your offline library is ready", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Upload a PDF textbook, scan a page image, paste Persian/Dari/English notes, or tap Test Corpus to inspect 3 analyzed subjects immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(textbooks, key = { it.id }) { book ->
                val isSelected = book.id == selectedTextbookId
                TextbookCard(
                    book = book,
                    isSelected = isSelected,
                    chapters = if (isSelected) chapters else emptyList(),
                    pages = if (isSelected) pages else emptyList(),
                    onSelect = { onSelectTextbook(book.id) },
                    onPreviewPdf = { if (book.filePath != null) pdfPreviewBook = book },
                    onOpenAnalysis = {
                        onSelectTextbook(book.id)
                        onNavigateToAnalysis()
                    },
                    onDelete = { onDeleteTextbook(book.id) },
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showPasteDialog) {
        PasteTextbookDialog(
            initialTitle = "",
            initialSubject = "",
            ocrHint = null,
            onDismiss = { showPasteDialog = false },
            onSave = { title, subject, author, content ->
                onPasteTextbook(title, subject, author, content, SourceType.TEXT_PASTE)
                showPasteDialog = false
            },
        )
    }

    if (pendingOcr != null) {
        PasteTextbookDialog(
            initialTitle = pendingOcr.displayName.substringBeforeLast('.'),
            initialSubject = "Scanned Textbook",
            ocrHint = "${pendingOcr.report.qualityLabel} · ${pendingOcr.report.detectedTextLines} text lines, " +
                "${pendingOcr.report.detectedTableRegions} table zone(s), contrast ${pendingOcr.report.contrastScore}%.\n" +
                pendingOcr.report.statusNote,
            onDismiss = onDismissOcr,
            onSave = { title, subject, author, content ->
                onPasteTextbook(title, subject, author, content, SourceType.IMAGE_OCR)
                onDismissOcr()
            },
        )
    }

    pdfPreviewBook?.let { book ->
        PdfPageViewerDialog(
            book = book,
            onDismiss = { pdfPreviewBook = null },
        )
    }
}

@Composable
private fun TextbookCard(
    book: TextbookEntity,
    isSelected: Boolean,
    chapters: List<ChapterEntity>,
    pages: List<PageContentEntity>,
    onSelect: () -> Unit,
    onPreviewPdf: () -> Unit,
    onOpenAnalysis: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember(isSelected) { mutableStateOf(isSelected) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onSelect()
                expanded = !expanded
            },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) AcademicTeal else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AcademicTeal.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (book.sourceType == SourceType.PDF.name) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                        contentDescription = null,
                        tint = AcademicTeal,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    BidiText(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${book.subject} · ${book.languageCode.uppercase()} · ${book.totalPages} pages",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete textbook", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                MetricPill("${book.conceptCount} concepts", AcademicTeal)
                MetricPill("${book.highImportanceCount} core I-4/5", BurnishedGold)
                MetricPill("${book.edgeCount} edges", MaterialTheme.colorScheme.primary)
            }

            if (book.analysisSummary.isNotBlank()) {
                Text(
                    book.analysisSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onOpenAnalysis) {
                        Text("Inspect Map", color = AcademicTeal, fontWeight = FontWeight.SemiBold)
                    }
                    if (book.filePath != null) {
                        TextButton(onClick = onPreviewPdf) {
                            Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("View PDF")
                        }
                    }
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = "Toggle chapters",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded && isSelected) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Chapters & Indexed Pages", style = MaterialTheme.typography.labelLarge)
                    chapters.forEach { ch ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    BidiText(
                                        "Ch ${ch.chapterNumber}: ${ch.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        "p.${ch.startPage}–${ch.endPage}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AcademicTeal,
                                    )
                                }
                                Text(
                                    "${ch.conceptCount} concepts · Coverage ${(ch.coverageScore * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (pages.isNotEmpty()) {
                        Text(
                            "Filtered low-value activity/filler lines: ${pages.sumOf { it.filteredActivityCount }} | " +
                                "Pages with formulas: ${pages.count { it.hasFormula }} | Tables: ${pages.count { it.hasTable }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, color: androidx.compose.ui.graphics.Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.12f)) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun PasteTextbookDialog(
    initialTitle: String,
    initialSubject: String,
    ocrHint: String?,
    onDismiss: () -> Unit,
    onSave: (title: String, subject: String, author: String, content: String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var subject by remember { mutableStateOf(initialSubject) }
    var author by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (ocrHint != null) "OCR Verification & Import" else "Import Textbook Text") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ocrHint != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AcademicTeal.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AcademicTeal.copy(alpha = 0.35f)),
                    ) {
                        Text(ocrHint, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Textbook Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("import_title_input"),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject (e.g. Biology, کیمیا)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Author (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Chapter & textbook content (EN / فارسی / دری)") },
                    placeholder = { Text("Chapter 1: Title\n--- Page 1 ---\nConcept: Definition...") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth().testTag("import_content_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, subject, author, content) },
                enabled = title.isNotBlank() && content.trim().length >= 80,
                modifier = Modifier.testTag("import_confirm_button"),
            ) {
                Text("Analyze Offline")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PdfPageViewerDialog(
    book: TextbookEntity,
    onDismiss: () -> Unit,
) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(book.totalPages.coerceAtLeast(1)) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(book.filePath, pageIndex) {
        val path = book.filePath ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            totalPages = PdfTextExtractor.getPdfPageCount(path).coerceAtLeast(1)
            bitmap = PdfTextExtractor.renderPdfPageBitmap(path, pageIndex, 920)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("PDF Page ${pageIndex + 1} / $totalPages", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close viewer") }
            }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } ?: Text("Rendering page offline...", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (pageIndex > 0) pageIndex-- },
                    enabled = pageIndex > 0,
                ) { Text("Prev") }
                Button(
                    onClick = { if (pageIndex < totalPages - 1) pageIndex++ },
                    enabled = pageIndex < totalPages - 1,
                ) { Text("Next") }
            }
        },
    )
}
