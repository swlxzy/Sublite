package com.sublite.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
import kotlin.math.pow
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

sealed class AssClipSpec {
    abstract val inverse: Boolean

    data class RectClip(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        override val inverse: Boolean
    ) : AssClipSpec()

    data class PathClip(
        val commands: String,
        val scale: Int,
        override val inverse: Boolean
    ) : AssClipSpec()
}

data class AssTransformClip(
    val t1Ms: Long?,
    val t2Ms: Long?,
    val accel: Float,
    val clip: AssClipSpec
)

data class AssTransformAlpha(
    val t1Ms: Long?,
    val t2Ms: Long?,
    val accel: Float,
    val targetAlpha: Float
)

data class AssDrawingSegment(
    val commands: String,
    val scale: Int,
    val pbo: Float,
    val fillColor: Color,
    val fillAlpha: Float,
    val outlineColor: Color,
    val outlineAlpha: Float,
    val outlineSize: Float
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
    val primaryAlpha: Float,
    val outlineColor: Color,
    val outlineAlpha: Float,
    val backColor: Color,
    val shadowAlpha: Float,
    val borderStyle: Int,
    val outlineSize: Float,
    val shadowSize: Float,
    val shadowX: Float?,
    val shadowY: Float?,
    val blurRadius: Float,
    val rotZ: Float,
    val rotX: Float,
    val rotY: Float,
    val rawFontSize: Float,
    val scaleX: Float,
    val scaleY: Float,
    val alphaMultiplier: Float,
    val clipSpec: AssClipSpec? = null,
    val clipTransforms: List<AssTransformClip> = emptyList(),
    val primaryAlphaTransforms: List<AssTransformAlpha> = emptyList(),
    val outlineAlphaTransforms: List<AssTransformAlpha> = emptyList(),
    val shadowAlphaTransforms: List<AssTransformAlpha> = emptyList(),
    val drawingSegments: List<AssDrawingSegment> = emptyList()
)

private val tagBlockRegex = Regex("\\{([^}]*)\\}")
private val posRegex = Regex("\\\\pos\\(\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*\\)")
private val moveRegex = Regex("\\\\move\\(\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)(?:\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+))?\\s*\\)")
private val fadRegex = Regex("\\\\fad\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\)")
private val anRegex = Regex("\\\\an([1-9])")
private val color1Regex = Regex("\\\\(?:1?c)(&H[0-9A-Fa-f]+&?)")
private val color3Regex = Regex("\\\\3c(&H[0-9A-Fa-f]+&?)")
private val color4Regex = Regex("\\\\4c(&H[0-9A-Fa-f]+&?)")
private val alphaAllRegex = Regex("\\\\alpha(&H[0-9A-Fa-f]+&?)")
private val alpha1Regex = Regex("\\\\1a(&H[0-9A-Fa-f]+&?)")
private val alpha3Regex = Regex("\\\\3a(&H[0-9A-Fa-f]+&?)")
private val alpha4Regex = Regex("\\\\4a(&H[0-9A-Fa-f]+&?)")
private val fsRegex = Regex("\\\\fs(\\d+(?:\\.\\d+)?)")
private val fscxRegex = Regex("\\\\fscx(\\d+(?:\\.\\d+)?)")
private val fscyRegex = Regex("\\\\fscy(\\d+(?:\\.\\d+)?)")
private val frzRegex = Regex("\\\\frz?(-?\\d+(?:\\.\\d+)?)")
private val frxRegex = Regex("\\\\frx(-?\\d+(?:\\.\\d+)?)")
private val fryRegex = Regex("\\\\fry(-?\\d+(?:\\.\\d+)?)")
private val bordRegex = Regex("\\\\bord(\\d+(?:\\.\\d+)?)")
private val shadRegex = Regex("\\\\shad(-?\\d+(?:\\.\\d+)?)")
private val xshadRegex = Regex("\\\\xshad(-?\\d+(?:\\.\\d+)?)")
private val yshadRegex = Regex("\\\\yshad(-?\\d+(?:\\.\\d+)?)")
private val blurRegex = Regex("\\\\(?:blur|be)(\\d+(?:\\.\\d+)?)")
private val pRegex = Regex("\\\\p(\\d+)")
private val pboRegex = Regex("\\\\pbo(-?\\d+(?:\\.\\d+)?)")
private val drawCommandTokenRegex = Regex("[mnlbc]|-?\\d+(?:\\.\\d+)?")

/**
 * Parses an ASS hex alpha token like `&HFD&` into opacity in [0f, 1f] (00 = opaque, FF = transparent).
 */
private fun parseAssAlphaOpacity(hexToken: String): Float? {
    val hex = hexToken.removePrefix("&H").removePrefix("&h").removeSuffix("&").trim()
    val aVal = hex.toIntOrNull(16) ?: return null
    return ((255 - aVal.coerceIn(0, 255)) / 255f)
}

/**
 * Extracts all balanced-parenthesis argument strings for a given ASS tag name (e.g. `\clip`, `\iclip`, `\t`).
 */
private fun extractAssTagCalls(input: String, tagName: String): List<String> {
    val results = ArrayList<String>()
    val needle = "\\$tagName("
    var searchFrom = 0
    while (searchFrom < input.length) {
        val idx = input.indexOf(needle, startIndex = searchFrom, ignoreCase = true)
        if (idx < 0) break
        val openIdx = idx + needle.length - 1
        var depth = 0
        var closeIdx = -1
        for (i in openIdx until input.length) {
            when (input[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) {
                        closeIdx = i
                        break
                    }
                }
            }
        }
        if (closeIdx > openIdx) {
            results.add(input.substring(openIdx + 1, closeIdx))
            searchFrom = closeIdx + 1
        } else {
            break
        }
    }
    return results
}

private fun parseClipArgs(rawArgs: String, inverse: Boolean): AssClipSpec? {
    val trimmed = rawArgs.trim()
    if (trimmed.isEmpty()) return null
    val parts = trimmed.split(",").map { it.trim() }
    if (parts.size == 4) {
        val x1 = parts[0].toFloatOrNull()
        val y1 = parts[1].toFloatOrNull()
        val x2 = parts[2].toFloatOrNull()
        val y2 = parts[3].toFloatOrNull()
        if (x1 != null && y1 != null && x2 != null && y2 != null) {
            return AssClipSpec.RectClip(x1, y1, x2, y2, inverse)
        }
    }
    if (parts.size == 2) {
        val scale = parts[0].toIntOrNull()?.coerceIn(1, 8)
        val cmd = parts[1]
        if (scale != null && cmd.isNotEmpty()) {
            return AssClipSpec.PathClip(cmd, scale, inverse)
        }
    }
    return AssClipSpec.PathClip(trimmed, 1, inverse)
}

/**
 * Splits a `\t([t1,t2,[accel,]]mods)` argument string into timing metadata and inner override tags.
 */
private fun parseTransformArgs(rawArgs: String): Triple<Pair<Long?, Long?>, Float, String> {
    val parts = ArrayList<String>()
    val cur = StringBuilder()
    var depth = 0
    for (ch in rawArgs) {
        when (ch) {
            '(' -> {
                depth++
                cur.append(ch)
            }
            ')' -> {
                depth = (depth - 1).coerceAtLeast(0)
                cur.append(ch)
            }
            ',' -> {
                if (depth == 0) {
                    parts.add(cur.toString().trim())
                    cur.clear()
                } else {
                    cur.append(ch)
                }
            }
            else -> cur.append(ch)
        }
    }
    if (cur.isNotEmpty()) parts.add(cur.toString().trim())

    return when {
        parts.size >= 4 -> {
            val t1 = parts[0].toLongOrNull()
            val t2 = parts[1].toLongOrNull()
            val accel = parts[2].toFloatOrNull()?.coerceAtLeast(0.05f) ?: 1f
            val mods = parts.subList(3, parts.size).joinToString(",")
            Triple(t1 to t2, accel, mods)
        }
        parts.size == 3 -> {
            val t1 = parts[0].toLongOrNull()
            val t2 = parts[1].toLongOrNull()
            Triple(t1 to t2, 1f, parts[2])
        }
        parts.size == 2 -> {
            val accel = parts[0].toFloatOrNull()?.coerceAtLeast(0.05f) ?: 1f
            Triple((null to null), accel, parts[1])
        }
        else -> Triple((null to null), 1f, rawArgs)
    }
}

/**
 * Parses ASS vector drawing commands (`m`, `n`, `l`, `b`, `c`) into a Compose [Path].
 */
fun parseAssDrawingPath(
    commands: String,
    scaleX: Float,
    scaleY: Float,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    drawScale: Int = 1,
    pbo: Float = 0f
): Pair<Path, Rect?> {
    val path = Path()
    val div = (1 shl (drawScale.coerceIn(1, 8) - 1)).toFloat()
    val mapX = { x: Float -> offsetX + (x / div) * scaleX }
    val mapY = { y: Float -> offsetY + (y / div + pbo) * scaleY }

    val tokens = drawCommandTokenRegex.findAll(commands.lowercase(Locale.US)).map { it.value }.toList()
    var i = 0
    var cmd = 'm'
    var hasSubpath = false
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY

    val track = { x: Float, y: Float ->
        if (x < minX) minX = x
        if (y < minY) minY = y
        if (x > maxX) maxX = x
        if (y > maxY) maxY = y
    }

    while (i < tokens.size) {
        val tok = tokens[i]
        if (tok.length == 1 && tok[0] in charArrayOf('m', 'n', 'l', 'b', 'c')) {
            cmd = tok[0]
            i++
            if (cmd == 'c' && hasSubpath) {
                path.close()
            }
            continue
        }

        when (cmd) {
            'm', 'n' -> {
                if (i + 1 < tokens.size) {
                    val x = tokens[i].toFloatOrNull()
                    val y = tokens[i + 1].toFloatOrNull()
                    if (x != null && y != null) {
                        val px = mapX(x)
                        val py = mapY(y)
                        path.moveTo(px, py)
                        track(px, py)
                        hasSubpath = true
                        cmd = 'l'
                    }
                }
                i += 2
            }
            'l' -> {
                if (i + 1 < tokens.size) {
                    val x = tokens[i].toFloatOrNull()
                    val y = tokens[i + 1].toFloatOrNull()
                    if (x != null && y != null) {
                        val px = mapX(x)
                        val py = mapY(y)
                        if (!hasSubpath) {
                            path.moveTo(px, py)
                            hasSubpath = true
                        } else {
                            path.lineTo(px, py)
                        }
                        track(px, py)
                    }
                }
                i += 2
            }
            'b' -> {
                if (i + 5 < tokens.size) {
                    val x1 = tokens[i].toFloatOrNull()
                    val y1 = tokens[i + 1].toFloatOrNull()
                    val x2 = tokens[i + 2].toFloatOrNull()
                    val y2 = tokens[i + 3].toFloatOrNull()
                    val x3 = tokens[i + 4].toFloatOrNull()
                    val y3 = tokens[i + 5].toFloatOrNull()
                    if (x1 != null && y1 != null && x2 != null && y2 != null && x3 != null && y3 != null) {
                        val px1 = mapX(x1)
                        val py1 = mapY(y1)
                        val px2 = mapX(x2)
                        val py2 = mapY(y2)
                        val px3 = mapX(x3)
                        val py3 = mapY(y3)
                        if (!hasSubpath) {
                            path.moveTo(px1, py1)
                            hasSubpath = true
                        }
                        path.cubicTo(px1, py1, px2, py2, px3, py3)
                        track(px1, py1)
                        track(px2, py2)
                        track(px3, py3)
                    }
                }
                i += 6
            }
            else -> i++
        }
    }

    val bounds = if (hasSubpath && minX.isFinite() && maxX.isFinite() && minY.isFinite() && maxY.isFinite()) {
        Rect(minX, minY, maxX, maxY)
    } else {
        null
    }
    return path to bounds
}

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

private fun stripTransformCalls(tags: String): String {
    var out = tags
    while (true) {
        val idx = out.indexOf("\\t(", ignoreCase = true)
        if (idx < 0) break
        val openIdx = idx + 2
        var depth = 0
        var closeIdx = -1
        for (i in openIdx until out.length) {
            when (out[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) {
                        closeIdx = i
                        break
                    }
                }
            }
        }
        if (closeIdx > openIdx) {
            out = out.removeRange(idx, closeIdx + 1)
        } else {
            break
        }
    }
    return out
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
    var shadowX: Float? = null
    var shadowY: Float? = null
    var blur = 0f
    var alphaMult = 1f
    var primaryAlpha = baseStyle.primaryColor.alpha
    var outlineColor = baseStyle.outlineColor
    var outlineAlpha = baseStyle.outlineColor.alpha
    var backColor = baseStyle.backColor
    var shadowAlpha = baseStyle.backColor.alpha
    var clipSpec: AssClipSpec? = null
    val clipTransforms = ArrayList<AssTransformClip>()
    val primaryAlphaTransforms = ArrayList<AssTransformAlpha>()
    val outlineAlphaTransforms = ArrayList<AssTransformAlpha>()
    val shadowAlphaTransforms = ArrayList<AssTransformAlpha>()
    val drawingSegments = ArrayList<AssDrawingSegment>()
    var drawScale = 0
    var pbo = 0f

    var curBold = baseStyle.bold
    var curItalic = baseStyle.italic
    var curUnderline = baseStyle.underline
    var curStrike = baseStyle.strikeOut
    var curColor = baseStyle.primaryColor
    var rawFontSize = baseStyle.fontSize
    // In libass/VSFilter, ASS Fontsize maps to winAscent+winDescent (cell height),
    // whereas Android/Compose Text fontSize sets the em square (~15-18% larger visually).
    val assFontSizeToEm = 0.85f
    val calcSp = { assFs: Float ->
        (assFs * assFontSizeToEm * scaleFactor * pxToSpFactor).coerceIn(6f, 120f)
    }
    var curFontSizeSp = calcSp(rawFontSize)

    val builder = AnnotatedString.Builder()
    var lastIndex = 0
    val normalized = rawText
        .replace("\\N", "\n")
        .replace("\\n", "\n")
        .replace("\\h", "\u00A0")

    val handleContentChunk = { chunk: String ->
        if (chunk.isNotEmpty()) {
            if (drawScale > 0) {
                drawingSegments.add(
                    AssDrawingSegment(
                        commands = chunk,
                        scale = drawScale,
                        pbo = pbo,
                        fillColor = curColor.copy(alpha = 1f),
                        fillAlpha = (primaryAlpha * alphaMult).coerceIn(0f, 1f),
                        outlineColor = outlineColor.copy(alpha = 1f),
                        outlineAlpha = (outlineAlpha * alphaMult).coerceIn(0f, 1f),
                        outlineSize = outlineSize
                    )
                )
            } else {
                appendStyled(
                    builder,
                    chunk,
                    curBold,
                    curItalic,
                    curUnderline,
                    curStrike,
                    curColor.copy(alpha = 1f),
                    visualOverride?.fontSize?.let { calcSp(it) } ?: curFontSizeSp
                )
            }
        }
    }

    for (match in tagBlockRegex.findAll(normalized)) {
        if (match.range.first > lastIndex) {
            handleContentChunk(normalized.substring(lastIndex, match.range.first))
        }
        val rawTags = match.groupValues[1]

        // Parse \t(...) transforms first so inner \clip/\iclip/\4a don't overwrite base values
        for (tArgs in extractAssTagCalls(rawTags, "t")) {
            val (times, accel, inner) = parseTransformArgs(tArgs)
            for (cArgs in extractAssTagCalls(inner, "iclip")) {
                parseClipArgs(cArgs, inverse = true)?.let {
                    clipTransforms.add(AssTransformClip(times.first, times.second, accel, it))
                }
            }
            for (cArgs in extractAssTagCalls(inner, "clip")) {
                parseClipArgs(cArgs, inverse = false)?.let {
                    clipTransforms.add(AssTransformClip(times.first, times.second, accel, it))
                }
            }
            alpha1Regex.findAll(inner).lastOrNull()?.let { m ->
                parseAssAlphaOpacity(m.groupValues[1])?.let {
                    primaryAlphaTransforms.add(AssTransformAlpha(times.first, times.second, accel, it))
                }
            }
            alpha3Regex.findAll(inner).lastOrNull()?.let { m ->
                parseAssAlphaOpacity(m.groupValues[1])?.let {
                    outlineAlphaTransforms.add(AssTransformAlpha(times.first, times.second, accel, it))
                }
            }
            alpha4Regex.findAll(inner).lastOrNull()?.let { m ->
                parseAssAlphaOpacity(m.groupValues[1])?.let {
                    shadowAlphaTransforms.add(AssTransformAlpha(times.first, times.second, accel, it))
                }
            }
            alphaAllRegex.findAll(inner).lastOrNull()?.let { m ->
                parseAssAlphaOpacity(m.groupValues[1])?.let {
                    primaryAlphaTransforms.add(AssTransformAlpha(times.first, times.second, accel, it))
                    outlineAlphaTransforms.add(AssTransformAlpha(times.first, times.second, accel, it))
                    shadowAlphaTransforms.add(AssTransformAlpha(times.first, times.second, accel, it))
                }
            }
        }

        val tags = stripTransformCalls(rawTags)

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

        for (cArgs in extractAssTagCalls(tags, "iclip")) {
            parseClipArgs(cArgs, inverse = true)?.let { clipSpec = it }
        }
        for (cArgs in extractAssTagCalls(tags, "clip")) {
            parseClipArgs(cArgs, inverse = false)?.let { clipSpec = it }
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
            primaryAlpha = baseStyle.primaryColor.alpha
            outlineColor = baseStyle.outlineColor
            outlineAlpha = baseStyle.outlineColor.alpha
            backColor = baseStyle.backColor
            shadowAlpha = baseStyle.backColor.alpha
            rawFontSize = baseStyle.fontSize
            curFontSizeSp = calcSp(rawFontSize)
            drawScale = 0
        }

        color1Regex.findAll(tags).lastOrNull()?.let { curColor = SubtitleParser.parseAssColor(it.groupValues[1], curColor) }
        color3Regex.findAll(tags).lastOrNull()?.let { outlineColor = SubtitleParser.parseAssColor(it.groupValues[1], outlineColor) }
        color4Regex.findAll(tags).lastOrNull()?.let { backColor = SubtitleParser.parseAssColor(it.groupValues[1], backColor) }
        alphaAllRegex.findAll(tags).lastOrNull()?.let { m ->
            parseAssAlphaOpacity(m.groupValues[1])?.let { alphaMult = it }
        }
        alpha1Regex.findAll(tags).lastOrNull()?.let { m ->
            parseAssAlphaOpacity(m.groupValues[1])?.let { primaryAlpha = it }
        }
        alpha3Regex.findAll(tags).lastOrNull()?.let { m ->
            parseAssAlphaOpacity(m.groupValues[1])?.let { outlineAlpha = it }
        }
        alpha4Regex.findAll(tags).lastOrNull()?.let { m ->
            parseAssAlphaOpacity(m.groupValues[1])?.let { shadowAlpha = it }
        }
        fsRegex.findAll(tags).lastOrNull()?.let { m ->
            m.groupValues[1].toFloatOrNull()?.let {
                rawFontSize = it
                curFontSizeSp = calcSp(it)
            }
        }
        fscxRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { scX = (it / 100f).coerceIn(0.1f, 4f) } }
        fscyRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { scY = (it / 100f).coerceIn(0.1f, 4f) } }
        frzRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { rotZ = -it } }
        frxRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { rotX = it } }
        fryRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { rotY = it } }
        bordRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { outlineSize = it } }
        shadRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { shadowSize = it } }
        xshadRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { shadowX = it } }
        yshadRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { shadowY = it } }
        blurRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { blur = it } }
        pboRegex.findAll(tags).lastOrNull()?.let { m -> m.groupValues[1].toFloatOrNull()?.let { pbo = it } }
        pRegex.findAll(tags).lastOrNull()?.let { m -> drawScale = m.groupValues[1].toIntOrNull()?.coerceIn(0, 8) ?: 0 }

        lastIndex = match.range.last + 1
    }

    if (lastIndex < normalized.length) {
        handleContentChunk(normalized.substring(lastIndex))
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
        primaryAlpha = primaryAlpha,
        outlineColor = outlineColor,
        outlineAlpha = outlineAlpha,
        backColor = backColor,
        shadowAlpha = shadowAlpha,
        borderStyle = baseStyle.borderStyle,
        outlineSize = outlineSize,
        shadowSize = shadowSize,
        shadowX = shadowX,
        shadowY = shadowY,
        blurRadius = blur,
        rotZ = finalRotZ,
        rotX = finalRotX,
        rotY = finalRotY,
        rawFontSize = finalRawFs,
        scaleX = scX,
        scaleY = scY,
        alphaMultiplier = alphaMult,
        clipSpec = clipSpec,
        clipTransforms = clipTransforms,
        primaryAlphaTransforms = primaryAlphaTransforms,
        outlineAlphaTransforms = outlineAlphaTransforms,
        shadowAlphaTransforms = shadowAlphaTransforms,
        drawingSegments = drawingSegments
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

private fun evalAnimatedAlpha(
    baseAlpha: Float,
    transforms: List<AssTransformAlpha>,
    relMs: Long,
    durationMs: Long
): Float {
    var current = baseAlpha
    for (tr in transforms) {
        val t1 = tr.t1Ms ?: 0L
        val t2 = tr.t2Ms ?: durationMs.coerceAtLeast(1L)
        val frac = if (t2 <= t1) {
            if (relMs >= t1) 1f else 0f
        } else {
            ((relMs - t1).toFloat() / (t2 - t1).toFloat()).coerceIn(0f, 1f).pow(tr.accel)
        }
        if (relMs >= t1) {
            current = current + (tr.targetAlpha - current) * frac
        }
    }
    return current.coerceIn(0f, 1f)
}

private fun evalAnimatedClip(
    baseClip: AssClipSpec?,
    transforms: List<AssTransformClip>,
    relMs: Long,
    durationMs: Long
): AssClipSpec? {
    var active = baseClip
    for (tr in transforms) {
        val t1 = tr.t1Ms ?: 0L
        val t2 = tr.t2Ms ?: durationMs.coerceAtLeast(1L)
        if (relMs < t1) continue
        val target = tr.clip
        if (active is AssClipSpec.RectClip && target is AssClipSpec.RectClip && active.inverse == target.inverse) {
            val frac = if (t2 <= t1) 1f else ((relMs - t1).toFloat() / (t2 - t1).toFloat()).coerceIn(0f, 1f).pow(tr.accel)
            active = AssClipSpec.RectClip(
                x1 = active.x1 + (target.x1 - active.x1) * frac,
                y1 = active.y1 + (target.y1 - active.y1) * frac,
                x2 = active.x2 + (target.x2 - active.x2) * frac,
                y2 = active.y2 + (target.y2 - active.y2) * frac,
                inverse = target.inverse
            )
        } else {
            active = target
        }
    }
    return active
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
        val playToPxX = vidW / playResX
        val playToPxY = vidH / playResY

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
                if (parsed.annotatedText.isEmpty() && parsed.drawingSegments.isEmpty()) continue

                val durationMs = (cue.endMs - cue.startMs).coerceAtLeast(1L)
                val relMs = currentPositionMs - cue.startMs
                val fadAlpha = computeFadeAlpha(
                    posMs = currentPositionMs,
                    startMs = cue.startMs,
                    endMs = cue.endMs,
                    fadIn = parsed.fadInMs,
                    fadOut = parsed.fadOutMs
                )
                val dynPrimaryAlpha = evalAnimatedAlpha(parsed.primaryAlpha, parsed.primaryAlphaTransforms, relMs, durationMs)
                val dynOutlineAlpha = evalAnimatedAlpha(parsed.outlineAlpha, parsed.outlineAlphaTransforms, relMs, durationMs)
                val dynShadowAlpha = evalAnimatedAlpha(parsed.shadowAlpha, parsed.shadowAlphaTransforms, relMs, durationMs)
                val maxVisibleAlpha = maxOf(dynPrimaryAlpha, dynOutlineAlpha, dynShadowAlpha)
                val baseAlpha = (parsed.alphaMultiplier * fadAlpha).coerceIn(0f, 1f)
                val effectiveAlpha = (baseAlpha * maxVisibleAlpha).coerceIn(0f, 1f)
                if (effectiveAlpha <= 0.005f && overrideForCue == null) continue

                val targetPos: Pair<Float, Float>? = when {
                    parsed.moveStartX != null && parsed.moveStartY != null &&
                        parsed.moveEndX != null && parsed.moveEndY != null -> {
                        val t1 = parsed.moveT1 ?: 0L
                        val t2 = parsed.moveT2 ?: durationMs
                        val frac = if (t2 <= t1) 1f else ((relMs - t1).toFloat() / (t2 - t1).toFloat()).coerceIn(0f, 1f)
                        val curX = parsed.moveStartX + (parsed.moveEndX - parsed.moveStartX) * frac
                        val curY = parsed.moveStartY + (parsed.moveEndY - parsed.moveStartY) * frac
                        curX to curY
                    }
                    parsed.posX != null && parsed.posY != null -> parsed.posX to parsed.posY
                    else -> null
                }

                // Active clip in video PlayRes coordinate space
                val activeClip = evalAnimatedClip(parsed.clipSpec, parsed.clipTransforms, relMs, durationMs)
                val clipMod = if (activeClip != null) {
                    val clipPathObj = remember(activeClip, playToPxX, playToPxY) {
                        when (activeClip) {
                            is AssClipSpec.RectClip -> {
                                Path().apply {
                                    addRect(
                                        Rect(
                                            left = activeClip.x1 * playToPxX,
                                            top = activeClip.y1 * playToPxY,
                                            right = activeClip.x2 * playToPxX,
                                            bottom = activeClip.y2 * playToPxY
                                        )
                                    )
                                }
                            }
                            is AssClipSpec.PathClip -> {
                                parseAssDrawingPath(
                                    commands = activeClip.commands,
                                    scaleX = playToPxX,
                                    scaleY = playToPxY,
                                    drawScale = activeClip.scale
                                ).first
                            }
                        }
                    }
                    val op = if (activeClip.inverse) ClipOp.Difference else ClipOp.Intersect
                    Modifier.drawWithContent {
                        clipPath(path = clipPathObj, clipOp = op) {
                            this@drawWithContent.drawContent()
                        }
                    }
                } else {
                    Modifier
                }

                Box(modifier = Modifier.fillMaxSize().then(clipMod)) {
                    // 1) Vector drawing (\p1+) rendering
                    if (parsed.drawingSegments.isNotEmpty()) {
                        for (seg in parsed.drawingSegments) {
                            val (rawPath, bounds) = remember(seg.commands, seg.scale, seg.pbo, playToPxX, playToPxY, parsed.scaleX, parsed.scaleY) {
                                parseAssDrawingPath(
                                    commands = seg.commands,
                                    scaleX = playToPxX * parsed.scaleX,
                                    scaleY = playToPxY * parsed.scaleY,
                                    drawScale = seg.scale,
                                    pbo = seg.pbo
                                )
                            }
                            val anchorPxX = ((targetPos?.first ?: (playResX / 2f)) / playResX) * vidW
                            val anchorPxY = ((targetPos?.second ?: (playResY / 2f)) / playResY) * vidH
                            val bw = bounds?.width ?: 0f
                            val bh = bounds?.height ?: 0f
                            val originX = bounds?.left ?: 0f
                            val originY = bounds?.top ?: 0f
                            val shiftX = when (parsed.alignment) {
                                1, 4, 7 -> anchorPxX - originX
                                2, 5, 8 -> anchorPxX - originX - bw / 2f
                                else -> anchorPxX - originX - bw
                            }
                            val shiftY = when (parsed.alignment) {
                                7, 8, 9 -> anchorPxY - originY
                                4, 5, 6 -> anchorPxY - originY - bh / 2f
                                else -> anchorPxY - originY - bh
                            }
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = if (overrideForCue != null) baseAlpha.coerceAtLeast(0.75f) else baseAlpha
                                        rotationZ = parsed.rotZ
                                        rotationX = parsed.rotX
                                        rotationY = parsed.rotY
                                        cameraDistance = 12f * density.density
                                        translationX = shiftX
                                        translationY = shiftY
                                        transformOrigin = TransformOrigin(
                                            (originX + bw / 2f) / vidW.coerceAtLeast(1f),
                                            (originY + bh / 2f) / vidH.coerceAtLeast(1f)
                                        )
                                    }
                            ) {
                                val fAlpha = (seg.fillAlpha * fadAlpha).coerceIn(0f, 1f)
                                if (fAlpha > 0.005f) {
                                    drawPath(
                                        path = rawPath,
                                        color = seg.fillColor.copy(alpha = fAlpha)
                                    )
                                }
                                val oAlpha = (seg.outlineAlpha * fadAlpha).coerceIn(0f, 1f)
                                if (seg.outlineSize > 0f && oAlpha > 0.005f) {
                                    drawPath(
                                        path = rawPath,
                                        color = seg.outlineColor.copy(alpha = oAlpha),
                                        style = Stroke(width = (seg.outlineSize * scaleFactor).coerceAtLeast(1f))
                                    )
                                }
                            }
                        }
                    }

                    // 2) Text dialogue rendering
                    if (parsed.annotatedText.isNotEmpty()) {
                        val textAlign = when (parsed.alignment) {
                            1, 4, 7 -> TextAlign.Start
                            3, 6, 9 -> TextAlign.End
                            else -> TextAlign.Center
                        }

                        val mL = ((cue.marginL.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginL) * scaleFactor).coerceAtLeast(4f)
                        val mR = ((cue.marginR.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginR) * scaleFactor).coerceAtLeast(4f)
                        val mV = ((cue.marginV.toIntOrNull()?.takeIf { it > 0 } ?: baseStyle.marginV) * scaleFactor).coerceAtLeast(4f)

                        val shadowOffX = ((parsed.shadowX ?: parsed.shadowSize) * scaleFactor + parsed.outlineSize * 0.25f).coerceIn(-16f, 16f)
                        val shadowOffY = ((parsed.shadowY ?: parsed.shadowSize) * scaleFactor + parsed.outlineSize * 0.25f).coerceIn(-16f, 16f)
                        val useShadowLayer = dynShadowAlpha >= dynOutlineAlpha && (parsed.shadowX != null || parsed.shadowY != null || parsed.shadowSize > 0f)
                        val resolvedShadowColor = if (useShadowLayer) {
                            parsed.backColor.copy(alpha = (dynShadowAlpha * baseAlpha).coerceIn(0f, 1f))
                        } else {
                            parsed.outlineColor.copy(alpha = (dynOutlineAlpha * baseAlpha).coerceIn(0f, 1f))
                        }
                        val layerAlpha = if (overrideForCue != null) baseAlpha.coerceAtLeast(0.75f) else baseAlpha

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
                                    alpha = layerAlpha
                                    rotationZ = parsed.rotZ
                                    rotationX = parsed.rotX
                                    rotationY = parsed.rotY
                                    cameraDistance = 12f * density.density
                                    scaleX = parsed.scaleX
                                    scaleY = parsed.scaleY
                                    transformOrigin = TransformOrigin.Center
                                }
                            ) {
                                val textWithDynAlpha = remember(parsed.annotatedText, dynPrimaryAlpha) {
                                    if (dynPrimaryAlpha >= 0.999f) {
                                        parsed.annotatedText
                                    } else {
                                        AnnotatedString.Builder(parsed.annotatedText.text).apply {
                                            for (span in parsed.annotatedText.spanStyles) {
                                                addStyle(
                                                    span.item.copy(
                                                        color = span.item.color.copy(
                                                            alpha = (span.item.color.alpha * dynPrimaryAlpha).coerceIn(0f, 1f)
                                                        )
                                                    ),
                                                    span.start,
                                                    span.end
                                                )
                                            }
                                        }.toAnnotatedString()
                                    }
                                }
                                Text(
                                    text = textWithDynAlpha,
                                    textAlign = textAlign,
                                    style = TextStyle(
                                        shadow = Shadow(
                                            color = resolvedShadowColor,
                                            offset = Offset(shadowOffX, shadowOffY),
                                            blurRadius = (parsed.outlineSize * 1.5f + parsed.blurRadius * scaleFactor).coerceIn(0.5f, 18f)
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
