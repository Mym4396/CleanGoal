package com.cleangoal.app.core.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cleangoal.app.core.ui.TopBarCollapseMath
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TopBarAutoHidePreferencesAndMathTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun autoHideTopBarOnScroll_defaultsToTrueOnEmptyStore() = runTest {
        val storeFile = tempFolder.newFile("top_bar_default.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { storeFile },
        )
        val repo = UserPreferencesRepository(dataStore)

        val initial = repo.preferences.first()
        assertTrue(initial.autoHideTopBarOnScroll)
        assertEquals(UserPreferences(), initial)
        assertTrue(UserPreferences().autoHideTopBarOnScroll)
    }

    @Test
    fun autoHideTopBarOnScroll_persistsWritesAndResetsToDefaults() = runTest {
        val storeFile = tempFolder.newFile("top_bar_persist.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { storeFile },
        )
        val repo = UserPreferencesRepository(dataStore)

        assertTrue(repo.preferences.first().autoHideTopBarOnScroll)

        repo.setAutoHideTopBarOnScroll(false)
        assertFalse(repo.preferences.first().autoHideTopBarOnScroll)

        // Another repository reading the same DataStore observes the persisted value.
        val secondReader = UserPreferencesRepository(dataStore)
        assertFalse(secondReader.preferences.first().autoHideTopBarOnScroll)

        repo.setAutoHideTopBarOnScroll(true)
        assertTrue(repo.preferences.first().autoHideTopBarOnScroll)
        assertTrue(secondReader.preferences.first().autoHideTopBarOnScroll)

        repo.setAutoHideTopBarOnScroll(false)
        repo.resetToDefaults()
        val reset = repo.preferences.first()
        assertTrue(reset.autoHideTopBarOnScroll)
        assertEquals(UserPreferences(), reset)
    }

    @Test
    fun autoHideTopBarOnScroll_isIndependentOfBottomBarAndOtherPreferences() = runTest {
        val storeFile = tempFolder.newFile("top_bar_independent.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { storeFile },
        )
        val repo = UserPreferencesRepository(dataStore)

        repo.setAutoHideBottomBarOnScroll(false)
        assertFalse(repo.preferences.first().autoHideBottomBarOnScroll)
        assertTrue(repo.preferences.first().autoHideTopBarOnScroll)

        repo.setAutoHideTopBarOnScroll(false)
        assertFalse(repo.preferences.first().autoHideTopBarOnScroll)

        repo.setAutoHideBottomBarOnScroll(true)
        val restoredBottom = repo.preferences.first()
        assertTrue(restoredBottom.autoHideBottomBarOnScroll)
        assertFalse(restoredBottom.autoHideTopBarOnScroll)

        // Unrelated fields remain untouched by the top-bar switch.
        repo.setPrimaryTeam(
            teamId = "team-beicheng",
            teamName = "北城联",
            teamLogoUrl = "https://example.invalid/teams/beicheng.png",
        )
        repo.setAutoHideTopBarOnScroll(true)
        val withTeam = repo.preferences.first()
        assertTrue(withTeam.autoHideTopBarOnScroll)
        assertTrue(withTeam.autoHideBottomBarOnScroll)
        assertEquals("北城联", withTeam.primaryTeamName)
        assertEquals("https://example.invalid/teams/beicheng.png", withTeam.primaryTeamLogoUrl)
    }

    @Test
    fun heightOffsetLimit_isNegativeCollapsibleHeightAndGuardsInvalidInputs() {
        assertEquals(-174f, TopBarCollapseMath.heightOffsetLimitPx(174f), 0.001f)
        assertEquals(-152.25f, TopBarCollapseMath.heightOffsetLimitPx(152.25f), 0.001f)
        assertEquals(0f, TopBarCollapseMath.heightOffsetLimitPx(0f), 0.001f)
        assertEquals(0f, TopBarCollapseMath.heightOffsetLimitPx(-60f), 0.001f)
    }

    @Test
    fun clampHeightOffset_staysWithinLimitAndZero_evenForPositiveOrZeroLimit() {
        val limit = -100f
        assertEquals(0f, TopBarCollapseMath.clampHeightOffset(40f, limit), 0.001f)
        assertEquals(-40f, TopBarCollapseMath.clampHeightOffset(-40f, limit), 0.001f)
        assertEquals(-100f, TopBarCollapseMath.clampHeightOffset(-250f, limit), 0.001f)

        assertEquals(0f, TopBarCollapseMath.clampHeightOffset(-50f, 0f), 0.001f)
        // A positive limit is treated as 0 so min <= max always holds and bar never over-expands.
        assertEquals(0f, TopBarCollapseMath.clampHeightOffset(-50f, 50f), 0.001f)
        assertEquals(0f, TopBarCollapseMath.clampHeightOffset(80f, 50f), 0.001f)
    }

    @Test
    fun feedDownCollapsesBrandRowOnly_thenFeedUpRevealsImmediatelyWithoutOvershoot() {
        val statusBarTopPx = 72f
        val contentHeightPx = 174f // 58.dp at density 3.0
        val expandedHeightPx = statusBarTopPx + contentHeightPx // 246f
        val limit = TopBarCollapseMath.heightOffsetLimitPx(contentHeightPx)

        var offset = 0f
        assertEquals(
            expandedHeightPx,
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeightPx, statusBarTopPx, offset),
            0.001f,
        )

        // Scrolling further into the feed: negative vertical deltas collapse the bar gradually.
        val expectedAfterSteps = listOf(-50f, -100f, -150f, -174f)
        for ((index, delta) in listOf(-50f, -50f, -50f, -120f).withIndex()) {
            offset = TopBarCollapseMath.offsetAfterScroll(offset, delta, limit)
            assertEquals(expectedAfterSteps[index], offset, 0.001f)
        }
        // Fully collapsed: only the status bar inset strip remains visible.
        val collapsedVisibleHeight =
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeightPx, statusBarTopPx, offset)
        assertEquals(statusBarTopPx, collapsedVisibleHeight, 0.001f)
        assertEquals(
            72,
            TopBarCollapseMath.visibleContainerHeightIntPx(246, 72, offset),
        )

        // Scrolling further down while already collapsed never pushes height below status bar strip.
        offset = TopBarCollapseMath.offsetAfterScroll(offset, -500f, limit)
        assertEquals(limit, offset, 0.001f)
        assertEquals(
            statusBarTopPx,
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeightPx, statusBarTopPx, offset),
            0.001f,
        )

        // Any upward scroll immediately starts revealing the bar (enter-always behavior).
        offset = TopBarCollapseMath.offsetAfterScroll(offset, 60f, limit)
        assertEquals(-114f, offset, 0.001f)
        assertEquals(
            132f,
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeightPx, statusBarTopPx, offset),
            0.001f,
        )

        // Continued upward scroll clamps at fully expanded height without overshooting.
        offset = TopBarCollapseMath.offsetAfterScroll(offset, 500f, limit)
        assertEquals(0f, offset, 0.001f)
        assertEquals(
            expandedHeightPx,
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeightPx, statusBarTopPx, offset),
            0.001f,
        )
    }

    @Test
    fun zeroStatusBarInset_collapsesCompletelyToZeroHeight() {
        val expandedHeightPx = 174f
        val minVisibleHeightPx = 0f
        val limit = TopBarCollapseMath.heightOffsetLimitPx(expandedHeightPx)
        val collapsed = TopBarCollapseMath.offsetAfterScroll(0f, -1000f, limit)

        assertEquals(
            0f,
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeightPx, minVisibleHeightPx, collapsed),
            0.001f,
        )
        assertEquals(
            0,
            TopBarCollapseMath.visibleContainerHeightIntPx(174, 0, collapsed),
        )
    }

    @Test
    fun collapsibleHeaderHeight_brandAndCapsuleStripCollapseTogetherDownToStatusBarInset() {
        val statusBarPx = 72f
        val brandRowPx = 174f
        val capsuleStripPx = 138f

        val combined = TopBarCollapseMath.collapsibleHeaderHeightPx(brandRowPx, capsuleStripPx, true)
        assertEquals(312f, combined, 0.001f)
        assertEquals(brandRowPx, TopBarCollapseMath.collapsibleHeaderHeightPx(brandRowPx, capsuleStripPx, false), 0.001f)

        val limit = TopBarCollapseMath.heightOffsetLimitPx(combined)
        val expandedPx = (statusBarPx + combined).toInt()
        // Fully collapsed container leaves exactly the status-bar inset (no strip sliver, no extra gap).
        assertEquals(
            statusBarPx.toInt(),
            TopBarCollapseMath.visibleContainerHeightIntPx(expandedPx, statusBarPx.toInt(), limit),
        )
        // Fully expanded container keeps brand row + strip below the status bar.
        assertEquals(
            expandedPx,
            TopBarCollapseMath.visibleContainerHeightIntPx(expandedPx, statusBarPx.toInt(), 0f),
        )
    }

    @Test
    fun visibleContainerHeight_isMonotonicAndBoundedAcrossOffsetSweepAndExtremes() {
        val expandedHeight = 246f
        val minVisibleHeight = 72f
        var previous = minVisibleHeight

        var offset = -400f
        while (offset <= 200f) {
            val visible = TopBarCollapseMath.visibleContainerHeightPx(expandedHeight, minVisibleHeight, offset)
            assertTrue(visible in minVisibleHeight..expandedHeight)
            assertTrue("visible height must not decrease when offset increases", visible >= previous)
            previous = visible

            val visibleInt = TopBarCollapseMath.visibleContainerHeightIntPx(246, 72, offset)
            assertTrue(visibleInt in 72..246)
            offset += 3.5f
        }

        assertEquals(
            minVisibleHeight,
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeight, minVisibleHeight, -100_000f),
            0.001f,
        )
        assertEquals(
            expandedHeight,
            TopBarCollapseMath.visibleContainerHeightPx(expandedHeight, minVisibleHeight, 100_000f),
            0.001f,
        )
    }
}
