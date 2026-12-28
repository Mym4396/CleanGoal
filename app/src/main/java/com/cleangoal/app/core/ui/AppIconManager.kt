package com.cleangoal.app.core.ui

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.AppIconStyle

internal const val ALIAS_STATE_ENABLED = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
internal const val ALIAS_STATE_DISABLED = PackageManager.COMPONENT_ENABLED_STATE_DISABLED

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
 * Pure plan for launcher alias changes: always enable [selectedAlias] first, then disable every
 * non-selected alias EXCEPT [protectedAliases].
 *
 * Why protection matters: when an Activity is started through an activity-alias, the system stores
 * that alias as the ActivityRecord's component name. Disabling the component backing a running
 * Activity causes ActivityTaskManager to finish that Activity and close its task (dropping the
 * user to the launcher), even with `PackageManager.DONT_KILL_APP` (which only preserves the process).
 */
fun planIconAliasChanges(
    selectedAlias: String,
    allAliases: List<String>,
    protectedAliases: Set<String>,
): List<Pair<String, Int>> {
    val ops = ArrayList<Pair<String, Int>>(allAliases.size + 1)
    ops.add(selectedAlias to ALIAS_STATE_ENABLED)
    for (alias in allAliases) {
        if (alias != selectedAlias && alias !in protectedAliases) {
            ops.add(alias to ALIAS_STATE_DISABLED)
        }
    }
    return ops
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return (ctx as? Activity)
}

/** Alias component names that currently back running tasks/activities of this app. */
private fun currentRunningAliasNames(context: Context): Set<String> {
    val names = LinkedHashSet<String>()
    runCatching {
        context.findActivity()?.let { act ->
            names.add(act.componentName.className)
            act.intent?.component?.className?.let(names::add)
        }
    }
    runCatching {
        val am = context.getSystemService(ActivityManager::class.java)
        am?.appTasks?.forEach { task ->
            runCatching { task.taskInfo?.baseIntent?.component?.className?.let(names::add) }
        }
    }
    return names.filterTo(LinkedHashSet()) { name ->
        AppIconStyle.entries.any { it.aliasClassName == name }
    }
}

@Volatile
private var pendingConvergeStyle: AppIconStyle? = null

private fun applyPlan(context: Context, selected: AppIconStyle, protectedNames: Set<String>) {
    val pm = context.packageManager
    val packageName = context.packageName
    val ops = planIconAliasChanges(
        selectedAlias = selected.aliasClassName,
        allAliases = AppIconStyle.entries.map { it.aliasClassName },
        protectedAliases = protectedNames,
    )
    for ((className, state) in ops) {
        runCatching {
            pm.setComponentEnabledSetting(
                ComponentName(packageName, className),
                state,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}

/**
 * Runtime-safe icon switch used from foreground UI: enables [selected] and disables other aliases
 * while keeping any alias backing the current running task enabled, so the current screen stays
 * open. The remaining single-alias convergence runs when the app leaves the foreground
 * ([convergePendingIconOnStop]) or on cold process start ([convergeAppIconOnColdStart]).
 */
fun applyAppIconStyle(context: Context, selected: AppIconStyle) {
    pendingConvergeStyle = selected
    applyPlan(context, selected, protectedNames = currentRunningAliasNames(context))
}

/**
 * Called when the app leaves the foreground (`Activity.onStop`): converge to one enabled icon so
 * the app drawer and launcher never show duplicates. Process is preserved via DONT_KILL_APP.
 */
fun convergePendingIconOnStop(context: Context) {
    val target = pendingConvergeStyle ?: return
    pendingConvergeStyle = null
    applyPlan(context, target, protectedNames = emptySet())
}

internal fun hasUnconvergedProtectedAlias(
    selectedAlias: String,
    protectedAliases: Set<String>,
): Boolean = protectedAliases.any { it != selectedAlias }

/** Cold process start alignment before any Activity is created. */
fun convergeAppIconOnColdStart(context: Context, selected: AppIconStyle) {
    val running = currentRunningAliasNames(context)
    applyPlan(context, selected, protectedNames = running)
    pendingConvergeStyle = if (hasUnconvergedProtectedAlias(selected.aliasClassName, running)) {
        selected
    } else {
        null
    }
}
