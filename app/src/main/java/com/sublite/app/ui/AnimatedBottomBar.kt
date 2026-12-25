package com.sublite.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.itshedimisawi.vitro.GlassBackdrop
import io.github.itshedimisawi.vitro.glassEffect
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.SubliteGlassConfig
import com.sublite.app.ui.theme.buildSubliteVitroGlass
import com.sublite.app.ui.theme.LocalReducedMotion
import com.sublite.app.ui.theme.LocalSubliteTheme
import com.sublite.app.ui.theme.LocalTabIndicatorAlpha
import com.sublite.app.ui.theme.LocalTabIndicatorColor
import com.sublite.app.ui.theme.LocalWavyAmplitude
import com.sublite.app.ui.theme.LocalWavyFrequency
import com.sublite.app.ui.theme.shapeForCardStyle
import kotlin.math.roundToInt

data class BottomTabItem(
    val id: Int,
    val label: String,
    val icon: ImageVector
)

/**
 * Custom animated bottom navigation bar for SubLite v5.0.0 ("Redesign").
 * Features:
 * - Sliding indicator pill rendered in a contrasting accent color distinct from the active theme.
 * - Subtle overshoot bounce ("slide & settle") as the pill travels between tabs.
 * - Previous tab icon shrinks slightly while the newly selected tab icon pops slightly larger.
 * - Adapts container and pill shape to the selected CardStyleTheme (Liquid Glass, Wavy, Square, Soft Rounded).
 * - Honors the Reduced Motion setting.
 */
@Composable
fun AnimatedSubLiteBottomBar(
    tabs: List<BottomTabItem>,
    selectedTabId: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    glassBackdrop: GlassBackdrop? = null,
    glassVariant: String = "regular",
    glassTintAlpha: Float = 0f,
    glassInteractive: Boolean = true,
    glassCustomParams: Boolean = false,
    glassBlurDp: Float = 2.5f,
    glassRefractionHeightDp: Float = 12.0f,
    glassRefractionAmountDp: Float = 26.0f,
    glassDispersion: Float = 0.0f,
    glassDimming: Float = 0.0f,
    glassMagnification: Float = 1.0f,
    glassSaturation: Float = 1.1f,
    glassBrightness: Float = 0.5f,
    glassLightAngle: Float = -45f,
    glassHighlightIntensity: Float = 1.0f,
    glassShadowRadiusDp: Float = 30f,
    glassShadowOffsetDp: Float = 8f,
    glassShadowOpacity: Float = 0.16f
) {
    if (tabs.isEmpty()) return

    val cardStyle = LocalCardStyle.current
    val reducedMotion = LocalReducedMotion.current
    val themeDef = LocalSubliteTheme.current
    val contrastColor = LocalTabIndicatorColor.current
    val indicatorAlpha = LocalTabIndicatorAlpha.current.coerceIn(0.05f, 0.75f)
    val wavyAmp = LocalWavyAmplitude.current
    val wavyFreq = LocalWavyFrequency.current
    val density = LocalDensity.current

    val selectedIndex = remember(tabs, selectedTabId) {
        tabs.indexOfFirst { it.id == selectedTabId }.coerceAtLeast(0)
    }

    // Animated fractional tab slot index with spring overshoot so it slightly slides past and settles
    val indicatorPos = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, reducedMotion) {
        if (reducedMotion) {
            indicatorPos.snapTo(selectedIndex.toFloat())
        } else {
            indicatorPos.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = 380f
                )
            )
        }
    }

    val barShape = when (cardStyle) {
        CardStyleTheme.SQUARE -> RoundedCornerShape(0.dp)
        CardStyleTheme.LIQUID_GLASS -> RoundedCornerShape(34.dp)
        CardStyleTheme.WAVY -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        CardStyleTheme.SOFT_ROUNDED -> RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    }

    val barBackgroundModifier = when (cardStyle) {
        CardStyleTheme.LIQUID_GLASS -> {
            val finalGlass = buildSubliteVitroGlass(
                config = SubliteGlassConfig(
                    variant = glassVariant,
                    tintAlpha = glassTintAlpha,
                    interactive = true,
                    customParams = glassCustomParams,
                    blurDp = glassBlurDp,
                    refractionHeightDp = glassRefractionHeightDp,
                    refractionAmountDp = glassRefractionAmountDp,
                    dispersion = glassDispersion,
                    dimming = glassDimming,
                    magnification = glassMagnification,
                    saturation = glassSaturation,
                    brightness = glassBrightness,
                    lightAngle = glassLightAngle,
                    highlightIntensity = glassHighlightIntensity,
                    shadowRadiusDp = glassShadowRadiusDp,
                    shadowOffsetDp = glassShadowOffsetDp,
                    shadowOpacity = glassShadowOpacity
                ),
                tintColor = contrastColor,
                interactive = true
            )
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .then(
                    if (glassBackdrop != null) {
                        Modifier.glassEffect(
                            backdrop = glassBackdrop,
                            glass = finalGlass,
                            shape = barShape
                        )
                    } else {
                        Modifier
                            .clip(barShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (themeDef.isDark) 0.24f else 0.62f),
                                        Color.White.copy(alpha = if (themeDef.isDark) 0.06f else 0.24f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = if (themeDef.isDark) 0.48f else 0.85f),
                                shape = barShape
                            )
                    }
                )
        }
        else -> Modifier
            .clip(barShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = barShape
            )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(barBackgroundModifier)
            .then(if (cardStyle == CardStyleTheme.LIQUID_GLASS) Modifier else Modifier.navigationBarsPadding())
            .height(56.dp)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val activeWeight = 1.65f
            val totalWeight = (tabs.size - 1) + activeWeight
            val unitWidthPx = totalWidthPx / totalWeight
            val pillWidthPx = unitWidthPx * activeWeight - with(density) { 4.dp.toPx() }
            val pillWidthDp = with(density) { pillWidthPx.toDp() }.coerceAtLeast(48.dp)
            val pillOffsetX = (indicatorPos.value * unitWidthPx) + with(density) { 2.dp.toPx() }
            val pillShape = if (cardStyle == CardStyleTheme.LIQUID_GLASS) {
                RoundedCornerShape(28.dp)
            } else {
                shapeForCardStyle(cardStyle, compact = true, wavyAmplitudeDp = wavyAmp, wavyFrequency = wavyFreq)
            }

            // Sliding harmonious indicator pill behind the selected tab icon/label
            Box(
                modifier = Modifier
                    .offset { IntOffset(pillOffsetX.roundToInt(), 0) }
                    .width(pillWidthDp)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                contrastColor.copy(alpha = (indicatorAlpha * 1.15f).coerceIn(0.05f, 0.85f)),
                                contrastColor.copy(alpha = (indicatorAlpha * 0.65f).coerceIn(0.03f, 0.65f))
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = contrastColor.copy(alpha = (indicatorAlpha * 1.75f).coerceIn(0.12f, 0.78f)),
                        shape = pillShape
                    )
            )

            // Tab items row
            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                tabs.forEachIndexed { idx, tab ->
                    val isSelected = idx == selectedIndex
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.12f else 0.92f,
                        animationSpec = if (reducedMotion) {
                            spring(stiffness = Spring.StiffnessHigh)
                        } else {
                            spring(
                                dampingRatio = 0.52f,
                                stiffness = 420f
                            )
                        },
                        label = "tabIconScale_${tab.id}"
                    )
                    val labelScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.03f else 0.96f,
                        animationSpec = if (reducedMotion) tween(0) else tween(180),
                        label = "tabLabelScale_${tab.id}"
                    )
                    val iconColor by animateColorAsState(
                        targetValue = if (isSelected) contrastColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = if (reducedMotion) tween(0) else tween(200),
                        label = "tabIconColor_${tab.id}"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = if (reducedMotion) tween(0) else tween(200),
                        label = "tabLabelColor_${tab.id}"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .weight(if (isSelected) 1.65f else 1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) { onSelectTab(tab.id) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = iconColor,
                            modifier = Modifier
                                .size(if (isSelected) 20.dp else 21.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        AnimatedVisibility(
                            visible = isSelected,
                            enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(150)) + expandHorizontally(tween(180)),
                            exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(100)) + shrinkHorizontally(tween(150))
                        ) {
                            Text(
                                text = tab.label,
                                color = labelColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(start = 5.dp)
                                    .graphicsLayer {
                                        scaleX = labelScale
                                        scaleY = labelScale
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}
