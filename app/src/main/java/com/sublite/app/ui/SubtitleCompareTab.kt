package com.sublite.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.ui.theme.LocalCardBorder
import com.sublite.app.ui.theme.LocalCardShape
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.subliteCardBorder
import com.sublite.app.ui.theme.subliteCardContainerColor
import com.sublite.app.ui.theme.subliteGlassSurface
import com.sublite.app.ui.theme.subliteFilterChipBorder
import com.sublite.app.ui.theme.subliteFilterChipColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import com.sublite.app.util.CpsCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ComparePaneData(
    val title: String,
    val format: SubtitleFormat,
    val cues: List<SubtitleCue>
)

@Composable
fun SubtitleCompareTab(
    activeProjectName: String?,
    activeFormat: SubtitleFormat,
    activeCues: List<SubtitleCue>,
    listFontSizeSp: Float = 14f,
    subtitleTextColorHex: String = ""
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var paneA by remember { mutableStateOf<ComparePaneData?>(null) }
    var paneB by remember { mutableStateOf<ComparePaneData?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var syncEnabled by remember { mutableStateOf(true) }
    var selectedA by remember { mutableStateOf<Int?>(null) }
    var selectedB by remember { mutableStateOf<Int?>(null) }

    val listStateA = rememberLazyListState()
    val listStateB = rememberLazyListState()

    fun loadUriIntoPane(uri: Uri, targetIsA: Boolean) {
        scope.launch {
            loadError = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    } ?: "subtitle.ass"

                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("File could not be opened")
                    val (meta, cues) = stream.use { SubtitleParser.parse(it, fileName) }
                    ComparePaneData(title = fileName, format = meta.format, cues = cues)
                }
            }
            result.fold(
                onSuccess = { data ->
                    if (targetIsA) {
                        paneA = data
                        selectedA = null
                    } else {
                        paneB = data
                        selectedB = null
                    }
                },
                onFailure = { e ->
                    loadError = e.localizedMessage ?: "Failed to load subtitle"
                }
            )
        }
    }

    val pickerA = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) loadUriIntoPane(uri, targetIsA = true)
    }

    val pickerB = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) loadUriIntoPane(uri, targetIsA = false)
    }

    fun findClosestCueIndex(cues: List<SubtitleCue>, targetMs: Long): Int? {
        if (cues.isEmpty()) return null
        var bestIdx = 0
        var bestDist = kotlin.math.abs(cues[0].startMs - targetMs)
        for (i in 1 until cues.size) {
            val d = kotlin.math.abs(cues[i].startMs - targetMs)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Compact header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CompareArrows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.compareHeader,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            FilterChip(
                selected = syncEnabled,
                colors = subliteFilterChipColors(),
                border = subliteFilterChipBorder(syncEnabled),
                onClick = { syncEnabled = !syncEnabled },
                leadingIcon = {
                    Icon(
                        imageVector = if (syncEnabled) Icons.Default.Link else Icons.Default.LinkOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(strings.compareSyncLabel, style = MaterialTheme.typography.labelSmall) }
            )
        }

        if (loadError != null) {
            Text(
                text = loadError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        // Pure 50/50 responsive split:
        // Portrait (phone/tablet vertical) -> Top / Bottom
        // Landscape (phone/tablet horizontal) -> Left / Right
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isLandscape = maxWidth >= maxHeight
            if (isLandscape) {
                Row(modifier = Modifier.fillMaxSize()) {
                    ComparePane(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        label = "A",
                        data = paneA,
                        otherCues = paneB?.cues.orEmpty(),
                        selectedIndex = selectedA,
                        listState = listStateA,
                        listFontSizeSp = listFontSizeSp,
                        subtitleTextColorHex = subtitleTextColorHex,
                        hasActiveProject = activeCues.isNotEmpty(),
                        onPickFile = { pickerA.launch(arrayOf("*/*")) },
                        onUseActive = {
                            paneA = ComparePaneData(
                                title = activeProjectName ?: "Active",
                                format = activeFormat,
                                cues = activeCues
                            )
                            selectedA = null
                        },
                        onCueClick = { idx, cue ->
                            selectedA = idx
                            if (syncEnabled && paneB != null) {
                                val target = findClosestCueIndex(paneB!!.cues, cue.startMs)
                                selectedB = target
                                if (target != null) {
                                    scope.launch { listStateB.animateScrollToItem(target) }
                                }
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    ComparePane(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        label = "B",
                        data = paneB,
                        otherCues = paneA?.cues.orEmpty(),
                        selectedIndex = selectedB,
                        listState = listStateB,
                        listFontSizeSp = listFontSizeSp,
                        subtitleTextColorHex = subtitleTextColorHex,
                        hasActiveProject = activeCues.isNotEmpty(),
                        onPickFile = { pickerB.launch(arrayOf("*/*")) },
                        onUseActive = {
                            paneB = ComparePaneData(
                                title = activeProjectName ?: "Active",
                                format = activeFormat,
                                cues = activeCues
                            )
                            selectedB = null
                        },
                        onCueClick = { idx, cue ->
                            selectedB = idx
                            if (syncEnabled && paneA != null) {
                                val target = findClosestCueIndex(paneA!!.cues, cue.startMs)
                                selectedA = target
                                if (target != null) {
                                    scope.launch { listStateA.animateScrollToItem(target) }
                                }
                            }
                        }
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    ComparePane(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        label = "A",
                        data = paneA,
                        otherCues = paneB?.cues.orEmpty(),
                        selectedIndex = selectedA,
                        listState = listStateA,
                        listFontSizeSp = listFontSizeSp,
                        subtitleTextColorHex = subtitleTextColorHex,
                        hasActiveProject = activeCues.isNotEmpty(),
                        onPickFile = { pickerA.launch(arrayOf("*/*")) },
                        onUseActive = {
                            paneA = ComparePaneData(
                                title = activeProjectName ?: "Active",
                                format = activeFormat,
                                cues = activeCues
                            )
                            selectedA = null
                        },
                        onCueClick = { idx, cue ->
                            selectedA = idx
                            if (syncEnabled && paneB != null) {
                                val target = findClosestCueIndex(paneB!!.cues, cue.startMs)
                                selectedB = target
                                if (target != null) {
                                    scope.launch { listStateB.animateScrollToItem(target) }
                                }
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    ComparePane(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        label = "B",
                        data = paneB,
                        otherCues = paneA?.cues.orEmpty(),
                        selectedIndex = selectedB,
                        listState = listStateB,
                        listFontSizeSp = listFontSizeSp,
                        subtitleTextColorHex = subtitleTextColorHex,
                        hasActiveProject = activeCues.isNotEmpty(),
                        onPickFile = { pickerB.launch(arrayOf("*/*")) },
                        onUseActive = {
                            paneB = ComparePaneData(
                                title = activeProjectName ?: "Active",
                                format = activeFormat,
                                cues = activeCues
                            )
                            selectedB = null
                        },
                        onCueClick = { idx, cue ->
                            selectedB = idx
                            if (syncEnabled && paneA != null) {
                                val target = findClosestCueIndex(paneA!!.cues, cue.startMs)
                                selectedA = target
                                if (target != null) {
                                    scope.launch { listStateA.animateScrollToItem(target) }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComparePane(
    modifier: Modifier,
    label: String,
    data: ComparePaneData?,
    otherCues: List<SubtitleCue>,
    selectedIndex: Int?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    listFontSizeSp: Float,
    subtitleTextColorHex: String = "",
    hasActiveProject: Boolean,
    onPickFile: () -> Unit,
    onUseActive: () -> Unit,
    onCueClick: (Int, SubtitleCue) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    var inspectingCue by remember { mutableStateOf<Pair<Int, SubtitleCue>?>(null) }

    Column(
        modifier = modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
    ) {
        // Pane toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                Text(
                    text = data?.let { "${it.title} (${it.cues.size})" } ?: strings.comparePickPrompt,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasActiveProject) {
                    TextButton(
                        onClick = onUseActive,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(strings.compareUseActive, style = MaterialTheme.typography.labelSmall)
                    }
                }
                FilledTonalButton(
                    onClick = onPickFile,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(strings.compareSelectFile, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (data == null || data.cues.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = strings.comparePickPrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onPickFile) {
                            Text(strings.compareSelectFile)
                        }
                        if (hasActiveProject) {
                            OutlinedButton(onClick = onUseActive) {
                                Text(strings.compareUseActive)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(data.cues, key = { idx, cue -> "${label}_${cue.id}_$idx" }) { idx, cue ->
                    val isSelected = selectedIndex == idx
                    val plainText = CpsCalculator.stripTagsForCounting(cue.text).ifBlank { cue.text }
                    val counterpart = otherCues.getOrNull(idx)
                    val timeDiff = counterpart != null && kotlin.math.abs(counterpart.startMs - cue.startMs) > 250L
                    val hasEffects = remember(cue.text) { cue.text.contains('{') && cue.text.contains('}') }
                    var showMenu by remember { mutableStateOf(false) }
                    val rowCardShape = LocalCardShape.current
                    val rowCardStyle = LocalCardStyle.current
                    val rowCardBorder = subliteCardBorder()
                    val bgColor = when {
                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        timeDiff -> Color(0xFFFFB300).copy(alpha = 0.12f)
                        rowCardStyle == CardStyleTheme.LIQUID_GLASS -> subliteCardContainerColor()
                        else -> MaterialTheme.colorScheme.surface
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .subliteGlassSurface(shape = rowCardShape)
                                .clip(rowCardShape)
                                .background(bgColor, rowCardShape)
                                .then(
                                    if (rowCardBorder != null) Modifier.border(rowCardBorder, rowCardShape)
                                    else Modifier
                                )
                                .combinedClickable(
                                    onClick = { onCueClick(idx, cue) },
                                    onLongClick = { showMenu = true }
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${SubtitleParser.formatAssTime(cue.startMs)} -> ${SubtitleParser.formatAssTime(cue.endMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (timeDiff) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasEffects) {
                                    Text(
                                        text = "FX",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            val customCompareColor = com.sublite.app.ui.theme.parseHexColorOrNull(subtitleTextColorHex)
                                ?: MaterialTheme.colorScheme.onSurface
                            Text(
                                text = plainText,
                                color = customCompareColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = listFontSizeSp.coerceIn(10f, 22f).sp,
                                    lineHeight = (listFontSizeSp.coerceIn(10f, 22f) + 4f).sp
                                ),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.compareCopyPlain) },
                                onClick = {
                                    showMenu = false
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("SubLite", plainText))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.compareCopyRaw) },
                                onClick = {
                                    showMenu = false
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("SubLite Raw", cue.text))
                                }
                            )
                            if (hasEffects) {
                                DropdownMenuItem(
                                    text = { Text(strings.compareInspectTags) },
                                    onClick = {
                                        showMenu = false
                                        inspectingCue = (idx + 1) to cue
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val inspect = inspectingCue
    if (inspect != null) {
        AlertDialog(
            onDismissRequest = { inspectingCue = null },
            title = { Text("${strings.compareTagsTitle} (#${inspect.first})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.compareEffectsEnabled,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        SelectionContainer {
                            Text(
                                text = inspect.second.text,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingCue = null }) { Text(strings.close) }
            }
        )
    }
}
