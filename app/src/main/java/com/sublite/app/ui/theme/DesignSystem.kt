package com.sublite.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sublite.app.model.CardStyleTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

val LocalCardStyle = staticCompositionLocalOf { CardStyleTheme.SOFT_ROUNDED }
val LocalCardShape = staticCompositionLocalOf<Shape> { RoundedCornerShape(10.dp) }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalTabIndicatorColor = staticCompositionLocalOf { Color(0xFFFF8F5E) }

/**
 * Custom organic wavy rectangle shape for the "Wavy Box" (Dalgalı Kutu) theme style.
 * Top and bottom edges follow a smooth, subtle sinusoidal wave while keeping vertical
 * edges cleanly readable inside lists and cards.
 */
class WavyBoxShape(
    private val waveHeightDp: Float = 3.2f,
    private val wavesPerWidth: Float = 5.0f,
    private val cornerRadiusDp: Float = 10f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        }
        val amp = (waveHeightDp * density.density).coerceAtMost(h * 0.14f)
        val r = (cornerRadiusDp * density.density).coerceAtMost(minOf(w, h) * 0.25f)
        val steps = 36
        val path = Path()

        val usableW = (w - 2f * r).coerceAtLeast(1f)
        // Start after top-left rounded corner
        path.moveTo(r, amp)

        // Top wavy edge
        for (i in 1..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = r + usableW * t
            val wave = sin(t * wavesPerWidth * 2f * PI.toFloat()) * amp * 0.72f
            path.lineTo(x, amp + wave)
        }

        // Top-right corner
        path.quadraticTo(w, amp, w, r + amp)

        // Right edge
        path.lineTo(w, (h - r - amp).coerceAtLeast(r + amp))

        // Bottom-right corner
        path.quadraticTo(w, h - amp, w - r, h - amp)

        // Bottom wavy edge (mirrored phase for organic flow)
        for (i in 1..steps) {
            val t = i.toFloat() / steps.toFloat()
            val x = (w - r) - usableW * t
            val wave = sin((1f - t) * wavesPerWidth * 2f * PI.toFloat() + 1.1f) * amp * 0.72f
            path.lineTo(x, (h - amp) + wave)
        }

        // Bottom-left corner
        path.quadraticTo(0f, h - amp, 0f, (h - r - amp).coerceAtLeast(r + amp))

        // Left edge
        path.lineTo(0f, r + amp)

        // Top-left corner back to start
        path.quadraticTo(0f, amp, r, amp)
        path.close()
        return Outline.Generic(path)
    }
}

fun shapeForCardStyle(style: CardStyleTheme, compact: Boolean = false): Shape = when (style) {
    CardStyleTheme.SOFT_ROUNDED -> RoundedCornerShape(if (compact) 8.dp else 10.dp)
    CardStyleTheme.SQUARE -> RoundedCornerShape(0.dp)
    CardStyleTheme.WAVY -> WavyBoxShape(
        waveHeightDp = if (compact) 2.2f else 3.0f,
        wavesPerWidth = if (compact) 3.5f else 5.0f,
        cornerRadiusDp = if (compact) 6f else 10f
    )
    CardStyleTheme.LIQUID_GLASS -> RoundedCornerShape(if (compact) 14.dp else 20.dp)
}

fun shapesForCardStyle(style: CardStyleTheme): Shapes = when (style) {
    CardStyleTheme.SOFT_ROUNDED -> Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(16.dp)
    )
    CardStyleTheme.SQUARE -> Shapes(
        extraSmall = RoundedCornerShape(0.dp),
        small = RoundedCornerShape(0.dp),
        medium = RoundedCornerShape(0.dp),
        large = RoundedCornerShape(0.dp),
        extraLarge = RoundedCornerShape(0.dp)
    )
    CardStyleTheme.WAVY -> Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = WavyBoxShape(waveHeightDp = 2.0f, wavesPerWidth = 3.5f, cornerRadiusDp = 6f),
        medium = WavyBoxShape(waveHeightDp = 2.8f, wavesPerWidth = 4.5f, cornerRadiusDp = 10f),
        large = WavyBoxShape(waveHeightDp = 3.4f, wavesPerWidth = 5.0f, cornerRadiusDp = 12f),
        extraLarge = RoundedCornerShape(18.dp)
    )
    CardStyleTheme.LIQUID_GLASS -> Shapes(
        extraSmall = RoundedCornerShape(10.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp)
    )
}

/**
 * Generates a distinct, harmonious contrasting accent color for the active tab indicator
 * so it visibly stands out from the active theme's primary color.
 */
fun computeTabIndicatorColor(primary: Color, secondary: Color, isDark: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(
            255,
            (primary.red * 255).toInt().coerceIn(0, 255),
            (primary.green * 255).toInt().coerceIn(0, 255),
            (primary.blue * 255).toInt().coerceIn(0, 255)
        ),
        hsv
    )
    // Shift hue by ~140° (triadic/complementary pop) while keeping saturation crisp
    val shiftedHue = (hsv[0] + 142f) % 360f
    val sat = if (hsv[1] < 0.18f) 0.72f else hsv[1].coerceIn(0.48f, 0.85f)
    val value = if (isDark) 0.96f else 0.78f
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(shiftedHue, sat, value))
    return Color(argb)
}

/**
 * Visual surface modifier applying Liquid Glass frost + specular border, Wavy border,
 * Square sharp edge, or Soft Rounded styling.
 */
fun Modifier.themedCardChrome(
    cardStyle: CardStyleTheme,
    baseColor: Color,
    borderWidthDp: Dp = 1.dp,
    borderColor: Color = Color.White.copy(alpha = 0.22f),
    isDark: Boolean = true,
    compact: Boolean = false
): Modifier {
    val shape = shapeForCardStyle(cardStyle, compact)
    return when (cardStyle) {
        CardStyleTheme.LIQUID_GLASS -> {
            val topTint = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.72f)
            val bottomTint = if (isDark) baseColor.copy(alpha = 0.58f) else baseColor.copy(alpha = 0.62f)
            val glassBorderBrush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.48f else 0.85f),
                    borderColor.copy(alpha = if (isDark) 0.22f else 0.35f),
                    Color.White.copy(alpha = if (isDark) 0.14f else 0.45f)
                )
            )
            this
                .clip(shape)
                .background(Brush.verticalGradient(colors = listOf(topTint, bottomTint)))
                .border(
                    width = borderWidthDp.coerceAtLeast(1.dp),
                    brush = glassBorderBrush,
                    shape = shape
                )
        }
        CardStyleTheme.WAVY -> {
            this
                .clip(shape)
                .background(baseColor)
                .border(BorderStroke(borderWidthDp.coerceAtLeast(0.75.dp), borderColor), shape)
        }
        CardStyleTheme.SQUARE -> {
            this
                .clip(shape)
                .background(baseColor)
                .then(
                    if (borderWidthDp.value > 0.05f) {
                        Modifier.border(BorderStroke(borderWidthDp, borderColor), shape)
                    } else Modifier
                )
        }
        CardStyleTheme.SOFT_ROUNDED -> {
            this
                .clip(shape)
                .background(baseColor)
                .then(
                    if (borderWidthDp.value > 0.05f) {
                        Modifier.border(BorderStroke(borderWidthDp, borderColor), shape)
                    } else Modifier
                )
        }
    }
}

/**
 * Staggered "pyramid grow & settle" entrance animation for vertically stacked lists and cards.
 * Each item scales up from slightly smaller size and rises into place with a brief stagger delay
 * based on its index, creating a cascading pyramid reveal effect.
 * Respects [reducedMotion] by jumping immediately to its final settled state.
 */
fun Modifier.staggeredPyramidAppear(
    index: Int,
    reducedMotion: Boolean,
    stepDelayMs: Int = 38,
    maxStaggerItems: Int = 10,
    restartKey: Any? = Unit
): Modifier = composed {
    if (reducedMotion) {
        return@composed this
    }
    val clampedIdx = index.coerceIn(0, maxStaggerItems)
    val scale = remember(restartKey) { Animatable(0.86f) }
    val alpha = remember(restartKey) { Animatable(0f) }
    val offsetY = remember(restartKey) { Animatable(26f) }

    LaunchedEffect(restartKey) {
        if (clampedIdx > 0) {
            delay((clampedIdx * stepDelayMs).toLong())
        }
        alpha.animateTo(1f, animationSpec = tween(durationMillis = 220))
    }
    LaunchedEffect(restartKey) {
        if (clampedIdx > 0) {
            delay((clampedIdx * stepDelayMs).toLong())
        }
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(restartKey) {
        if (clampedIdx > 0) {
            delay((clampedIdx * stepDelayMs).toLong())
        }
        offsetY.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
        translationY = offsetY.value
    }
}
