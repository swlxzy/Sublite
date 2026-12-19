package com.sublite.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublite.app.model.AssScriptInfo
import com.sublite.app.model.AssStyle
import com.sublite.app.model.SubtitleCue
import com.sublite.app.parser.SubtitleParser
import java.util.Locale
import kotlin.math.roundToInt

data class AssVisualOverride(
    val cueId: Long,
    val posX: Float? = null,
    val posY: Float? = null,
    val fontSize: Float? = null,
    val rotZ: Float? = null,
    val rotX: Float? = null,
    val rotY: Float? = null
)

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
    val rotX: Float,
    val rotY: Float,
    val rawFontSize: Float,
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
private val frxRegex = Regex("\\\\frx(-?\\d+(?:\\.\\d+)?)")
private val fryRegex = Regex("\\\\fry(-?\\d+(?:\\.\\d+)?)")
private val bordRegex = Regex("\\\\bord(\\d+(?:\\.\\d+)?)")
private val shadRegex = Regex("\\\\shad(\\d+(?:\\.\\d+)?)")
private val blurRegex = Regex("\\\\(?:blur|be)(\\d+(?:\\.\\d+)?)")

/**
 * Updates or inserts \pos(x,y), \fs, \frz, \frx, \fry inside the first ASS override block
 * without stripping or altering any other tags or dialogue text.
 */
fun updateAssVisualTags(
    rawText: String,
    posX: Float?,
    posY: Float?,
    fontSize: Float?,
    rotZ: Float?,
    rotX: Float?,
    rotY: Float?
): String {
    val fmt = { v: Float -> String.format(Locale.US, "%.1f", v).removeSuffix(".0") }
    val firstMatch = tagBlockRegex.find(rawText)
    var block = firstMatch?.groupValues?.get(1).orEmpty()

    if (posX != null && posY != null) {
        val tag = "\\pos(${fmt(posX)},${fmt(posY)})"
        block = if (posRegex.containsMatchIn(block)) posRegex.replace(block, tag) else block + tag
    }
    if (fontSize != null) {
        val tag = "\\fs${fmt(fontSize.coerceAtLeast(1f))}"
        block = if (fsRegex.containsMatchIn(block)) fsRegex.replace(block, tag) else block + tag
    }
    if (rotZ != null) {
        val tag = "\\frz${fmt(rotZ)}"
        block = if (frzRegex.containsMatchIn(block)) frzRegex.replace(block, tag) else block + tag
    }
    if (rotX != null) {
        val tag = "\\frx${fmt(rotX)}"
        block = if (frxRegex.containsMatchIn(block)) frxRegex.replace(block, tag) else block + tag
    }
    if (rotY != null) {
        val tag = "\\fry${fmt(rotY)}"
        block = if (fryRegex.containsMatchIn(block)) fryRegex.replace(block, tag) else block + tag
    }

    return if (firstMatch != null) {
        rawText.replaceRange(firstMatch.range, "{$block}")
    } else if (block.isNotEmpty()) {
        "{$block}$rawText"
    } else {
        rawText
    }
}

fun parseAssCueForRender(
    rawText: String,
    baseStyle: AssStyle,
    scaleFactor: Float,
    pxToSpFactor: Float = 1f,
    visualOverride: AssVisualOverride? = null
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
    var rotX = 0f
    var rotY = 0f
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
    var rawFontSize = baseStyle.fontSize
    val calcSp = { assFs: Float ->
        (assFs * scaleFactor * pxToSpFactor).coerceIn(6f, 120f)
    }
    var curFontSizeSp = calcSp(rawFontSize)

    val builder = AnnotatedString.Builder()
    var lastIndex = 0
    val normalized = rawText
        .replace("\\N", "\n")
        .replace("\\n", "\n")
        .replace("\\h", "\u00A0")

    for (match in tagBlockRegex.findAll(normalized)) {
        if (match.range.first > lastIndex) {
            val chunk = normalized.substring(lastIndex, match.range.first)
            appendStyled(
                builder,
                chunk,
                curBold,
                curItalic,
                curUnderline,
                curStrike,
                curColor,
                visualOverride?.fontSize?.let { calcSp(it) } ?: curFontSizeSp
            )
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
            rawFontSize = baseStyle.fontSize
            curFontSizeSp = calcSp(rawFontSize)
        }

        colorRegex.find(tags)?.let { curColor = SubtitleParser.parseAssColor(it.groupValues[1], curColor) }
        alphaRegex.find(tags)?.let { m ->
            val hex = m.groupValues[1].removePrefix("&H").removePrefix("&h").removeSuffix("&")
            val aVal = hex.toIntOrNull(16)
            if (aVal != null) alphaMult = ((255 - aVal.coerceIn(0, 255)) / 255f)
        }
        fsRegex.find(tags)?.let { m ->
            m.groupValues[1].toFloatOrNull()?.let {
                rawFontSize = it
                curFontSizeSp = calcSp(it)
            }
        }
        fscxRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { scX = (it / 100f).coerceIn(0.2f, 3f) } }
        fscyRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { scY = (it / 100f).coerceIn(0.2f, 3f) } }
        frzRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { rotZ = -it } }
        frxRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { rotX = it } }
        fryRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { rotY = it } }
        bordRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { outlineSize = it } }
        shadRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { shadowSize = it } }
        blurRegex.find(tags)?.let { m -> m.groupValues[1].toFloatOrNull()?.let { blur = it } }

        lastIndex = match.range.last + 1
    }

    if (lastIndex < normalized.length) {
        appendStyled(
            builder,
            normalized.substring(lastIndex),
            curBold,
            curItalic,
            curUnderline,
            curStrike,
            curColor,
            visualOverride?.fontSize?.let { calcSp(it) } ?: curFontSizeSp
        )
    }

    val finalPosX = visualOverride?.posX ?: posX
    val finalPosY = visualOverride?.posY ?: posY
    val finalRotZ = visualOverride?.rotZ?.let { -it } ?: rotZ
    val finalRotX = visualOverride?.rotX ?: rotX
    val finalRotY = visualOverride?.rotY ?: rotY
    val finalRawFs = visualOverride?.fontSize ?: rawFontSize

    return ParsedAssLine(
        annotatedText = builder.toAnnotatedString(),
        alignment = alignment,
        posX = finalPosX,
        posY = finalPosY,
        moveStartX = if (visualOverride?.posX != null) null else mX1,
        moveStartY = if (visualOverride?.posY != null) null else mY1,
        moveEndX = if (visualOverride?.posX != null) null else mX2,
        moveEndY = if (visualOverride?.posY != null) null else mY2,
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
        rotZ = finalRotZ,
        rotX = finalRotX,
        rotY = finalRotY,
        rawFontSize = finalRawFs,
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
    visualEditEnabled: Boolean = false,
    visualOverride: AssVisualOverride? = null,
    onVisualDragPlayRes: ((dxPlayRes: Float, dyPlayRes: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (activeCues.isEmpty()) return

    val layeredCues = remember(activeCues) {
        activeCues.sortedBy { it.layer.toIntOrNull() ?: 0 }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }
        // Convert physical pixel font height accurately to Compose sp without double-scaling
        val pxToSpFactor = 1f / (density.density * density.fontScale).coerceAtLeast(0.5f)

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
        val playResX = scriptInfo.playResX.coerceAtLeast(1f)
        val playResY = scriptInfo.playResY.coerceAtLeast(360f)
        val scaleFactor = (vidH / playResY).coerceIn(0.10f, 3.0f)

        val dragMod = if (visualEditEnabled && onVisualDragPlayRes != null) {
            Modifier.pointerInput(vidW, vidH, playResX, playResY) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val dxRes = (dragAmount.x / vidW.coerceAtLeast(1f)) * playResX
                    val dyRes = (dragAmount.y / vidH.coerceAtLeast(1f)) * playResY
                    onVisualDragPlayRes(dxRes, dyRes)
                }
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .offset(x = offXDp, y = offYDp)
                .size(width = vidWDp, height = vidHDp)
                .then(dragMod)
        ) {
            for (cue in layeredCues) {
                if (!cue.isDialogue) continue
                val baseStyle = styles[cue.style] ?: styles["Default"] ?: AssStyle()
                val overrideForCue = if (visualOverride?.cueId == cue.id) visualOverride else null
                val parsed = remember(cue.id, cue.text, cue.style, scaleFactor, pxToSpFactor, overrideForCue) {
                    parseAssCueForRender(cue.text, baseStyle, scaleFactor, pxToSpFactor, overrideForCue)
                }
                if (parsed.annotatedText.isEmpty()) continue

                val fadAlpha = computeFadeAlpha(
                    posMs = currentPositionMs,
                    startMs = cue.startMs,
                    endMs = cue.endMs,
                    fadIn = parsed.fadInMs,
                    fadOut = parsed.fadOutMs
                )
                val finalAlpha = (parsed.alphaMultiplier * fadAlpha).coerceIn(0f, 1f)
                if (finalAlpha <= 0.01f && overrideForCue == null) continue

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
                    } else if (visualEditEnabled && overrideForCue != null) {
                        Modifier
                            .background(Color(0x336C9EFF), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    } else {
                        Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    }
                    Box(
                        modifier = bgMod.graphicsLayer {
                            alpha = if (overrideForCue != null) finalAlpha.coerceAtLeast(0.75f) else finalAlpha
                            rotationZ = parsed.rotZ
                            rotationX = parsed.rotX
                            rotationY = parsed.rotY
                            cameraDistance = 12f * density.density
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
                    val anchorPxX = (targetPos.first / playResX) * vidW
                    val anchorPxY = (targetPos.second / playResY) * vidH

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
