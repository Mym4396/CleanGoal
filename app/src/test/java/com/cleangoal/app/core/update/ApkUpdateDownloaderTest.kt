package com.cleangoal.app.core.update

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkUpdateDownloaderTest {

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

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    private fun fakeApkBytes(size: Int = 200_000): ByteArray =
        ByteArray(size) { i -> ((i * 31 + 7) % 251).toByte() }

    private fun installServerRoutes(
        apkBytes: ByteArray,
        sumsBody: String,
        apkHits: AtomicInteger,
    ) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/sums") -> MockResponse().setResponseCode(200).setBody(sumsBody)
                    path.startsWith("/apk") -> {
                        apkHits.incrementAndGet()
                        val body = Buffer().write(apkBytes)
                        MockResponse()
                            .setResponseCode(200)
                            .setHeader("Content-Length", apkBytes.size)
                            .setBody(body)
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
    }

    private fun newDownloader(destDir: File): ApkDownloader =
        ApkDownloader(client = OkHttpClient(), destDir = destDir)

    @Test
    fun downloadApk_streamsFileVerifiesSha256AndReportsProgress() = runTest {
        val apkBytes = fakeApkBytes(300_000)
        val hash = sha256Hex(apkBytes)
        val sums = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef *CleanGoal-old.apk\n" +
            "$hash  CleanGoal-v1.0.4.apk\n"
        val apkHits = AtomicInteger(0)
        installServerRoutes(apkBytes, sums, apkHits)
        val destDir = File(tempFolder.root, "updates")

        val progressSnapshots = mutableListOf<ApkDownloadProgress>()
        val result = newDownloader(destDir).downloadApk(
            apkUrl = server.url("/apk/clean.apk").toString(),
            expectedFileName = "CleanGoal-v1.0.4.apk",
            sha256SumsUrl = server.url("/sums/SHA256SUMS.txt").toString(),
            onProgress = { p -> synchronized(progressSnapshots) { progressSnapshots.add(p) } },
        )

        assertTrue(result.isFailure.not())
        val downloaded = result.getOrThrow()
        assertEquals("CleanGoal-v1.0.4.apk", downloaded.file.name)
        assertTrue(downloaded.file.isFile)
        assertTrue(apkBytes.contentEquals(downloaded.file.readBytes()))
        assertEquals(hash, downloaded.sha256Hex)
        assertTrue(downloaded.sha256Verified)
        assertEquals(300_000L, downloaded.sizeBytes)
        assertTrue(progressSnapshots.isNotEmpty())
        assertEquals(1f, progressSnapshots.last().fraction ?: 0f, 0.0001f)
        assertFalse(destDir.listFiles().orEmpty().any { it.name.endsWith(".part") })
    }

    @Test
    fun downloadApk_sha256Mismatch_failsAndDeletesPartialAndStaleFiles() = runTest {
        val apkBytes = fakeApkBytes(120_000)
        val sums = "${"0".repeat(64)} *CleanGoal-v1.0.4.apk\n"
        val apkHits = AtomicInteger(0)
        installServerRoutes(apkBytes, sums, apkHits)
        val destDir = File(tempFolder.root, "updates")
        assertTrue(destDir.mkdirs())
        File(destDir, "old-version.apk").writeText("stale apk")

        val result = newDownloader(destDir).downloadApk(
            apkUrl = server.url("/apk/clean.apk").toString(),
            expectedFileName = "CleanGoal-v1.0.4.apk",
            sha256SumsUrl = server.url("/sums/SHA256SUMS.txt").toString(),
        )

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ApkDownloadException)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("SHA-256"))
        assertFalse(File(destDir, "old-version.apk").exists())
        assertFalse(File(destDir, "CleanGoal-v1.0.4.apk").exists())
        assertFalse(destDir.listFiles().orEmpty().any { it.name.endsWith(".part") })
    }

    @Test
    fun downloadApk_withoutSumsUrlStillReturnsSha256WithUnverifiedFlag() = runTest {
        val apkBytes = fakeApkBytes(50_000)
        val hash = sha256Hex(apkBytes)
        val destDir = File(tempFolder.root, "updates")
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(apkBytes)))

        val result = newDownloader(destDir).downloadApk(
            apkUrl = server.url("/apk/clean.apk").toString(),
            expectedFileName = "CleanGoal-v1.0.4.apk",
            sha256SumsUrl = null,
        )

        val downloaded = result.getOrThrow()
        assertEquals(hash, downloaded.sha256Hex)
        assertFalse(downloaded.sha256Verified)
    }

    @Test
    fun downloadApk_secondCallReusesVerifiedCacheWithoutRedownloadingApk() = runTest {
        val apkBytes = fakeApkBytes(64_000)
        val hash = sha256Hex(apkBytes)
        val sums = "$hash  CleanGoal-v1.0.4.apk\n"
        val apkHits = AtomicInteger(0)
        installServerRoutes(apkBytes, sums, apkHits)
        val destDir = File(tempFolder.root, "updates")
        val downloader = newDownloader(destDir)

        val first = downloader.downloadApk(
            apkUrl = server.url("/apk/clean.apk").toString(),
            expectedFileName = "CleanGoal-v1.0.4.apk",
            sha256SumsUrl = server.url("/sums/SHA256SUMS.txt").toString(),
        )
        assertTrue(first.isSuccess)
        assertEquals(1, apkHits.get())

        val second = downloader.downloadApk(
            apkUrl = server.url("/apk/clean.apk").toString(),
            expectedFileName = "CleanGoal-v1.0.4.apk",
            sha256SumsUrl = server.url("/sums/SHA256SUMS.txt").toString(),
        )
        assertTrue(second.isSuccess)
        assertEquals("Cache should skip re-downloading APK", 1, apkHits.get())
        assertEquals(first.getOrThrow().sha256Hex, second.getOrThrow().sha256Hex)
    }

    @Test
    fun downloadApk_cancellationMidStream_removesPartFileAndDeletesPartialData() {
        runBlocking {
            val apkBytes = fakeApkBytes(400_000)
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(Buffer().write(apkBytes))
                    .setHeader("Content-Length", apkBytes.size)
                    .throttleBody(4_096L, 50L, TimeUnit.MILLISECONDS),
            )
            val destDir = File(tempFolder.root, "updates")
            val ioScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
            val deferred = ioScope.async {
                newDownloader(destDir).downloadApk(
                    apkUrl = server.url("/apk/clean.apk").toString(),
                    expectedFileName = "CleanGoal-v1.0.4.apk",
                    sha256SumsUrl = null,
                )
            }
            // Let the download get well into the body (400KB at ~80KB/s takes ~5s; 400ms is mid-stream).
            Thread.sleep(400)
            ioScope.cancel()

            try {
                deferred.await()
            } catch (_: CancellationException) {
                // Expected cancellation propagates out of the downloader.
            }
            assertTrue(!destDir.exists() || destDir.listFiles().orEmpty().none { it.name.endsWith(".part") })
            assertFalse(File(destDir, "CleanGoal-v1.0.4.apk").exists())
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun parseSha256ForFile_matchesBothFormatsAndAvoidsWrongFiles() {
        val targetHash = "a".repeat(64)
        val otherHash = "b".repeat(64)
        val sums = "  # comment line\n" +
            "$otherHash *other.apk\n" +
            "$targetHash  ./CleanGoal-v1.0.4.apk\n"
        assertEquals(targetHash, parseSha256ForFile(sums, listOf("CleanGoal-v1.0.4.apk")))
        assertEquals(otherHash, parseSha256ForFile(sums, listOf("other.apk")))
        assertNull(parseSha256ForFile(sums, listOf("missing.apk")))
        // Single valid entry falls back even if filename differs.
        assertEquals(targetHash, parseSha256ForFile("$targetHash *anything.apk", listOf("CleanGoal-v1.0.4.apk")))
        assertNull(parseSha256ForFile("not a hash line", listOf("CleanGoal-v1.0.4.apk")))
    }

    @Test
    fun safeApkFileName_andStatusFormatters_produceCleanOutput() {
        assertEquals("CleanGoal-v1.0.4.apk", safeApkFileName("v1.0.4"))
        val traversal = safeApkFileName("../../etc/passwd")
        assertFalse(traversal.contains("/"))
        assertFalse(traversal.contains("\\"))
        assertTrue(traversal.endsWith(".apk"))

        assertEquals("已下载 2.50 MB / 5.00 MB（50%）", formatDownloadStatus(ApkDownloadProgress(2L * 1024 * 1024 + 512 * 1024, 5L * 1024 * 1024)))
        assertEquals("正在下载… 已下载 2.0 KB", formatDownloadStatus(ApkDownloadProgress(2_048L, -1L)))
        assertEquals("正在连接下载服务器…", formatDownloadStatus(ApkDownloadProgress(0L, 5_000L)))
        assertNotNull(formatByteSize(0L))
    }

    @Test
    fun downloadApk_rejectsNonHttpsSha256SumsUrl() = runTest {
        val destDir = File(tempFolder.root, "sums_https_check")
        val result = newDownloader(destDir).downloadApk(
            apkUrl = server.url("/apk/clean.apk").toString(),
            expectedFileName = "CleanGoal-v1.0.4.apk",
            sha256SumsUrl = "http://example.invalid/SHA256SUMS.txt",
        )
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ApkDownloadException)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun downloadApk_rejectsEmptyOrTruncatedResponse() = runTest {
        val destDir = File(tempFolder.root, "empty_check")
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        val result = newDownloader(destDir).downloadApk(
            apkUrl = server.url("/apk/empty.apk").toString(),
            expectedFileName = "CleanGoal-v1.0.4.apk",
            sha256SumsUrl = null,
        )
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is ApkDownloadException)
        assertFalse(File(destDir, "CleanGoal-v1.0.4.apk").exists())
        assertFalse(destDir.listFiles().orEmpty().any { it.name.endsWith(".part") })
    }
}
