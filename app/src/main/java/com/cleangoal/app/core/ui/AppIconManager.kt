package com.cleangoal.app.core.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.AppIconStyle

/**
 * Maps an active [AppColorPalette] + light/dark mode to its matching Goal-Arc launcher icon
 * colorway so home screen and in-app tone remain cohesive.
 */
fun resolveAdaptiveGoalIconStyle(
    palette: AppColorPalette,
    isDark: Boolean,
): AppIconStyle = when (palette) {
    AppColorPalette.CLAUDE_WARM -> if (isDark) AppIconStyle.GOAL_WARM_DARK else AppIconStyle.GOAL_WARM_LIGHT
    AppColorPalette.PITCH_EMERALD, AppColorPalette.MORANDI_SAGE -> AppIconStyle.GOAL_MOSS
    AppColorPalette.CRIMSON_RED, AppColorPalette.ROSE_INK -> AppIconStyle.GOAL_CRIMSON
    AppColorPalette.ROYAL_GOLD -> AppIconStyle.GOAL_GOLD
    AppColorPalette.OCEAN_BLUE, AppColorPalette.NORD_SLATE, AppColorPalette.MONOCHROME -> AppIconStyle.SLATE
}

/**
 * Switches the active launcher icon alias safely by enabling [selected] before disabling the
 * remaining aliases so the launcher never observes zero enabled entry points.
 */
fun applyAppIconStyle(context: Context, selected: AppIconStyle) {
    val pm = context.packageManager
    val packageName = context.packageName

    pm.setComponentEnabledSetting(
        ComponentName(packageName, selected.aliasClassName),
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
    )

    AppIconStyle.entries
        .filter { it != selected }
        .forEach { style ->
            pm.setComponentEnabledSetting(
                ComponentName(packageName, style.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
}
