package com.cleangoal.app.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.navigation.NavDestination

/**
 * Global switch controlling whether top bars auto-collapse while browsing lists.
 * Provided from `MainActivity` using `prefs.autoHideTopBarOnScroll` (default enabled).
 */
val LocalAutoHideTopBarOnScroll = staticCompositionLocalOf { true }

/**
 * Current navigation destination exposed by `MainActivity` so tab screens can reset their
 * top bar visibility when the user switches back to them without changing screen signatures.
 */
val LocalCurrentDestination = staticCompositionLocalOf<NavDestination?> { null }

/**
 * Reports a smoothly varying height to parent layout (`Scaffold` `topBar` slot or `Column`) while
 * clipping the full-height child below the top status-bar inset area.
 *
 * Because parent layout only sees this container's height changing, child lists below it simply
 * shift vertically 1:1 with the bar without any `LazyListState` index or scroll-offset mutation.
 */
fun Modifier.collapsibleTopBarContainerHeight(
    heightOffsetPx: Float,
    minVisibleHeightPx: Int,
): Modifier = this
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val visibleHeightPx = TopBarCollapseMath.visibleContainerHeightIntPx(
            expandedHeightPx = placeable.height,
            minVisibleHeightPx = minVisibleHeightPx,
            heightOffsetPx = heightOffsetPx,
        )
        layout(placeable.width, visibleHeightPx) {
            placeable.placeRelative(0, 0)
        }
    }
