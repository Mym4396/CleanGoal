package com.cleangoal.app.core.ui

import kotlin.math.roundToInt

/**
 * Pure vertical-collapse math for auto-hiding top bars.
 *
 * Follows the Material3 [androidx.compose.material3.TopAppBarState] offset convention:
 * `heightOffset` lives in `[heightOffsetLimit, 0]`, where `0` means fully expanded and
 * `heightOffsetLimit` (a negative pixel value equal to the collapsible content height) means
 * the collapsible portion is fully hidden.
 */
object TopBarCollapseMath {

    /** Negative scroll offset limit for a collapsible section of [collapsibleHeightPx] pixels. */
    fun heightOffsetLimitPx(collapsibleHeightPx: Float): Float =
        -collapsibleHeightPx.coerceAtLeast(0f)

    /**
     * Total collapsible height below the status-bar inset when the brand row and channel capsule
     * strip collapse together; the status-bar inset itself stays pinned above them.
     */
    fun collapsibleHeaderHeightPx(
        brandRowHeightPx: Float,
        capsuleStripHeightPx: Float,
        showCapsuleStrip: Boolean,
    ): Float =
        brandRowHeightPx.coerceAtLeast(0f) +
            if (showCapsuleStrip) capsuleStripHeightPx.coerceAtLeast(0f) else 0f

    /**
     * Coerces [heightOffsetPx] into `[heightOffsetLimitPx, 0]`.
     * Non-positive limits are guarded so `min <= max` always holds.
     */
    fun clampHeightOffset(heightOffsetPx: Float, heightOffsetLimitPx: Float): Float {
        val limit = heightOffsetLimitPx.coerceAtMost(0f)
        return heightOffsetPx.coerceIn(limit, 0f)
    }

    /**
     * Applies a vertical scroll delta [deltaYPx] (negative when reading further down a list,
     * positive when swiping content back down to reveal the bar) to [currentHeightOffsetPx].
     */
    fun offsetAfterScroll(
        currentHeightOffsetPx: Float,
        deltaYPx: Float,
        heightOffsetLimitPx: Float,
    ): Float = clampHeightOffset(currentHeightOffsetPx + deltaYPx, heightOffsetLimitPx)

    /**
     * Maps [heightOffsetPx] to the visible container height reported to parent layout.
     *
     * Result is always within `[minVisibleHeightPx, expandedHeightPx]`, where [minVisibleHeightPx]
     * typically equals the status bar top inset so the status bar strip stays clean while the
     * brand/title row below it collapses completely.
     */
    fun visibleContainerHeightPx(
        expandedHeightPx: Float,
        minVisibleHeightPx: Float,
        heightOffsetPx: Float,
    ): Float {
        val minVisible = minVisibleHeightPx.coerceAtLeast(0f)
        val expanded = expandedHeightPx.coerceAtLeast(minVisible)
        return (expanded + heightOffsetPx).coerceIn(minVisible, expanded)
    }

    /** Integer pixel variant used inside Compose `MeasureScope.layout`. */
    fun visibleContainerHeightIntPx(
        expandedHeightPx: Int,
        minVisibleHeightPx: Int,
        heightOffsetPx: Float,
    ): Int {
        val minVisible = minVisibleHeightPx.coerceAtLeast(0)
        val expanded = expandedHeightPx.coerceAtLeast(minVisible)
        return (expanded + heightOffsetPx).roundToInt().coerceIn(minVisible, expanded)
    }
}
