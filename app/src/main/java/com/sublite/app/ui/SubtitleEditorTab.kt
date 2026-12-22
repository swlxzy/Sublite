package com.sublite.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.model.AiTranslationProgress
import com.sublite.app.model.AppSettings
import com.sublite.app.model.DiagnosticFilter
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import com.sublite.app.util.CpsCalculator
import com.sublite.app.util.CpsLevel
import com.sublite.app.ui.theme.LocalCardBorder
import com.sublite.app.ui.theme.LocalCardShape
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.LocalReducedMotion
import com.sublite.app.ui.theme.staggeredPyramidAppear
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.util.TimingAnalysisReport
import kotlinx.coroutines.launch

@Composable
fun SubtitleEditorTab(
    cues: List<SubtitleCue>,
    format: SubtitleFormat,
    settings: AppSettings,
    searchQuery: String,
    caseSensitive: Boolean,
    wholeWord: Boolean,
    diagnosticFilter: DiagnosticFilter,
    filteredIndices: List<Int>,
    activeCueIndices: List<Int>,
    canUndo: Boolean,
    canRedo: Boolean,
    aiProgress: AiTranslationProgress?,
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
    onCopyLines: (Set<Int>) -> Unit = {},
    onPasteLines: (Int?) -> Unit = {},
    onToggleCpsEnabled: () -> Unit,
    onAnalyzeTiming: (Boolean) -> TimingAnalysisReport,
    onApplyTimingReport: (TimingAnalysisReport) -> Unit,
    onAiTranslateBatch: (Set<Int>?) -> Unit,
    onCancelAiTranslation: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    pendingScrollToIndex: Int? = null,
    onConsumePendingScroll: () -> Unit = {},
    onJumpToVideoTime: (Long) -> Unit
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(pendingScrollToIndex, cues.size) {
        val target = pendingScrollToIndex ?: return@LaunchedEffect
        if (target in cues.indices) {
            if (searchQuery.isNotBlank()) onSearchQueryChange("")
            if (diagnosticFilter != DiagnosticFilter.ALL) onSetDiagnosticFilter(DiagnosticFilter.ALL)
            listState.scrollToItem(target)
            onConsumePendingScroll()
        }
    }

    var showJumpDialog by remember { mutableStateOf(false) }
    var showReplaceDialog by remember { mutableStateOf(false) }
    var showShiftDialog by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showTimingDialog by remember { mutableStateOf(false) }
    var timingSkipSigns by remember { mutableStateOf(true) }
    var timingReport by remember { mutableStateOf<TimingAnalysisReport?>(null) }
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
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = strings.clear)
                        }
                    }
                }
            )
            FilledTonalIconButton(
                onClick = { showJumpDialog = true },
                enabled = cues.isNotEmpty(),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.FormatListNumbered, contentDescription = strings.jumpToLine)
            }
            FilledTonalIconButton(
                onClick = { showReplaceDialog = true },
                enabled = cues.isNotEmpty(),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.FindReplace, contentDescription = strings.findAndReplace)
            }
        }

        // Quick Tools Row: Undo, Redo, Case, Word, Add, Shift, Sort, AI Translate
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = strings.undo)
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = strings.redo)
            }
            FilterChip(
                selected = caseSensitive,
                onClick = onToggleCaseSensitive,
                label = { Text("Aa") }
            )
            FilterChip(
                selected = wholeWord,
                onClick = onToggleWholeWord,
                label = { Text(strings.wholeWord) }
            )
            AssistChip(
                onClick = { showAddDialog = true },
                label = { Text(strings.addLine) },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = { onPasteLines(activeCueIndices.lastOrNull()) },
                label = { Text(strings.pasteLines) },
                leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = { showShiftDialog = true },
                enabled = cues.isNotEmpty(),
                label = { Text(strings.shiftTime) },
                leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = onSortByTime,
                enabled = cues.size > 1,
                label = { Text(strings.sort) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            FilterChip(
                selected = settings.cpsEnabled,
                onClick = onToggleCpsEnabled,
                label = { Text("CPS") },
                leadingIcon = { Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = {
                    timingReport = onAnalyzeTiming(timingSkipSigns)
                    showTimingDialog = true
                },
                enabled = cues.isNotEmpty(),
                label = { Text(strings.timingAnalyzer) },
                leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = { onAiTranslateBatch(selectedIndices.ifEmpty { null }) },
                enabled = cues.isNotEmpty() && aiProgress == null,
                label = { Text(if (selectedIndices.isNotEmpty()) strings.aiTranslateSelected else strings.aiTranslateAll) },
                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        // Diagnostic Filter Chips (with High CPS filter)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val filters = listOf(
                DiagnosticFilter.ALL to strings.filterAll,
                DiagnosticFilter.HIGH_CPS to strings.filterHighCps,
                DiagnosticFilter.MODIFIED to strings.filterModified,
                DiagnosticFilter.INVALID_TIME to strings.filterInvalidTime,
                DiagnosticFilter.OVERLAPPING to strings.filterOverlapping,
                DiagnosticFilter.EMPTY_TEXT to strings.filterEmpty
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
                border = LocalCardBorder.current,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sortedLines = remember(selectedIndices) { selectedIndices.sorted().map { it + 1 } }
                    val lineNumsPreview = remember(sortedLines) {
                        val shown = sortedLines.take(5).joinToString(", ") { "#$it" }
                        val extra = sortedLines.size - 5
                        if (extra > 0) " ($shown +$extra)" else " ($shown)"
                    }
                    Text(
                        text = strings.selectedLinesCount(selectedIndices.size) + lineNumsPreview,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { onAiTranslateBatch(selectedIndices) }) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("AI")
                        }
                        IconButton(onClick = { onCopyLines(selectedIndices) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = strings.copyLines, modifier = Modifier.size(18.dp))
                        }
                        TextButton(onClick = { showShiftDialog = true }) { Text(strings.shiftShort) }
                        TextButton(
                            onClick = {
                                onDeleteCues(selectedIndices)
                                selectedIndices = emptySet()
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(strings.delete)
                        }
                        IconButton(onClick = { selectedIndices = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = strings.clear)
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
                        strings.totalLinesHint(cues.size)
                    } else {
                        strings.matchedLinesHint(filteredIndices.size, cues.size)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeCueIndices.isNotEmpty() && !isFiltering) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeCueIndices.take(6).forEach { actIdx ->
                            FilterChip(
                                selected = true,
                                onClick = { scope.launch { listState.scrollToItem(actIdx) } },
                                label = { Text("#${actIdx + 1}", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.height(26.dp)
                            )
                        }
                        if (activeCueIndices.size > 6) {
                            Text(
                                text = "+${activeCueIndices.size - 6}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (cues.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = strings.emptyEditorHint,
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
                            settings = settings,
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
                            settings = settings,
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

    if (aiProgress != null) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(strings.aiTranslatingTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val progress = if (aiProgress.total > 0) aiProgress.completed.toFloat() / aiProgress.total.toFloat() else 0f
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = strings.aiProgressText(aiProgress.completed, aiProgress.total),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (aiProgress.currentStatus.isNotBlank()) {
                        Text(
                            text = aiProgress.currentStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onCancelAiTranslation) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (showTimingDialog) {
        val rep = timingReport
        AlertDialog(
            onDismissRequest = { showTimingDialog = false },
            title = { Text(strings.timingAnalyzerTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.skipSignsLabel,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = timingSkipSigns,
                            onCheckedChange = { checked ->
                                timingSkipSigns = checked
                                timingReport = onAnalyzeTiming(checked)
                            }
                        )
                    }
                    if (rep == null || rep.items.isEmpty()) {
                        Text(
                            text = strings.timingNoIssues,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        Text(
                            text = listOf(
                                strings.timingSummaryOverlap(rep.overlapCount),
                                strings.timingSummaryTooLong(rep.tooLongCount),
                                strings.timingSummaryHighCps(rep.highCpsCount)
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (rep.unresolvedCount > 0) {
                            Text(
                                text = strings.timingSummaryUnresolved(rep.unresolvedCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFB300)
                            )
                        }
                        if (rep.skippedSignCount > 0) {
                            Text(
                                text = strings.timingSummarySkippedSigns(rep.skippedSignCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                        rep.items.take(40).forEach { item ->
                            val statusColor = if (item.isResolved) Color(0xFF4CAF50) else Color(0xFFFFB300)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(statusColor.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "#${item.lineNumber} • ${item.issues.joinToString(", ") { it.name }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                                Text(
                                    text = "${SubtitleParser.formatSrtTime(item.oldStartMs)}→${SubtitleParser.formatSrtTime(item.oldEndMs)}  ⇒  ${SubtitleParser.formatSrtTime(item.newStartMs)}→${SubtitleParser.formatSrtTime(item.newEndMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (item.textPreview.isNotBlank()) {
                                    Text(
                                        text = item.textPreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (rep != null && rep.fixableCount > 0) {
                    Button(
                        onClick = {
                            onApplyTimingReport(rep)
                            showTimingDialog = false
                        }
                    ) { Text(strings.applyFixes(rep.fixableCount)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimingDialog = false }) { Text(strings.close) }
            }
        )
    }

    if (showJumpDialog) {
        var lineInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text(strings.jumpDialogTitle) },
            text = {
                OutlinedTextField(
                    value = lineInput,
                    onValueChange = { ch -> lineInput = ch.filter { it.isDigit() } },
                    label = { Text(strings.lineNumberLabel(cues.size)) },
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
                }) { Text(strings.go) }
            },
            dismissButton = { TextButton(onClick = { showJumpDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showReplaceDialog) {
        var findText by remember { mutableStateOf(searchQuery) }
        var replaceText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReplaceDialog = false },
            title = { Text(strings.findAndReplace) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        label = { Text(strings.findLabel) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = replaceText,
                        onValueChange = { replaceText = it },
                        label = { Text(strings.replaceLabel) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onFindAndReplace(findText, replaceText, caseSensitive, wholeWord)
                    showReplaceDialog = false
                }) { Text(strings.replaceAll) }
            },
            dismissButton = { TextButton(onClick = { showReplaceDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showShiftDialog) {
        var shiftInput by remember { mutableStateOf("500") }
        AlertDialog(
            onDismissRequest = { showShiftDialog = false },
            title = {
                Text(
                    if (selectedIndices.isNotEmpty()) strings.shiftSelectedTitle(selectedIndices.size)
                    else strings.shiftAllTitle
                )
            },
            text = {
                OutlinedTextField(
                    value = shiftInput,
                    onValueChange = { shiftInput = it },
                    label = { Text(strings.shiftMsLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            confirmButton = {
                Button(onClick = {
                    val delta = shiftInput.trim().toLongOrNull() ?: 0L
                    onShiftTimes(selectedIndices.ifEmpty { null }, delta)
                    showShiftDialog = false
                }) { Text(strings.apply) }
            },
            dismissButton = { TextButton(onClick = { showShiftDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showAddDialog) {
        var startStr by remember { mutableStateOf("00:00:00,000") }
        var endStr by remember { mutableStateOf("00:00:02,000") }
        var bodyStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(strings.addLineTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startStr, onValueChange = { startStr = it }, label = { Text(strings.startLabel) }, singleLine = true)
                    OutlinedTextField(value = endStr, onValueChange = { endStr = it }, label = { Text(strings.endLabel) }, singleLine = true)
                    OutlinedTextField(value = bodyStr, onValueChange = { bodyStr = it }, label = { Text(strings.textLabel) }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val s = SubtitleParser.parseFlexibleTime(startStr) ?: 0L
                    val e = SubtitleParser.parseFlexibleTime(endStr) ?: (s + 2000L)
                    onAddCueAfter(cues.lastIndex, s, e, bodyStr)
                    showAddDialog = false
                }) { Text(strings.add) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubtitleCueRow(
    lineNumber: Int,
    cue: SubtitleCue,
    format: SubtitleFormat,
    settings: AppSettings,
    isActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onJumpVideo: () -> Unit
) {
    val strings = LocalStrings.current
    val timeStr = if (format == SubtitleFormat.SRT) {
        "${SubtitleParser.formatSrtTime(cue.startMs)} --> ${SubtitleParser.formatSrtTime(cue.endMs)}"
    } else {
        "${SubtitleParser.formatAssTime(cue.startMs)} -> ${SubtitleParser.formatAssTime(cue.endMs)}"
    }

    val cps = remember(cue.text, cue.startMs, cue.endMs, settings.cpsWarningThreshold, settings.cpsCriticalThreshold) {
        CpsCalculator.calculate(
            cue.text,
            cue.startMs,
            cue.endMs,
            settings.cpsWarningThreshold,
            settings.cpsCriticalThreshold
        )
    }
    val cpsColor = when (cps.level) {
        CpsLevel.NORMAL -> Color(0xFF4CAF50)
        CpsLevel.WARNING -> Color(0xFFFFB300)
        CpsLevel.CRITICAL, CpsLevel.INVALID -> Color(0xFFEF5350)
    }
    val isCpsProblem = settings.cpsEnabled && cue.isDialogue && (cps.level == CpsLevel.CRITICAL || cps.level == CpsLevel.INVALID)
    val isCpsWarning = settings.cpsEnabled && cue.isDialogue && cps.level == CpsLevel.WARNING
    val unsupportedTags = remember(cue.text) { CpsCalculator.findUnsupportedAssTags(cue.text) }

    val cardStyle = LocalCardStyle.current
    val cardShape = LocalCardShape.current
    val reducedMotion = LocalReducedMotion.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .staggeredPyramidAppear(
                index = (lineNumber - 1) % 8,
                reducedMotion = reducedMotion,
                stepDelayMs = 30,
                maxStaggerItems = 8,
                restartKey = cue.id
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                isCpsProblem -> Color(0xFFEF5350).copy(alpha = 0.11f)
                isCpsWarning -> Color(0xFFFFB300).copy(alpha = 0.08f)
                cardStyle == CardStyleTheme.LIQUID_GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = when {
            isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
            isActive -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            isCpsProblem -> BorderStroke(1.dp, Color(0xFFEF5350).copy(alpha = 0.7f))
            isCpsWarning -> BorderStroke(1.dp, Color(0xFFFFB300).copy(alpha = 0.45f))
            else -> LocalCardBorder.current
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
                    if (unsupportedTags.isNotEmpty()) {
                        Text(
                            text = "ƒ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFB300),
                            modifier = Modifier
                                .background(Color(0xFFFFB300).copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    val timeAlpha = (0.78f * settings.subtitleTextContrast).coerceIn(0.45f, 1.0f)
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = timeAlpha)
                    )
                    if (settings.cpsEnabled && cue.isDialogue) {
                        Text(
                            text = strings.cpsBadge(cps.formattedCps()),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCpsProblem || isCpsWarning) FontWeight.Bold else FontWeight.Medium,
                            color = cpsColor,
                            modifier = Modifier
                                .background(cpsColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                val customCueTextColor = com.sublite.app.ui.theme.parseHexColorOrNull(settings.subtitleTextColorHex)
                    ?: MaterialTheme.colorScheme.onSurface
                val textAlpha = settings.subtitleTextContrast.coerceIn(0.45f, 1.0f)
                Text(
                    text = cue.text,
                    color = customCueTextColor.copy(alpha = textAlpha),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = settings.subtitleListFontSizeSp.coerceIn(10f, 22f).sp,
                        lineHeight = (settings.subtitleListFontSizeSp.coerceIn(10f, 22f) + 4f).sp
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (cue.isDialogue) {
                IconButton(onClick = onJumpVideo) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = strings.videoButton,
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
    originalText: String? = null,
    format: SubtitleFormat,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (Long, Long, String) -> Unit,
    onDelete: () -> Unit,
    onNavigateNeighbor: (Int) -> Unit,
    onAiTranslateSingle: (String, (String) -> Unit, (String) -> Unit) -> Unit,
    onCopyLine: () -> Unit = {},
    onMoveToLine: (Int) -> Unit = {},
    onJumpToVideo: (Long) -> Unit
) {
    val strings = LocalStrings.current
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
    // Strictly lossless separation: only split leading {tag} blocks when remaining dialogue has no '{' or '}'
    val splitResult = remember(cue.id) {
        val m = Regex("^((?:\\{[^}]*\\})+)(.*)$", RegexOption.DOT_MATCHES_ALL).matchEntire(cue.text)
        if (m != null) {
            val lead = m.groupValues[1]
            val rest = m.groupValues[2]
            if (!rest.contains('{') && !rest.contains('}')) lead to rest else null
        } else {
            null
        }
    }
    val initialEffectTags = splitResult?.first
    var editableEffectTags by remember(cue.id) { mutableStateOf(initialEffectTags.orEmpty()) }
    var showEffectDetails by remember(cue.id) { mutableStateOf(false) }
    var bodyText by remember(cue.id) { mutableStateOf(splitResult?.second ?: cue.text) }
    val fullTextToSave = if (initialEffectTags != null) editableEffectTags + bodyText else bodyText
    var timeError by remember(cue.id) { mutableStateOf(false) }
    var aiError by remember(cue.id) { mutableStateOf<String?>(null) }
    var aiLoading by remember(cue.id) { mutableStateOf(false) }
    var moveTargetText by remember(cue.id) { mutableStateOf(lineNumber.toString()) }

    val parsedStart = SubtitleParser.parseFlexibleTime(startText) ?: cue.startMs
    val parsedEnd = SubtitleParser.parseFlexibleTime(endText) ?: cue.endMs
    val liveCps = CpsCalculator.calculate(
        bodyText,
        parsedStart,
        parsedEnd,
        settings.cpsWarningThreshold,
        settings.cpsCriticalThreshold
    )
    val cpsColor = when (liveCps.level) {
        CpsLevel.NORMAL -> Color(0xFF4CAF50)
        CpsLevel.WARNING -> Color(0xFFFFB300)
        CpsLevel.CRITICAL, CpsLevel.INVALID -> Color(0xFFEF5350)
    }

    val origTagCount = remember(cue.id) { CpsCalculator.countAssTagBlocks(cue.text) }
    val curTagCount = CpsCalculator.countAssTagBlocks(fullTextToSave)
    val unsupportedTags = remember(fullTextToSave) { CpsCalculator.findUnsupportedAssTags(fullTextToSave) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#$lineNumber")
                Row {
                    TextButton(
                        onClick = { onNavigateNeighbor(-1) },
                        enabled = lineNumber > 1
                    ) { Text(strings.prev) }
                    TextButton(
                        onClick = { onNavigateNeighbor(1) },
                        enabled = lineNumber < totalCount
                    ) { Text(strings.next) }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it; timeError = false },
                        label = { Text(strings.startLabel) },
                        singleLine = true,
                        isError = timeError,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it; timeError = false },
                        label = { Text(strings.endLabel) },
                        singleLine = true,
                        isError = timeError,
                        modifier = Modifier.weight(1f)
                    )
                }
                var origExpanded by remember(cue.id) { mutableStateOf(false) }
                val showOrigRef = !originalText.isNullOrBlank() && originalText != fullTextToSave && originalText != bodyText
                val origRefBlock: @Composable () -> Unit = {
                    if (showOrigRef) {
                        val origFull = originalText.orEmpty()
                        val isOrigLong = origFull.length > 80
                        val origDisplay = if (isOrigLong && !origExpanded) origFull.take(80) + "…" else origFull
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isOrigLong) "${strings.originalTextLabel} (${origFull.length} ch)" else strings.originalTextLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (isOrigLong) {
                                    TextButton(
                                        onClick = { origExpanded = !origExpanded },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(22.dp)
                                    ) {
                                        Text(
                                            text = if (origExpanded) strings.showLessText else strings.showAllText,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 160.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = origDisplay,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                if (settings.originalTextAbove) origRefBlock()
                if (initialEffectTags != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { showEffectDetails = !showEffectDetails }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${strings.effectTagsLabel} (${editableEffectTags.length} ch)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            TextButton(
                                onClick = { showEffectDetails = !showEffectDetails },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(
                                    text = if (showEffectDetails) strings.effectTagsToggleHide else strings.effectTagsToggleShow,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Text(
                            text = strings.effectTagsHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                        )
                        if (showEffectDetails) {
                            OutlinedTextField(
                                value = editableEffectTags,
                                onValueChange = { editableEffectTags = it },
                                label = { Text(strings.effectTagsEditHint, style = MaterialTheme.typography.labelSmall) },
                                minLines = 2,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodySmall
                            )
                            if (editableEffectTags != initialEffectTags) {
                                TextButton(
                                    onClick = { editableEffectTags = initialEffectTags },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(24.dp)
                                ) {
                                    Text(strings.effectTagsReset, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = bodyText,
                    onValueChange = { bodyText = it },
                    label = { Text(strings.assTextLabel) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                // Compact ASS quick tools: 3x3 \an alignment picker + quick override tag chips
                var showAssGrid by remember { mutableStateOf(false) }
                val isEnAss = settings.languageCode == "en"
                val anRegex = remember { Regex("\\\\an([1-9])") }
                val activeAn = remember(bodyText) { anRegex.find(bodyText)?.groupValues?.get(1)?.toIntOrNull() }
                val applyAnTag: (Int) -> Unit = { num ->
                    bodyText = when {
                        activeAn == num -> {
                            bodyText
                                .replace(Regex("\\{\\s*\\\\an$num\\s*\\}"), "")
                                .replace(Regex("\\\\an$num"), "")
                        }
                        anRegex.containsMatchIn(bodyText) -> {
                            bodyText.replaceFirst(anRegex, Regex.escapeReplacement("\\an$num"))
                        }
                        bodyText.trimStart().startsWith("{") -> {
                            val idx = bodyText.indexOf('{')
                            bodyText.substring(0, idx + 1) + "\\an$num" + bodyText.substring(idx + 1)
                        }
                        else -> "{\\an$num}$bodyText"
                    }
                }
                val appendQuickTag: (String) -> Unit = { tag ->
                    bodyText = if (tag == "\\N") {
                        bodyText + "\\N"
                    } else if (bodyText.trimStart().startsWith("{") && bodyText.contains("}")) {
                        val closeIdx = bodyText.indexOf('}')
                        val inner = bodyText.substring(1, closeIdx)
                        val cleanTag = tag.removePrefix("{").removeSuffix("}")
                        "{" + inner + cleanTag + bodyText.substring(closeIdx)
                    } else {
                        tag + bodyText
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showAssGrid || activeAn != null,
                            onClick = { showAssGrid = !showAssGrid },
                            label = {
                                Text(
                                    text = if (activeAn != null) "\\an$activeAn" else if (isEnAss) "Align \\an" else "Hizala \\an",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier.height(30.dp)
                        )
                        val quickChips = remember(isEnAss) {
                            listOf(
                                (if (isEnAss) "Bold" else "Kalın") to "{\\b1}",
                                (if (isEnAss) "Italic" else "İtalik") to "{\\i1}",
                                (if (isEnAss) "Line Break" else "Yeni Satır") to "\\N",
                                "Fade" to "{\\fad(300,300)}",
                                (if (isEnAss) "Pos" else "Konum") to "{\\pos(960,540)}",
                                (if (isEnAss) "Size" else "Boyut") to "{\\fs48}",
                                (if (isEnAss) "Color" else "Renk") to "{\\c&HFFFFFF&}",
                                (if (isEnAss) "Blur" else "Blur") to "{\\blur2}",
                                (if (isEnAss) "Reset" else "Sıfırla") to "{\\r}"
                            )
                        }
                        quickChips.forEach { (label, tag) ->
                            AssistChip(
                                onClick = { appendQuickTag(tag) },
                                label = {
                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                },
                                modifier = Modifier.height(30.dp)
                            )
                        }
                    }
                    if (showAssGrid) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isEnAss) "ASS Alignment (tap to insert/replace)" else "ASS Hizalama (eklemek/değiştirmek için dokun)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val rows = listOf(
                                    listOf(7 to "↖ 7", 8 to "↑ 8", 9 to "↗ 9"),
                                    listOf(4 to "← 4", 5 to "• 5", 6 to "→ 6"),
                                    listOf(1 to "↙ 1", 2 to "↓ 2", 3 to "↘ 3")
                                )
                                rows.forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        rowItems.forEach { (num, glyph) ->
                                            val isSelected = activeAn == num
                                            Surface(
                                                onClick = { applyAnTag(num) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                                border = BorderStroke(
                                                    width = if (isSelected) 1.5.dp else 0.75.dp,
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                                    }
                                                )
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = glyph,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isSelected) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!settings.originalTextAbove) origRefBlock()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.cpsBadge(liveCps.formattedCps())} (${liveCps.charCount} ch)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cpsColor,
                        modifier = Modifier
                            .background(cpsColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    FilledTonalButton(
                        enabled = !aiLoading,
                        onClick = {
                            aiError = null
                            aiLoading = true
                            onAiTranslateSingle(
                                bodyText,
                                { translated ->
                                    aiLoading = false
                                    bodyText = translated
                                },
                                { err ->
                                    aiLoading = false
                                    aiError = err
                                }
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        if (aiLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(strings.aiTranslateLine, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (aiError != null) {
                    Text(
                        text = aiError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                if (unsupportedTags.isNotEmpty()) {
                    Text(
                        text = strings.approxPreviewNotice(unsupportedTags.joinToString(", ")),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFB300)
                    )
                }
                if (origTagCount > 0 && curTagCount != origTagCount) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFFB300),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.assTagsWarning,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFB300)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = moveTargetText,
                        onValueChange = { moveTargetText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(strings.moveToLineLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            val target = moveTargetText.toIntOrNull()
                            if (target != null && target >= 1) onMoveToLine(target)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(strings.moveButton, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onCopyLine) {
                        Icon(Icons.Default.ContentCopy, contentDescription = strings.copyLines, modifier = Modifier.size(18.dp))
                    }
                }
                if (timeError) {
                    Text(
                        text = strings.invalidTimeError,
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
                        onSave(s, e, fullTextToSave)
                    }
                }
            ) { Text(strings.save) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onDelete) { Text(strings.delete, color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = {
                    val s = SubtitleParser.parseFlexibleTime(startText) ?: cue.startMs
                    onJumpToVideo(s)
                    onDismiss()
                }) { Text(strings.videoButton) }
                TextButton(onClick = onDismiss) { Text(strings.close) }
            }
        }
    )
}
