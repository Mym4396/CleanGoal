package com.cleangoal.app.core.ui

import com.cleangoal.app.core.preferences.AppIconStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconAndFollowScrollTest {

    @Test
    fun planIconAliasChanges_neverDisablesProtectedRunningAliasAndEnablesSelectedFirst() {
        val allAliases = AppIconStyle.entries.map { it.aliasClassName }
        val currentAlias = AppIconStyle.SLATE.aliasClassName
        val selectedAlias = AppIconStyle.GOAL_WARM_DARK.aliasClassName

        val ops = planIconAliasChanges(
            selectedAlias = selectedAlias,
            allAliases = allAliases,
            protectedAliases = setOf(currentAlias),
        )

        // First op must be ENABLE on the new target icon.
        assertEquals(selectedAlias to ALIAS_STATE_ENABLED, ops.first())

        // Protected current task alias must never be disabled (disabling it closes the running task).
        assertFalse(ops.any { (cls, state) -> cls == currentAlias && state == ALIAS_STATE_DISABLED })

        // All other non-selected aliases get disabled exactly once.
        val expectedDisabled = allAliases.filter { it != selectedAlias && it != currentAlias }.toSet()
        val actualDisabled = ops.filter { it.second == ALIAS_STATE_DISABLED }.map { it.first }.toSet()
        assertEquals(expectedDisabled, actualDisabled)
        assertEquals(ops.size, ops.map { it.first }.toSet().size) // no duplicate class entries
    }

    @Test
    fun planIconAliasChanges_whenSelectedIsProtectedStillDisablesOtherAliases() {
        val allAliases = AppIconStyle.entries.map { it.aliasClassName }
        val slate = AppIconStyle.SLATE.aliasClassName
        val ops = planIconAliasChanges(slate, allAliases, protectedAliases = setOf(slate))
        assertEquals(slate to ALIAS_STATE_ENABLED, ops.first())
        assertFalse(ops.any { (cls, state) -> cls == slate && state == ALIAS_STATE_DISABLED })
        val expectedDisabled = allAliases.filter { it != slate }.toSet()
        val actualDisabled = ops.filter { it.second == ALIAS_STATE_DISABLED }.map { it.first }.toSet()
        assertEquals(expectedDisabled, actualDisabled)
        assertEquals(allAliases.size, ops.size)
    }

    @Test
    fun planIconAliasChanges_whenAllAliasesProtectedOnlyEnablesSelected() {
        val allAliases = AppIconStyle.entries.map { it.aliasClassName }
        val slate = AppIconStyle.SLATE.aliasClassName
        val ops = planIconAliasChanges(slate, allAliases, protectedAliases = allAliases.toSet())
        assertEquals(listOf(slate to ALIAS_STATE_ENABLED), ops)
    }

    @Test
    fun hasUnconvergedProtectedAlias_detectsStaleRunningAlias() {
        val slate = AppIconStyle.SLATE.aliasClassName
        val warmDark = AppIconStyle.GOAL_WARM_DARK.aliasClassName
        assertFalse(hasUnconvergedProtectedAlias(slate, emptySet()))
        assertFalse(hasUnconvergedProtectedAlias(slate, setOf(slate)))
        assertTrue(hasUnconvergedProtectedAlias(warmDark, setOf(slate)))
        assertTrue(hasUnconvergedProtectedAlias(warmDark, setOf(slate, warmDark)))
    }

    @Test
    fun nextFollowHideProgress_tracksFingerOneToOneAndClampsToUnitRange() {
        val range = 200f // 200px finger travel == full hide

        // Scrolling content up by 50px (dy = -50) hides by 25%.
        val afterUp = nextFollowHideProgress(0f, consumedDeltaYPx = -50f, rangePx = range)
        assertEquals(0.25f, afterUp, 0.0001f)

        // Continuing up another 50px goes to 50% (linear, not threshold jump).
        assertEquals(0.5f, nextFollowHideProgress(afterUp, consumedDeltaYPx = -50f, rangePx = range), 0.0001f)

        // Scrolling content back down by 80px (dy = +80) reveals by 40%.
        assertEquals(0.1f, nextFollowHideProgress(0.5f, consumedDeltaYPx = 80f, rangePx = range), 0.0001f)

        // Never below 0 or above 1 regardless of large deltas.
        assertEquals(0f, nextFollowHideProgress(0.1f, consumedDeltaYPx = 500f, rangePx = range), 0.0001f)
        assertEquals(1f, nextFollowHideProgress(0.9f, consumedDeltaYPx = -500f, rangePx = range), 0.0001f)
        assertEquals(1f, nextFollowHideProgress(0f, consumedDeltaYPx = -range, rangePx = range), 0.0001f)
        assertTrue(nextFollowHideProgress(0f, consumedDeltaYPx = -1f, rangePx = range) > 0f)
    }
}
