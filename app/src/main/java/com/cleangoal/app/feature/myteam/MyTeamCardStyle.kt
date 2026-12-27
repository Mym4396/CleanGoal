package com.cleangoal.app.feature.myteam

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.preferences.FeedCardStyle

/**
 * Pure style mapping for MyTeam card containers driven by [FeedCardStyle].
 *
 * The spec types and mapper functions in this object are free of Android runtime calls
 * so plain JVM unit tests can verify border, background, shape, padding and container rules
 * across SEAMLESS / GROUPED / FLOATING in light, dark and OLED schemes.
 */
object MyTeamCardStyle {

    /** Distinguishes full-width section/list containers from compact grid/horizontal tiles. */
    enum class Variant {
        SECTION,
        GRID_TILE,
    }

    /** How the outer container is structured. */
    enum class ContainerType {
        /** Flat borderless row with hairline divider (SEAMLESS section containers). */
        BORDERLESS_ROW,

        /** Rounded background Surface (GROUPED, FLOATING, and compact grid tiles). */
        SURFACE,
    }

    /** Semantic background fill, resolved against ColorScheme via [MyTeamCardStyleSpec.backgroundColor]. */
    enum class BackgroundRole {
        /** Transparent so the row sits directly on the page canvas. */
        CANVAS,

        /** colorScheme.surfaceContainerLow (used in both light and dark for GROUPED). */
        SURFACE_CONTAINER_LOW,

        /** colorScheme.surface. */
        SURFACE,
    }

    enum class BorderKind {
        NONE,
        OUTLINE_FAINT,
        PRIMARY,
    }

    /**
     * Pure specification consumed by [MyTeamCardContainer].
     *
     * Invariants guaranteed by [styleSpec]:
     * - SEAMLESS and GROUPED never produce an outlineVariant border (borderWidth == 0.dp and borderKind == NONE
     *   unless isSelected is true, where the primary highlight border is explicitly retained).
     * - FLOATING uses a faint outlineVariant border only when isDark == false (0.5.dp at alpha 0.35f);
     *   in dark/OLED FLOATING border is null (except selected primary border).
     */
    data class MyTeamCardStyleSpec(
        val feedCardStyle: FeedCardStyle,
        val variant: Variant,
        val isDark: Boolean,
        val isSelected: Boolean,
        val containerType: ContainerType,
        val cornerRadius: Dp,
        val borderKind: BorderKind,
        val borderWidth: Dp,
        val borderColorAlpha: Float,
        val backgroundRole: BackgroundRole,
        val selectedContainerAlpha: Float,
        val outerHorizontalPadding: Dp,
        val contentHorizontalPadding: Dp,
        val contentVerticalPadding: Dp,
        val showBottomDivider: Boolean,
        val dividerColorAlpha: Float,
        val dividerHorizontalPadding: Dp,
    ) {
        val hasBorder: Boolean
            get() = borderKind != BorderKind.NONE && borderWidth > 0.dp

        val usesSurfaceContainer: Boolean
            get() = containerType == ContainerType.SURFACE

        fun shape(): Shape = RoundedCornerShape(cornerRadius)

        /** Background color painted by the card Surface (CANVAS resolves to Transparent over page canvas). */
        fun backgroundColor(colorScheme: ColorScheme): Color = when {
            isSelected -> colorScheme.primaryContainer.copy(alpha = selectedContainerAlpha)
            backgroundRole == BackgroundRole.CANVAS -> Color.Transparent
            backgroundRole == BackgroundRole.SURFACE_CONTAINER_LOW -> colorScheme.surfaceContainerLow
            else -> colorScheme.surface
        }

        /** Resolved border color (outlineVariant at borderColorAlpha, or primary when selected); null if borderless. */
        fun borderColor(colorScheme: ColorScheme): Color? = when (borderKind) {
            BorderKind.NONE -> null
            BorderKind.PRIMARY -> colorScheme.primary
            BorderKind.OUTLINE_FAINT -> colorScheme.outlineVariant.copy(alpha = borderColorAlpha)
        }

        /** Exact BorderStroke passed to Surface; null whenever the spec says borderless. */
        fun borderStroke(colorScheme: ColorScheme): BorderStroke? {
            if (!hasBorder) return null
            val resolvedColor = borderColor(colorScheme) ?: return null
            return BorderStroke(borderWidth, resolvedColor)
        }

        fun dividerColor(colorScheme: ColorScheme): Color =
            colorScheme.outlineVariant.copy(alpha = dividerColorAlpha)
    }

    /**
     * Maps (FeedCardStyle, isDark, Variant, isSelected) -> [MyTeamCardStyleSpec].
     */
    fun styleSpec(
        style: FeedCardStyle,
        isDark: Boolean,
        variant: Variant = Variant.SECTION,
        isSelected: Boolean = false,
    ): MyTeamCardStyleSpec {
        val selectedContainerAlpha = if (isDark) 0.24f else 0.28f
        val contentHorizontalPadding = 16.dp
        val contentVerticalPadding = if (variant == Variant.SECTION) 14.dp else 10.dp

        return when (style) {
            FeedCardStyle.SEAMLESS -> {
                val isSection = variant == Variant.SECTION
                MyTeamCardStyleSpec(
                    feedCardStyle = style,
                    variant = variant,
                    isDark = isDark,
                    isSelected = isSelected,
                    containerType = if (isSection) ContainerType.BORDERLESS_ROW else ContainerType.SURFACE,
                    cornerRadius = when {
                        isSection -> 0.dp
                        else -> 12.dp
                    },
                    borderKind = if (isSelected) BorderKind.PRIMARY else BorderKind.NONE,
                    borderWidth = if (isSelected) 1.5.dp else 0.dp,
                    borderColorAlpha = if (isSelected) 1f else 0f,
                    backgroundRole = if (isSection) BackgroundRole.CANVAS else BackgroundRole.SURFACE_CONTAINER_LOW,
                    selectedContainerAlpha = selectedContainerAlpha,
                    outerHorizontalPadding = 0.dp,
                    contentHorizontalPadding = contentHorizontalPadding,
                    contentVerticalPadding = contentVerticalPadding,
                    showBottomDivider = isSection && !isSelected,
                    dividerColorAlpha = if (isDark) 0.50f else 0.65f,
                    dividerHorizontalPadding = 16.dp,
                )
            }

            FeedCardStyle.GROUPED -> {
                val isSection = variant == Variant.SECTION
                MyTeamCardStyleSpec(
                    feedCardStyle = style,
                    variant = variant,
                    isDark = isDark,
                    isSelected = isSelected,
                    containerType = ContainerType.SURFACE,
                    cornerRadius = 10.dp,
                    borderKind = if (isSelected) BorderKind.PRIMARY else BorderKind.NONE,
                    borderWidth = if (isSelected) 1.5.dp else 0.dp,
                    borderColorAlpha = if (isSelected) 1f else 0f,
                    backgroundRole = BackgroundRole.SURFACE_CONTAINER_LOW,
                    selectedContainerAlpha = selectedContainerAlpha,
                    outerHorizontalPadding = if (isSection) 12.dp else 0.dp,
                    contentHorizontalPadding = contentHorizontalPadding,
                    contentVerticalPadding = contentVerticalPadding,
                    showBottomDivider = false,
                    dividerColorAlpha = 0f,
                    dividerHorizontalPadding = 16.dp,
                )
            }

            FeedCardStyle.FLOATING -> {
                val isSection = variant == Variant.SECTION
                val useFaintBorder = !isDark
                MyTeamCardStyleSpec(
                    feedCardStyle = style,
                    variant = variant,
                    isDark = isDark,
                    isSelected = isSelected,
                    containerType = ContainerType.SURFACE,
                    cornerRadius = 16.dp,
                    borderKind = when {
                        isSelected -> BorderKind.PRIMARY
                        useFaintBorder -> BorderKind.OUTLINE_FAINT
                        else -> BorderKind.NONE
                    },
                    borderWidth = when {
                        isSelected -> 1.5.dp
                        useFaintBorder -> 0.5.dp
                        else -> 0.dp
                    },
                    borderColorAlpha = if (isSelected) 1f else if (useFaintBorder) 0.35f else 0f,
                    backgroundRole = if (isDark) BackgroundRole.SURFACE_CONTAINER_LOW else BackgroundRole.SURFACE,
                    selectedContainerAlpha = selectedContainerAlpha,
                    outerHorizontalPadding = if (isSection) 12.dp else 0.dp,
                    contentHorizontalPadding = contentHorizontalPadding,
                    contentVerticalPadding = contentVerticalPadding,
                    showBottomDivider = false,
                    dividerColorAlpha = 0f,
                    dividerHorizontalPadding = 16.dp,
                )
            }
        }
    }

    /** Effective background painted behind card text, compositing any translucent card fill over the page canvas. */
    fun effectiveBackgroundColor(spec: MyTeamCardStyleSpec, colorScheme: ColorScheme): Color {
        val cardBg = spec.backgroundColor(colorScheme)
        if (cardBg.alpha >= 1f) return cardBg
        val canvas = colorScheme.background
        val fgA = cardBg.alpha
        val outA = fgA + canvas.alpha * (1f - fgA)
        if (outA <= 0f) return canvas
        return Color(
            red = (cardBg.red * fgA + canvas.red * canvas.alpha * (1f - fgA)) / outA,
            green = (cardBg.green * fgA + canvas.green * canvas.alpha * (1f - fgA)) / outA,
            blue = (cardBg.blue * fgA + canvas.blue * canvas.alpha * (1f - fgA)) / outA,
            alpha = 1f,
        )
    }

    /** WCAG 2.x contrast ratio between two opaque colors. */
    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
    }

    private fun relativeLuminance(color: Color): Float {
        fun channel(c: Float): Float =
            if (c <= 0.04045f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        return 0.2126f * channel(color.red) +
            0.7152f * channel(color.green) +
            0.0722f * channel(color.blue)
    }
}

/**
 * Shared card container renderer driven purely by a [MyTeamCardStyle.MyTeamCardStyleSpec].
 * Preserves click callbacks while delegating shape, fill, border, outer padding and
 * SEAMLESS bottom hairline to the spec.
 */
@Composable
fun MyTeamCardContainer(
    spec: MyTeamCardStyle.MyTeamCardStyleSpec,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape: Shape = spec.shape()
    val backgroundColor: Color = spec.backgroundColor(colorScheme)
    val border: BorderStroke? = spec.borderStroke(colorScheme)
    val clickModifier: Modifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    if (spec.showBottomDivider) {
        Column(
            modifier = modifier
                .padding(horizontal = spec.outerHorizontalPadding)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Top,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .then(clickModifier),
                shape = shape,
                color = backgroundColor,
                border = border,
                content = content,
            )
            HorizontalDivider(
                thickness = 0.5.dp,
                color = spec.dividerColor(colorScheme),
                modifier = Modifier.padding(horizontal = spec.dividerHorizontalPadding),
            )
        }
    } else {
        Surface(
            modifier = modifier
                .padding(horizontal = spec.outerHorizontalPadding)
                .fillMaxWidth()
                .clip(shape)
                .then(clickModifier),
            shape = shape,
            color = backgroundColor,
            border = border,
            content = content,
        )
    }
}
