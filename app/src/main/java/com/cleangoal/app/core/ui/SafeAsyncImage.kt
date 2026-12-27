package com.cleangoal.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.cleangoal.app.R
import com.cleangoal.app.core.network.ImageLoadingPolicy

/**
 * When true, non-essential remote images (news thumbnails, article images) show a lightweight
 * tap-to-load placeholder to conserve mobile data. Essential tiny crests can pass bypassDataSaver = true.
 */
val LocalDataSaverMode = staticCompositionLocalOf { false }

/**
 * @param isGif Explicit hint that [url] is an animated GIF. When false, URLs ending in `.gif`
 * (or using `format=gif` directives) are still detected automatically. Only GIF requests get a
 * bounded decode size cap; static images keep layout-constraint sizing so high-res images stay sharp.
 * @param placeholderUrl Optional lightweight preview URL (e.g. server-precompressed `data-src`)
 * rendered with a non-subcompose [AsyncImage] while [url] is loading. Falls back to the plain
 * [placeholderColor] box when null or blank.
 */
@Composable
fun SafeAsyncImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    bypassDataSaver: Boolean = false,
    showDataSaverLabel: Boolean = false,
    placeholderColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    isGif: Boolean = false,
    placeholderUrl: String? = null,
) {
    val isDataSaver = LocalDataSaverMode.current && !bypassDataSaver
    var userRevealed by remember(url) { mutableStateOf(false) }

    if (url.isNullOrBlank()) {
        ImageFallbackBox(
            modifier = modifier,
            backgroundColor = placeholderColor,
            isBroken = false,
        )
        return
    }

    if (isDataSaver && !userRevealed) {
        Box(
            modifier = modifier
                .background(placeholderColor)
                .clickable { userRevealed = true }
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                if (showDataSaverLabel) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.data_saver_image_placeholder),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        return
    }

    val normalizedUrl = remember(url) {
        ImageLoadingPolicy.normalizeImageUrl(url)
    }
    val treatAsGif = remember(normalizedUrl, isGif) {
        ImageLoadingPolicy.shouldOptimizeAsGif(normalizedUrl, isGif)
    }

    val context = LocalContext.current
    // Unconditional remember keeps Compose slot positions stable across recompositions and ensures
    // the same SizeResolver / ImageRequest identity is reused so GIF playback is not restarted.
    val gifSizeResolver = remember { GifBoundedSizeResolver() }
    val request = remember(normalizedUrl, context, treatAsGif, gifSizeResolver) {
        ImageRequest.Builder(context)
            .data(normalizedUrl)
            .crossfade(false)
            .apply {
                if (treatAsGif) {
                    size(gifSizeResolver)
                    precision(Precision.INEXACT)
                }
            }
            .build()
    }
    val imageModifier = remember(modifier, treatAsGif, gifSizeResolver) {
        if (treatAsGif) modifier.then(gifSizeResolver) else modifier
    }

    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = imageModifier,
        contentScale = contentScale,
        loading = {
            val preview = placeholderUrl
            if (!preview.isNullOrBlank()) {
                LoadingPreviewImage(
                    previewUrl = preview,
                    contentScale = contentScale,
                    backgroundColor = placeholderColor,
                )
            } else {
                // Static low-cost placeholder instead of an infinite shimmer animation per loading
                // image. Also honors placeholderColor (e.g. Color.Transparent in fullscreen gallery).
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(placeholderColor),
                )
            }
        },
        error = {
            ImageFallbackBox(
                modifier = Modifier.fillMaxSize(),
                backgroundColor = placeholderColor,
                isBroken = true,
            )
        },
    )
}

/**
 * Lightweight non-subcompose preview shown while the main image loads.
 * Isolated [remember] keys on [previewUrl] keep the [ImageRequest] identity stable across parent
 * recompositions so an in-flight preview download is never cancelled and restarted.
 */
@Composable
private fun LoadingPreviewImage(
    previewUrl: String,
    contentScale: ContentScale,
    backgroundColor: Color,
) {
    val context = LocalContext.current
    val normalizedPreviewUrl = remember(previewUrl) {
        ImageLoadingPolicy.normalizeImageUrl(previewUrl)
    }
    val previewRequest = remember(normalizedPreviewUrl, context) {
        ImageRequest.Builder(context)
            .data(normalizedPreviewUrl)
            .crossfade(false)
            .build()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor),
    ) {
        AsyncImage(
            model = previewRequest,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
        )
        // While preview is shown during full-resolution/GIF download, make the ongoing load visible.
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.6f),
        ) {
            Text(
                text = "原图加载中…",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ImageFallbackBox(
    modifier: Modifier,
    backgroundColor: Color,
    isBroken: Boolean,
) {
    Box(
        modifier = modifier.background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isBroken) Icons.Outlined.BrokenImage else Icons.Outlined.Image,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(22.dp),
        )
    }
}
