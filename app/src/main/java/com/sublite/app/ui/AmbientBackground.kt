package com.sublite.app.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.sublite.app.model.AppSettings
import com.sublite.app.ui.theme.LocalReducedMotion
import com.sublite.app.ui.theme.LocalSubliteTheme
import com.sublite.app.ui.theme.parseHexColorOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Compose background layer supporting:
 * - "solid": Flat theme background (or custom picked solid hex color)
 * - "ambient": Living fluid mesh with orbiting color blobs and subtle HSV hue drift
 *   derived from the active theme/accent palette (no static hardcoded purple wash).
 * - "photo": User-selected gallery photo with safe downsampling and dimming overlay
 */
@Composable
fun SubLiteAmbientBackground(
    settings: AppSettings,
    modifier: Modifier = Modifier
) {
    val theme = LocalSubliteTheme.current
    val reducedMotion = LocalReducedMotion.current
    val baseBg = when (settings.bgMode) {
        "solid" -> parseHexColorOrNull(settings.bgSolidColorHex) ?: theme.background
        "ambient" -> if (theme.isDark) Color.Black else Color(0xFFF4F6FA)
        else -> theme.background
    }
    val dimAlpha = settings.bgDimAlpha.coerceIn(0f, 0.85f)

    Box(modifier = modifier.fillMaxSize().background(baseBg)) {
        when (settings.bgMode) {
            "ambient" -> {
                val animate = settings.bgAmbientAnimated && !reducedMotion
                val durationMs = when (settings.bgAmbientSpeed) {
                    "slow" -> 16000
                    "fast" -> 4500
                    else -> 9000
                }
                val transition = rememberInfiniteTransition(label = "ambientMesh")
                val phase by if (animate) {
                    transition.animateFloat(
                        initialValue = 0f,
                        targetValue = (2f * PI).toFloat(),
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = durationMs, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "ambientPhase_$durationMs"
                    )
                } else {
                    remember { mutableStateOf(0.8f) }
                }

                // Derive base hues from the active theme/accent (never forcing hardcoded purple)
                val primaryBase = parseHexColorOrNull(settings.accentColorHex) ?: theme.primary
                val secondaryBase = theme.secondary

                val alpha1 = if (theme.isDark) 0.56f else 0.42f
                val alpha2 = if (theme.isDark) 0.46f else 0.34f
                val alpha3 = if (theme.isDark) 0.40f else 0.28f

                // Smoothly breathe/shift hues across the cycle so color changes remain subtly alive
                val c1 = shiftHue(primaryBase, degrees = 24f * sin(phase)).copy(alpha = alpha1)
                val c2 = shiftHue(secondaryBase, degrees = -32f * cos(phase + 0.8f)).copy(alpha = alpha2)
                val c3 = shiftHue(
                    primaryBase,
                    degrees = 125f + 35f * sin(phase * 1.0f + 1.9f),
                    satBoost = 0.08f
                ).copy(alpha = alpha3)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Tighter, distinct radii so the 3 colors glide cleanly instead of averaging flat
                    val baseR = minOf(w, h) * 0.56f

                    val p1 = Offset(
                        x = w * (0.28f + 0.30f * cos(phase)),
                        y = h * (0.26f + 0.20f * sin(phase))
                    )
                    val p2 = Offset(
                        x = w * (0.72f + 0.26f * sin(phase + 2.0f)),
                        y = h * (0.52f + 0.26f * cos(phase + 1.2f))
                    )
                    val p3 = Offset(
                        x = w * (0.38f + 0.32f * cos(phase + 4.0f)),
                        y = h * (0.76f + 0.18f * sin(phase + 2.6f))
                    )

                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c1, c1.copy(alpha = c1.alpha * 0.35f), Color.Transparent),
                            center = p1,
                            radius = baseR * 1.05f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c2, c2.copy(alpha = c2.alpha * 0.32f), Color.Transparent),
                            center = p2,
                            radius = baseR * 0.96f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c3, c3.copy(alpha = c3.alpha * 0.28f), Color.Transparent),
                            center = p3,
                            radius = baseR * 0.92f
                        )
                    )
                }

                if (dimAlpha > 0.01f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background((if (theme.isDark) Color.Black else Color.White).copy(alpha = dimAlpha * 0.45f))
                    )
                }
            }

            "photo" -> {
                val context = LocalContext.current
                var bitmap by remember(settings.bgPhotoUri) { mutableStateOf<ImageBitmap?>(null) }

                LaunchedEffect(settings.bgPhotoUri) {
                    if (settings.bgPhotoUri.isBlank()) {
                        bitmap = null
                        return@LaunchedEffect
                    }
                    bitmap = withContext(Dispatchers.IO) {
                        runCatching {
                            val uri = Uri.parse(settings.bgPhotoUri)
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            context.contentResolver.openInputStream(uri)?.use {
                                BitmapFactory.decodeStream(it, null, bounds)
                            }
                            var sample = 1
                            val targetMax = 1280
                            while (bounds.outWidth / sample > targetMax || bounds.outHeight / sample > targetMax) {
                                sample *= 2
                            }
                            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                            context.contentResolver.openInputStream(uri)?.use {
                                BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap()
                            }
                        }.getOrNull()
                    }
                }

                bitmap?.let { img ->
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            (if (theme.isDark) Color.Black else Color.White)
                                .copy(alpha = dimAlpha.coerceIn(0.10f, 0.85f))
                        )
                )
            }
        }
    }
}

private fun shiftHue(color: Color, degrees: Float, satBoost: Float = 0f): Color {
    val hsv = FloatArray(3)
    val argb = android.graphics.Color.argb(
        255,
        (color.red * 255f).toInt().coerceIn(0, 255),
        (color.green * 255f).toInt().coerceIn(0, 255),
        (color.blue * 255f).toInt().coerceIn(0, 255)
    )
    android.graphics.Color.colorToHSV(argb, hsv)
    hsv[0] = ((hsv[0] + degrees) % 360f + 360f) % 360f
    // Ensure even neutral/monochrome themes get a subtle living tint shift
    hsv[1] = if (hsv[1] < 0.08f) {
        (0.18f + satBoost).coerceIn(0f, 1f)
    } else {
        (hsv[1] + satBoost).coerceIn(0.28f, 0.92f)
    }
    hsv[2] = hsv[2].coerceIn(0.42f, 0.96f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}
