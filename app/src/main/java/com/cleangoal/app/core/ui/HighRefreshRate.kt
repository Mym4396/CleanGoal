package com.cleangoal.app.core.ui

import android.app.Activity
import android.os.Build
import android.view.Display

/**
 * Requests the highest resolution-matched display refresh rate (e.g. 120Hz / 144Hz / 165Hz) on
 * this [Activity]'s window when [enabled] is true, or restores system default when false.
 */
fun Activity.applyHighRefreshRate(enabled: Boolean) {
    val lp = window.attributes
    if (enabled) {
        val activeDisplay = resolveActiveDisplay()
        val currentMode = activeDisplay?.mode
        val bestMode = if (activeDisplay != null && currentMode != null) {
            activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
        } else {
            null
        }
        if (bestMode != null) {
            lp.preferredDisplayModeId = bestMode.modeId
            lp.preferredRefreshRate = bestMode.refreshRate
        }
    } else {
        lp.preferredDisplayModeId = 0
        lp.preferredRefreshRate = 0f
    }
    window.attributes = lp
}

/**
 * Returns the maximum refresh rate (Hz) supported at the current display resolution, or 60f as a
 * safe fallback when unavailable.
 */
fun Activity.queryMaxSupportedRefreshRate(): Float {
    val activeDisplay = resolveActiveDisplay() ?: return 60f
    val currentMode = activeDisplay.mode ?: return activeDisplay.refreshRate.takeIf { it > 0f } ?: 60f
    return activeDisplay.supportedModes
        .filter {
            it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight
        }
        .maxOfOrNull { it.refreshRate }
        ?.takeIf { it > 0f }
        ?: 60f
}

private fun Activity.resolveActiveDisplay(): Display? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display
    } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay
    }
