package com.cleangoal.app.core

import androidx.compose.ui.graphics.Color
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.theme.colorSchemeForPalette
import com.cleangoal.app.core.theme.deriveCleanGoalColors
import com.cleangoal.app.core.theme.toOledDarkScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemePaletteTest {

    @Test
    fun allPalettes_produceDistinctLightDarkAndOledSchemes() {
        val lightPrimaries = AppColorPalette.entries.map {
            colorSchemeForPalette(it, isDark = false, oledPureBlack = false).primary
        }.toSet()
        assertEquals(AppColorPalette.entries.size, lightPrimaries.size)

        AppColorPalette.entries.forEach { palette ->
            val standardDark = colorSchemeForPalette(palette, isDark = true, oledPureBlack = false)
            val oledDark = colorSchemeForPalette(palette, isDark = true, oledPureBlack = true)

            assertNotEquals(
                "Standard dark for $palette should not be pure black",
                Color.Black,
                standardDark.background,
            )
            assertEquals(Color.Black, oledDark.background)
            assertEquals(Color.Black, oledDark.surface)
            assertEquals(Color.Black, oledDark.surfaceContainerLowest)
            assertEquals(standardDark.primary, oledDark.primary)
        }
    }

    @Test
    fun toOledDarkScheme_preservesPrimaryAndForcesPureBlackCanvas() {
        val base = colorSchemeForPalette(
            palette = AppColorPalette.OCEAN_BLUE,
            isDark = true,
            oledPureBlack = false,
        )
        val oled = base.toOledDarkScheme()

        assertEquals(Color.Black, oled.background)
        assertEquals(Color.Black, oled.surface)
        assertEquals(Color.Black, oled.surfaceContainerLowest)
        assertEquals(base.primary, oled.primary)
        assertEquals(base.secondary, oled.secondary)
        assertEquals(base.tertiary, oled.tertiary)
    }

    @Test
    fun deriveCleanGoalColors_reflectsActiveSchemePrimaryAndGlassSurface() {
        val oceanLight = colorSchemeForPalette(AppColorPalette.OCEAN_BLUE, isDark = false, oledPureBlack = false)
        val oceanLightColors = deriveCleanGoalColors(oceanLight, isDark = false)
        assertEquals(oceanLight.primary, oceanLightColors.pitchGreen)
        assertEquals(oceanLight.outlineVariant, oceanLightColors.cardDivider)

        val crimsonOled = colorSchemeForPalette(AppColorPalette.CRIMSON_RED, isDark = true, oledPureBlack = true)
        val crimsonDarkColors = deriveCleanGoalColors(crimsonOled, isDark = true)
        assertEquals(crimsonOled.primary, crimsonDarkColors.pitchGreen)
        assertEquals(crimsonOled.surfaceContainerHigh.copy(alpha = 0.72f), crimsonDarkColors.glassSurface)
        assertEquals(crimsonOled.surfaceContainerHigh.copy(alpha = 0.92f), crimsonDarkColors.glassFallbackSurface)
    }

    @Test
    fun claudeWarmPalette_matchesWarmPaperLightAndWarmCharcoalDark() {
        val warmLight = colorSchemeForPalette(AppColorPalette.CLAUDE_WARM, isDark = false, oledPureBlack = false)
        assertEquals(Color(0xFFFAF9F5), warmLight.background)
        assertEquals(Color(0xFFC96442), warmLight.primary)

        val warmDark = colorSchemeForPalette(AppColorPalette.CLAUDE_WARM, isDark = true, oledPureBlack = false)
        assertEquals(Color(0xFF1C1B19), warmDark.background)
        assertEquals(Color(0xFFDE8364), warmDark.primary)
    }
}
