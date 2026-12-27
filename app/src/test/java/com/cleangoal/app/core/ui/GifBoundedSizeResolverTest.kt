package com.cleangoal.app.core.ui

import androidx.compose.ui.unit.Constraints
import coil.size.Dimension
import coil.size.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GifBoundedSizeResolverTest {

    private fun Size.pxPair(): Pair<Int, Int> {
        val w = (width as Dimension.Pixels).px
        val h = (height as Dimension.Pixels).px
        assertTrue("Expected positive pixel dimensions, got $w x $h", w > 0 && h > 0)
        return w to h
    }

    private fun constraintsOf(
        minW: Int = 0,
        minH: Int = 0,
        maxW: Int = Constraints.Infinity,
        maxH: Int = Constraints.Infinity,
    ): Constraints = Constraints(minWidth = minW, minHeight = minH, maxWidth = maxW, maxHeight = maxH)

    @Test
    fun targetSizeFor_keepsBoundedThumbnailDimensionsSoSmallThumbnailsAreNotInflated() {
        val resolver = GifBoundedSizeResolver()
        val out = resolver.targetSizeFor(constraintsOf(minW = 264, minH = 264, maxW = 264, maxH = 264))
        assertEquals(264 to 264, out.pxPair())
    }

    @Test
    fun targetSizeFor_fillsUnboundedHeightWithCapPixelsInsteadOfUndefined() {
        val resolver = GifBoundedSizeResolver(maxDimensionPx = 1440)
        val out = resolver.targetSizeFor(constraintsOf(minW = 1080, maxW = 1080, maxH = Constraints.Infinity))
        assertEquals(1080 to 1440, out.pxPair())
    }

    @Test
    fun targetSizeFor_fillsUnboundedWidthWithCapPixelsInsteadOfUndefined() {
        val resolver = GifBoundedSizeResolver(maxDimensionPx = 1440)
        val out = resolver.targetSizeFor(constraintsOf(minH = 600, maxW = Constraints.Infinity, maxH = 600))
        assertEquals(1440 to 600, out.pxPair())
    }

    @Test
    fun targetSizeFor_handlesCompletelyUnboundedConstraintsWithPositivePixels() {
        val resolver = GifBoundedSizeResolver(maxDimensionPx = 1280)
        val out = resolver.targetSizeFor(constraintsOf(maxW = Constraints.Infinity, maxH = Constraints.Infinity))
        assertEquals(1280 to 1280, out.pxPair())
    }

    @Test
    fun targetSizeFor_capsOversizedLayoutConstraintsAtConfiguredMaximum() {
        val resolver = GifBoundedSizeResolver(maxDimensionPx = 1440)
        val out = resolver.targetSizeFor(constraintsOf(minW = 2560, maxW = 2560, minH = 1440, maxH = 1440))
        assertEquals(1440 to 1440, out.pxPair())
    }

    @Test
    fun targetSizeFor_mapsFullWidthAndHeightInBoundsToMaxConstraints() {
        // Article image without intrinsic ratio: fillMaxWidth().heightIn(min=170.dp, max=440.dp) @3x
        // yields constraints minW=1080, maxW=1080, minH=510, maxH=1320 -> target uses bounded max sizes.
        val resolver = GifBoundedSizeResolver(maxDimensionPx = 1440)
        val out = resolver.targetSizeFor(constraintsOf(minW = 1080, minH = 510, maxW = 1080, maxH = 1320))
        assertEquals(1080 to 1320, out.pxPair())
    }
}
