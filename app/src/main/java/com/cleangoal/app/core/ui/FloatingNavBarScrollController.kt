package com.cleangoal.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Coordinates scroll-driven hide/reveal visibility for [FrostedFloatingNavBar] across all
 * top-level screens without triggering list relayouts or hiding on unscrollable/horizontal gestures.
 */
@Stable
class FloatingNavBarScrollController(
    private val hideThresholdPx: Float,
    private val showThresholdPx: Float,
) {
    private var accumulatedDy = 0f

    var autoHideEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                show()
            }
        }

    var isVisible by mutableStateOf(true)
        private set

    fun show() {
        accumulatedDy = 0f
        if (!isVisible) {
            isVisible = true
        }
    }

    fun hide() {
        accumulatedDy = 0f
        if (isVisible) {
            isVisible = false
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (!autoHideEnabled) return Offset.Zero

            if (consumed.y == 0f) {
                // Pulling down past the top edge restores a hidden dock immediately.
                if (available.y > 4f && !isVisible) {
                    show()
                }
                return Offset.Zero
            }

            // Reset accumulation immediately whenever scroll direction reverses.
            if ((consumed.y < 0f && accumulatedDy > 0f) || (consumed.y > 0f && accumulatedDy < 0f)) {
                accumulatedDy = 0f
            }
            accumulatedDy += consumed.y

            if (accumulatedDy <= -hideThresholdPx && isVisible) {
                isVisible = false
                accumulatedDy = 0f
            } else if (accumulatedDy >= showThresholdPx && !isVisible) {
                isVisible = true
                accumulatedDy = 0f
            }

            return Offset.Zero
        }
    }
}

@Composable
fun rememberFloatingNavBarScrollController(
    hideThreshold: Dp = 28.dp,
    showThreshold: Dp = 14.dp,
): FloatingNavBarScrollController {
    val density = LocalDensity.current
    val hideThresholdPx = with(density) { hideThreshold.toPx() }
    val showThresholdPx = with(density) { showThreshold.toPx() }
    return remember(hideThresholdPx, showThresholdPx) {
        FloatingNavBarScrollController(
            hideThresholdPx = hideThresholdPx,
            showThresholdPx = showThresholdPx,
        )
    }
}

val LocalFloatingNavBarScrollController = staticCompositionLocalOf<FloatingNavBarScrollController?> {
    null
}
