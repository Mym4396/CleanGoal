package com.cleangoal.app.core.ui

import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import coil.size.Dimension
import coil.size.Size
import coil.size.SizeResolver
import com.cleangoal.app.core.network.ImageLoadingPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/**
 * SizeResolver + LayoutModifier for animated GIF requests that preserves layout-driven decode sizing
 * while bounding and well-forming both target dimensions.
 *
 * Uses only public Compose (`LayoutModifier`) and Coil (`SizeResolver`) APIs (Coil's own
 * `ConstraintsSizeResolver` is `internal` and cannot be referenced by app code).
 *
 * Usage contract:
 * - The same instance is attached both to the request (`ImageRequest.Builder.size(resolver)`) and to
 *   the image's Modifier chain (`modifier.then(resolver)`). Because its type is not Coil's internal
 *   `ConstraintsSizeResolver`, SubcomposeAsyncImage uses its plain Box container (no BoxWithConstraints
 *   subcomposition) while [measure] records the exact constraints reaching this modifier.
 * - Both dimensions are returned as positive `Dimension.Pixels`, avoiding `Dimension.Undefined`
 *   mapping (`Integer.MAX_VALUE` / `Integer.MIN_VALUE`) inside Coil's ImageDecoderDecoder. Coil
 *   computes one uniform scale multiplier for width and height, so aspect ratio is never distorted.
 * - With `Precision.INEXACT`, ImageDecoderDecoder only calls `ImageDecoder.setTargetSize` when the
 *   uniform multiplier < 1.0, so GIFs smaller than the target are decoded at native size (never upscaled).
 */
class GifBoundedSizeResolver(
    private val maxDimensionPx: Int = ImageLoadingPolicy.GIF_MAX_DECODE_DIMENSION_PX,
) : SizeResolver, LayoutModifier {

    private val currentConstraints = MutableStateFlow(
        Constraints(minWidth = 0, minHeight = 0, maxWidth = 0, maxHeight = 0),
    )

    override suspend fun size(): Size {
        val constraints = currentConstraints.first { it.maxWidth > 0 || it.maxHeight > 0 }
        return targetSizeFor(constraints)
    }

    /**
     * Pure mapping from Compose [Constraints] to bounded pixel dimensions (no Android framework calls).
     */
    fun targetSizeFor(constraints: Constraints): Size {
        val widthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else null
        val heightPx = if (constraints.hasBoundedHeight) constraints.maxHeight else null
        val (targetW, targetH) = ImageLoadingPolicy.resolveGifDecodeBounds(
            widthPx = widthPx,
            heightPx = heightPx,
            maxDimensionPx = maxDimensionPx,
        )
        return Size(Dimension.Pixels(targetW), Dimension.Pixels(targetH))
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        currentConstraints.value = constraints
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.place(0, 0)
        }
    }
}
