package com.cleangoal.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.database.MutedKeywordEntity
import com.cleangoal.app.core.database.ReadHistoryEntity
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.TopBarCollapseMath
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.core.ui.collapsibleTopBarContainerHeight
import com.cleangoal.app.core.update.ApkDownloader
import com.cleangoal.app.core.update.UpdateCheckRow
import com.cleangoal.app.core.update.UpdateChecker
import com.cleangoal.app.core.update.UpdateSessionManager
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.Comment
import com.cleangoal.app.domain.model.CommentPage
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.UserLibraryRepository
import com.cleangoal.app.feature.article.CommentSectionState
import com.cleangoal.app.feature.article.CommentSortMode
import com.cleangoal.app.feature.article.commentsSectionItems
import com.cleangoal.app.feature.favorites.MineScreen
import com.cleangoal.app.feature.favorites.MineViewModel
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w400dp-h1600dp-mdpi")
class CleanGoalUiContractsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun comment(id: String, replyCount: Int = 0): Comment = Comment(
        id = id,
        articleId = "10001",
        userId = "u1",
        username = "球迷甲",
        content = "精彩比赛",
        upCount = 10,
        replyCount = replyCount,
        createdAtDisplay = "2026-12-27 10:00",
        createdAtEpochSec = 1_798_320_000L,
    )

    @Test
    fun commentsSectionHeader_showsServerTotalNotLoadedCount() {
        val comments = listOf(comment("c1"), comment("c2", replyCount = 47), comment("c3"))
        val section = CommentSectionState(
            sortMode = CommentSortMode.HOT,
            hotComments = UiState.Success(
                CommentPage(comments = comments, nextPageUrl = null, totalCount = 5756),
            ),
            totalCommentCount = 5756,
        )
        composeTestRule.setContent {
            MaterialTheme {
                LazyColumn {
                    commentsSectionItems(
                        commentSection = section,
                        onSelectSort = {},
                        onRetryComments = {},
                        onLoadMoreComments = {},
                        onOpenReplies = {},
                        onOpenCommentImage = { _, _ -> },
                    )
                }
            }
        }
        composeTestRule.onNodeWithText("评论区 5756").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("评论区 3").assertCountEquals(0)
        composeTestRule.onNodeWithText("查看全部 47 条回复").assertExists()
    }

    @Test
    fun collapsibleHeaderContainer_collapsesDownToStatusBarInsetHeight() {
        val measuredHeight = AtomicInteger(-1)
        val offsetPx = androidx.compose.runtime.mutableStateOf(-10_000f)
        composeTestRule.setContent {
            MaterialTheme {
                Box(
                    modifier = Modifier
                        .onSizeChanged { measuredHeight.set(it.height) }
                        .collapsibleTopBarContainerHeight(
                            heightOffsetPx = offsetPx.value,
                            minVisibleHeightPx = 72,
                        ),
                ) {
                    Column {
                        Box(modifier = Modifier.height(58.dp))
                        Box(modifier = Modifier.height(46.dp))
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(72, measuredHeight.get())

        // With zero offset it returns to expanded content height.
        composeTestRule.runOnIdle { offsetPx.value = 0f }
        composeTestRule.waitForIdle()
        assertEquals(true, measuredHeight.get() > 72)
        assertEquals(-104f, TopBarCollapseMath.heightOffsetLimitPx(104f), 0.001f)
    }

    @Test
    fun mineScreen_hidesCheckUpdateAndHistoryCountBadge_evenWithHistoryRows() {
        val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val history = List(7) { idx ->
            ReadHistoryEntity(articleId = "a$idx", title = "测试文章$idx", readAt = 1_000L + idx)
        }
        val fakeLibrary = object : UserLibraryRepository {
            override fun observeBookmarks(): Flow<List<com.cleangoal.app.core.database.BookmarkEntity>> =
                MutableStateFlow(emptyList())
            override fun observeIsBookmarked(articleId: String): Flow<Boolean> = MutableStateFlow(false)
            override suspend fun toggleBookmark(article: ArticleDetail): Boolean = true
            override suspend fun toggleBookmark(article: NewsArticle): Boolean = true
            override suspend fun removeBookmark(articleId: String) = Unit
            override fun observeReadHistory(limit: Int): Flow<List<ReadHistoryEntity>> = MutableStateFlow(history.take(limit))
            override suspend fun recordReadHistory(articleId: String, title: String, coverUrl: String?, source: String) = Unit
            override suspend fun clearReadHistory() = Unit
            override fun observeFavorites(): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())
            override fun observeFavoritesByType(type: String): Flow<List<FavoriteEntity>> = MutableStateFlow(emptyList())
            override fun observeIsFavorite(type: String, entityId: String): Flow<Boolean> = MutableStateFlow(false)
            override suspend fun toggleFavorite(type: String, entityId: String, name: String, logoUrl: String?): Boolean = true
            override fun observeMutedKeywords(): Flow<List<MutedKeywordEntity>> = MutableStateFlow(emptyList())
            override suspend fun addMutedKeyword(keyword: String) = Unit
            override suspend fun removeMutedKeyword(keyword: String) = Unit
            override suspend fun computeCacheSizeBytes(): Long = 0L
            override suspend fun clearCaches() = Unit
        }
        val prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = dataStoreScope,
                produceFile = { File(tempFolder.root, "ui_mine_prefs.preferences_pb") },
            ),
        )
        val vm = MineViewModel(
            preferencesRepository = prefsRepo,
            userLibraryRepository = fakeLibrary,
            purifiedCountFlow = MutableStateFlow(0),
        )

        try {
            composeTestRule.setContent {
                MaterialTheme {
                    MineScreen(
                        viewModel = vm,
                        onNavigateToMyTeamTab = {},
                        onOpenTeamDetail = {},
                        onOpenSearch = {},
                        onOpenBookmarks = {},
                        onOpenHistory = {},
                        onOpenMutedKeywords = {},
                        onOpenSettings = {},
                        onOpenAbout = {},
                    )
                }
            }
            composeTestRule.waitUntil(10_000) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                composeTestRule.onAllNodesWithText("浏览历史").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onAllNodesWithText("检查更新").assertCountEquals(0)
            composeTestRule.onAllNodesWithText("7").assertCountEquals(0)
            composeTestRule.onNodeWithText("浏览历史").assertExists()
        } finally {
            dataStoreScope.cancel()
        }
    }

    @Test
    fun updateCheckRow_downloadsVerifiesAndShowsReadyDialogThroughManager() {
        val server = MockWebServer()
        server.start()
        try {
            val apkBytes = ByteArray(120_000) { (it % 199).toByte() }
            val sha = MessageDigest.getInstance("SHA-256").digest(apkBytes)
                .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            val base = server.url("/").toString().trimEnd('/')
            val releaseBody = """
                {
                  "tag_name": "v1.1.0",
                  "name": "v1.1.0",
                  "html_url": "https://example.invalid/releases/v1.1.0",
                  "body": "界面精简与体验优化",
                  "published_at": "2026-12-27T00:00:00Z",
                  "assets": [
                    {"name": "CleanGoal-v1.1.0.apk", "browser_download_url": "$base/CleanGoal-v1.1.0.apk", "size": ${apkBytes.size}},
                    {"name": "SHA256SUMS-v1.1.0.txt", "browser_download_url": "$base/SHA256SUMS-v1.1.0.txt", "size": 87}
                  ]
                }
            """.trimIndent()

            server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
                override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse =
                    when (request.path.orEmpty()) {
                        "/latest" -> MockResponse().setResponseCode(200).setBody(releaseBody)
                        "/SHA256SUMS-v1.1.0.txt" -> MockResponse().setResponseCode(200).setBody("$sha *CleanGoal-v1.1.0.apk\n")
                        "/CleanGoal-v1.1.0.apk" -> MockResponse().setResponseCode(200).setBody(Buffer().write(apkBytes))
                        else -> MockResponse().setResponseCode(404)
                    }
            }

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val client = OkHttpClient()
            val manager = UpdateSessionManager(
                updateChecker = UpdateChecker(client = client, latestReleaseUrl = "$base/latest"),
                downloader = ApkDownloader(client = client, destDir = File(tempFolder.root, "ui_updates")),
                scope = scope,
            )

            try {
                composeTestRule.setContent {
                    MaterialTheme {
                        UpdateCheckRow(sessionManager = manager, currentVersion = "1.0.5")
                    }
                }
                composeTestRule.onNodeWithText("检查更新").performClick()
                composeTestRule.waitUntil(15_000) {
                    composeTestRule.onAllNodesWithText("立即下载安装").fetchSemanticsNodes().isNotEmpty()
                }
                composeTestRule.onNodeWithText("远端版本：v1.1.0").assertIsDisplayed()
                composeTestRule.onNodeWithText("立即下载安装").performClick()
                composeTestRule.waitUntil(30_000) {
                    composeTestRule.onAllNodesWithText("安装包已下载完成").fetchSemanticsNodes().isNotEmpty()
                }
                composeTestRule.onNodeWithText("SHA-256 完整性校验通过，可放心安装").assertIsDisplayed()
                composeTestRule.runOnIdle { manager.dismissDialog() }
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodesWithText("安装包已下载完成").assertCountEquals(0)
            } finally {
                manager.close()
                scope.cancel()
            }
        } finally {
            server.shutdown()
        }
    }
}
