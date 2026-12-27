package com.cleangoal.app.core.network

import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import kotlinx.coroutines.asCoroutineDispatcher
import okio.buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

/**
 * JVM tests for image caching behavior using OkHttp + MockWebServer and Coil's DiskCache directly.
 *
 * Neither test requires Android framework classes or Robolectric:
 * - OkHttp's client, interceptor chain, and Cache run on plain JVM.
 * - Coil's `DiskCache.Builder().maxSizeBytes(...)` uses explicit byte size (skipping android.os.StatFs)
 *   and its DiskLruCache is pure Kotlin + Okio.
 */
@OptIn(ExperimentalCoilApi::class)
class ImageLoadingCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun imageOkHttpClient_avoidsDoubleHttpCachingForGifsWhileApiCacheStaysIntact() {
        val server = MockWebServer()
        server.start()
        val sharedCacheDir = tempFolder.newFolder("shared_cache")
        val baseClient = NetworkFactory.createOkHttpClient(
            cacheDir = sharedCacheDir,
            isDebug = false,
        )
        val imageClient = NetworkFactory.createImageOkHttpClient(baseClient)

        try {
            // Dedicated image client has no OkHttp HTTP cache; base Retrofit client is untouched.
            assertNull(imageClient.cache)
            val apiCache: Cache = baseClient.cache!!
            assertNotNull(apiCache)
            assertEquals(File(sharedCacheDir, "http_cache").canonicalPath, apiCache.directory.canonicalPath)

            // Shares connection pool, dispatcher, and interceptors (User-Agent injection).
            assertSame(baseClient.connectionPool, imageClient.connectionPool)
            assertSame(baseClient.dispatcher, imageClient.dispatcher)
            assertEquals(baseClient.interceptors.size, imageClient.interceptors.size)
            assertEquals(baseClient.readTimeoutMillis, imageClient.readTimeoutMillis)

            // 1. API response with max-age is cached in OkHttp HTTP cache.
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Cache-Control", "public, max-age=3600")
                    .setBody("""{"ok":true}"""),
            )
            val apiUrl = server.url("/api/v1/news").toString()
            repeat(2) {
                baseClient.newCall(Request.Builder().url(apiUrl).build()).execute().use { resp ->
                    assertEquals(200, resp.code)
                    assertEquals("""{"ok":true}""", resp.body!!.string())
                }
            }
            assertEquals("Expected second API call to be served from OkHttp cache", 1, server.requestCount)

            // 2. Large GIF-like binary responses are NOT written into the API HTTP cache, even when
            // the server permits HTTP caching (Coil's own image DiskCache handles image caching).
            val gifBytes = ByteArray(512 * 1024) { (it % 251).toByte() }.also { arr ->
                val header = "GIF89a".toByteArray(Charsets.US_ASCII)
                System.arraycopy(header, 0, arr, 0, header.size)
            }
            repeat(2) {
                server.enqueue(
                    MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Type", "image/gif")
                        .addHeader("Cache-Control", "public, max-age=3600")
                        .setBody(okio.Buffer().write(gifBytes)),
                )
            }
            val gifUrl = server.url("/media/clip.gif").toString()
            repeat(2) {
                imageClient.newCall(Request.Builder().url(gifUrl).build()).execute().use { resp ->
                    assertEquals(200, resp.code)
                    assertArrayEquals(gifBytes, resp.body!!.bytes())
                }
            }
            // Both GIF requests went to network (no double caching in 20 MB http_cache), and both
            // carried the clean browser User-Agent header via the shared interceptor.
            assertEquals(3, server.requestCount)
            val apiReq = server.takeRequest(2, TimeUnit.SECONDS)
            val firstGifReq = server.takeRequest(2, TimeUnit.SECONDS)
            val secondGifReq = server.takeRequest(2, TimeUnit.SECONDS)
            assertNotNull(apiReq)
            assertNotNull(firstGifReq)
            assertNotNull(secondGifReq)
            assertEquals("/api/v1/news", apiReq!!.path)
            assertEquals("/media/clip.gif", firstGifReq!!.path)
            assertEquals("/media/clip.gif", secondGifReq!!.path)
            assertEquals(NetworkFactory.DEFAULT_MOBILE_USER_AGENT, firstGifReq.getHeader("User-Agent"))
            assertEquals(NetworkFactory.DEFAULT_MOBILE_USER_AGENT, secondGifReq.getHeader("User-Agent"))

            // 3. API cache entry was not evicted by the large image responses and still hits cache.
            baseClient.newCall(Request.Builder().url(apiUrl).build()).execute().use { resp ->
                assertEquals(200, resp.code)
                assertEquals("""{"ok":true}""", resp.body!!.string())
            }
            assertEquals("API cache must remain intact after fetching large images", 3, server.requestCount)
            assertTrue(apiCache.size() > 0L)
        } finally {
            runCatching { baseClient.cache?.close() }
            baseClient.connectionPool.evictAll()
            runCatching { server.shutdown() }
        }
    }

    @Test
    fun coilDiskCache_storesLargeGifPayloadAndServesItAfterReopenWithProductionBudget() {
        val dir = tempFolder.newFolder("image_cache_persist")
        val key = "https://example.invalid/gif/large_goal.gif"
        val budget = ImageLoadingPolicy.IMAGE_DISK_CACHE_MAX_BYTES
        val payload = ByteArray(2 * 1024 * 1024 + 123) { (it % 253).toByte() }.also { arr ->
            val header = "GIF89a".toByteArray(Charsets.US_ASCII)
            System.arraycopy(header, 0, arr, 0, header.size)
        }

        val first = newCoilDiskCache(dir, maxSizeBytes = budget)
        try {
            writeEntry(first, key, payload)
            assertTrue(first.openSnapshot(key)?.let { snap -> snap.close(); true } == true)
        } finally {
            closeCoilDiskCacheQuietly(first)
        }

        // Simulate process restart: new DiskCache instance on the same directory.
        val reopened = newCoilDiskCache(dir, maxSizeBytes = budget)
        try {
            assertEquals(budget, reopened.maxSize)
            reopened.openSnapshot(key)?.use { snapshot ->
                val bytes = reopened.fileSystem.source(snapshot.data).buffer().use { it.readByteArray() }
                assertArrayEquals(payload, bytes)
            } ?: throw AssertionError("Expected large GIF entry to survive disk cache reopen")
        } finally {
            closeCoilDiskCacheQuietly(reopened)
        }
    }

    @Test
    fun coilDiskCache_largerBudgetRetainsLargeEntriesThatSmallBudgetEvicts() {
        val executor: ExecutorService = Executors.newSingleThreadExecutor()
        val dispatcher = executor.asCoroutineDispatcher()
        try {
            val itemSize = 300 * 1024 // ~300 KB per simulated large GIF
            val itemBytes = ByteArray(itemSize) { 7 }
            val keys = (0 until 4).map { "https://example.invalid/gif/clip_$it.gif" }

            val smallMax = 620L * 1024L // fits ~2 entries, not 4
            val bigMax = 2L * 1024L * 1024L // fits all 4 entries

            val smallCache = newCoilDiskCache(
                dir = tempFolder.newFolder("small_image_cache"),
                maxSizeBytes = smallMax,
                cleanupDispatcher = dispatcher,
            )
            val bigCache = newCoilDiskCache(
                dir = tempFolder.newFolder("big_image_cache"),
                maxSizeBytes = bigMax,
                cleanupDispatcher = dispatcher,
            )

            try {
                assertEquals(smallMax, smallCache.maxSize)
                assertEquals(bigMax, bigCache.maxSize)

                // Populate big cache and confirm all 4 entries fit within its larger budget.
                for (key in keys) {
                    writeEntry(bigCache, key, itemBytes)
                }
                assertTrue("All entries should fit in larger cache budget", hasAllEntries(bigCache, keys))

                // Populate small cache in LRU order and wait for background trimToSize eviction.
                for (key in keys) {
                    writeEntry(smallCache, key, itemBytes)
                }
                val oldestEvicted = awaitCondition(timeoutMs = 8_000) {
                    val oldestPresent = smallCache.openSnapshot(keys.first())?.let { snap ->
                        snap.close()
                        true
                    } ?: false
                    !oldestPresent
                }
                assertTrue("Expected oldest GIF entry to be evicted when small budget is exceeded", oldestEvicted)

                // Most recent entry is retained in small cache, and all entries remain in big cache.
                assertTrue(smallCache.openSnapshot(keys.last())?.let { it.close(); true } == true)
                assertTrue("Larger budget must still retain all entries", hasAllEntries(bigCache, keys))
            } finally {
                closeCoilDiskCacheQuietly(smallCache)
                closeCoilDiskCacheQuietly(bigCache)
            }
        } finally {
            executor.shutdownNow()
        }
    }

    private fun newCoilDiskCache(
        dir: File,
        maxSizeBytes: Long,
        cleanupDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO,
    ): DiskCache {
        return DiskCache.Builder()
            .directory(dir)
            .maxSizeBytes(maxSizeBytes)
            .cleanupDispatcher(cleanupDispatcher)
            .build()
    }

    private fun writeEntry(cache: DiskCache, key: String, bytes: ByteArray) {
        val editor = checkNotNull(cache.openEditor(key)) { "openEditor returned null for $key" }
        try {
            cache.fileSystem.sink(editor.metadata).buffer().use { sink ->
                sink.writeUtf8("HTTP/1.1 200 OK\n")
            }
            cache.fileSystem.sink(editor.data).buffer().use { sink ->
                sink.write(bytes)
            }
            editor.commit()
        } catch (t: Throwable) {
            runCatching { editor.abort() }
            throw t
        }
    }

    private fun hasAllEntries(cache: DiskCache, keys: List<String>): Boolean =
        keys.all { key -> cache.openSnapshot(key)?.let { snap -> snap.close(); true } == true }

    private fun awaitCondition(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(40)
        }
        return condition()
    }

    private fun closeCoilDiskCacheQuietly(cache: DiskCache) {
        runCatching {
            val field = cache.javaClass.getDeclaredField("cache")
            field.isAccessible = true
            val lru = field.get(cache)
            lru.javaClass.getMethod("close").invoke(lru)
        }
    }
}
