package com.cleangoal.app.feature.myteam

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.theme.colorSchemeForPalette
import com.cleangoal.app.core.theme.toOledDarkScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardStyleFixMyTeamCardStyleTest {

    private data class ThemedScheme(
        val label: String,
        val colorScheme: ColorScheme,
        val isDark: Boolean,
    )

    private fun allThemedSchemes(): List<ThemedScheme> {
        val result = mutableListOf<ThemedScheme>()
        AppColorPalette.entries.forEach { palette ->
            val light = colorSchemeForPalette(palette, isDark = false, oledPureBlack = false)
            val dark = colorSchemeForPalette(palette, isDark = true, oledPureBlack = false)
            val oled = colorSchemeForPalette(palette, isDark = true, oledPureBlack = true)
            result += ThemedScheme("palette=$palette/light", light, isDark = false)
            result += ThemedScheme("palette=$palette/dark", dark, isDark = true)
            result += ThemedScheme("palette=$palette/oled", oled, isDark = true)
            result += ThemedScheme("palette=$palette/darkToOled", dark.toOledDarkScheme(), isDark = true)
        }
        return result
    }

    @Test
    fun seamless_section_isBorderlessFlatRowWithHairlineDivider() {
        allThemedSchemes().forEach { themed ->
            val spec = MyTeamCardStyle.styleSpec(
                style = FeedCardStyle.SEAMLESS,
                isDark = themed.isDark,
                variant = MyTeamCardStyle.Variant.SECTION,
                isSelected = false,
            )

            assertEquals("${themed.label} container", MyTeamCardStyle.ContainerType.BORDERLESS_ROW, spec.containerType)
            assertFalse("${themed.label} usesSurfaceContainer", spec.usesSurfaceContainer)
            assertEquals("${themed.label} cornerRadius", 0.dp, spec.cornerRadius)
            assertEquals("${themed.label} borderKind", MyTeamCardStyle.BorderKind.NONE, spec.borderKind)
            assertEquals("${themed.label} borderWidth", 0.dp, spec.borderWidth)
            assertFalse("${themed.label} hasBorder", spec.hasBorder)
            assertNull("${themed.label} borderStroke", spec.borderStroke(themed.colorScheme))
            assertEquals("${themed.label} outerHorizontalPadding", 0.dp, spec.outerHorizontalPadding)
            assertEquals("${themed.label} backgroundRole", MyTeamCardStyle.BackgroundRole.CANVAS, spec.backgroundRole)
            assertEquals("${themed.label} canvas fill", Color.Transparent, spec.backgroundColor(themed.colorScheme))
            assertTrue("${themed.label} bottom divider shown", spec.showBottomDivider)
            assertTrue("${themed.label} divider alpha > 0", spec.dividerColorAlpha > 0f)
            assertTrue("${themed.label} divider subtle", spec.dividerColorAlpha < 1f)
            assertTrue("${themed.label} content horizontal padding", spec.contentHorizontalPadding >= 12.dp)
        }
    }

    @Test
    fun grouped_section_usesTenDpSurfaceContainerLowWithoutAnyBorder() {
        allThemedSchemes().forEach { themed ->
            val spec = MyTeamCardStyle.styleSpec(
                style = FeedCardStyle.GROUPED,
                isDark = themed.isDark,
                variant = MyTeamCardStyle.Variant.SECTION,
                isSelected = false,
            )

            assertEquals("${themed.label} container", MyTeamCardStyle.ContainerType.SURFACE, spec.containerType)
            assertTrue("${themed.label} usesSurfaceContainer", spec.usesSurfaceContainer)
            assertEquals("${themed.label} cornerRadius", 10.dp, spec.cornerRadius)
            assertEquals("${themed.label} borderKind", MyTeamCardStyle.BorderKind.NONE, spec.borderKind)
            assertEquals("${themed.label} borderWidth", 0.dp, spec.borderWidth)
            assertEquals("${themed.label} borderAlpha", 0f, spec.borderColorAlpha, 0f)
            assertFalse("${themed.label} hasBorder", spec.hasBorder)
            assertNull("${themed.label} must not draw border", spec.borderStroke(themed.colorScheme))
            assertEquals(
                "${themed.label} backgroundRole",
                MyTeamCardStyle.BackgroundRole.SURFACE_CONTAINER_LOW,
                spec.backgroundRole,
            )
            assertEquals(
                "${themed.label} surfaceContainerLow fill (light & dark)",
                themed.colorScheme.surfaceContainerLow,
                spec.backgroundColor(themed.colorScheme),
            )
            assertFalse("${themed.label} no bottom divider", spec.showBottomDivider)
        }
    }

    @Test
    fun floating_section_usesSixteenDpFaintLightBorderOnlyAndNoDarkBorder() {
        allThemedSchemes().forEach { themed ->
            val spec = MyTeamCardStyle.styleSpec(
                style = FeedCardStyle.FLOATING,
                isDark = themed.isDark,
                variant = MyTeamCardStyle.Variant.SECTION,
                isSelected = false,
            )

            assertEquals("${themed.label} container", MyTeamCardStyle.ContainerType.SURFACE, spec.containerType)
            assertEquals("${themed.label} cornerRadius", 16.dp, spec.cornerRadius)
            assertFalse("${themed.label} no bottom divider", spec.showBottomDivider)

            if (themed.isDark) {
                assertEquals("${themed.label} dark/OLED borderKind", MyTeamCardStyle.BorderKind.NONE, spec.borderKind)
                assertEquals("${themed.label} dark/OLED borderWidth", 0.dp, spec.borderWidth)
                assertNull("${themed.label} dark/OLED borderStroke must be null", spec.borderStroke(themed.colorScheme))
                assertEquals(
                    "${themed.label} dark background",
                    themed.colorScheme.surfaceContainerLow,
                    spec.backgroundColor(themed.colorScheme),
                )
            } else {
                assertEquals(
                    "${themed.label} light borderKind",
                    MyTeamCardStyle.BorderKind.OUTLINE_FAINT,
                    spec.borderKind,
                )
                assertEquals("${themed.label} light borderWidth", 0.5.dp, spec.borderWidth)
                assertEquals("${themed.label} light border alpha", 0.35f, spec.borderColorAlpha, 0.0001f)
                val border = spec.borderStroke(themed.colorScheme)
                assertNotNull("${themed.label} light borderStroke non-null", border)
                assertEquals(0.5.dp, border!!.width)
                assertEquals(0.35f, spec.borderColor(themed.colorScheme)!!.alpha, 1f / 255f)
                assertEquals(
                    "${themed.label} light background",
                    themed.colorScheme.surface,
                    spec.backgroundColor(themed.colorScheme),
                )
            }
        }
    }

    @Test
    fun gridTiles_keepClickableCardShapeAndHaveNoDarkBorderInSeamlessOrGrouped() {
        val lightSchemes = allThemedSchemes().filterNot { it.isDark }
        val darkSchemes = allThemedSchemes().filter { it.isDark }

        FeedCardStyle.entries.forEach { style ->
            allThemedSchemes().forEach { themed ->
                val unselected = MyTeamCardStyle.styleSpec(
                    style = style,
                    isDark = themed.isDark,
                    variant = MyTeamCardStyle.Variant.GRID_TILE,
                    isSelected = false,
                )
                // Grid tiles remain rounded, clickable card surfaces rather than full-width bare rows.
                assertEquals("${themed.label} $style tile container", MyTeamCardStyle.ContainerType.SURFACE, unselected.containerType)
                assertTrue("${themed.label} $style tile corner radius > 0", unselected.cornerRadius > 0.dp)
                assertFalse("${themed.label} $style tile divider", unselected.showBottomDivider)

                if (style == FeedCardStyle.SEAMLESS || style == FeedCardStyle.GROUPED) {
                    assertNull(
                        "${themed.label} $style tile must not have border",
                        unselected.borderStroke(themed.colorScheme),
                    )
                    assertEquals(0.dp, unselected.borderWidth)
                    // Tiles rely on background tonal separation from the page canvas instead of borders.
                    assertNotEquals(
                        "${themed.label} $style tile fill must differ from canvas",
                        themed.colorScheme.background,
                        unselected.backgroundColor(themed.colorScheme),
                    )
                }

                val selected = MyTeamCardStyle.styleSpec(
                    style = style,
                    isDark = themed.isDark,
                    variant = MyTeamCardStyle.Variant.GRID_TILE,
                    isSelected = true,
                )
                assertEquals("${themed.label} $style selected borderKind", MyTeamCardStyle.BorderKind.PRIMARY, selected.borderKind)
                assertEquals("${themed.label} $style selected borderWidth", 1.5.dp, selected.borderWidth)
                val selectedBorder = selected.borderStroke(themed.colorScheme)
                assertNotNull(selectedBorder)
                assertEquals(
                    "${themed.label} $style selected uses primary highlight border",
                    themed.colorScheme.primary,
                    selected.borderColor(themed.colorScheme),
                )
            }
        }

        // GRID_TILE in SEAMLESS/GROUPED never shows a border in either light or dark/OLED themes.
        (lightSchemes + darkSchemes).forEach { themed ->
            listOf(FeedCardStyle.SEAMLESS, FeedCardStyle.GROUPED).forEach { style ->
                val spec = MyTeamCardStyle.styleSpec(style, themed.isDark, MyTeamCardStyle.Variant.GRID_TILE, false)
                assertEquals(MyTeamCardStyle.BorderKind.NONE, spec.borderKind)
            }
        }
    }

    @Test
    fun searchResultSelection_keepsPrimaryHighlightBorderInEveryStyle() {
        allThemedSchemes().forEach { themed ->
            FeedCardStyle.entries.forEach { style ->
                val spec = MyTeamCardStyle.styleSpec(
                    style = style,
                    isDark = themed.isDark,
                    variant = MyTeamCardStyle.Variant.SECTION,
                    isSelected = true,
                )
                assertEquals("${themed.label} $style selected kind", MyTeamCardStyle.BorderKind.PRIMARY, spec.borderKind)
                assertEquals("${themed.label} $style selected width", 1.5.dp, spec.borderWidth)
                assertTrue("${themed.label} $style selected hasBorder", spec.hasBorder)
                assertEquals(
                    "${themed.label} $style selected border color",
                    themed.colorScheme.primary,
                    spec.borderColor(themed.colorScheme),
                )
            }
        }
    }

    @Test
    fun typographyAndBadgeColors_stayReadableAcrossLightDarkAndOled() {
        allThemedSchemes().forEach { themed ->
            val cs = themed.colorScheme
            val label = themed.label

            // Container / content color pairs used by badges, pills and buttons in MyTeam & TeamPicker.
            // onPrimary on primary is used by the 12dp non-text check icon (WCAG AA non-text >= 3.0).
            assertTrue("$label icon onPrimary on primary >= 3.0", MyTeamCardStyle.contrastRatio(cs.onPrimary, cs.primary) >= 3.0f)
            // Small text badges/pills use guaranteed container content color pairs (>= 4.5).
            assertTrue(
                "$label onPrimaryContainer on primaryContainer >= 4.5",
                MyTeamCardStyle.contrastRatio(cs.onPrimaryContainer, cs.primaryContainer) >= 4.5f,
            )
            assertTrue(
                "$label onSecondaryContainer on secondaryContainer >= 4.5",
                MyTeamCardStyle.contrastRatio(cs.onSecondaryContainer, cs.secondaryContainer) >= 4.5f,
            )
            assertTrue(
                "$label onTertiaryContainer on tertiaryContainer >= 4.5",
                MyTeamCardStyle.contrastRatio(cs.onTertiaryContainer, cs.tertiaryContainer) >= 4.5f,
            )

            MyTeamCardStyle.Variant.entries.forEach { variant ->
                FeedCardStyle.entries.forEach { style ->
                    listOf(false, true).forEach { selected ->
                        val spec = MyTeamCardStyle.styleSpec(style, themed.isDark, variant, selected)
                        val bg = MyTeamCardStyle.effectiveBackgroundColor(spec, cs)
                        val titleRatio = MyTeamCardStyle.contrastRatio(cs.onSurface, bg)
                        val metaRatio = MyTeamCardStyle.contrastRatio(cs.onSurfaceVariant, bg)
                        assertTrue(
                            "$label $style $variant selected=$selected onSurface contrast=$titleRatio",
                            titleRatio >= 4.5f,
                        )
                        assertTrue(
                            "$label $style $variant selected=$selected onSurfaceVariant contrast=$metaRatio",
                            metaRatio >= 4.5f,
                        )

                        if (style != FeedCardStyle.SEAMLESS || variant == MyTeamCardStyle.Variant.GRID_TILE) {
                            val primaryRatio = MyTeamCardStyle.contrastRatio(cs.primary, bg)
                            assertTrue(
                                "$label $style $variant primary accent on card contrast=$primaryRatio",
                                primaryRatio >= 3.0f,
                            )
                        }
                    }
                }
            }

            // Hero top gradient overlay over card background must not wash out headline or subtitle text.
            val heroGradientAlpha = if (themed.isDark) 0.16f else 0.08f
            val gradientTop = Color(
                red = cs.primary.red * heroGradientAlpha + cs.background.red * (1f - heroGradientAlpha),
                green = cs.primary.green * heroGradientAlpha + cs.background.green * (1f - heroGradientAlpha),
                blue = cs.primary.blue * heroGradientAlpha + cs.background.blue * (1f - heroGradientAlpha),
                alpha = 1f,
            )
            assertTrue(
                "$label hero gradient onSurface contrast",
                MyTeamCardStyle.contrastRatio(cs.onSurface, gradientTop) >= 4.5f,
            )
            assertTrue(
                "$label hero gradient onSurfaceVariant contrast",
                MyTeamCardStyle.contrastRatio(cs.onSurfaceVariant, gradientTop) >= 4.5f,
            )
        }
    }

    @Test
    fun borderlessDarkAndOledCards_haveLuminanceSeparationFromCanvas() {
        allThemedSchemes().filter { it.isDark }.forEach { themed ->
            val cs = themed.colorScheme
            val seamlessSpec = MyTeamCardStyle.styleSpec(FeedCardStyle.SEAMLESS, isDark = true)
            val floatingSpec = MyTeamCardStyle.styleSpec(FeedCardStyle.FLOATING, isDark = true)
            val groupedSpec = MyTeamCardStyle.styleSpec(FeedCardStyle.GROUPED, isDark = true)

            // SEAMLESS sits directly on canvas (transparent fill) with hairline divider, so no fill separation is needed.
            assertEquals(Color.Transparent, seamlessSpec.backgroundColor(cs))
            assertTrue(seamlessSpec.showBottomDivider)

            // Dark/OLED GROUPED and FLOATING rely on surfaceContainerLow tonal elevation instead of a border.
            assertTrue(
                "${themed.label} surfaceContainerLow must lift above canvas",
                cs.surfaceContainerLow.luminance() > cs.background.luminance(),
            )
            assertEquals(cs.surfaceContainerLow, groupedSpec.backgroundColor(cs))
            assertEquals(cs.surfaceContainerLow, floatingSpec.backgroundColor(cs))
        }
    }
}
