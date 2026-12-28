package com.cleangoal.app.core.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure follow-finger progress step: content scrolling up ([consumedDeltaYPx] negative) hides the
 * bar by increasing [current] toward 1f; content scrolling down reveals it toward 0f.
 */
internal fun nextFollowHideProgress(
    current: Float,
    consumedDeltaYPx: Float,
    rangePx: Float,
): Float {
    val safeRange = rangePx.coerceAtLeast(1f)
    return (current - consumedDeltaYPx / safeRange).coerceIn(0f, 1f)
}

/**
 * Coordinates scroll-driven visibility for bars across screens.
 *
 * In follow-finger mode ([followFinger] = true, used by the main bottom dock) [hideProgress] tracks
 * finger scroll 1:1 (matching the top bar's proportional nested-scroll feel) and springs to a
 * settled 0f or 1f on finger release / fling. In threshold mode ([followFinger] = false, used by
 * the article mini reading bar) the original accumulated-dy threshold flips [isVisible].
 */
@Stable
class FloatingNavBarScrollController(
    private val followFinger: Boolean,
    private val hideRangePx: Float,
    private val hideThresholdPx: Float,
    private val showThresholdPx: Float,
    private val scope: CoroutineScope,
) {
    private var accumulatedDy = 0f
    private var scrolledInCurrentGesture = false
    private var idleSettleJob: Job? = null
    private var settleJob: Job? = null

    var autoHideEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                show()
            }
        }

    var hideProgress by mutableStateOf(0f)
        private set

    var isVisible by mutableStateOf(true)
        private set

    private fun settleTo(target: Float, initialVelocity: Float = 0f) {
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(
                initialValue = hideProgress,
                targetValue = target,
                initialVelocity = initialVelocity,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
            ) { value, _ ->
                hideProgress = value.coerceIn(0f, 1f)
                isVisible = hideProgress < 0.5f
            }
        }
    }

    private fun scheduleIdleSettle() {
        idleSettleJob?.cancel()
        idleSettleJob = scope.launch {
            delay(120)
            settleTo(if (hideProgress >= 0.4f) 1f else 0f)
        }
    }

    fun show() {
        accumulatedDy = 0f
        scrolledInCurrentGesture = false
        idleSettleJob?.cancel()
        isVisible = true
        if (followFinger) {
            if (hideProgress > 0f) settleTo(0f) else {
                settleJob?.cancel()
                hideProgress = 0f
            }
        }
    }

    fun hide() {
        accumulatedDy = 0f
        scrolledInCurrentGesture = false
        idleSettleJob?.cancel()
        if (followFinger) {
            settleTo(1f)
        } else {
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

            if (followFinger) {
                if (source == NestedScrollSource.UserInput) {
                    val effectiveDy = when {
                        consumed.y != 0f -> consumed.y
                        available.y > 0f -> available.y // overscroll pull-down reveals hidden dock
                        else -> 0f
                    }
                    if (effectiveDy != 0f) {
                        settleJob?.cancel()
                        scrolledInCurrentGesture = true
                        hideProgress = nextFollowHideProgress(hideProgress, effectiveDy, hideRangePx)
                        isVisible = hideProgress < 0.5f
                        scheduleIdleSettle()
                    }
                }
                return Offset.Zero
            }

            // Threshold mode (article mini reading bar): original behavior.
            if (consumed.y == 0f) {
                if (available.y > 4f && !isVisible) {
                    show()
                }
                return Offset.Zero
            }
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

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (followFinger && autoHideEnabled) {
                idleSettleJob?.cancel()
                val hadVerticalScroll = scrolledInCurrentGesture
                scrolledInCurrentGesture = false
                if (!hadVerticalScroll && hideProgress <= 0f) {
                    return Velocity.Zero
                }
                val isVerticalFling = abs(available.y) > 150f && abs(available.y) >= abs(available.x)
                val target = if (isVerticalFling) {
                    if (available.y < 0f) {
                        if (hadVerticalScroll || hideProgress > 0f) 1f else 0f
                    } else {
                        0f
                    }
                } else {
                    if (hideProgress >= 0.4f) 1f else 0f
                }
                if (abs(hideProgress - target) < 0.001f) {
                    settleJob?.cancel()
                    hideProgress = target
                    isVisible = target < 0.5f
                    return Velocity.Zero
                }
                val initialVelProgress = (-available.y / hideRangePx.coerceAtLeast(1f)).coerceIn(-8f, 8f)
                settleTo(target, initialVelProgress)
            }
            return Velocity.Zero // never consume fling; let lists fling naturally
        }
    }
}

@Composable
fun rememberFloatingNavBarScrollController(
    followFinger: Boolean = true,
    hideRange: Dp = 64.dp,
    hideThreshold: Dp = 28.dp,
    showThreshold: Dp = 14.dp,
): FloatingNavBarScrollController {
    val density = LocalDensity.current
    val hideRangePx = with(density) { hideRange.toPx() }
    val hideThresholdPx = with(density) { hideThreshold.toPx() }
    val showThresholdPx = with(density) { showThreshold.toPx() }
    val scope = rememberCoroutineScope()
    return remember(followFinger, hideRangePx, hideThresholdPx, showThresholdPx, scope) {
        FloatingNavBarScrollController(
            followFinger = followFinger,
            hideRangePx = hideRangePx,
            hideThresholdPx = hideThresholdPx,
            showThresholdPx = showThresholdPx,
            scope = scope,
        )
    }
}

val LocalFloatingNavBarScrollController = staticCompositionLocalOf<FloatingNavBarScrollController?> {
    null
}
