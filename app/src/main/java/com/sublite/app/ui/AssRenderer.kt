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
    lightweightPreview: Boolean = true,
    maxAssPreviewLayers: Int = 24,
    modifier: Modifier = Modifier
) {
    if (activeCues.isEmpty()) return

    // Guard against 14,000-line anime typesetting episodes freezing the device during playback:
    // keep normal dialogue cues intact while capping simultaneous heavy vector/clip layers.
    val layeredCues = remember(activeCues, lightweightPreview, maxAssPreviewLayers, visualOverride?.cueId) {
        val sorted = activeCues.sortedBy { it.layer.toIntOrNull() ?: 0 }
        if (!lightweightPreview || sorted.size <= 16) {
            sorted
        } else {
            val maxLayers = maxAssPreviewLayers.coerceIn(8, 120)
            val overrideId = visualOverride?.cueId
            val dialoguePriority = ArrayList<SubtitleCue>()
            val heavyEffects = ArrayList<SubtitleCue>()
            for (cue in sorted) {
                val isOverride = overrideId != null && cue.id == overrideId
                val isHeavy = cue.text.length > 140 ||
                    cue.text.contains("\\iclip", ignoreCase = true) ||
                    cue.text.contains("\\p1")
                if (isOverride || !isHeavy) {
                    dialoguePriority.add(cue)
                } else {
                    heavyEffects.add(cue)
                }
            }
            if (dialoguePriority.size >= maxLayers) {
                dialoguePriority.take(maxLayers)
            } else {
                dialoguePriority + heavyEffects.take(maxLayers - dialoguePriority.size)
            }
        }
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
