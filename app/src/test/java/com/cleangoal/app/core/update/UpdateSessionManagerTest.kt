package com.cleangoal.app.core.update

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateSessionManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun releaseJson(tag: String, apkUrl: String, sumsUrl: String): String =
        """
            {
              "tag_name": "$tag",
              "name": "$tag",
              "html_url": "https://example.invalid/releases/$tag",
              "body": "更新说明",
              "published_at": "2026-12-27T00:00:00Z",
              "assets": [
                {"name": "CleanGoal-$tag.apk", "browser_download_url": "$apkUrl", "size": 1024},
                {"name": "SHA256SUMS-$tag.txt", "browser_download_url": "$sumsUrl", "size": 80}
              ]
            }
        """.trimIndent()

    @Test
    fun downloadState_survivesNewUiSubscriberAndBlocksDismissWhileDownloading() = runBlocking {
        val apkBytes = ByteArray(400_000) { (it % 127).toByte() }
        val hash = sha256Hex(apkBytes)
        val base = server.url("/").toString().trimEnd('/')
        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson("v9.9.9", "$base/apk", "$base/sums")))
        server.enqueue(MockResponse().setResponseCode(200).setBody("$hash *CleanGoal-v9.9.9.apk\n"))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Length", apkBytes.size)
                .setBody(Buffer().write(apkBytes))
                .throttleBody(16_384L, 20L, TimeUnit.MILLISECONDS),
        )

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val client = OkHttpClient()
        val manager = UpdateSessionManager(
            updateChecker = UpdateChecker(client = client, latestReleaseUrl = server.url("/latest").toString()),
            downloader = ApkDownloader(client = client, destDir = File(tempFolder.root, "updates")),
            scope = scope,
        )

        try {
            manager.startCheck(currentVersion = "1.0.0")
            // First UI subscriber (e.g. About screen before rotation) observes NewVersion.
            withTimeout(5_000) {
                while (manager.uiState.value.dialog !is UpdateDialogState.NewVersion) {
                    kotlinx.coroutines.delay(20)
                }
            }
            val newVersion = manager.uiState.value.dialog as UpdateDialogState.NewVersion
            manager.startDownload(newVersion.release)

            // Simulate Activity recreation: dismissDialog is a no-op during Downloading, and a brand-new
            // StateFlow collector (post-rotation Composable) immediately sees Downloading then Downloaded.
            manager.dismissDialog()
            assertTrue(manager.uiState.value.dialog is UpdateDialogState.Downloading)

            val secondCollectorSnapshot = withTimeout(30_000) {
                var latest: UpdateDialogState = manager.uiState.value.dialog ?: UpdateDialogState.CheckFailure
                while (latest !is UpdateDialogState.Downloaded) {
                    kotlinx.coroutines.delay(25)
                    latest = manager.uiState.value.dialog ?: UpdateDialogState.CheckFailure
                }
                latest
            }
            assertTrue((secondCollectorSnapshot as UpdateDialogState.Downloaded).apk.sha256Verified)
        } finally {
            manager.close()
            scope.cancel()
        }
    }

    @Test
    fun startCheckFailure_setsCheckFailureDialogWithoutCrashing() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("rate limited"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val manager = UpdateSessionManager(
            updateChecker = UpdateChecker(client = OkHttpClient(), latestReleaseUrl = server.url("/latest").toString()),
            downloader = ApkDownloader(client = OkHttpClient(), destDir = tempFolder.root),
            scope = scope,
        )
        try {
            manager.startCheck("1.0.5")
            withTimeout(5_000) {
                while (manager.uiState.value.dialog !is UpdateDialogState.CheckFailure) {
                    kotlinx.coroutines.delay(20)
                }
            }
            assertEquals(UpdateDialogState.CheckFailure, manager.uiState.value.dialog)
            assertFalse(manager.uiState.value.isChecking)
            manager.dismissDialog()
            assertEquals(null, manager.uiState.value.dialog)
        } finally {
            manager.close()
            scope.cancel()
        }
    }

    @Test
    fun cleanupStaleUpdateFiles_deletesPartAndObsoleteApksButKeepsNewerUninstalledApk() {
        val dir = File(tempFolder.root, "updates").apply { mkdirs() }
        val part = File(dir, ".download-123.part").apply { writeText("partial") }
        val oldApk = File(dir, "CleanGoal-v1.0.4.apk").apply { writeText("old") }
        val currentApk = File(dir, "CleanGoal-v1.0.5.apk").apply { writeText("same as installed") }
        val futureApk = File(dir, "CleanGoal-v1.1.0.apk").apply { writeText("newer not installed yet") }
        val unrelated = File(dir, "keep.txt").apply { writeText("untouched") }

        // Installed version = 1.0.5 -> part, v1.0.4 and v1.0.5 removed; v1.1.0 kept.
        val removed = cleanupStaleUpdateFiles(dir, installedVersion = "1.0.5")
        assertEquals(3, removed)
        assertFalse(part.exists())
        assertFalse(oldApk.exists())
        assertFalse(currentApk.exists())
        assertTrue(futureApk.exists())
        assertTrue(unrelated.exists())

        // After user finishes updating to 1.1.0, next startup removes the v1.1.0 installer too.
        val removedNext = cleanupStaleUpdateFiles(dir, installedVersion = "1.1.0")
        assertEquals(1, removedNext)
        assertFalse(futureApk.exists())
        assertTrue(unrelated.exists())
    }

    @Test
    fun downloadApk_rejectsNonHttpsRemoteUrls() = runTest {
        val destDir = File(tempFolder.root, "https_check")
        val result = ApkDownloader(OkHttpClient(), destDir).downloadApk(
            apkUrl = "http://example.invalid/app.apk",
            expectedFileName = "CleanGoal-v1.0.0.apk",
            sha256SumsUrl = null,
        )
        assertTrue(result.isFailure)
        assertEquals(0, server.requestCount)
    }
}
