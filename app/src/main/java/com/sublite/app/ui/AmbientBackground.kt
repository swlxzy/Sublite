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
 * - "ambient": Soft 4-corner radial color blobs drifting slowly (no video/GIF needed)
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
                val transition = rememberInfiniteTransition(label = "ambientMesh")
                val phase by if (animate) {
                    transition.animateFloat(
                        initialValue = 0f,
                        targetValue = (2f * PI).toFloat(),
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 18000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "ambientPhase"
                    )
                } else {
                    remember { mutableStateOf(0.8f) }
                }

                val c1 = (parseHexColorOrNull(settings.accentColorHex) ?: theme.primary)
                    .copy(alpha = if (theme.isDark) 0.42f else 0.32f)
                val c2 = theme.secondary.copy(alpha = if (theme.isDark) 0.34f else 0.28f)
                val c3 = Color(0xFF9D4EDD).copy(alpha = if (theme.isDark) 0.28f else 0.20f)
                val c4 = Color(0xFF38BDF8).copy(alpha = if (theme.isDark) 0.24f else 0.18f)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val maxR = maxOf(w, h) * 0.72f

                    val p1 = Offset(
                        x = w * (0.20f + 0.16f * cos(phase)),
                        y = h * (0.18f + 0.10f * sin(phase))
                    )
                    val p2 = Offset(
                        x = w * (0.82f + 0.14f * sin(phase + 1.4f)),
                        y = h * (0.30f + 0.14f * cos(phase + 1.1f))
                    )
                    val p3 = Offset(
                        x = w * (0.24f + 0.18f * sin(phase + 2.8f)),
                        y = h * (0.78f + 0.12f * cos(phase + 2.1f))
                    )
                    val p4 = Offset(
                        x = w * (0.80f + 0.14f * cos(phase + 3.9f)),
                        y = h * (0.82f + 0.10f * sin(phase + 3.4f))
                    )

                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c1, Color.Transparent),
                            center = p1,
                            radius = maxR
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c2, Color.Transparent),
                            center = p2,
                            radius = maxR * 0.92f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c3, Color.Transparent),
                            center = p3,
                            radius = maxR * 0.95f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(c4, Color.Transparent),
                            center = p4,
                            radius = maxR * 0.85f
                        )
                    )
                }

                if (dimAlpha > 0.01f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background((if (theme.isDark) Color.Black else Color.White).copy(alpha = dimAlpha * 0.7f))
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
