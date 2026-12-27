package com.cleangoal.app.feature.competition

import org.junit.Assert.assertEquals
import org.junit.Test

class CompetitionPagerMathTest {

    @Test
    fun totalPages_scalesByFourSubTabsPerLeague() {
        assertEquals(4, CompetitionPagerMath.totalPages(0))
        assertEquals(4, CompetitionPagerMath.totalPages(1))
        assertEquals(28, CompetitionPagerMath.totalPages(7))
    }

    @Test
    fun chainedBoundaries_mapLeagueAndSubTabAccurately() {
        val leagueCount = 3 // 英超(0), 西甲(1), 意甲(2)

        // 英超·赛程 (flat page 3) -> 西甲·积分榜 (flat page 4)
        assertEquals(0, CompetitionPagerMath.competitionIndex(3, leagueCount))
        assertEquals(3, CompetitionPagerMath.subTabIndex(3))
        assertEquals(1, CompetitionPagerMath.competitionIndex(4, leagueCount))
        assertEquals(0, CompetitionPagerMath.subTabIndex(4))

        // Reverse & round-trip across all pages
        for (compIdx in 0 until leagueCount) {
            for (subIdx in 0 until CompetitionPagerMath.SUB_TAB_COUNT) {
                val flat = CompetitionPagerMath.flatPageFor(compIdx, subIdx)
                assertEquals(compIdx, CompetitionPagerMath.competitionIndex(flat, leagueCount))
                assertEquals(subIdx, CompetitionPagerMath.subTabIndex(flat))
            }
        }
    }

    @Test
    fun outOfRangeIndices_clampSafely() {
        assertEquals(0, CompetitionPagerMath.competitionIndex(-1, 3))
        assertEquals(2, CompetitionPagerMath.competitionIndex(99, 3))
        assertEquals(0, CompetitionPagerMath.competitionIndex(5, 0))
        assertEquals(0, CompetitionPagerMath.flatPageFor(-2, -1))
        assertEquals(7, CompetitionPagerMath.flatPageFor(1, 9))
    }
}
