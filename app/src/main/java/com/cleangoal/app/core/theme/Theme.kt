package com.cleangoal.app.core.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.preferences.ListDensity
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.ui.LocalDataSaverMode

val LocalArticleFontScale = staticCompositionLocalOf { 1.0f }
val LocalFeedCardStyle = staticCompositionLocalOf { FeedCardStyle.SEAMLESS }
val LocalListDensity = staticCompositionLocalOf { ListDensity.STANDARD }

val CleanGoalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun CleanGoalTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    colorPalette: AppColorPalette = AppColorPalette.CLAUDE_WARM,
    oledPureBlack: Boolean = false,
    feedCardStyle: FeedCardStyle = FeedCardStyle.SEAMLESS,
    listDensity: ListDensity = ListDensity.STANDARD,
    fontScale: Float = 1.0f,
    dataSaverNoImages: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.OLED_DARK -> true
    }

    val context = LocalContext.current
    val useDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = if (useDynamicColor) {
        val dynamicScheme = if (isDark) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
        if (isDark && oledPureBlack) dynamicScheme.toOledDarkScheme() else dynamicScheme
    } else {
        colorSchemeForPalette(
            palette = colorPalette,
            isDark = isDark,
            oledPureBlack = oledPureBlack,
        )
    }

    val cleanGoalColors = remember(colorScheme, isDark) {
        deriveCleanGoalColors(colorScheme = colorScheme, isDark = isDark)
    }
    val clampedScale = fontScale.coerceIn(0.85f, 1.45f)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(
        LocalCleanGoalColors provides cleanGoalColors,
        LocalArticleFontScale provides clampedScale,
        LocalFeedCardStyle provides feedCardStyle,
        LocalListDensity provides listDensity,
        LocalDataSaverMode provides dataSaverNoImages,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CleanGoalTypography,
            shapes = CleanGoalShapes,
            content = content,
        )
    }
}

object CleanGoalThemeDefaults {
    val colors: CleanGoalColors
        @Composable get() = LocalCleanGoalColors.current

    val articleFontScale: Float
        @Composable get() = LocalArticleFontScale.current
}
