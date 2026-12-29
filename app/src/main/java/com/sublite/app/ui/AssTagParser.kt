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

internal val tagBlockRegex = Regex("\\{([^}]*)\\}")
internal val posRegex = Regex("\\\\pos\\(\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*\\)")
internal val moveRegex = Regex("\\\\move\\(\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)\\s*,\\s*(-?[\\d.]+)(?:\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+))?\\s*\\)")
internal val fadRegex = Regex("\\\\fad\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*\\)")
internal val anRegex = Regex("\\\\an([1-9])")
internal val color1Regex = Regex("\\\\(?:1?c)(&H[0-9A-Fa-f]+&?)")
internal val color3Regex = Regex("\\\\3c(&H[0-9A-Fa-f]+&?)")
internal val color4Regex = Regex("\\\\4c(&H[0-9A-Fa-f]+&?)")
internal val alphaAllRegex = Regex("\\\\alpha(&H[0-9A-Fa-f]+&?)")
internal val alpha1Regex = Regex("\\\\1a(&H[0-9A-Fa-f]+&?)")
internal val alpha3Regex = Regex("\\\\3a(&H[0-9A-Fa-f]+&?)")
internal val alpha4Regex = Regex("\\\\4a(&H[0-9A-Fa-f]+&?)")
internal val fsRegex = Regex("\\\\fs(\\d+(?:\\.\\d+)?)")
internal val fscxRegex = Regex("\\\\fscx(\\d+(?:\\.\\d+)?)")
internal val fscyRegex = Regex("\\\\fscy(\\d+(?:\\.\\d+)?)")
internal val frzRegex = Regex("\\\\frz?(-?\\d+(?:\\.\\d+)?)")
internal val frxRegex = Regex("\\\\frx(-?\\d+(?:\\.\\d+)?)")
internal val fryRegex = Regex("\\\\fry(-?\\d+(?:\\.\\d+)?)")
internal val bordRegex = Regex("\\\\bord(\\d+(?:\\.\\d+)?)")
internal val shadRegex = Regex("\\\\shad(-?\\d+(?:\\.\\d+)?)")
internal val xshadRegex = Regex("\\\\xshad(-?\\d+(?:\\.\\d+)?)")
internal val yshadRegex = Regex("\\\\yshad(-?\\d+(?:\\.\\d+)?)")
internal val blurRegex = Regex("\\\\(?:blur|be)(\\d+(?:\\.\\d+)?)")
internal val pRegex = Regex("\\\\p(\\d+)")
internal val pboRegex = Regex("\\\\pbo(-?\\d+(?:\\.\\d+)?)")
internal val drawCommandTokenRegex = Regex("[mnlbc]|-?\\d+(?:\\.\\d+)?")

/**
 * Parses an ASS hex alpha token like `&HFD&` into opacity in [0f, 1f] (00 = opaque, FF = transparent).
 */
internal fun parseAssAlphaOpacity(hexToken: String): Float? {
    val hex = hexToken.removePrefix("&H").removePrefix("&h").removeSuffix("&").trim()
    val aVal = hex.toIntOrNull(16) ?: return null
    return ((255 - aVal.coerceIn(0, 255)) / 255f)
}

/**
 * Extracts all balanced-parenthesis argument strings for a given ASS tag name (e.g. `\clip`, `\iclip`, `\t`).
 */
internal fun extractAssTagCalls(input: String, tagName: String): List<String> {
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

internal fun parseClipArgs(rawArgs: String, inverse: Boolean): AssClipSpec? {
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
internal fun parseTransformArgs(rawArgs: String): Triple<Pair<Long?, Long?>, Float, String> {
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

internal fun stripTransformCalls(tags: String): String {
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
            parseAssAlphaOpacity(m.groupValues[1])?.let { op ->
                // Distribute \alpha across channels so subsequent \t(\1a/\3a/\4a) transforms work
                primaryAlpha = op
                outlineAlpha = op
                shadowAlpha = op
                alphaMult = 1f
            }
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

internal fun appendStyled(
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

internal fun evalAnimatedAlpha(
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

internal fun evalAnimatedClip(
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



/**
 * Result of stripping ASS override tags strictly for lightweight list/row preview.
 * The original cue text is never modified (100% lossless).
 */
data class AssPreviewTextResult(
    val cleanText: String,
    val hasAssTags: Boolean,
    val hasHeavyEffect: Boolean
)

/**
 * Single-pass O(n) ASS override tag stripper (no regex backtracking) designed to stay fast
 * even on 14,000-line anime typesetting files with huge \iclip(...) or vector drawing blocks.
 */
fun stripAssTagsForPreview(raw: String): AssPreviewTextResult {
    if (raw.isEmpty()) {
        return AssPreviewTextResult(cleanText = "", hasAssTags = false, hasHeavyEffect = false)
    }
    if (!raw.contains('{') && !raw.contains("\\N") && !raw.contains("\\n") && !raw.contains("\\h")) {
        return AssPreviewTextResult(cleanText = raw, hasAssTags = false, hasHeavyEffect = false)
    }

    val sb = StringBuilder(raw.length.coerceAtMost(512))
    var hasTags = false
    var hasHeavy = false
    var i = 0
    val n = raw.length
    var inDrawingMode = false

    while (i < n) {
        val ch = raw[i]
        if (ch == '{') {
            val close = raw.indexOf('}', i + 1)
            if (close > i) {
                hasTags = true
                val blockLen = close - i - 1
                if (blockLen > 80) hasHeavy = true
                val block = raw.substring(i + 1, close)
                if (!hasHeavy && (
                        block.contains("\\iclip", ignoreCase = true) ||
                            block.contains("\\clip", ignoreCase = true) ||
                            block.contains("\\t(", ignoreCase = true) ||
                            block.contains("\\blur", ignoreCase = true) ||
                            block.contains("\\p1") ||
                            block.contains("\\p2") ||
                            block.contains("\\p4")
                        )
                ) {
                    hasHeavy = true
                }
                if (block.contains("\\p0")) {
                    inDrawingMode = false
                } else if (block.contains("\\p1") || block.contains("\\p2") || block.contains("\\p3") || block.contains("\\p4")) {
                    inDrawingMode = true
                    hasHeavy = true
                }
                i = close + 1
                continue
            }
        }
        if (inDrawingMode) {
            i++
            continue
        }
        if (ch == '\\' && i + 1 < n) {
            val next = raw[i + 1]
            if (next == 'N' || next == 'n') {
                sb.append(' ')
                i += 2
                continue
            } else if (next == 'h') {
                sb.append(' ')
                i += 2
                continue
            }
        }
        sb.append(ch)
        i++
    }

    val cleaned = sb.toString().replace(Regex("\\s{2,}"), " ").trim()
    return AssPreviewTextResult(
        cleanText = if (cleaned.isEmpty() && hasTags) "[FX]" else cleaned,
        hasAssTags = hasTags,
        hasHeavyEffect = hasHeavy
    )
}

/**
 * Replaces visible text in an ASS/SRT line while preserving every {...} override tag block
 * losslessly. Treats \N, \n, \h and consecutive whitespace as a single space when matching
 * visible text (e.g. searching "Mikoto Elementary School" matches
 * "{\pos(...)}Mikoto Elementary \NSchool").
 *
 * If [find] contains '{', '}', or '\', falls back to raw literal regex replace so users can
 * still edit ASS tags directly when desired.
 *
 * Returns the updated raw text, or null if no match occurred.
 */
fun replaceVisibleAssText(
    raw: String,
    find: String,
    replace: String,
    caseSensitive: Boolean,
    wholeWord: Boolean
): String? {
    if (find.isEmpty() || raw.isEmpty()) return null
    val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)

    // Raw mode when user explicitly searches for ASS syntax
    if (find.contains('{') || find.contains('}') || find.contains('\\')) {
        val rawPattern = if (wholeWord) "\\b${Regex.escape(find)}\\b" else Regex.escape(find)
        val rawRegex = Regex(rawPattern, opts)
        return if (rawRegex.containsMatchIn(raw)) rawRegex.replace(raw, Regex.escapeReplacement(replace)) else null
    }

    // Fast path: plain line without ASS tags or line-break escapes
    if (!raw.contains('{') && !raw.contains("\\N") && !raw.contains("\\n") && !raw.contains("\\h")) {
        val pattern = if (wholeWord) "\\b${Regex.escape(find)}\\b" else Regex.escape(find)
        val regex = Regex(pattern, opts)
        return if (regex.containsMatchIn(raw)) regex.replace(raw, Regex.escapeReplacement(replace)) else null
    }

    // Build visible text string with parallel rawStart/rawEnd mapping per visible character.
    val visible = StringBuilder(raw.length.coerceAtMost(512))
    val visRawStart = IntArray(raw.length)
    val visRawEnd = IntArray(raw.length)
    var visLen = 0
    var inDrawingMode = false
    var i = 0
    val n = raw.length

    fun emitChar(ch: Char, rStart: Int, rEnd: Int) {
        if (ch == ' ' && visLen > 0 && visible[visLen - 1] == ' ') {
            // Collapse adjacent whitespace / \N into a single virtual space spanning raw range
            visRawEnd[visLen - 1] = rEnd
            return
        }
        visible.append(ch)
        visRawStart[visLen] = rStart
        visRawEnd[visLen] = rEnd
        visLen++
    }

    while (i < n) {
        val ch = raw[i]
        if (ch == '{') {
            val close = raw.indexOf('}', i + 1)
            if (close > i) {
                val block = raw.substring(i + 1, close)
                if (block.contains("\\p0")) {
                    inDrawingMode = false
                } else if (
                    block.contains("\\p1") || block.contains("\\p2") ||
                    block.contains("\\p3") || block.contains("\\p4")
                ) {
                    inDrawingMode = true
                }
                i = close + 1
                continue
            }
        }
        if (inDrawingMode) {
            i++
            continue
        }
        if (ch == '\\' && i + 1 < n) {
            val next = raw[i + 1]
            if (next == 'N' || next == 'n' || next == 'h') {
                emitChar(' ', i, i + 2)
                i += 2
                continue
            }
        }
        if (ch == ' ' || ch == '\t') {
            emitChar(' ', i, i + 1)
            i++
            continue
        }
        emitChar(ch, i, i + 1)
        i++
    }

    if (visLen == 0) return null

    val normalizedFind = find.trim().replace(Regex("\\s+"), " ")
    if (normalizedFind.isEmpty()) return null
    val pattern = if (wholeWord) "\\b${Regex.escape(normalizedFind)}\\b" else Regex.escape(normalizedFind)
    val regex = Regex(pattern, opts)
    val visibleStr = visible.toString()
    val matches = regex.findAll(visibleStr).toList()
    if (matches.isEmpty()) return null

    // Apply matches from right to left so raw indices remain valid
    val out = StringBuilder(raw)
    for (m in matches.asReversed()) {
        val rStart = visRawStart[m.range.first]
        val rEnd = visRawEnd[m.range.last]
        // Preserve any inline {...} override tag blocks that appeared inside the matched span
        val preservedTags = StringBuilder()
        var scan = rStart
        while (scan < rEnd) {
            if (raw[scan] == '{') {
                val close = raw.indexOf('}', scan + 1)
                if (close in (scan + 1) until rEnd) {
                    preservedTags.append(raw, scan, close + 1)
                    scan = close + 1
                    continue
                }
            }
            scan++
        }
        out.replace(rStart, rEnd, preservedTags.toString() + replace)
    }

    val updated = out.toString()
    return if (updated != raw) updated else null
}
