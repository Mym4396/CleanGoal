package com.cleangoal.app.core

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.cleangoal.app.core.ui.FloatingNavBarScrollController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingNavBarScrollControllerTest {

    private fun newController(
        followFinger: Boolean = false,
        hideThresholdPx: Float = 80f,
        showThresholdPx: Float = 40f,
        hideRangePx: Float = 200f,
    ) = FloatingNavBarScrollController(
        followFinger = followFinger,
        hideRangePx = hideRangePx,
        hideThresholdPx = hideThresholdPx,
        showThresholdPx = showThresholdPx,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
    )

    private fun postScroll(
        controller: FloatingNavBarScrollController,
        consumedY: Float,
        availableY: Float = 0f,
    ) {
        controller.nestedScrollConnection.onPostScroll(
            consumed = Offset(x = 0f, y = consumedY),
            available = Offset(x = 0f, y = availableY),
            source = NestedScrollSource.UserInput,
        )
    }

    @Test
    fun unscrollableZeroConsumedDrag_neverHidesDock() {
        val controller = newController()
        postScroll(controller, consumedY = 0f, availableY = -300f)
        postScroll(controller, consumedY = 0f, availableY = -500f)
        assertTrue(controller.isVisible)
    }

    @Test
    fun scrollDown_hidesOnlyAfterExceedingThreshold() {
        val controller = newController(hideThresholdPx = 80f, showThresholdPx = 40f)
        postScroll(controller, consumedY = -50f)
        assertTrue(controller.isVisible)

        postScroll(controller, consumedY = -29f)
        assertTrue(controller.isVisible)

        postScroll(controller, consumedY = -1f)
        assertFalse(controller.isVisible)
    }

    @Test
    fun directionReversal_resetsAccumulation() {
        val controller = newController(hideThresholdPx = 80f, showThresholdPx = 40f)
        postScroll(controller, consumedY = -70f)
        postScroll(controller, consumedY = 10f)
        postScroll(controller, consumedY = -70f)
        assertTrue(controller.isVisible)

        postScroll(controller, consumedY = -20f)
        assertFalse(controller.isVisible)
    }

    @Test
    fun scrollUpPastShowThreshold_revealsDock() {
        val controller = newController(hideThresholdPx = 80f, showThresholdPx = 40f)
        postScroll(controller, consumedY = -100f)
        assertFalse(controller.isVisible)

        postScroll(controller, consumedY = 25f)
        assertFalse(controller.isVisible)

        postScroll(controller, consumedY = 20f)
        assertTrue(controller.isVisible)
    }

    @Test
    fun topOverscroll_revealsHiddenDockImmediately() {
        val controller = newController(hideThresholdPx = 80f, showThresholdPx = 40f)
        controller.hide()
        assertFalse(controller.isVisible)

        postScroll(controller, consumedY = 0f, availableY = 2f)
        assertFalse(controller.isVisible)

        postScroll(controller, consumedY = 0f, availableY = 10f)
        assertTrue(controller.isVisible)
    }

    @Test
    fun autoHideDisabled_forcesDockVisibleAndIgnoresScrolling() {
        val controller = newController(hideThresholdPx = 50f, showThresholdPx = 30f)
        controller.hide()
        assertFalse(controller.isVisible)

        controller.autoHideEnabled = false
        assertTrue(controller.isVisible)

        postScroll(controller, consumedY = -500f)
        assertTrue(controller.isVisible)
    }

    @Test
    fun followFinger_mode_tracksScrollProportionallyInsteadOfThresholdJump() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = FloatingNavBarScrollController(
            followFinger = true,
            hideRangePx = 200f,
            hideThresholdPx = 80f,
            showThresholdPx = 40f,
            scope = scope,
        )
        try {
            postScroll(controller, consumedY = -50f)
            assertEquals(0.25f, controller.hideProgress, 0.0001f)
            assertTrue(controller.isVisible)

            postScroll(controller, consumedY = -40f)
            assertEquals(0.45f, controller.hideProgress, 0.0001f)
            assertTrue(controller.isVisible)

            postScroll(controller, consumedY = -60f)
            assertEquals(0.75f, controller.hideProgress, 0.0001f)
            assertFalse(controller.isVisible)

            // Pulling down reveals proportionally.
            postScroll(controller, consumedY = 50f)
            assertEquals(0.5f, controller.hideProgress, 0.0001f)

            // Top overscroll pull-down also reveals even when list consumes nothing.
            postScroll(controller, consumedY = 0f, availableY = 60f)
            assertEquals(0.2f, controller.hideProgress, 0.0001f)

            // Pure horizontal / unconsumed upward drag (consumed.y == 0, available.y < 0) never hides dock.
            postScroll(controller, consumedY = 0f, availableY = -400f)
            assertEquals(0.2f, controller.hideProgress, 0.0001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun followFinger_unscrollableFling_doesNotHideVisibleDock() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = FloatingNavBarScrollController(
            followFinger = true,
            hideRangePx = 200f,
            hideThresholdPx = 80f,
            showThresholdPx = 40f,
            scope = scope,
        )
        try {
            controller.nestedScrollConnection.onPreFling(Velocity(x = 0f, y = -600f))
            assertEquals(0f, controller.hideProgress, 0.0001f)
            assertTrue(controller.isVisible)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun followFinger_horizontalDiagonalFling_doesNotHideDock() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = FloatingNavBarScrollController(
            followFinger = true,
            hideRangePx = 200f,
            hideThresholdPx = 80f,
            showThresholdPx = 40f,
            scope = scope,
        )
        try {
            controller.nestedScrollConnection.onPreFling(Velocity(x = -1200f, y = -250f))
            assertEquals(0f, controller.hideProgress, 0.0001f)
            assertTrue(controller.isVisible)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun followFinger_newScrollInput_cancelsPendingSettleAndTracksFinger() = runBlocking {
        val frameClock = object : androidx.compose.runtime.MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
                kotlinx.coroutines.awaitCancellation()
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined + frameClock)
        val controller = FloatingNavBarScrollController(
            followFinger = true,
            hideRangePx = 200f,
            hideThresholdPx = 80f,
            showThresholdPx = 40f,
            scope = scope,
        )
        try {
            postScroll(controller, consumedY = -100f)
            assertEquals(0.5f, controller.hideProgress, 0.0001f)

            controller.nestedScrollConnection.onPreFling(Velocity(x = 0f, y = -800f))

            postScroll(controller, consumedY = 40f)
            assertTrue(controller.hideProgress < 0.5f)
            assertEquals(0.3f, controller.hideProgress, 0.0001f)
            assertTrue(controller.isVisible)
        } finally {
            scope.cancel()
        }
    }
}
