package com.cleangoal.app.feature.article

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.theme.colorSchemeForPalette
import com.cleangoal.app.core.theme.toOledDarkScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingBarVisualsTest {

    private fun allSchemes(): List<Pair<String, ColorScheme>> {
        val schemes = mutableListOf<Pair<String, ColorScheme>>()
        AppColorPalette.entries.forEach { palette ->
            val light = colorSchemeForPalette(palette, isDark = false, oledPureBlack = false)
            val dark = colorSchemeForPalette(palette, isDark = true, oledPureBlack = false)
            val oled = colorSchemeForPalette(palette, isDark = true, oledPureBlack = true)
            schemes += "palette=$palette/light" to light
            schemes += "palette=$palette/dark" to dark
            schemes += "palette=$palette/oled" to oled
            schemes += "palette=$palette/darkToOled" to dark.toOledDarkScheme()
        }
        // Synthetic Monet/dynamic-color-like schemes with varied wallpaper hues (light & dark).
        val dynamicLight = colorSchemeForPalette(AppColorPalette.MONOCHROME, isDark = false, oledPureBlack = false)
            .copy(
                primary = Color(0xFF6750A4),
                onSurface = Color(0xFF1D1B20),
                surface = Color(0xFFFEF7FF),
                background = Color(0xFFFEF7FF),
                secondaryContainer = Color(0xFFE8DEF8),
                onSecondaryContainer = Color(0xFF1D192B),
            )
        val dynamicDark = colorSchemeForPalette(AppColorPalette.MONOCHROME, isDark = true, oledPureBlack = false)
            .copy(
                primary = Color(0xFFD0BCFF),
                onSurface = Color(0xFFE6E0E9),
                surface = Color(0xFF141218),
                background = Color(0xFF141218),
                secondaryContainer = Color(0xFF4A4458),
                onSecondaryContainer = Color(0xFFE8DEF8),
            )
        schemes += "dynamicLight" to dynamicLight
        schemes += "dynamicDark" to dynamicDark
        schemes += "dynamicDarkOled" to dynamicDark.toOledDarkScheme()
        return schemes
    }

    @Test
    fun backdropColor_alwaysKeepsReadableAlphaEvenIfHazeDrawsNothing() {
        allSchemes().forEach { (label, cs) ->
            val backdrop = ReadingBarVisuals.backdropColor(cs)
            assertTrue("$label backdrop alpha must be >= 0.88", backdrop.alpha >= 0.88f)
            assertTrue("$label backdrop alpha must stay translucent (<= 0.95)", backdrop.alpha <= 0.95f)
            // sRGB Color packs channels into 8-bit values, so alpha quantizes to multiples of 1/255.
            assertEquals(ReadingBarVisuals.BackdropAlpha, backdrop.alpha, 1f / 255f)

            // Even if Haze draws literally nothing and the window behind the bar were fully
            // transparent, the painted capsule background pixels themselves carry alpha >= 0.93.
            val paintedOverTransparentWindow = ReadingBarVisuals.compositeOver(backdrop, Color.Transparent)
            assertTrue(
                "$label painted bar alpha over empty window must be >= 0.88, got ${paintedOverTransparentWindow.alpha}",
                paintedOverTransparentWindow.alpha >= 0.88f,
            )

            // Scrim-only fallback (SDK 31) stacked on the backdrop keeps net alpha in readable range
            // and preserves the exact surface hue.
            val scrim = ReadingBarVisuals.hazeFallbackScrimColor(cs)
            val stackedScrim = ReadingBarVisuals.compositeOver(scrim, backdrop)
            assertTrue("$label stacked scrim alpha should be >= 0.88", stackedScrim.alpha >= 0.88f)
            assertTrue("$label stacked scrim alpha should be <= 0.95", stackedScrim.alpha <= 0.95f)
        }
    }

    @Test
    fun hazeStyleSurfaceBase_isOpaqueSoBlurLayerCoversUnderlyingContent() {
        allSchemes().forEach { (label, cs) ->
            val base = ReadingBarVisuals.surfaceBaseColor(cs)
            assertEquals("$label Haze backgroundColor must be opaque", 1f, base.alpha, 0.0f)
            assertEquals(cs.surface, base)
            assertEquals(ReadingBarVisuals.HazeTintAlpha, ReadingBarVisuals.hazeTintColor(cs).alpha, 1f / 255f)
        }
    }

    @Test
    fun actionContentColors_keepHighContrast_overScrimAndBlurredContent() {
        // Colors that could sit behind the capsule (black, white, mid-gray and saturated accents).
        val behindColors = listOf(
            Color.Black,
            Color.White,
            Color(0xFF808080),
            Color(0xFF111827),
            Color(0xFFF8FAFC),
            Color(0xFFD32F2F),
            Color(0xFF00894B),
            Color(0xFF1565C0),
            Color(0xFFFFD54F),
        )

        allSchemes().forEach { (label, cs) ->
            val inactiveContent = ReadingBarVisuals.actionContentColor(cs, isActive = false)
            val backdrop = ReadingBarVisuals.backdropColor(cs)
            val base = ReadingBarVisuals.surfaceBaseColor(cs)
            val tint = ReadingBarVisuals.hazeTintColor(cs)

            behindColors.forEach { behind ->
                // 1) Haze failed or did not draw: only our always-on backdrop covers `behind`.
                val scrimBg = ReadingBarVisuals.compositeOver(backdrop, behind)
                val scrimContrast = ReadingBarVisuals.contrastRatio(inactiveContent, scrimBg)
                assertTrue(
                    "$label inactive content over scrim backdrop ($behind) contrast=$scrimContrast < 7.0",
                    scrimContrast >= 7.0f,
                )

                // 2) Haze drew blurred content: opaque `base` + blurred content + `tint` layer.
                val blurLayerBeforeTint = ReadingBarVisuals.compositeOver(behind, base)
                val blurBg = ReadingBarVisuals.compositeOver(tint, blurLayerBeforeTint)
                val blurContrast = ReadingBarVisuals.contrastRatio(inactiveContent, blurBg)
                assertTrue(
                    "$label inactive content over simulated blur ($behind) contrast=$blurContrast < 7.0",
                    blurContrast >= 7.0f,
                )
            }

            // 3) Active state: onSecondaryContainer on opaque secondaryContainer pill.
            val activeContent = ReadingBarVisuals.actionContentColor(cs, isActive = true)
            val activeContainer = ReadingBarVisuals.actionContainerColor(cs, isActive = true)
            assertEquals("$label active container must be opaque", 1f, activeContainer.alpha, 0.0f)
            val activeContrast = ReadingBarVisuals.contrastRatio(activeContent, activeContainer)
            assertTrue("$label active pill contrast=$activeContrast < 4.5", activeContrast >= 4.5f)

            // 4) Active -> inactive cross-fade midpoint also stays >= 4.5 on both bar backgrounds.
            val inactiveContainer = ReadingBarVisuals.actionContainerColor(cs, isActive = false)
            assertEquals(0f, inactiveContainer.alpha, 0.0f)
            val surfaceBehindPill = ReadingBarVisuals.compositeOver(backdrop, Color.Black)
            listOf(0.0f, 0.25f, 0.5f, 0.75f, 1.0f).forEach { fraction ->
                val blendedFg = lerp(inactiveContent, activeContent, fraction)
                val blendedContainer = lerpColor(
                    from = cs.secondaryContainer,
                    to = cs.secondaryContainer,
                    alphaFraction = fraction,
                    behind = surfaceBehindPill,
                )
                val ratio = ReadingBarVisuals.contrastRatio(blendedFg, blendedContainer)
                assertTrue(
                    "$label cross-fade at $fraction contrast=$ratio < 4.5",
                    ratio >= 4.5f,
                )
            }
        }
    }

    @Test
    fun targetHideProgress_andAlpha_stayVisibleWheneverDetailLoadedAndScrollVisible() {
        // First entry while detail is loading: hidden target.
        assertEquals(1f, ReadingBarVisuals.targetHideProgress(hasDetail = false, isScrollBarVisible = true), 0f)
        // Detail loaded -> visible target.
        assertEquals(0f, ReadingBarVisuals.targetHideProgress(hasDetail = true, isScrollBarVisible = true), 0f)
        // User scrolls down -> hidden; scrolls back up -> visible again.
        assertEquals(1f, ReadingBarVisuals.targetHideProgress(hasDetail = true, isScrollBarVisible = false), 0f)
        assertEquals(0f, ReadingBarVisuals.targetHideProgress(hasDetail = true, isScrollBarVisible = true), 0f)

        // At rest (visible) the bar is mounted, translated to 0 and fully opaque at layer level.
        val restingProgress = ReadingBarVisuals.targetHideProgress(hasDetail = true, isScrollBarVisible = true)
        assertEquals(0f, restingProgress, 0f)
        assertTrue(ReadingBarVisuals.isBarMounted(restingProgress))
        assertEquals(1f, ReadingBarVisuals.barAlpha(restingProgress), 0.0001f)

        // Already-cached detail on re-entry starts animation at target 0f (fully visible immediately).
        assertEquals(1f, ReadingBarVisuals.barAlpha(restingProgress), 0.0001f)
    }

    @Test
    fun alphaCurve_isMonotonicBoundedAndNeverSticksAtZeroWhenVisible() {
        assertFalse(ReadingBarVisuals.isBarMounted(0.995f))
        assertFalse(ReadingBarVisuals.isBarMounted(1f))
        assertTrue(ReadingBarVisuals.isBarMounted(0.99f))

        var previousAlpha = 1f
        var progress = 0f
        while (progress <= 1.0001f) {
            val alpha = ReadingBarVisuals.barAlpha(progress)
            assertTrue("alpha must be in 0..1, got $alpha at $progress", alpha in 0f..1f)
            assertTrue("alpha must not increase while hiding: $alpha > $previousAlpha", alpha <= previousAlpha + 0.0001f)
            previousAlpha = alpha
            progress += 0.01f
        }
        assertEquals(0f, ReadingBarVisuals.barAlpha(1f), 0.0001f)
        // Spring overshoot below 0 never produces alpha > 1.
        assertEquals(1f, ReadingBarVisuals.barAlpha(-0.05f), 0.0001f)

        // On reveal, once the bar is mounted (hideProgress < 0.995), alpha grows linearly from
        // 0 (at progress = 1 / 1.15) up to full 1f at settled progress = 0f.
        assertEquals(0f, ReadingBarVisuals.barAlpha(0.995f), 0.0001f)
        assertEquals(0f, ReadingBarVisuals.barAlpha(1f / 1.15f), 0.0001f)
        assertTrue(ReadingBarVisuals.barAlpha(0.85f) > 0f)
        assertEquals(0.425f, ReadingBarVisuals.barAlpha(0.5f), 0.0001f)
    }

    private fun lerp(from: Color, to: Color, fraction: Float): Color = Color(
        red = from.red + (to.red - from.red) * fraction,
        green = from.green + (to.green - from.green) * fraction,
        blue = from.blue + (to.blue - from.blue) * fraction,
        alpha = 1f,
    )

    private fun lerpColor(from: Color, to: Color, alphaFraction: Float, behind: Color): Color {
        val solid = Color(
            red = from.red + (to.red - from.red) * alphaFraction,
            green = from.green + (to.green - from.green) * alphaFraction,
            blue = from.blue + (to.blue - from.blue) * alphaFraction,
            alpha = alphaFraction,
        )
        return ReadingBarVisuals.compositeOver(solid, behind)
    }
}
