package com.sublite.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.i18n.LocalizedStrings
import com.sublite.app.model.AppSettings
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import com.sublite.app.ui.theme.LocalCardShape
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.subliteCardBorder
import com.sublite.app.ui.theme.subliteCardContainerColor
import com.sublite.app.util.CpsCalculator
import com.sublite.app.util.CpsLevel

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
    val preview = remember(cue.text) { stripAssTagsForPreview(cue.text) }

    val cardStyle = LocalCardStyle.current
    val cardShape = LocalCardShape.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                isCpsProblem -> Color(0xFFEF5350).copy(alpha = 0.11f)
                isCpsWarning -> Color(0xFFFFB300).copy(alpha = 0.08f)
                cardStyle == CardStyleTheme.LIQUID_GLASS -> subliteCardContainerColor(forceFrostedFallback = true)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = when {
            isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
            isActive -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            isCpsProblem -> BorderStroke(1.dp, Color(0xFFEF5350).copy(alpha = 0.7f))
            isCpsWarning -> BorderStroke(1.dp, Color(0xFFFFB300).copy(alpha = 0.45f))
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
                    if (preview.hasAssTags) {
                        Text(
                            text = strings.assFxBadgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (preview.hasHeavyEffect) Color(0xFFFF7043) else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .background(
                                    (if (preview.hasHeavyEffect) Color(0xFFFF7043) else MaterialTheme.colorScheme.tertiary)
                                        .copy(alpha = 0.16f),
                                    RoundedCornerShape(4.dp)
                                )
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
                    text = preview.cleanText,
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

