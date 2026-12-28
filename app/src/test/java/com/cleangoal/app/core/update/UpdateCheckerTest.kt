package com.cleangoal.app.core.update

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpdateCheckerTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun createChecker(): UpdateChecker = UpdateChecker(
        client = OkHttpClient(),
        latestReleaseUrl = server.url("/repos/Mym4396/CleanGoal/releases/latest").toString(),
    )

    private fun releaseJson(
        tagName: String,
        name: String = "CleanGoal $tagName",
        htmlUrl: String = "https://example.invalid/releases/tag/$tagName",
        body: String = "常规问题修复与体验优化",
        publishedAt: String = "2026-12-20T08:30:00Z",
    ): String = """
        {
          "tag_name": "$tagName",
          "name": "$name",
          "html_url": "$htmlUrl",
          "body": ${jsonQuote(body)},
          "published_at": "$publishedAt"
        }
    """.trimIndent()

    private fun jsonQuote(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
        append('"')
    }

    @Test
    fun compareVersions_newerRemotePatchAndMinor_returnNegative() {
        assertTrue(compareVersions("1.0.2", "v1.0.10") < 0)
        assertTrue(compareVersions("1.0.2", "v1.0.3") < 0)
        assertTrue(compareVersions("1.0.9", "v1.1.0") < 0)
        assertTrue(UpdateChecker.compareVersions("v1.0.2", "v2.0.0") < 0)
    }

    @Test
    fun compareVersions_higherOrEqualCurrent_returnNonNegative() {
        assertTrue(compareVersions("v1.0.10", "1.0.2") > 0)
        assertTrue(compareVersions("1.1.0", "1.0.9") > 0)
        assertEquals(0, compareVersions("1.0.2", "v1.0.2"))
        assertEquals(0, compareVersions("1.0", "1.0.0"))
    }

    @Test
    fun compareVersions_stripsDebugSuffixAndIgnoresNonNumericSegments() {
        assertEquals(0, compareVersions("1.0.2-debug", "v1.0.2"))
        assertEquals(0, compareVersions("v1.0.2-debug", "1.0.2"))
        assertEquals(0, compareVersions("1.0.beta", "1.0.0"))
        assertTrue(compareVersions("1.0.2-debug", "1.0.3") < 0)
        assertTrue(compareVersions("1.0.3-debug", "1.0.2") > 0)
    }

    @Test
    fun check_whenRemoteIsNewer_returnsUpdateAvailableAndSendsExpectedHeaders() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    releaseJson(
                        tagName = "v1.0.10",
                        htmlUrl = "https://example.invalid/releases/tag/v1.0.10",
                        body = "## 更新日志\n- 修复**赛程**卡片显示问题\n- 详情见 [说明](https://example.invalid/notes)",
                    ),
                ),
        )

        val result = createChecker().check("1.0.2")

        assertTrue(result.isSuccess)
        val outcome = result.getOrThrow()
        assertTrue(outcome is UpdateCheckResult.UpdateAvailable)
        outcome as UpdateCheckResult.UpdateAvailable
        assertEquals("1.0.2", outcome.currentVersion)
        assertEquals("v1.0.10", outcome.release.tagName)
        assertEquals("CleanGoal v1.0.10", outcome.release.name)
        assertEquals("https://example.invalid/releases/tag/v1.0.10", outcome.release.htmlUrl)
        assertEquals("2026-12-20T08:30:00Z", outcome.release.publishedAt)

        val recorded = server.takeRequest(5, TimeUnit.SECONDS)
        assertNotNull(recorded)
        assertEquals("GET", recorded!!.method)
        assertEquals("application/vnd.github+json", recorded.getHeader("Accept"))
    }

    @Test
    fun check_whenRemoteMatchesCurrentOrIsOlder_returnsUpToDate() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(releaseJson(tagName = "v1.0.2")),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(releaseJson(tagName = "v1.0.1")),
        )
        val checker = createChecker()

        val equalResult = checker.check("1.0.2-debug")
        assertTrue(equalResult.isSuccess)
        assertTrue(equalResult.getOrThrow() is UpdateCheckResult.UpToDate)
        assertEquals("v1.0.2", equalResult.getOrThrow().release.tagName)

        val newerLocalResult = checker.check("1.0.2")
        assertTrue(newerLocalResult.isSuccess)
        assertTrue(newerLocalResult.getOrThrow() is UpdateCheckResult.UpToDate)
    }

    @Test
    fun check_http403RateLimit_returnsFailureResult() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setBody("""{"message":"API rate limit exceeded"}"""),
        )

        val result = createChecker().check("1.0.2")

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()
        assertTrue(error is UpdateHttpException)
        assertEquals(403, (error as UpdateHttpException).statusCode)
    }

    @Test
    fun check_http500ServerError_returnsFailureResult() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setBody("""{"message":"Internal Server Error"}"""),
        )

        val result = createChecker().check("1.0.2")

        assertTrue(result.isFailure)
        val error = result.exceptionOrNull()
        assertTrue(error is UpdateHttpException)
        assertEquals(500, (error as UpdateHttpException).statusCode)
    }

    @Test
    fun fetchLatestRelease_parsesApkAndSha256AssetsAndLeavesMissingAssetsNull() = runTest {
        val jsonWithAssets = releaseJson(tagName = "v1.0.4").trim().removeSuffix("}") + """,
          "assets": [
            {
              "name": "Source.zip",
              "browser_download_url": "https://example.invalid/download/Source.zip",
              "size": 1000
            },
            {
              "name": "SHA256SUMS-v1.0.4.txt",
              "browser_download_url": "https://example.invalid/download/SHA256SUMS-v1.0.4.txt",
              "size": 87
            },
            {
              "name": "CleanGoal-v1.0.4.apk",
              "browser_download_url": "https://example.invalid/download/CleanGoal-v1.0.4.apk",
              "size": 5011628
            }
          ]
        }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(jsonWithAssets))
        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson(tagName = "v1.0.3")))

        val releaseWithAssets = createChecker().fetchLatestRelease().getOrThrow()
        assertEquals("https://example.invalid/download/CleanGoal-v1.0.4.apk", releaseWithAssets.apkDownloadUrl)
        assertEquals("CleanGoal-v1.0.4.apk", releaseWithAssets.apkFileName)
        assertEquals(5011628L, releaseWithAssets.apkSizeBytes)
        assertEquals("https://example.invalid/download/SHA256SUMS-v1.0.4.txt", releaseWithAssets.sha256SumsUrl)

        val releaseWithoutAssets = createChecker().fetchLatestRelease().getOrThrow()
        assertEquals(null, releaseWithoutAssets.apkDownloadUrl)
        assertEquals(null, releaseWithoutAssets.sha256SumsUrl)
        assertEquals(0L, releaseWithoutAssets.apkSizeBytes)
    }

    @Test
    fun check_missingTagNameInJson_returnsFailureResult() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"name":"unknown"}"""),
        )

        val result = createChecker().check("1.0.2")

        assertTrue(result.isFailure)
    }

    @Test
    fun check_networkFailure_returnsFailureResultWithoutThrowing() = runTest {
        val offlineServer = MockWebServer()
        offlineServer.start()
        val offlineUrl = offlineServer.url("/releases/latest").toString()
        offlineServer.shutdown()

        val checker = UpdateChecker(client = OkHttpClient(), latestReleaseUrl = offlineUrl)
        val result = checker.check("1.0.2")

        assertTrue(result.isFailure)
    }

    @Test
    fun formatReleaseNotesSummary_stripsMarkdownAndCapsAt400Chars() {
        val summary = formatReleaseNotesSummary(
            "## 标题\n**加粗** `code` [北城联战报](https://example.invalid/news)\n林远在蓝湾FC进球",
        )
        assertTrue(!summary.contains("**"))
        assertTrue(!summary.contains("`"))
        assertTrue(!summary.contains("#"))
        assertTrue(!summary.contains("https://"))
        assertTrue(summary.contains("北城联战报"))
        assertTrue(summary.contains("林远在蓝湾FC进球"))

        val longSummary = formatReleaseNotesSummary("甲".repeat(600), maxLength = 400)
        assertEquals(400, longSummary.length)
    }

    @Test
    fun fetchLatestRelease_fallsBackForNonHttpsHtmlUrlAndIgnoresNonHttpsAssets() = runTest {
        val payload = """
            {
              "tag_name": "v1.1.1",
              "name": "CleanGoal v1.1.1",
              "html_url": "javascript:alert(1)",
              "body": "安全校验测试",
              "published_at": "2026-12-28T00:00:00Z",
              "assets": [
                {
                  "name": "CleanGoal-v1.1.1.apk",
                  "browser_download_url": "http://example.invalid/CleanGoal-v1.1.1.apk",
                  "size": 1024
                },
                {
                  "name": "SHA256SUMS-v1.1.1.txt",
                  "browser_download_url": "http://example.invalid/SHA256SUMS-v1.1.1.txt",
                  "size": 80
                }
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(payload))

        val release = createChecker().fetchLatestRelease().getOrThrow()
        assertEquals(UpdateChecker.RELEASES_PAGE_URL, release.htmlUrl)
        assertEquals(null, release.apkDownloadUrl)
        assertEquals(null, release.sha256SumsUrl)
    }
}
