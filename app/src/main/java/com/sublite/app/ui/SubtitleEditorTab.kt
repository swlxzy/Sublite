package com.sublite.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sublite.app.model.DiagnosticFilter
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import kotlinx.coroutines.launch

@Composable
fun SubtitleEditorTab(
    cues: List<SubtitleCue>,
    format: SubtitleFormat,
    searchQuery: String,
    caseSensitive: Boolean,
    wholeWord: Boolean,
    diagnosticFilter: DiagnosticFilter,
    filteredIndices: List<Int>,
    activeCueIndices: List<Int>,
    canUndo: Boolean,
    canRedo: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleCaseSensitive: () -> Unit,
    onToggleWholeWord: () -> Unit,
    onSetDiagnosticFilter: (DiagnosticFilter) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onEditCue: (Int) -> Unit,
    onAddCueAfter: (Int, Long, Long, String) -> Unit,
    onDeleteCues: (Set<Int>) -> Unit,
    onShiftTimes: (Set<Int>?, Long) -> Unit,
    onFindAndReplace: (String, String, Boolean, Boolean) -> Unit,
    onSortByTime: () -> Unit,
    onJumpToVideoTime: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showJumpDialog by remember { mutableStateOf(false) }
    var showReplaceDialog by remember { mutableStateOf(false) }
    var showShiftDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

    val activeSet = remember(activeCueIndices) { activeCueIndices.toSet() }
    val isFiltering = searchQuery.isNotBlank() || diagnosticFilter != DiagnosticFilter.ALL

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Search + Action Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Cümle veya kelime ara...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Temizle")
                        }
                    }
                }
            )
            FilledTonalIconButton(
                onClick = { showJumpDialog = true },
                enabled = cues.isNotEmpty(),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.FormatListNumbered, contentDescription = "Satıra Git")
            }
            FilledTonalIconButton(
                onClick = { showReplaceDialog = true },
                enabled = cues.isNotEmpty(),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.FindReplace, contentDescription = "Bul ve Değiştir")
            }
        }

        // Quick Tools Row: Undo, Redo, Add, Shift, Sort, Case/Word toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Geri Al")
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Yinele")
            }
            FilterChip(
                selected = caseSensitive,
                onClick = onToggleCaseSensitive,
                label = { Text("Aa") }
            )
            FilterChip(
                selected = wholeWord,
                onClick = onToggleWholeWord,
                label = { Text("Tam Kelime") }
            )
            AssistChip(
                onClick = { showAddDialog = true },
                label = { Text("Satır Ekle") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = { showShiftDialog = true },
                enabled = cues.isNotEmpty(),
                label = { Text("Zaman Kaydır") },
                leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = onSortByTime,
                enabled = cues.size > 1,
                label = { Text("Sırala") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        // Diagnostic Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val filters = listOf(
                DiagnosticFilter.ALL to "Tümü",
                DiagnosticFilter.MODIFIED to "Düzenlenen",
                DiagnosticFilter.INVALID_TIME to "Hatalı Zaman",
                DiagnosticFilter.OVERLAPPING to "Çakışan",
                DiagnosticFilter.EMPTY_TEXT to "Boş"
            )
            for ((f, label) in filters) {
                FilterChip(
                    selected = diagnosticFilter == f,
                    onClick = { onSetDiagnosticFilter(f) },
                    label = { Text(label) }
                )
            }
        }

        // Multi-Select Action Bar OR Count Row
        if (selectedIndices.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedIndices.size} satır seçili",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { showShiftDialog = true }) { Text("Kaydır") }
                        TextButton(
                            onClick = {
                                onDeleteCues(selectedIndices)
                                selectedIndices = emptySet()
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sil")
                        }
                        IconButton(onClick = { selectedIndices = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "Seçimi Temizle")
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (!isFiltering) {
                        "Toplam: ${cues.size} satır (Uzun basarak çoklu seç)"
                    } else {
                        "Eşleşen: ${filteredIndices.size} / ${cues.size} satır"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeCueIndices.isNotEmpty() && !isFiltering) {
                    val firstActive = activeCueIndices.first()
                    TextButton(
                        onClick = { scope.launch { listState.scrollToItem(firstActive) } },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Aktif (#${firstActive + 1})")
                    }
                }
            }
        }

        if (cues.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Henüz altyazı yok.\n'Projeler / Aktar' sekmesinden dosya seçin veya 'Satır Ekle'ye basın.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isFiltering) {
                    items(count = cues.size, key = { idx -> cues[idx].id }) { idx ->
                        SubtitleCueRow(
                            lineNumber = idx + 1,
                            cue = cues[idx],
                            format = format,
                            isActive = idx in activeSet,
                            isSelected = idx in selectedIndices,
                            onClick = {
                                if (selectedIndices.isNotEmpty()) {
                                    selectedIndices = if (idx in selectedIndices) selectedIndices - idx else selectedIndices + idx
                                } else {
                                    onEditCue(idx)
                                }
                            },
                            onLongClick = {
                                selectedIndices = if (idx in selectedIndices) selectedIndices - idx else selectedIndices + idx
                            },
                            onJumpVideo = { onJumpToVideoTime(cues[idx].startMs) }
                        )
                    }
                } else {
                    items(items = filteredIndices, key = { idx -> cues[idx].id }) { idx ->
                        SubtitleCueRow(
                            lineNumber = idx + 1,
                            cue = cues[idx],
                            format = format,
                            isActive = idx in activeSet,
                            isSelected = idx in selectedIndices,
                            onClick = {
                                if (selectedIndices.isNotEmpty()) {
                                    selectedIndices = if (idx in selectedIndices) selectedIndices - idx else selectedIndices + idx
                                } else {
                                    onEditCue(idx)
                                }
                            },
                            onLongClick = {
                                selectedIndices = if (idx in selectedIndices) selectedIndices - idx else selectedIndices + idx
                            },
                            onJumpVideo = { onJumpToVideoTime(cues[idx].startMs) }
                        )
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        var lineInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Satıra Atla") },
            text = {
                OutlinedTextField(
                    value = lineInput,
                    onValueChange = { ch -> lineInput = ch.filter { it.isDigit() } },
                    label = { Text("Satır numarası (1 - ${cues.size})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            confirmButton = {
                Button(onClick = {
                    val target = (lineInput.toIntOrNull() ?: 1).coerceIn(1, cues.size) - 1
                    onSearchQueryChange("")
                    onSetDiagnosticFilter(DiagnosticFilter.ALL)
                    showJumpDialog = false
                    scope.launch { listState.scrollToItem(target) }
                }) { Text("Git") }
            },
            dismissButton = { TextButton(onClick = { showJumpDialog = false }) { Text("İptal") } }
        )
    }

    if (showReplaceDialog) {
        var findText by remember { mutableStateOf(searchQuery) }
        var replaceText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReplaceDialog = false },
            title = { Text("Bul ve Değiştir") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        label = { Text("Aranacak metin") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = replaceText,
                        onValueChange = { replaceText = it },
                        label = { Text("Yeni metin") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onFindAndReplace(findText, replaceText, caseSensitive, wholeWord)
                    showReplaceDialog = false
                }) { Text("Tümünü Değiştir") }
            },
            dismissButton = { TextButton(onClick = { showReplaceDialog = false }) { Text("İptal") } }
        )
    }

    if (showShiftDialog) {
        var shiftInput by remember { mutableStateOf("500") }
        AlertDialog(
            onDismissRequest = { showShiftDialog = false },
            title = {
                Text(
                    if (selectedIndices.isNotEmpty()) "${selectedIndices.size} Satırı Kaydır"
                    else "Tüm Satırları Kaydır"
                )
            },
            text = {
                OutlinedTextField(
                    value = shiftInput,
                    onValueChange = { shiftInput = it },
                    label = { Text("Milisaniye (örn: 500 veya -500)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            confirmButton = {
                Button(onClick = {
                    val delta = shiftInput.trim().toLongOrNull() ?: 0L
                    onShiftTimes(selectedIndices.ifEmpty { null }, delta)
                    showShiftDialog = false
                }) { Text("Uygula") }
            },
            dismissButton = { TextButton(onClick = { showShiftDialog = false }) { Text("İptal") } }
        )
    }

    if (showAddDialog) {
        var startStr by remember { mutableStateOf("00:00:00,000") }
        var endStr by remember { mutableStateOf("00:00:02,000") }
        var bodyStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Yeni Satır Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startStr, onValueChange = { startStr = it }, label = { Text("Başlangıç") }, singleLine = true)
                    OutlinedTextField(value = endStr, onValueChange = { endStr = it }, label = { Text("Bitiş") }, singleLine = true)
                    OutlinedTextField(value = bodyStr, onValueChange = { bodyStr = it }, label = { Text("Metin") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val s = SubtitleParser.parseFlexibleTime(startStr) ?: 0L
                    val e = SubtitleParser.parseFlexibleTime(endStr) ?: (s + 2000L)
                    onAddCueAfter(cues.lastIndex, s, e, bodyStr)
                    showAddDialog = false
                }) { Text("Ekle") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("İptal") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubtitleCueRow(
    lineNumber: Int,
    cue: SubtitleCue,
    format: SubtitleFormat,
    isActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onJumpVideo: () -> Unit
) {
    val timeStr = if (format == SubtitleFormat.SRT) {
        "${SubtitleParser.formatSrtTime(cue.startMs)} --> ${SubtitleParser.formatSrtTime(cue.endMs)}"
    } else {
        "${SubtitleParser.formatAssTime(cue.startMs)} -> ${SubtitleParser.formatAssTime(cue.endMs)}"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = when {
            isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
            isActive -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            else -> null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#$lineNumber",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!cue.isDialogue) {
                        Text(
                            text = "[${cue.eventType}]",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (cue.isModified) {
                        Text(
                            text = "●",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = cue.text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (cue.isDialogue) {
                IconButton(onClick = onJumpVideo) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Videoda Bu Ana Git",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
fun EditCueDialog(
    lineNumber: Int,
    totalCount: Int,
    cue: SubtitleCue,
    format: SubtitleFormat,
    onDismiss: () -> Unit,
    onSave: (Long, Long, String) -> Unit,
    onDelete: () -> Unit,
    onNavigateNeighbor: (Int) -> Unit,
    onJumpToVideo: (Long) -> Unit
) {
    val initialStart = remember(cue.id) {
        if (format == SubtitleFormat.SRT) SubtitleParser.formatSrtTime(cue.startMs)
        else SubtitleParser.formatAssTime(cue.startMs)
    }
    val initialEnd = remember(cue.id) {
        if (format == SubtitleFormat.SRT) SubtitleParser.formatSrtTime(cue.endMs)
        else SubtitleParser.formatAssTime(cue.endMs)
    }

    var startText by remember(cue.id) { mutableStateOf(initialStart) }
    var endText by remember(cue.id) { mutableStateOf(initialEnd) }
    var bodyText by remember(cue.id) { mutableStateOf(cue.text) }
    var timeError by remember(cue.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Satır #$lineNumber")
                Row {
                    TextButton(
                        onClick = { onNavigateNeighbor(-1) },
                        enabled = lineNumber > 1
                    ) { Text("< Önceki") }
                    TextButton(
                        onClick = { onNavigateNeighbor(1) },
                        enabled = lineNumber < totalCount
                    ) { Text("Sonraki >") }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it; timeError = false },
                    label = { Text("Başlangıç") },
                    singleLine = true,
                    isError = timeError
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it; timeError = false },
                    label = { Text("Bitiş") },
                    singleLine = true,
                    isError = timeError
                )
                OutlinedTextField(
                    value = bodyText,
                    onValueChange = { bodyText = it },
                    label = { Text("Altyazı Metni (ASS etiketleri korunur)") },
                    minLines = 3,
                    maxLines = 6
                )
                if (timeError) {
                    Text(
                        text = "Geçersiz zaman (ör: 00:12:34,500 veya 0:12:34.50)",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val s = SubtitleParser.parseFlexibleTime(startText)
                    val e = SubtitleParser.parseFlexibleTime(endText)
                    if (s == null || e == null) {
                        timeError = true
                    } else {
                        onSave(s, e, bodyText)
                    }
                }
            ) { Text("Kaydet") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onDelete) { Text("Sil", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = {
                    val s = SubtitleParser.parseFlexibleTime(startText) ?: cue.startMs
                    onJumpToVideo(s)
                    onDismiss()
                }) { Text("Video") }
                TextButton(onClick = onDismiss) { Text("Kapat") }
            }
        }
    )
}
