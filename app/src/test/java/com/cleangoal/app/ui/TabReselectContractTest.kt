package com.cleangoal.app.ui

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.database.BookmarkEntity
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.core.ui.LocalTabReselectDispatcher
import com.cleangoal.app.core.ui.ObserveTabReselect
import com.cleangoal.app.core.ui.TabReselectAction
import com.cleangoal.app.core.ui.TabReselectDispatcher
import com.cleangoal.app.core.ui.TabReselectEvent
import com.cleangoal.app.core.ui.decideTabReselectAction
import com.cleangoal.app.core.ui.rememberTabAutoScrollController
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.CompetitionMenuItem
import com.cleangoal.app.domain.model.CompetitionSchedule
import com.cleangoal.app.domain.model.CompetitionStandings
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.model.PlayerRankingRow
import com.cleangoal.app.domain.model.ScheduleRound
import com.cleangoal.app.domain.model.SeasonItem
import com.cleangoal.app.domain.model.StandingGroup
import com.cleangoal.app.domain.model.StandingRow
import com.cleangoal.app.domain.repository.CompetitionRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import com.cleangoal.app.feature.competition.CompetitionScreen
import com.cleangoal.app.feature.competition.CompetitionViewModel
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w400dp-h1600dp-mdpi")
class TabReselectContractTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // =========================================================================
    // Pure unit tests for decideTabReselectAction (every branch & edge case)
    // =========================================================================

    @Test
    fun decideAction_whenAutoScrollingMidAnimation_alwaysIgnores() {
        assertEquals(
            TabReselectAction.IGNORE,
            decideTabReselectAction(
                firstVisibleItemIndex = 12,
                firstVisibleItemScrollOffset = 40,
                canScrollBackward = true,
                canScrollForward = true,
                topBarHeightOffset = -96f,
                isAutoScrollingToTop = true,
                isRefreshing = false,
                hasScrollableItems = true,
            ),
        )
        assertEquals(
            TabReselectAction.IGNORE,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = true,
                topBarHeightOffset = 0f,
                isAutoScrollingToTop = true,
                isRefreshing = false,
                hasScrollableItems = false,
            ),
        )
    }

    @Test
    fun decideAction_standardTargetZero_scrollsWhenScrolledDownOrPartiallyOffset() {
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 3,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = true,
            ),
        )
        // Partially scrolled item 0 beyond 4px tolerance must scroll back to exact top first.
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 16,
                canScrollBackward = false,
                canScrollForward = true,
            ),
        )
        // Offset within tolerance (<= 4px) and cannot scroll backward -> treat as at top -> REFRESH.
        assertEquals(
            TabReselectAction.REFRESH,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 4,
                canScrollBackward = false,
                canScrollForward = true,
            ),
        )
        // Even if index/offset report 0, canScrollBackward=true (e.g. top contentPadding) scrolls first.
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = true,
            ),
        )
    }

    @Test
    fun decideAction_standardTargetZero_expandsCollapsedTopBarBeforeRefreshing() {
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = true,
                topBarHeightOffset = -48f,
            ),
        )
        // Tiny sub-pixel rounding noise (> -1f) should not block refresh.
        assertEquals(
            TabReselectAction.REFRESH,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = true,
                topBarHeightOffset = -0.5f,
            ),
        )
    }

    @Test
    fun decideAction_atTop_refreshesUnlessAlreadyRefreshing() {
        assertEquals(
            TabReselectAction.REFRESH,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = true,
                isRefreshing = false,
            ),
        )
        assertEquals(
            TabReselectAction.IGNORE,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = true,
                isRefreshing = true,
            ),
        )
    }

    @Test
    fun decideAction_emptyList_expandsCollapsedBarElseRefreshesOrIgnores() {
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = false,
                topBarHeightOffset = -80f,
                isRefreshing = false,
                hasScrollableItems = false,
            ),
        )
        assertEquals(
            TabReselectAction.REFRESH,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = false,
                topBarHeightOffset = 0f,
                isRefreshing = false,
                hasScrollableItems = false,
            ),
        )
        assertEquals(
            TabReselectAction.IGNORE,
            decideTabReselectAction(
                firstVisibleItemIndex = 0,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = false,
                topBarHeightOffset = 0f,
                isRefreshing = true,
                hasScrollableItems = false,
            ),
        )
    }

    @Test
    fun decideAction_bidirectionalTodayTarget_handlesAboveBelowAtAndClampedBounds() {
        // Above Today (scrolled into past history) with room to scroll forward -> scroll back to Today.
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 2,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = true,
                targetTopIndex = 10,
            ),
        )
        // Above Today but viewport is physically clamped at bottom (cannot scroll further forward) -> REFRESH.
        assertEquals(
            TabReselectAction.REFRESH,
            decideTabReselectAction(
                firstVisibleItemIndex = 8,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = false,
                targetTopIndex = 10,
            ),
        )
        // Same clamped state, but top bar is collapsed -> expand top bar first.
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 8,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = false,
                targetTopIndex = 10,
                topBarHeightOffset = -32f,
            ),
        )
        // Below Today (scrolled into future matches) with room to scroll backward -> scroll back to Today.
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 16,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = true,
                targetTopIndex = 10,
            ),
        )
        // Below Today but physically clamped at top (cannot scroll backward) -> REFRESH.
        assertEquals(
            TabReselectAction.REFRESH,
            decideTabReselectAction(
                firstVisibleItemIndex = 12,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = false,
                canScrollForward = true,
                targetTopIndex = 10,
            ),
        )
        // At Today index but partially scrolled past header -> align back to (target, 0).
        assertEquals(
            TabReselectAction.SCROLL_TO_TOP,
            decideTabReselectAction(
                firstVisibleItemIndex = 10,
                firstVisibleItemScrollOffset = 24,
                canScrollBackward = true,
                canScrollForward = true,
                targetTopIndex = 10,
            ),
        )
        // Aligned at Today with expanded top bar -> REFRESH (or IGNORE while refreshing).
        assertEquals(
            TabReselectAction.REFRESH,
            decideTabReselectAction(
                firstVisibleItemIndex = 10,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = true,
                targetTopIndex = 10,
                isRefreshing = false,
            ),
        )
        assertEquals(
            TabReselectAction.IGNORE,
            decideTabReselectAction(
                firstVisibleItemIndex = 10,
                firstVisibleItemScrollOffset = 0,
                canScrollBackward = true,
                canScrollForward = true,
                targetTopIndex = 10,
                isRefreshing = true,
            ),
        )
    }

    // =========================================================================
    // TabReselectDispatcher monotonicity & fan-out tests
    // =========================================================================

    @Test
    fun tabReselectDispatcher_emitsDistinctMonotonicEventsOnRepeatedSameTabTaps() = runTest {
        val dispatcher = TabReselectDispatcher()
        val received = mutableListOf<TabReselectEvent>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            dispatcher.events.collect { received.add(it) }
        }

        val first = dispatcher.dispatch(Routes.News)
        val second = dispatcher.dispatch(Routes.News)
        val third = dispatcher.dispatch(Routes.Matches)

        assertEquals(3, received.size)
        assertEquals(first, received[0])
        assertEquals(second, received[1])
        assertEquals(third, received[2])
        assertEquals(Routes.News, received[0].route)
        assertEquals(Routes.News, received[1].route)
        assertEquals(Routes.Matches, received[2].route)
        assertTrue(received[0].seq < received[1].seq)
        assertTrue(received[1].seq < received[2].seq)
        assertFalse(received[0] == received[1])

        collectJob.cancel()
    }

    // =========================================================================
    // Robolectric Compose UI contract tests
    // =========================================================================

    @Test
    fun reselectFlow_scrollsToTopAndExpandsTopBarFirst_thenRefreshesOnlyOnSecondTap() {
        val dispatcher = TabReselectDispatcher()
        val listState = LazyListState(firstVisibleItemIndex = 20, firstVisibleItemScrollOffset = 40)
        var refreshCount by mutableIntStateOf(0)
        var isRefreshing by mutableStateOf(false)
        lateinit var capturedTopBarState: androidx.compose.material3.TopAppBarState
        lateinit var capturedAutoScroll: com.cleangoal.app.core.ui.TabAutoScrollController

        composeTestRule.setContent {
            MaterialTheme {
                val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
                val autoScrollController = rememberTabAutoScrollController()
                capturedTopBarState = topBarScrollBehavior.state
                capturedAutoScroll = autoScrollController

                remember(topBarScrollBehavior) {
                    topBarScrollBehavior.state.heightOffsetLimit = -200f
                    topBarScrollBehavior.state.heightOffset = -120f
                    topBarScrollBehavior.state.contentOffset = -450f
                    true
                }

                CompositionLocalProvider(
                    LocalTabReselectDispatcher provides dispatcher,
                ) {
                    ObserveTabReselect(route = Routes.News) {
                        val action = decideTabReselectAction(
                            firstVisibleItemIndex = listState.firstVisibleItemIndex,
                            firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                            canScrollBackward = listState.canScrollBackward,
                            canScrollForward = listState.canScrollForward,
                            targetTopIndex = 0,
                            topBarHeightOffset = topBarScrollBehavior.state.heightOffset,
                            isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
                            isRefreshing = isRefreshing,
                            hasScrollableItems = true,
                        )
                        when (action) {
                            TabReselectAction.SCROLL_TO_TOP -> autoScrollController.scrollToTop(
                                listState = listState,
                                targetIndex = 0,
                                topBarState = topBarScrollBehavior.state,
                            )
                            TabReselectAction.REFRESH -> refreshCount += 1
                            TabReselectAction.IGNORE -> Unit
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(40) { index ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                            ) {
                                Text(text = "资讯 #$index")
                            }
                        }
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        assertEquals(20, listState.firstVisibleItemIndex)
        assertEquals(-120f, capturedTopBarState.heightOffset, 0.01f)
        assertEquals(0, refreshCount)

        // Tap 1: must scroll to top and expand collapsed top bar, WITHOUT refreshing.
        composeTestRule.runOnIdle {
            dispatcher.dispatch(Routes.News)
        }
        composeTestRule.waitUntil(10_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset == 0 &&
                !capturedAutoScroll.isAutoScrollingToTop
        }
        composeTestRule.waitForIdle()

        assertEquals(0, refreshCount)
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)
        assertEquals(0f, capturedTopBarState.heightOffset, 0.01f)
        assertEquals(0f, capturedTopBarState.contentOffset, 0.01f)

        // Tap 2: already at top with expanded bar -> triggers refresh.
        composeTestRule.runOnIdle {
            dispatcher.dispatch(Routes.News)
        }
        composeTestRule.waitForIdle()
        assertEquals(1, refreshCount)

        // Tap 3 while already refreshing -> ignored.
        composeTestRule.runOnIdle {
            isRefreshing = true
        }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            dispatcher.dispatch(Routes.News)
        }
        composeTestRule.waitForIdle()
        assertEquals(1, refreshCount)
    }

    @Test
    fun competitionScreen_detailMode_ignoresDataHubReselectEvents() {
        val dispatcher = TabReselectDispatcher()
        val repo = CountingCompetitionRepository()
        val vm = CompetitionViewModel(
            initialCompetitionId = "4",
            initialCompetitionName = "英超",
            competitionRepository = repo,
            userLibraryRepository = StubUserLibraryRepository(),
        )

        composeTestRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalTabReselectDispatcher provides dispatcher,
                ) {
                    CompetitionScreen(
                        viewModel = vm,
                        isTopLevelTab = false,
                        onBackClick = {},
                        onSearchClick = {},
                        onTeamClick = {},
                        onPlayerClick = {},
                        onMatchClick = {},
                    )
                }
            }
        }

        composeTestRule.waitUntil(10_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.onAllNodesWithText("测试俱乐部").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        val baselineCalls = repo.standingsCalls.get()
        assertTrue(baselineCalls >= 1)

        // Dispatching bottom-bar DataHub reselect must NOT affect pushed detail screens.
        composeTestRule.runOnIdle {
            dispatcher.dispatch(Routes.DataHub)
            dispatcher.dispatch(Routes.DataHub)
        }
        composeTestRule.waitForIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(baselineCalls, repo.standingsCalls.get())
    }

    @Test
    fun competitionScreen_topLevelDataHub_refreshesWhenAlreadyAtTop() {
        val dispatcher = TabReselectDispatcher()
        val repo = CountingCompetitionRepository()
        val vm = CompetitionViewModel(
            initialCompetitionId = null,
            initialCompetitionName = null,
            competitionRepository = repo,
            userLibraryRepository = StubUserLibraryRepository(),
        )

        composeTestRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalTabReselectDispatcher provides dispatcher,
                ) {
                    CompetitionScreen(
                        viewModel = vm,
                        isTopLevelTab = true,
                        onBackClick = null,
                        onSearchClick = {},
                        onTeamClick = {},
                        onPlayerClick = {},
                        onMatchClick = {},
                    )
                }
            }
        }

        composeTestRule.waitUntil(10_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            composeTestRule.onAllNodesWithText("测试俱乐部").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        val baselineCalls = repo.standingsCalls.get()
        assertTrue(baselineCalls >= 1)

        // Already at top in top-level DataHub -> reselect triggers refresh.
        composeTestRule.runOnIdle {
            dispatcher.dispatch(Routes.DataHub)
        }
        composeTestRule.waitUntil(10_000) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            repo.standingsCalls.get() > baselineCalls
        }
        assertTrue(repo.standingsCalls.get() > baselineCalls)
    }
}

private class CountingCompetitionRepository : CompetitionRepository {
    val standingsCalls = AtomicInteger(0)

    override suspend fun getCleanCompetitions(): Result<List<CompetitionMenuItem>> = Result.success(
        listOf(
            CompetitionMenuItem(
                competitionId = "4",
                name = "英超",
                currentSeasonId = "27502",
            ),
        ),
    )

    override suspend fun getSeasons(competitionId: String): Result<List<SeasonItem>> = Result.success(
        listOf(SeasonItem(seasonId = "27502", seasonName = "26/27")),
    )

    override suspend fun getStandings(
        competitionId: String,
        seasonId: String,
    ): Result<CompetitionStandings> {
        standingsCalls.incrementAndGet()
        return Result.success(
            CompetitionStandings(
                competitionId = competitionId,
                seasonId = seasonId,
                groups = listOf(
                    StandingGroup(
                        groupName = "",
                        rows = listOf(
                            StandingRow(
                                rank = 1,
                                teamId = "t1",
                                teamName = "测试俱乐部",
                                played = 10,
                                won = 8,
                                drawn = 1,
                                lost = 1,
                                goalsFor = 22,
                                goalsAgainst = 7,
                                points = 25,
                            ),
                        ),
                        zones = emptyList(),
                    ),
                ),
            ),
        )
    }

    override suspend fun getPlayerRankings(
        seasonId: String,
        type: String,
    ): Result<List<PlayerRankingRow>> = Result.success(
        listOf(
            PlayerRankingRow(
                rank = 1,
                playerId = "p1",
                playerName = "测试前锋",
                teamId = "t1",
                teamName = "测试俱乐部",
                valueDisplay = "12",
            ),
        ),
    )

    override suspend fun getSchedule(
        seasonId: String,
        roundId: String?,
        gameweek: String?,
    ): Result<CompetitionSchedule> = Result.success(
        CompetitionSchedule(
            rounds = listOf(ScheduleRound(name = "第1轮", roundId = "r1", gameweek = "1")),
            selectedRoundIndex = 0,
            matches = emptyList(),
        ),
    )
}

private class StubUserLibraryRepository : UserLibraryRepository {
    override fun observeBookmarks(): Flow<List<BookmarkEntity>> = MutableStateFlow(emptyList())
    override fun observeIsBookmarked(articleId: String): Flow<Boolean> = MutableStateFlow(false)
    override suspend fun toggleBookmark(article: ArticleDetail): Boolean = false
    override suspend fun toggleBookmark(article: NewsArticle): Boolean = false
    override suspend fun removeBookmark(articleId: String) = Unit
    override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = MutableStateFlow(emptyList())
    override suspend fun recordReadHistory(articleId: String, title: String, coverUrl: String?, source: String) = Unit
    override suspend fun clearReadHistory() = Unit
    override fun observeFavorites(): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())
    override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())
    override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> = MutableStateFlow(false)
    override suspend fun toggleFavorite(type: String, entityId: String, name: String, logoUrl: String?): Boolean = false
    override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = MutableStateFlow(emptyList())
    override suspend fun addMutedKeyword(keyword: String) = Unit
    override suspend fun removeMutedKeyword(keyword: String) = Unit
    override suspend fun computeCacheSizeBytes(): Long = 0L
    override suspend fun clearCaches() = Unit
}
