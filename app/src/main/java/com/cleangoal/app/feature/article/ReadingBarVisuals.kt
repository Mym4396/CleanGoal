package com.cleangoal.app.feature.article

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure visibility and backdrop/color math for the article reader's floating mini action bar.
 *
 * Kept free of composable and Android runtime calls so JVM unit tests can verify:
 * - the bar targets visible state whenever detail is loaded and scroll-visibility is on;
 * - its non-Haze backdrop layer always carries enough alpha to stay readable even if blur fails;
 * - icon and label colors keep WCAG contrast on top of both the scrim backdrop and Haze blur.
 */
object ReadingBarVisuals {
    /** Alpha of the always-present surface scrim painted under Haze (and alone below Android 12). */
    const val BackdropAlpha: Float = 0.93f

    /** Alpha of the Haze tint applied over blurred content, retaining visible frosted glass. */
    const val HazeTintAlpha: Float = 0.84f

    fun targetHideProgress(hasDetail: Boolean, isScrollBarVisible: Boolean): Float =
        if (hasDetail && isScrollBarVisible) 0f else 1f

    fun isBarMounted(hideProgress: Float): Boolean =
        !hideProgress.isNaN() && hideProgress < 0.995f

    fun barAlpha(hideProgress: Float): Float =
        (1f - hideProgress * 1.15f).coerceIn(0f, 1f)

    /** Opaque surface color used as Haze backgroundColor so the blurred layer itself is opaque. */
    fun surfaceBaseColor(colorScheme: ColorScheme): Color = colorScheme.surface

    /** Guaranteed scrim under Haze (or standalone on API < 31); alpha is always [BackdropAlpha]. */
    fun backdropColor(colorScheme: ColorScheme): Color =
        surfaceBaseColor(colorScheme).copy(alpha = BackdropAlpha)

    fun hazeTintColor(colorScheme: ColorScheme): Color =
        surfaceBaseColor(colorScheme).copy(alpha = HazeTintAlpha)

    /**
     * Fallback tint used only on Haze's scrim path (e.g. SDK 31 where blur is disabled by Haze).
     * Because it shares the exact surface hue with [backdropColor], stacking it over the backdrop
     * slightly lifts net opacity (~0.936) without shifting color.
     */
    fun hazeFallbackScrimColor(colorScheme: ColorScheme): Color =
        surfaceBaseColor(colorScheme).copy(alpha = 0.08f)

    fun actionContainerColor(colorScheme: ColorScheme, isActive: Boolean): Color =
        colorScheme.secondaryContainer.copy(alpha = if (isActive) 1f else 0f)

    fun actionContentColor(colorScheme: ColorScheme, isActive: Boolean): Color =
        if (isActive) colorScheme.onSecondaryContainer else colorScheme.onSurface

    /** Standard Porter-Duff SrcOver compositing of [foreground] onto [background]. */
    fun compositeOver(foreground: Color, background: Color): Color {
        val fa = foreground.alpha
        val ba = background.alpha
        val outAlpha = fa + ba * (1f - fa)
        if (outAlpha <= 0f) return Color.Transparent
        val r = (foreground.red * fa + background.red * ba * (1f - fa)) / outAlpha
        val g = (foreground.green * fa + background.green * ba * (1f - fa)) / outAlpha
        val b = (foreground.blue * fa + background.blue * ba * (1f - fa)) / outAlpha
        return Color(r, g, b, outAlpha)
    }

    /** WCAG 2.x contrast ratio between two opaque (already composited) colors. */
    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    private fun relativeLuminance(color: Color): Float {
        fun channel(c: Float): Float =
            if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * channel(color.red) +
            0.7152f * channel(color.green) +
            0.0722f * channel(color.blue)
    }
}
