package com.cleangoal.app.core.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleangoal.app.core.preferences.DockBackdropStyle
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.abs

/**
 * Recommended bottom contentPadding for top-level scrollable screens so content scrolls smoothly
 * underneath the frosted floating bottom bar while the final item stays reachable above the dock.
 */
val LocalFloatingNavBarBottomPadding = compositionLocalOf<Dp> { 96.dp }

/**
 * Shared [HazeState] anchored at the top-level shell so [FrostedFloatingNavBar] blurs live
 * scrolling content beneath it across all 5 root screens.
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

data class FloatingNavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeImageUrl: String? = null,
)

private val DockShape = RoundedCornerShape(28.dp)
private val ActivePillShape = RoundedCornerShape(22.dp)

@Composable
fun FrostedFloatingNavBar(
    tabs: List<FloatingNavTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalHazeState.current,
    dockBackdropStyle: DockBackdropStyle = DockBackdropStyle.FROSTED,
    showLabels: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f

    val borderBrush = remember(pureColors.glassBorderTop, pureColors.glassBorderBottom) {
        Brush.verticalGradient(
            colors = listOf(pureColors.glassBorderTop, pureColors.glassBorderBottom),
        )
    }

    val hazeStyle = remember(
        colorScheme.surface,
        colorScheme.surfaceContainerHigh,
        pureColors.glassSurface,
        pureColors.glassFallbackSurface,
        isDark,
    ) {
        HazeStyle(
            backgroundColor = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surface,
            tint = HazeTint(pureColors.glassSurface),
            blurRadius = 18.dp,
            noiseFactor = 0.02f,
            fallbackTint = HazeTint(pureColors.glassFallbackSurface),
        )
    }

    val useNativeBackdropBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        dockBackdropStyle == DockBackdropStyle.FROSTED &&
        hazeState != null
    val dockHeight = if (showLabels) 64.dp else 56.dp
    val tabCount = tabs.size.coerceAtLeast(1)
    val clampedSelected = selectedIndex.coerceIn(0, tabCount - 1)
    val indicatorPosition by animateFloatAsState(
        targetValue = clampedSelected.toFloat(),
        animationSpec = CleanGoalMotion.SpatialFastFloat,
        label = "dock_pill_pos",
    )
    val pillColor = colorScheme.primary.copy(alpha = if (isDark) 0.20f else 0.13f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = if (showLabels) 16.dp else 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val dockModifier = Modifier
            .fillMaxWidth()
            .height(dockHeight)
            .shadow(
                elevation = if (isDark) 10.dp else 8.dp,
                shape = DockShape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f),
                clip = false,
            )
            .clip(DockShape)
            .then(
                if (useNativeBackdropBlur) {
                    Modifier.hazeEffect(state = hazeState, style = hazeStyle)
                } else {
                    Modifier.background(pureColors.glassFallbackSurface)
                },
            )
            .border(width = 0.7.dp, brush = borderBrush, shape = DockShape)

        BoxWithConstraints(
            modifier = dockModifier.padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            val density = LocalDensity.current
            val slotWidthDp = maxWidth / tabCount
            val slotWidthPx = with(density) { slotWidthDp.toPx() }
            val stretchX = 1f + (abs(indicatorPosition - clampedSelected).coerceAtMost(1f) * 0.14f)

            // Continuous liquid sliding active pill driven purely on GPU via graphicsLayer.
            Box(
                modifier = Modifier
                    .width(slotWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = indicatorPosition * slotWidthPx
                        scaleX = stretchX
                    }
                    .padding(horizontal = 3.dp, vertical = 2.dp)
                    .clip(ActivePillShape)
                    .background(pillColor),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == selectedIndex
                    FrostedFloatingNavItem(
                        tab = tab,
                        selected = isSelected,
                        showLabel = showLabels,
                        onClick = { onTabSelected(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FrostedFloatingNavItem(
    tab: FloatingNavTab,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val contentColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180, easing = CleanGoalMotion.EmphasizedDecelerate),
        label = "nav_content_color",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1.0f,
        animationSpec = CleanGoalMotion.SpatialPressFloat,
        label = "nav_press_scale",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 1.0f,
        animationSpec = CleanGoalMotion.SpatialIconPopFloat,
        label = "nav_icon_pop_scale",
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(ActivePillShape)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
            contentAlignment = Alignment.Center,
        ) {
            if (!tab.badgeImageUrl.isNullOrBlank()) {
                SafeAsyncImage(
                    url = tab.badgeImageUrl,
                    contentDescription = tab.label,
                    contentScale = ContentScale.Fit,
                    bypassDataSaver = true,
                    placeholderColor = Color.Transparent,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .then(
                            if (selected) {
                                Modifier.border(1.2.dp, colorScheme.primary, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                )
            } else {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                    tint = contentColor,
                    modifier = Modifier.size(if (showLabel) 21.dp else 23.dp),
                )
            }
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tab.label,
                color = contentColor,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}
