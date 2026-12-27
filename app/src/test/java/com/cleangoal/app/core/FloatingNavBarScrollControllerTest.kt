package com.cleangoal.app.core

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.cleangoal.app.core.ui.FloatingNavBarScrollController
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingNavBarScrollControllerTest {

    private fun newController(
        hideThresholdPx: Float = 80f,
        showThresholdPx: Float = 40f,
    ) = FloatingNavBarScrollController(
        hideThresholdPx = hideThresholdPx,
        showThresholdPx = showThresholdPx,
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
        // Reversing resets accumulatedDy to +10f, then scrolling down -70f yields -60f (< -80f).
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
}
