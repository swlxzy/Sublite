package com.sublite.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.ui.theme.LocalCardBorder
import com.sublite.app.ui.theme.LocalCardShape
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.subliteCardBorder
import com.sublite.app.ui.theme.subliteCardContainerColor
import android.os.Build
import androidx.compose.ui.graphics.Color
import com.sublite.app.ui.theme.LocalGlassCardBackdrop
import com.sublite.app.ui.theme.LocalReducedMotion
import com.sublite.app.ui.theme.subliteGlassSurface

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsCategoryCard(
    title: String,
    subtitle: String = "",
    expanded: Boolean,
    pinned: Boolean,
    onToggleExpand: () -> Unit,
    onTogglePin: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = LocalCardShape.current
    val cardBorder = LocalCardBorder.current
    val cardStyle = LocalCardStyle.current
    val reducedMotion = LocalReducedMotion.current
    val useRealGlass = cardStyle == CardStyleTheme.LIQUID_GLASS &&
        LocalGlassCardBackdrop.current != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val containerColor = if (useRealGlass) {
        Color.Transparent
    } else {
        subliteCardContainerColor(forceFrostedFallback = true)
    }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 220),
        label = "settingsChevronRotation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (useRealGlass) Modifier.subliteGlassSurface(shape = cardShape) else Modifier),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (useRealGlass) null else subliteCardBorder()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = onToggleExpand,
                        onLongClick = onTogglePin
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .background(
                                color = if (expanded || pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(2.dp)
                            )
                    )
                    if (pinned) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.7.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        if (subtitle.isNotBlank() && !expanded) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(rotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(
                    animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f)
                ) + fadeIn(tween(180)),
                exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
                ) + fadeOut(tween(120))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = content
                    )
                }
            }
        }
    }
}
