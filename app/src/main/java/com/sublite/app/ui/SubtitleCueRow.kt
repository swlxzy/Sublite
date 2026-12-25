package com.sublite.app.ui

import android.os.Build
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
import com.sublite.app.ui.theme.subliteCardBorder
import com.sublite.app.ui.theme.subliteCardContainerColor
import com.sublite.app.ui.theme.LocalGlassCardBackdrop
import com.sublite.app.ui.theme.subliteGlassSurface
import com.sublite.app.ui.theme.subliteFilterChipBorder
import com.sublite.app.ui.theme.subliteFilterChipColors
import com.sublite.app.ui.theme.LocalReducedMotion
import com.sublite.app.ui.theme.staggeredPyramidAppear
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.util.TimingAnalysisReport
import kotlinx.coroutines.launch


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SubtitleCueRow(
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
    val useRealGlass = cardStyle == CardStyleTheme.LIQUID_GLASS &&
        LocalGlassCardBackdrop.current != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !isSelected && !isActive && !isCpsProblem && !isCpsWarning

    val hasAssTags = remember(cue.text) { cue.text.contains('{') && cue.text.contains('}') }
    val displayText = remember(cue.text, hasAssTags) {
        if (!hasAssTags) {
            cue.text
        } else {
            val cleaned = cue.text.replace(Regex("\\{[^}]*\\}"), "").replace("\\N", "\n").replace("\\n", "\n").trim()
            if (cleaned.isEmpty()) "(Efekt satırı)" else cleaned
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (useRealGlass) Modifier.subliteGlassSurface(shape = cardShape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                isCpsProblem -> Color(0xFFEF5350).copy(alpha = 0.14f)
                isCpsWarning -> Color(0xFFFFB300).copy(alpha = 0.10f)
                useRealGlass -> Color.Transparent
                cardStyle == CardStyleTheme.LIQUID_GLASS -> subliteCardContainerColor(forceFrostedFallback = true)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = when {
            isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
            isActive -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            isCpsProblem -> BorderStroke(1.dp, Color(0xFFEF5350).copy(alpha = 0.7f))
            isCpsWarning -> BorderStroke(1.dp, Color(0xFFFFB300).copy(alpha = 0.45f))
            useRealGlass -> null
            else -> subliteCardBorder()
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
                    if (hasAssTags) {
                        Text(
                            text = "FX",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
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
                    text = displayText,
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

