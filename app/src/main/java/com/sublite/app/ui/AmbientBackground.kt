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
 * - "ambient": Apple Music-style 3-blob drifting radial mesh (zero video/GIF, speed tunable)
 * - "photo": User-selected gallery photo with safe downsampling and dimming overlay
 */
@Composable
fun SubLiteAmbientBackground(
    settings: AppSettings,
    modifier: Modifier = Modifier
) {
    val theme = LocalSubliteTheme.current
    val reducedMotion = LocalReducedMotion.current
    val baseBg = parseHexColorOrNull(settings.bgSolidColorHex) ?: theme.background
    val dimAlpha = settings.bgDimAlpha.coerceIn(0f, 0.85f)

    Box(modifier = modifier.fillMaxSize().background(baseBg)) {
        when (settings.bgMode) {
            "ambient" -> {
                val animate = settings.bgAmbientAnimated && !reducedMotion
                val durationMs = when (settings.bgAmbientSpeed) {
                    "slow" -> 26000
                    "fast" -> 7500
                    else -> 15000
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

                // Strictly 3 distinct, balanced Apple Music-style blobs
                val c1 = (parseHexColorOrNull(settings.accentColorHex) ?: theme.primary)
                    .copy(alpha = if (theme.isDark) 0.44f else 0.34f)
                val c2 = theme.secondary.copy(alpha = if (theme.isDark) 0.36f else 0.28f)
                val c3 = Color(0xFF9D4EDD).copy(alpha = if (theme.isDark) 0.30f else 0.22f)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Smaller, tighter radii so at most 3 distinct hues stay cleanly visible
                    val baseR = minOf(w, h) * 0.62f

                    val p1 = Offset(
                        x = w * (0.24f + 0.22f * cos(phase)),
                        y = h * (0.22f + 0.14f * sin(phase * 1.0f))
                    )
                    val p2 = Offset(
                        x = w * (0.76f + 0.18f * sin(phase + 2.1f)),
                        y = h * (0.48f + 0.18f * cos(phase + 1.4f))
                    )
                    val p3 = Offset(
                        x = w * (0.34f + 0.24f * cos(phase + 4.1f)),
                        y = h * (0.80f + 0.12f * sin(phase + 2.9f))
                    )

                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c1, Color.Transparent),
                            center = p1,
                            radius = baseR * 1.05f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c2, Color.Transparent),
                            center = p2,
                            radius = baseR * 0.94f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c3, Color.Transparent),
                            center = p3,
                            radius = baseR * 0.98f
                        )
                    )
                }

                if (dimAlpha > 0.01f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background((if (theme.isDark) Color.Black else Color.White).copy(alpha = dimAlpha * 0.65f))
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
