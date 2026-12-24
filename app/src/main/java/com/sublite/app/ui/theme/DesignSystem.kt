package com.sublite.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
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
import io.github.itshedimisawi.vitro.Glass
import io.github.itshedimisawi.vitro.GlassBackdrop
import io.github.itshedimisawi.vitro.glassEffect
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

val LocalCardStyle = staticCompositionLocalOf { CardStyleTheme.SOFT_ROUNDED }
val LocalCardShape = staticCompositionLocalOf<Shape> { RoundedCornerShape(10.dp) }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalTabIndicatorColor = staticCompositionLocalOf { Color(0xFF6C9EFF) }
val LocalTabIndicatorAlpha = staticCompositionLocalOf { 0.24f }
val LocalCardBorderAlpha = staticCompositionLocalOf { 1.0f }
val LocalWavyAmplitude = staticCompositionLocalOf { 3.0f }
val LocalWavyFrequency = staticCompositionLocalOf { 5.0f }
val LocalGlassTintAlpha = staticCompositionLocalOf { 0.0f }
val LocalGlassDimming = staticCompositionLocalOf { 0.0f }
val LocalGlassHighlight = staticCompositionLocalOf { 1.0f }
val LocalGlassBrightness = staticCompositionLocalOf { 0.5f }
val LocalGlassVariant = staticCompositionLocalOf { "regular" }

data class SubliteGlassConfig(
    val variant: String = "regular",
    val tintAlpha: Float = 0.0f,
    val interactive: Boolean = true,
    val customParams: Boolean = false,
    val blurDp: Float = 2.5f,
    val refractionHeightDp: Float = 12.0f,
    val refractionAmountDp: Float = 26.0f,
    val dispersion: Float = 0.0f,
    val dimming: Float = 0.0f,
    val magnification: Float = 1.0f,
    val saturation: Float = 1.1f,
    val brightness: Float = 0.5f,
    val lightAngle: Float = -45f,
    val highlightIntensity: Float = 1.0f,
    val shadowRadiusDp: Float = 30f,
    val shadowOffsetDp: Float = 8f,
    val shadowOpacity: Float = 0.16f
)

val LocalGlassConfig = staticCompositionLocalOf { SubliteGlassConfig() }
val LocalGlassCardBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

/**
 * Single source of truth for building the Vitro Liquid Glass shader/blur spec
 * shared by the floating bottom bar and all glass cards across tabs.
 */
fun buildSubliteVitroGlass(
    config: SubliteGlassConfig,
    tintColor: Color,
    interactive: Boolean = config.interactive
): Glass {
    val presetGlass = when (config.variant) {
        "clear" -> Glass.Clear
        "clear_dimmed" -> Glass.Clear.dimmed()
        else -> Glass.Regular
    }
    val baseGlass = if (config.customParams) {
        presetGlass.copy(
            blurRadius = config.blurDp.coerceIn(0f, 40f).dp,
            refractionHeight = config.refractionHeightDp.coerceIn(0f, 40f).dp,
            refractionAmount = config.refractionAmountDp.coerceIn(0f, 60f).dp,
            dispersion = config.dispersion.coerceIn(0f, 2.0f),
            magnification = config.magnification.coerceIn(0.8f, 1.5f),
            saturation = config.saturation.coerceIn(0.4f, 2.0f),
            brightness = config.brightness.coerceIn(0f, 1.0f),
            dimming = config.dimming.coerceIn(0f, 1.0f),
            lightAngle = config.lightAngle.coerceIn(-180f, 180f),
            highlightIntensity = config.highlightIntensity.coerceIn(0f, 2.0f),
            shadowRadius = config.shadowRadiusDp.coerceIn(0f, 60f).dp,
            shadowOffset = config.shadowOffsetDp.coerceIn(0f, 24f).dp,
            shadowOpacity = config.shadowOpacity.coerceIn(0f, 0.6f)
        )
    } else {
        presetGlass
    }
    val tintedGlass = if (config.tintAlpha > 0.01f) {
        baseGlass.tint(tintColor.copy(alpha = config.tintAlpha.coerceIn(0f, 0.65f)))
    } else {
        baseGlass
    }
    return if (interactive) tintedGlass.interactive() else tintedGlass
}

/**
 * Applies the real Vitro Liquid Glass effect behind a tab card when LIQUID_GLASS is active
 * and the tab is not excluded via `glassEnabledTabs`.
 */
@Composable
fun Modifier.subliteGlassSurface(
    shape: Shape = LocalCardShape.current,
    interactive: Boolean = false
): Modifier {
    val style = LocalCardStyle.current
    val backdrop = LocalGlassCardBackdrop.current
    if (style != CardStyleTheme.LIQUID_GLASS || backdrop == null) return this
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return this
    val config = LocalGlassConfig.current
    val tintColor = LocalTabIndicatorColor.current
    // Slightly cap dispersion/refraction on content cards to avoid HWUI texture bleed / RGB ghosting
    val safeConfig = config.copy(
        dispersion = config.dispersion.coerceIn(0f, 0.25f),
        refractionAmountDp = config.refractionAmountDp.coerceIn(0f, 18f)
    )
    val glass = buildSubliteVitroGlass(
        config = safeConfig,
        tintColor = tintColor,
        interactive = interactive && config.interactive
    )
    val glassShape = (shape as? androidx.compose.foundation.shape.CornerBasedShape) ?: RoundedCornerShape(20.dp)
    return this.glassEffect(
        backdrop = backdrop,
        glass = glass,
        shape = glassShape
    )
}

/**
 * Custom organic wavy rectangle shape for the "Wavy Box" (Dalgalı Kutu) theme style.
 * All four edges (top, right, bottom, left) follow a smooth sinusoidal wave scaled by
 * user-configurable amplitude and frequency.
 */
class WavyBoxShape(
    private val waveHeightDp: Float = 3.0f,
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
        if (w <= 6f || h <= 6f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        }
        val amp = (waveHeightDp * density.density).coerceAtMost(minOf(w, h) * 0.14f)
        val r = (cornerRadiusDp * density.density).coerceAtMost(minOf(w, h) * 0.22f)
        val edgeInset = amp * 0.85f
        val usableW = (w - 2f * (r + edgeInset)).coerceAtLeast(1f)
        val usableH = (h - 2f * (r + edgeInset)).coerceAtLeast(1f)
        // Use a consistent physical wavelength across all 4 edges so side waves stay equally crisp
        val wavelengthPx = (usableW / wavesPerWidth.coerceIn(1.5f, 10f)).coerceAtLeast(16f * density.density)
        val cyclesX = (usableW / wavelengthPx).coerceAtLeast(1.0f)
        val cyclesY = (usableH / wavelengthPx).coerceAtLeast(0.75f)
        val stepsX = (usableW / (5f * density.density)).toInt().coerceIn(24, 96)
        val stepsY = (usableH / (5f * density.density)).toInt().coerceIn(16, 96)
        val waveScale = amp * 0.78f
        val path = Path()

        val startX = r + edgeInset
        val startY = edgeInset
        path.moveTo(startX, startY)

        // Top wavy edge
        for (i in 1..stepsX) {
            val t = i.toFloat() / stepsX.toFloat()
            val x = startX + usableW * t
            val wave = sin(t * cyclesX * 2f * PI.toFloat()) * waveScale
            path.lineTo(x, edgeInset + wave)
        }

        // Top-right corner
        path.quadraticTo(w - edgeInset, edgeInset, w - edgeInset, r + edgeInset)

        // Right wavy edge
        for (i in 1..stepsY) {
            val t = i.toFloat() / stepsY.toFloat()
            val y = (r + edgeInset) + usableH * t
            val wave = sin(t * cyclesY * 2f * PI.toFloat() + 0.5f) * waveScale
            path.lineTo((w - edgeInset) + wave, y)
        }

        // Bottom-right corner
        path.quadraticTo(w - edgeInset, h - edgeInset, w - startX, h - edgeInset)

        // Bottom wavy edge
        for (i in 1..stepsX) {
            val t = i.toFloat() / stepsX.toFloat()
            val x = (w - startX) - usableW * t
            val wave = sin((1f - t) * cyclesX * 2f * PI.toFloat() + 1.0f) * waveScale
            path.lineTo(x, (h - edgeInset) + wave)
        }

        // Bottom-left corner
        path.quadraticTo(edgeInset, h - edgeInset, edgeInset, h - r - edgeInset)

        // Left wavy edge
        for (i in 1..stepsY) {
            val t = i.toFloat() / stepsY.toFloat()
            val y = (h - r - edgeInset) - usableH * t
            val wave = sin((1f - t) * cyclesY * 2f * PI.toFloat() + 1.5f) * waveScale
            path.lineTo(edgeInset + wave, y)
        }

        // Top-left corner back to start
        path.quadraticTo(edgeInset, edgeInset, startX, startY)
        path.close()
        return Outline.Generic(path)
    }
}

fun shapeForCardStyle(
    style: CardStyleTheme,
    compact: Boolean = false,
    wavyAmplitudeDp: Float = 3.0f,
    wavyFrequency: Float = 5.0f
): Shape = when (style) {
    CardStyleTheme.SOFT_ROUNDED -> RoundedCornerShape(if (compact) 8.dp else 10.dp)
    CardStyleTheme.SQUARE -> RoundedCornerShape(0.dp)
    CardStyleTheme.WAVY -> WavyBoxShape(
        waveHeightDp = if (compact) (wavyAmplitudeDp * 0.7f).coerceIn(0.8f, 4.0f) else wavyAmplitudeDp.coerceIn(1.0f, 6.0f),
        wavesPerWidth = if (compact) (wavyFrequency * 0.7f).coerceIn(1.5f, 6.0f) else wavyFrequency.coerceIn(2.0f, 8.0f),
        cornerRadiusDp = if (compact) 6f else 10f
    )
    CardStyleTheme.LIQUID_GLASS -> RoundedCornerShape(if (compact) 16.dp else 20.dp)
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
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(18.dp)
    )
    CardStyleTheme.LIQUID_GLASS -> Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp)
    )
}

/**
 * Generates a harmonious indicator accent derived directly from the active theme's primary
 * color (no arbitrary complementary hue jump).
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
    // Keep neutral/monochrome themes neutral instead of injecting random hue
    if (hsv[1] < 0.08f) {
        return if (isDark) Color(0xFFD4D8E0) else Color(0xFF334155)
    }
    val sat = hsv[1].coerceIn(0.30f, 0.82f)
    val value = if (isDark) 0.94f else 0.72f
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], sat, value))
    return Color(argb)
}

/**
 * Subtle, low-contrast FilterChip colors that avoid harsh white borders or inverted selection cues.
 */
@Composable
fun subliteFilterChipColors(): SelectableChipColors {
    val isDark = LocalSubliteTheme.current.isDark
    return FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.42f else 0.55f),
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.16f),
        selectedLabelColor = MaterialTheme.colorScheme.primary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
    )
}

@Composable
fun subliteFilterChipBorder(selected: Boolean): BorderStroke {
    val isDark = LocalSubliteTheme.current.isDark
    return BorderStroke(
        width = if (selected) 1.dp else 0.75.dp,
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.48f else 0.36f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.28f else 0.22f)
        }
    )
}

/**
 * Visual surface modifier applying Liquid Glass frost + specular border, Wavy 4-edge border,
 * Square sharp edge, or Soft Rounded styling consistently across all tabs.
 */
fun Modifier.themedCardChrome(
    cardStyle: CardStyleTheme,
    baseColor: Color,
    borderWidthDp: Dp = 1.dp,
    borderColor: Color = Color.White.copy(alpha = 0.22f),
    isDark: Boolean = true,
    compact: Boolean = false,
    wavyAmplitudeDp: Float = 3.0f,
    wavyFrequency: Float = 5.0f
): Modifier {
    val shape = shapeForCardStyle(cardStyle, compact, wavyAmplitudeDp, wavyFrequency)
    return when (cardStyle) {
        CardStyleTheme.LIQUID_GLASS -> {
            val topTint = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.70f)
            val bottomTint = if (isDark) baseColor.copy(alpha = 0.56f) else baseColor.copy(alpha = 0.64f)
            val glassBorderBrush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.34f else 0.72f),
                    borderColor.copy(alpha = if (isDark) 0.22f else 0.32f),
                    Color.White.copy(alpha = if (isDark) 0.10f else 0.38f)
                )
            )
            this
                .clip(shape)
                .background(Brush.verticalGradient(colors = listOf(topTint, bottomTint)))
                .border(
                    width = borderWidthDp.coerceAtLeast(0.75.dp),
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
 * Convenience Composable modifier that applies the active theme's CardStyleTheme
 * (Liquid Glass, Wavy, Square, Soft Rounded) with user border width/alpha/color and wave params.
 */
@Composable
fun Modifier.subliteCardSurface(
    baseColor: Color = MaterialTheme.colorScheme.surface,
    compact: Boolean = false
): Modifier {
    val style = LocalCardStyle.current
    val border = LocalCardBorder.current
    val themeDef = LocalSubliteTheme.current
    val borderAlpha = LocalCardBorderAlpha.current
    val waveAmp = LocalWavyAmplitude.current
    val waveFreq = LocalWavyFrequency.current
    val bw = border?.width ?: 0.dp
    val bc = MaterialTheme.colorScheme.outline.copy(alpha = borderAlpha.coerceIn(0.05f, 1.0f))
    return this.themedCardChrome(
        cardStyle = style,
        baseColor = baseColor,
        borderWidthDp = bw,
        borderColor = bc,
        isDark = themeDef.isDark,
        compact = compact,
        wavyAmplitudeDp = waveAmp,
        wavyFrequency = waveFreq
    )
}

/**
 * Staggered "pyramid grow & settle" entrance animation for vertically stacked lists and cards.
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


/**
 * Returns a crisp specular glass rim border when LIQUID_GLASS is active,
 * otherwise falls back to the user's configured card border.
 */
@Composable
fun subliteCardBorder(): BorderStroke? {
    val style = LocalCardStyle.current
    val base = LocalCardBorder.current
    val isDark = LocalSubliteTheme.current.isDark
    val alpha = LocalCardBorderAlpha.current.coerceIn(0.05f, 1.0f)
    val highlight = LocalGlassHighlight.current.coerceIn(0f, 2f)
    val tintAlpha = LocalGlassTintAlpha.current.coerceIn(0f, 0.65f)
    val indicatorColor = LocalTabIndicatorColor.current
    return if (style == CardStyleTheme.LIQUID_GLASS) {
        val topSpec = ((if (isDark) 0.42f else 0.82f) * alpha * highlight).coerceIn(0.08f, 0.92f)
        val midTint = (0.22f + tintAlpha * 0.55f) * alpha
        val botSpec = ((if (isDark) 0.14f else 0.40f) * alpha * highlight).coerceIn(0.04f, 0.65f)
        BorderStroke(
            width = (base?.width ?: 1.dp).coerceAtLeast(1.dp),
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = topSpec),
                    indicatorColor.copy(alpha = midTint.coerceIn(0.06f, 0.85f)),
                    Color.White.copy(alpha = botSpec)
                )
            )
        )
    } else {
        base
    }
}

@Composable
fun subliteCardContainerColor(
    defaultColor: Color = MaterialTheme.colorScheme.surface,
    forceFrostedFallback: Boolean = false
): Color {
    val style = LocalCardStyle.current
    val isDark = LocalSubliteTheme.current.isDark
    val variant = LocalGlassVariant.current
    val tintAlpha = LocalGlassTintAlpha.current.coerceIn(0f, 0.65f)
    val dimming = LocalGlassDimming.current.coerceIn(0f, 1f)
    val brightness = LocalGlassBrightness.current.coerceIn(0f, 1f)
    val indicatorColor = LocalTabIndicatorColor.current
    val hasLiveGlassBackdrop = LocalGlassCardBackdrop.current != null
    return if (style == CardStyleTheme.LIQUID_GLASS) {
        if (hasLiveGlassBackdrop && !forceFrostedFallback) {
            return Color.Transparent
        }
        val baseAlpha = when (variant) {
            "clear" -> if (isDark) 0.22f else 0.34f
            "clear_dimmed" -> if (isDark) 0.44f else 0.52f
            else -> if (isDark) 0.38f else 0.54f
        }
        val finalAlpha = (baseAlpha + dimming * 0.34f + (0.5f - brightness) * 0.12f).coerceIn(0.14f, 0.86f)
        val rawBase = if (isDark) Color(0xFF1A1E2A) else Color.White
        if (tintAlpha > 0.01f) {
            val mix = tintAlpha.coerceIn(0f, 0.55f)
            Color(
                red = rawBase.red * (1f - mix) + indicatorColor.red * mix,
                green = rawBase.green * (1f - mix) + indicatorColor.green * mix,
                blue = rawBase.blue * (1f - mix) + indicatorColor.blue * mix,
                alpha = finalAlpha
            )
        } else {
            rawBase.copy(alpha = finalAlpha)
        }
    } else {
        defaultColor
    }
}
