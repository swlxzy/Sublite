package com.sublite.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublite.app.model.AssScriptInfo
import com.sublite.app.model.AssStyle
import com.sublite.app.model.SubtitleCue
import com.sublite.app.parser.SubtitleParser
import kotlin.math.roundToInt

data class ParsedAssLine(
    val annotatedText: AnnotatedString,
    val alignment: Int,
    val posX: Float?,
    val posY: Float?,
    val moveStartX: Float?,
    val moveStartY: Float?,
    val moveEndX: Float?,
    val moveEndY: Float?,
    val moveT1: Long?,
    val moveT2: Long?,
    val fadInMs: Long,
    val fadOutMs: Long,
    val outlineColor: Color,
    val backColor: Color,
    val borderStyle: Int,
    val outlineSize: Float,
    val shadowSize: Float,
    val blurRadius: Float,
    val rotZ: Float,
    val scaleX: Float,
    val scaleY: Float,
    val alphaMultiplier: Float
)

private val tagBlockRegex = Regex("\\{([^}]*)\\}")
private val posRegex = Regex("\\\\pos\\(\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*\\)")
private val moveRegex = Regex("\\\\move\\(\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)(?:\\s*,\\s*(\\d+)\\s*,\\s*(\\d+))?\\s*\\)")
private val fadRegex = Regex("\\\\fad\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\)")
private val anRegex = Regex("\\\\an([1-9])")
private val colorRegex = Regex("\\\\(?:1?c)(&H[0-9A-Fa-f]+&?)")
private val alphaRegex = Regex("\\\\(?:alpha|1a)(&H[0-9A-Fa-f]+&?)")
private val fsRegex = Regex("\\\\fs(\\d+(?:\\.\\d+)?)")
private val fscxRegex = Regex("\\\\fscx(\\d+(?:\\.\\d+)?)")
private val fscyRegex = Regex("\\\\fscy(\\d+(?:\\.\\d+)?)")
private val frzRegex = Regex("\\\\frz?(-?\\d+(?:\\.\\d+)?)")
private val bordRegex = Regex("\\\\bord(\\d+(?:\\.\\d+)?)")
private val shadRegex = Regex("\\\\shad(\\d+(?:\\.\\d+)?)")
private val blurRegex = Regex("\\\\(?:blur|be)(\\d+(?:\\.\\d+)?)")

fun parseAssCueForRender(
    rawText: String,
    baseStyle: AssStyle,
    scaleFactor: Float
): ParsedAssLine {
    var alignment = baseStyle.alignment
    var posX: Float? = null
    var posY: Float? = null
    var mX1: Float? = null
    var mY1: Float? = null
    var mX2: Float? = null
    var mY2: Float? = null
    var mT1: Long? = null
    var mT2: Long? = null
    var fadIn = 0L
    var fadOut = 0L
    var rotZ = baseStyle.angle
    var scX = baseStyle.scaleX / 100f
    var scY = baseStyle.scaleY / 100f
    var outlineSize = baseStyle.outline
    var shadowSize = baseStyle.shadow
    var blur = 0f
    var alphaMult = 1f

    var curBold = baseStyle.bold
    var curItalic = baseStyle.italic
    var curUnderline = baseStyle.underline
    var curStrike = baseStyle.strikeOut
    var curColor = baseStyle.primaryColor
    var curFontSize = (baseStyle.fontSize * scaleFactor).coerceIn(10f, 38f)

    val builder = AnnotatedString.Builder()
    var lastIndex = 0
    val normalized = rawText
        .replace("\\N", "\n")
        .replace("\\n", "\n")
        .replace("\\h", "\u00A0")

    for (match in tagBlockRegex.findAll(normalized)) {
        if (match.range.first > lastIndex) {
            val chunk = normalized.substring(lastIndex, match.range.first)
            appendStyled(builder, chunk, curBold, curItalic, curUnderline, curStrike, curColor, curFontSize)
        }
        val tags = match.groupValues[1]

        anRegex.find(tags)?.let { alignment = it.groupValues[1].toIntOrNull() ?: alignment }
        posRegex.find(tags)?.let { m ->
            posX = m.groupValues[1].toFloatOrNull()
            posY = m.groupValues[2].toFloatOrNull()
        }
        moveRegex.find(tags)?.let { m ->
            mX1 = m.groupValues[1].toFloatOrNull()
            mY1 = m.groupValues[2].toFloatOrNull()
            mX2 = m.groupValues[3].toFloatOrNull()
            mY2 = m.groupValues[4].toFloatOrNull()
            mT1 = m.groupValues.getOrNull(5)?.toLongOrNull()
            mT2 = m.groupValues.getOrNull(6)?.toLongOrNull()
        }
        fadRegex.find(tags)?.let { m ->
            fadIn = m.groupValues[1].toLongOrNull() ?: 0L
            fadOut = m.groupValues[2].toLongOrNull() ?: 0L
        }
        if (tags.contains("\\b1")) curBold = true else if (tags.contains("\\b0")) curBold = false
        if (tags.contains("\\i1")) curItalic = true else if (tags.contains("\\i0")) curItalic = false
        if (tags.contains("\\u1")) curUnderline = true else if (tags.contains("\\u0")) curUnderline = false
        if (tags.contains("\\s1")) curStrike = true else if (tags.contains("\\s0")) curStrike = false

        if (tags.contains("\\r")) {
            curBold = baseStyle.bold
            curItalic = baseStyle.italic
            curUnderline = baseStyle.underline
            curStrike = baseStyle.strikeOut
            curColor = baseStyle.primaryColor
            curFontSize = (baseStyle.fontSize * scaleFactor).coerceIn(10f, 38f)
        }

        colorRegex.find(tags)?.let { curColor = SubtitleParser.parseAssColor(it.groupValues[1], curColor) }
        alphaRegex.find(tags)?.let { m ->
            val hex = m.groupValues[1].removePrefix("&H").removePrefix("&h").removeSuffix("&")
            val aVal = hex.toIntOrNull(16)
            if (aVal != null) alphaMult = ((255 - aVal.coerceIn(0, 255)) / 255f)
        }
        fsRegex.find(tags)?.let { m ->
            m.groupValues[1].toFloatOrNull()?.let { curFontSize = (it * scaleFactor).coerceIn(10f, 40f) }
        }
        fscxRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { scX = (it / 100f).coerceIn(0.2f, 3f) } }
        fscyRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { scY = (it / 100f).coerceIn(0.2f, 3f) } }
        frzRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { rotZ = -it } }
        bordRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { outlineSize = it } }
        shadRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { shadowSize = it } }
        blurRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { blur = it } }

        lastIndex = match.range.last + 1
    }

    if (lastIndex < normalized.length) {
        appendStyled(builder, normalized.substring(lastIndex), curBold, curItalic, curUnderline, curStrike, curColor, curFontSize)
    }

    return ParsedAssLine(
        annotatedText = builder.toAnnotatedString(),
        alignment = alignment,
        posX = posX,
        posY = posY,
        moveStartX = mX1,
        moveStartY = mY1,
        moveEndX = mX2,
        moveEndY = mY2,
        moveT1 = mT1,
        moveT2 = mT2,
        fadInMs = fadIn,
        fadOutMs = fadOut,
        outlineColor = baseStyle.outlineColor,
        backColor = baseStyle.backColor,
        borderStyle = baseStyle.borderStyle,
        outlineSize = outlineSize,
        shadowSize = shadowSize,
        blurRadius = blur,
        rotZ = rotZ,
        scaleX = scX,
        scaleY = scY,
        alphaMultiplier = alphaMult
    )
}

private fun appendStyled(
    builder: AnnotatedString.Builder,
    text: String,
    bold: Boolean,
    italic: Boolean,
    underline: Boolean,
    strike: Boolean,
    color: Color,
    fontSizeSp: Float
) {
    if (text.isEmpty()) return
    val deco = when {
        underline && strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
        underline -> TextDecoration.Underline
        strike -> TextDecoration.LineThrough
        else -> TextDecoration.None
    }
    builder.pushStyle(
        SpanStyle(
            color = color,
            fontSize = fontSizeSp.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = deco
        )
    )
    builder.append(text)
    builder.pop()
}

@Composable
fun AssOverlayLayer(
    activeCues: List<SubtitleCue>,
    styles: Map<String, AssStyle>,
    scriptInfo: AssScriptInfo,
    currentPositionMs: Long,
    videoWidth: Int,
    videoHeight: Int,
    modifier: Modifier = Modifier
) {
    if (activeCues.isEmpty()) return

    // Sort by ASS Layer so higher layers render on top
    val layeredCues = remember(activeCues) {
        activeCues.sortedBy { it.layer.toIntOrNull() ?: 0 }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }

        // Compute actual rendered video rectangle accounting for letterbox/pillarbox
        val vidAspect = if (videoWidth > 0 && videoHeight > 0) {
            videoWidth.toFloat() / videoHeight.toFloat()
        } else {
            scriptInfo.playResX / scriptInfo.playResY.coerceAtLeast(1f)
        }
        val containerAspect = containerW / containerH.coerceAtLeast(1f)
        val (vidW, vidH) = if (containerAspect > vidAspect) {
            (containerH * vidAspect) to containerH
        } else {
            containerW to (containerW / vidAspect)
        }
        val offsetX = (containerW - vidW) / 2f
        val offsetY = (containerH - vidH) / 2f

        val vidWDp = with(density) { vidW.toDp() }
        val vidHDp = with(density) { vidH.toDp() }
        val offXDp = with(density) { offsetX.toDp() }
        val offYDp = with(density) { offsetY.toDp() }
        val scaleFactor = (vidH / scriptInfo.playResY.coerceAtLeast(360f)).coerceIn(0.20f, 1.4f)

        Box(
            modifier = Modifier
                .offset(x = offXDp, y = offYDp)
                .size(width = vidWDp, height = vidHDp)
        ) {
            for (cue in layeredCues) {
                if (!cue.isDialogue) continue
                val baseStyle = styles[cue.style] ?: styles["Default"] ?: AssStyle()
                val parsed = remember(cue.id, cue.text, cue.style, scaleFactor) {
                    parseAssCueForRender(cue.text, baseStyle, scaleFactor)
                }
                if (parsed.annotatedText.isEmpty()) continue

                // Interpolate \fad(in, out)
                val fadAlpha = computeFadeAlpha(
                    posMs = currentPositionMs,
                    startMs = cue.startMs,
                    endMs = cue.endMs,
                    fadIn = parsed.fadInMs,
                    fadOut = parsed.fadOutMs
                )
                val finalAlpha = (parsed.alphaMultiplier * fadAlpha).coerceIn(0f, 1f)
                if (finalAlpha <= 0.01f) continue

                // Interpolate \move or use \pos
                val targetPos: Pair<Float, Float>? = when {
                    parsed.moveStartX != null && parsed.moveStartY != null &&
                        parsed.moveEndX != null && parsed.moveEndY != null -> {
                        val t1 = parsed.moveT1 ?: 0L
                        val t2 = parsed.moveT2 ?: (cue.endMs - cue.startMs).coerceAtLeast(1L)
                        val rel = currentPositionMs - cue.startMs
                        val frac = if (t2 <= t1) 1f else ((rel - t1).toFloat() / (t2 - t1).toFloat()).coerceIn(0f, 1f)
                        val curX = parsed.moveStartX + (parsed.moveEndX - parsed.moveStartX) * frac
                        val curY = parsed.moveStartY + (parsed.moveEndY - parsed.moveStartY) * frac
                        curX to curY
                    }
                    parsed.posX != null && parsed.posY != null -> parsed.posX to parsed.posY
                    else -> null
                }

                val textAlign = when (parsed.alignment) {
                    1, 4, 7 -> TextAlign.Start
                    3, 6, 9 -> TextAlign.End
                    else -> TextAlign.Center
                }

                val mL = ((cue.marginL.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginL) * scaleFactor).coerceAtLeast(4f)
                val mR = ((cue.marginR.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginR) * scaleFactor).coerceAtLeast(4f)
                val mV = ((cue.marginV.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginV) * scaleFactor).coerceAtLeast(4f)

                val contentBox: @Composable () -> Unit = {
                    val bgMod = if (parsed.borderStyle == 3) {
                        Modifier
                            .background(parsed.backColor, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    } else {
                        Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    }
                    Box(
                        modifier = bgMod.graphicsLayer {
                            alpha = finalAlpha
                            rotationZ = parsed.rotZ
                            scaleX = parsed.scaleX
                            scaleY = parsed.scaleY
                            transformOrigin = TransformOrigin.Center
                        }
                    ) {
                        Text(
                            text = parsed.annotatedText,
                            textAlign = textAlign,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = parsed.outlineColor,
                                    offset = Offset(
                                        (parsed.shadowSize + parsed.outlineSize * 0.4f).coerceIn(0.5f, 4f),
                                        (parsed.shadowSize + parsed.outlineSize * 0.4f).coerceIn(0.5f, 4f)
                                    ),
                                    blurRadius = (parsed.outlineSize * 1.5f + parsed.blurRadius).coerceIn(1f, 12f)
                                )
                            )
                        )
                    }
                }

                if (targetPos != null) {
                    val anchorPxX = (targetPos.first / scriptInfo.playResX.coerceAtLeast(1f)) * vidW
                    val anchorPxY = (targetPos.second / scriptInfo.playResY.coerceAtLeast(1f)) * vidH

                    // Anchor child according to ASS \an1..9!
                    Layout(content = contentBox) { measurables, constraints ->
                        val placeable = measurables.first().measure(constraints)
                        val w = placeable.width
                        val h = placeable.height
                        val xOff = when (parsed.alignment) {
                            1, 4, 7 -> anchorPxX
                            2, 5, 8 -> anchorPxX - w / 2f
                            else -> anchorPxX - w
                        }
                        val yOff = when (parsed.alignment) {
                            7, 8, 9 -> anchorPxY
                            4, 5, 6 -> anchorPxY - h / 2f
                            else -> anchorPxY - h
                        }
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.placeRelative(xOff.roundToInt(), yOff.roundToInt())
                        }
                    }
                } else {
                    val boxAlign = when (parsed.alignment) {
                        7 -> Alignment.TopStart
                        8 -> Alignment.TopCenter
                        9 -> Alignment.TopEnd
                        4 -> Alignment.CenterStart
                        5 -> Alignment.Center
                        6 -> Alignment.CenterEnd
                        1 -> Alignment.BottomStart
                        3 -> Alignment.BottomEnd
                        else -> Alignment.BottomCenter
                    }
                    Box(
                        modifier = Modifier
                            .align(boxAlign)
                            .padding(
                                start = with(density) { mL.toDp() },
                                end = with(density) { mR.toDp() },
                                top = with(density) { mV.toDp() },
                                bottom = with(density) { mV.toDp() }
                            )
                    ) {
                        contentBox()
                    }
                }
            }
        }
    }
}

private fun computeFadeAlpha(
    posMs: Long,
    startMs: Long,
    endMs: Long,
    fadIn: Long,
    fadOut: Long
): Float {
    var a = 1f
    if (fadIn > 0L) {
        val elapsed = (posMs - startMs).coerceAtLeast(0L)
        if (elapsed < fadIn) a = minOf(a, elapsed.toFloat() / fadIn.toFloat())
    }
    if (fadOut > 0L) {
        val rem = (endMs - posMs).coerceAtLeast(0L)
        if (rem < fadOut) a = minOf(a, rem.toFloat() / fadOut.toFloat())
    }
    return a.coerceIn(0f, 1f)
}
