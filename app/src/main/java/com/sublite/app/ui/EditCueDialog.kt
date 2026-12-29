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
