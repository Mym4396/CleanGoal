package com.cleangoal.app.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cleangoal.app.R
import com.cleangoal.app.core.preferences.AppIconStyle
import kotlin.math.abs

private val CapsuleShape = RoundedCornerShape(999.dp)
private val SegmentedTrackShape = RoundedCornerShape(20.dp)
private val SegmentedActiveShape = RoundedCornerShape(17.dp)

@Immutable
data class CapsuleTabItem(
    val id: String,
    val label: String,
    val logoUrl: String? = null,
)

val LocalAppIconStyle = staticCompositionLocalOf { AppIconStyle.SLATE }

fun AppIconStyle.previewDrawableRes(): Int = when (this) {
    AppIconStyle.SLATE -> R.drawable.ic_preview_goal
    AppIconStyle.GOAL_WARM_LIGHT -> R.drawable.ic_preview_goal_warm_light
    AppIconStyle.GOAL_WARM_DARK -> R.drawable.ic_preview_goal_warm_dark
    AppIconStyle.GOAL_MOSS -> R.drawable.ic_preview_goal_moss
    AppIconStyle.GOAL_CRIMSON -> R.drawable.ic_preview_goal_crimson
    AppIconStyle.GOAL_GOLD -> R.drawable.ic_preview_goal_gold
    AppIconStyle.OBSIDIAN -> R.drawable.ic_preview_bot
    AppIconStyle.MIST -> R.drawable.ic_preview_pitch
    AppIconStyle.MOSS -> R.drawable.ic_preview_ball
}

/**
 * Renders CleanGoal's brand emblem. When [adaptiveTint] is true and [iconStyle] belongs to the
 * Goal-Arc series, draws a crisp goal-corner + sweeping trajectory arc + football dynamically
 * tinted from the active Material 3 [MaterialTheme.colorScheme] (incl. Monet & Claude Warm!).
 * Set [adaptiveTint] = false for Settings picker preview cards to display exact launcher PNGs.
 */
@Composable
fun CleanGoalBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    iconStyle: AppIconStyle = LocalAppIconStyle.current,
    adaptiveTint: Boolean = true,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val shape = RoundedCornerShape(percent = 26)

    if (adaptiveTint && iconStyle.isGoalArcSeries) {
        PureGoalArcAdaptiveLogo(
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(width = 0.6.dp, color = borderColor, shape = shape),
        )
    } else {
        Image(
            painter = painterResource(id = iconStyle.previewDrawableRes()),
            contentDescription = iconStyle.displayName,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(width = 0.6.dp, color = borderColor, shape = shape),
        )
    }
}

@Composable
private fun PureGoalArcAdaptiveLogo(
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val bgColor = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainer
    val postColor = if (isDark) colorScheme.onSurfaceVariant else colorScheme.onSurface.copy(alpha = 0.72f)
    val accentColor = colorScheme.primary

    Canvas(modifier = modifier.background(bgColor)) {
        val w = size.width
        val h = size.height

        // Architectural goal crossbar & right post corner
        val framePath = Path().apply {
            moveTo(w * 0.24f, h * 0.29f)
            lineTo(w * 0.75f, h * 0.29f)
            lineTo(w * 0.75f, h * 0.77f)
        }
        drawPath(
            path = framePath,
            color = postColor,
            style = Stroke(
                width = w * 0.078f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Sweeping trajectory arc fading into top-right corner
        val arcPath = Path().apply {
            moveTo(w * 0.25f, h * 0.75f)
            quadraticTo(w * 0.34f, h * 0.51f, w * 0.53f, h * 0.45f)
        }
        drawPath(
            path = arcPath,
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, accentColor.copy(alpha = 0.85f)),
                start = Offset(w * 0.24f, h * 0.76f),
                end = Offset(w * 0.56f, h * 0.44f),
            ),
            style = Stroke(width = w * 0.048f, cap = StrokeCap.Round),
        )

        // Minimalist football curving inside the top corner
        drawCircle(
            color = accentColor,
            radius = w * 0.095f,
            center = Offset(w * 0.59f, h * 0.47f),
        )
    }
}

/**
 * Circular soft-tonal floating action button matching the frosted-capsule design language, with
 * spring press feedback.
 */
@Composable
fun PureFloatingIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.91f else 1f,
        animationSpec = CleanGoalMotion.SpatialPressFloat,
        label = "floating_icon_btn_scale",
    )

    Box(
        modifier = modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(CircleShape)
            .background(containerColor)
            .border(width = 0.6.dp, color = borderColor, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp),
        )
    }
}

/**
 * Horizontally scrollable capsule tab strip echoing [FrostedFloatingNavBar]. Automatically
 * scrolls the active pill into comfortable view whenever [selectedIndex] changes.
 */
@Composable
fun PureCapsuleTabStrip(
    items: List<CapsuleTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
) {
    if (items.isEmpty()) return

    val listState = rememberLazyListState()
    val safeSelected = selectedIndex.coerceIn(0, items.lastIndex)

    LaunchedEffect(safeSelected, items.size) {
        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val isComfortablyVisible = visibleItems.any { info ->
            info.index == safeSelected &&
                info.offset >= 0 &&
                (info.offset + info.size) <= listState.layoutInfo.viewportEndOffset
        }
        if (!isComfortablyVisible) {
            listState.animateScrollToItem(index = (safeSelected - 1).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(
            items = items,
            key = { index, item -> "${index}_${item.id}" },
        ) { index, item ->
            PureCapsuleTabPill(
                item = item,
                selected = index == safeSelected,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun PureCapsuleTabPill(
    item: CapsuleTabItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            colorScheme.primary
        } else {
            if (isDark) colorScheme.surfaceContainerLow else colorScheme.surfaceContainerLow
        },
        animationSpec = tween(durationMillis = 180, easing = CleanGoalMotion.EmphasizedDecelerate),
        label = "capsule_tab_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180, easing = CleanGoalMotion.EmphasizedDecelerate),
        label = "capsule_tab_fg",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = CleanGoalMotion.SpatialPressFloat,
        label = "capsule_tab_scale",
    )

    Row(
        modifier = Modifier
            .height(34.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CapsuleShape)
            .background(containerColor)
            .then(
                if (selected) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 0.6.dp,
                        color = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.65f else 0.75f),
                        shape = CapsuleShape,
                    )
                },
            )
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = if (item.logoUrl.isNullOrBlank()) 14.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (!item.logoUrl.isNullOrBlank()) {
            SafeAsyncImage(
                url = item.logoUrl,
                contentDescription = item.label,
                contentScale = ContentScale.Fit,
                bypassDataSaver = true,
                placeholderColor = Color.Transparent,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White.copy(alpha = 0.92f) else Color.Transparent)
                    .padding(if (selected) 1.dp else 0.dp),
            )
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Liquid sliding segmented pill bar sharing [FrostedFloatingNavBar]'s exact GPU-transformed capsule
 * physics. Pass continuous [pagePosition] (e.g. `pagerState.currentPage + currentPageOffsetFraction`)
 * when paired with a `HorizontalPager` so the active pill tracks finger drags 1:1 at 120Hz/165Hz.
 */
@Composable
fun PureSegmentedPillBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pagePosition: Float? = null,
) {
    if (labels.isEmpty()) return

    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val count = labels.size
    val clampedSelected = selectedIndex.coerceIn(0, count - 1)

    val animatedPosition by animateFloatAsState(
        targetValue = clampedSelected.toFloat(),
        animationSpec = CleanGoalMotion.SpatialFastFloat,
        label = "segmented_pill_pos",
    )
    val effectivePosition = (pagePosition ?: animatedPosition).coerceIn(0f, (count - 1).toFloat())
    val stretchX = if (pagePosition != null) {
        val frac = abs(effectivePosition - effectivePosition.toInt())
        1f + (if (frac <= 0.5f) frac else 1f - frac) * 0.14f
    } else {
        1f + (abs(animatedPosition - clampedSelected).coerceAtMost(1f) * 0.14f)
    }

    val activePillColor = if (isDark) {
        colorScheme.primary.copy(alpha = 0.22f)
    } else {
        colorScheme.primaryContainer.copy(alpha = 0.90f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(SegmentedTrackShape)
            .background(colorScheme.surfaceContainerLow)
            .border(
                width = 0.6.dp,
                color = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.6f else 0.7f),
                shape = SegmentedTrackShape,
            )
            .padding(3.dp),
    ) {
        val density = LocalDensity.current
        val slotWidthDp = maxWidth / count
        val slotWidthPx = with(density) { slotWidthDp.toPx() }

        // Continuous liquid sliding pill driven purely on GPU.
        Box(
            modifier = Modifier
                .width(slotWidthDp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = effectivePosition * slotWidthPx
                    scaleX = stretchX
                }
                .clip(SegmentedActiveShape)
                .background(activePillColor),
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labels.forEachIndexed { index, label ->
                val isSelected = index == clampedSelected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (isDark) colorScheme.primary else colorScheme.onPrimaryContainer
                    } else {
                        colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(durationMillis = 160, easing = CleanGoalMotion.EmphasizedDecelerate),
                    label = "segmented_label_color",
                )
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(SegmentedActiveShape)
                        .semantics { this.selected = isSelected }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
