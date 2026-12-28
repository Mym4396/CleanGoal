package com.cleangoal.app.core.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpdateSessionManagerTest {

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

    private fun releaseJson(tag: String): String =
        """
            {
              "tag_name": "$tag",
              "name": "$tag",
              "html_url": "https://example.invalid/releases/$tag",
              "body": "更新说明",
              "published_at": "2026-12-29T00:00:00Z"
            }
        """.trimIndent()

    @Test
    fun startCheck_newVersionAndDismiss_workCleanly() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson("v1.2.0")))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val manager = UpdateSessionManager(
            updateChecker = UpdateChecker(client = OkHttpClient(), latestReleaseUrl = server.url("/latest").toString()),
            scope = scope,
        )
        try {
            manager.startCheck("1.1.1")
            withTimeout(5_000) {
                while (manager.uiState.value.dialog !is UpdateDialogState.NewVersion) {
                    delay(20)
                }
            }
            val dialog = manager.uiState.value.dialog as UpdateDialogState.NewVersion
            assertEquals("v1.2.0", dialog.release.tagName)
            assertFalse(manager.uiState.value.isChecking)
            manager.dismissDialog()
            assertEquals(null, manager.uiState.value.dialog)
        } finally {
            manager.close()
            scope.cancel()
        }
    }

    @Test
    fun startCheck_upToDate_setsUpToDateDialog() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson("v1.2.0")))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val manager = UpdateSessionManager(
            updateChecker = UpdateChecker(client = OkHttpClient(), latestReleaseUrl = server.url("/latest").toString()),
            scope = scope,
        )
        try {
            manager.startCheck("1.2.0")
            withTimeout(5_000) {
                while (manager.uiState.value.dialog !is UpdateDialogState.UpToDate) {
                    delay(20)
                }
            }
            assertTrue(manager.uiState.value.dialog is UpdateDialogState.UpToDate)
            assertFalse(manager.uiState.value.isChecking)
        } finally {
            manager.close()
            scope.cancel()
        }
    }

    @Test
    fun startCheckFailure_setsCheckFailureDialogWithoutCrashing() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(403).setBody("rate limited"))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val manager = UpdateSessionManager(
            updateChecker = UpdateChecker(client = OkHttpClient(), latestReleaseUrl = server.url("/latest").toString()),
            scope = scope,
        )
        try {
            manager.startCheck("1.2.0")
            withTimeout(5_000) {
                while (manager.uiState.value.dialog !is UpdateDialogState.CheckFailure) {
                    delay(20)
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
}
