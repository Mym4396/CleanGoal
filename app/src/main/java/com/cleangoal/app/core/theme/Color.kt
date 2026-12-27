package com.cleangoal.app.core.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.cleangoal.app.core.preferences.AppColorPalette

// Pitch Emerald palette
val PitchEmeraldLight = Color(0xFF00894B)
val PitchEmeraldDark = Color(0xFF2DD484)
val PitchEmeraldContainerLight = Color(0xFFB7F3CE)
val PitchEmeraldOnContainerLight = Color(0xFF002110)
val PitchEmeraldContainerDark = Color(0xFF00522B)
val PitchEmeraldOnContainerDark = Color(0xFFB7F3CE)

// Semantic football domain accents
val LiveRed = Color(0xFFE53935)
val UclBlue = Color(0xFF1E88E5)
val UelOrange = Color(0xFFFB8C00)
val RelegationRed = Color(0xFFD32F2F)
val YellowCard = Color(0xFFFBC02D)

// 1. Claude Warm Paper & Terracotta palette (暖纸陶土 · Claude 暖白 / 暖黑)
private val ClaudeWarmLightColorScheme = lightColorScheme(
    primary = Color(0xFFC96442),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF5DDD4),
    onPrimaryContainer = Color(0xFF3E190C),
    secondary = Color(0xFF6B655B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECE7DD),
    onSecondaryContainer = Color(0xFF24211C),
    tertiary = Color(0xFF5D766B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE7E2),
    onTertiaryContainer = Color(0xFF15251E),
    error = Color(0xFFBA3A2A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD4),
    onErrorContainer = Color(0xFF410802),
    background = Color(0xFFFAF9F5),
    onBackground = Color(0xFF1F1E1C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F1E1C),
    surfaceVariant = Color(0xFFEFEDE5),
    onSurfaceVariant = Color(0xFF6B6860),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F1EA),
    surfaceContainer = Color(0xFFECE9E0),
    surfaceContainerHigh = Color(0xFFE5E1D6),
    surfaceContainerHighest = Color(0xFFDDD8CC),
    outline = Color(0xFFC9C4B8),
    outlineVariant = Color(0xFFE6E2D8),
    inverseSurface = Color(0xFF2C2A27),
    inverseOnSurface = Color(0xFFF6F4EE),
    inversePrimary = Color(0xFFDE8364),
    scrim = Color(0xFF000000),
)

private val ClaudeWarmDarkColorScheme = darkColorScheme(
    primary = Color(0xFFDE8364),
    onPrimary = Color(0xFF3C1609),
    primaryContainer = Color(0xFF5D3426),
    onPrimaryContainer = Color(0xFFF7DFD6),
    secondary = Color(0xFFC8C2B8),
    onSecondary = Color(0xFF312E28),
    secondaryContainer = Color(0xFF413D36),
    onSecondaryContainer = Color(0xFFEAE5DC),
    tertiary = Color(0xFF9CB8AA),
    onTertiary = Color(0xFF162C22),
    tertiaryContainer = Color(0xFF2D463B),
    onTertiaryContainer = Color(0xFFDCE7E2),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF690F05),
    errorContainer = Color(0xFF8C2518),
    onErrorContainer = Color(0xFFFFDAD4),
    background = Color(0xFF1C1B19),
    onBackground = Color(0xFFECEAE4),
    surface = Color(0xFF1C1B19),
    onSurface = Color(0xFFECEAE4),
    surfaceVariant = Color(0xFF2C2A27),
    onSurfaceVariant = Color(0xFFA4A096),
    surfaceContainerLowest = Color(0xFF161513),
    surfaceContainerLow = Color(0xFF252421),
    surfaceContainer = Color(0xFF2C2A27),
    surfaceContainerHigh = Color(0xFF35332F),
    surfaceContainerHighest = Color(0xFF3F3D38),
    outline = Color(0xFF524F49),
    outlineVariant = Color(0xFF34322E),
    inverseSurface = Color(0xFFECEAE4),
    inverseOnSurface = Color(0xFF252421),
    inversePrimary = Color(0xFFC96442),
    scrim = Color(0xFF000000),
)

// 2. Pitch Emerald palette (球场翡翠)
val CleanGoalLightColorScheme = lightColorScheme(
    primary = PitchEmeraldLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = PitchEmeraldContainerLight,
    onPrimaryContainer = PitchEmeraldOnContainerLight,
    secondary = Color(0xFF4D6356),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0E8D8),
    onSecondaryContainer = Color(0xFF0A1F15),
    tertiary = Color(0xFF1E6E9E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDE5FF),
    onTertiaryContainer = Color(0xFF001E31),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5F7F6),
    onBackground = Color(0xFF111815),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111815),
    surfaceVariant = Color(0xFFE9F0EC),
    onSurfaceVariant = Color(0xFF48564F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4F2),
    surfaceContainer = Color(0xFFE9EFEA),
    surfaceContainerHigh = Color(0xFFE1E8E4),
    surfaceContainerHighest = Color(0xFFD8E1DC),
    outline = Color(0xFFBAC7C0),
    outlineVariant = Color(0xFFDCE4DF),
    inverseSurface = Color(0xFF1E2622),
    inverseOnSurface = Color(0xFFEFF4F1),
    inversePrimary = PitchEmeraldDark,
    scrim = Color(0xFF000000),
)

private val PitchEmeraldDarkColorScheme = darkColorScheme(
    primary = PitchEmeraldDark,
    onPrimary = Color(0xFF00391D),
    primaryContainer = PitchEmeraldContainerDark,
    onPrimaryContainer = PitchEmeraldOnContainerDark,
    secondary = Color(0xFFB4CCBC),
    onSecondary = Color(0xFF203529),
    secondaryContainer = Color(0xFF364B3F),
    onSecondaryContainer = Color(0xFFD0E8D8),
    tertiary = Color(0xFF8CCBFF),
    onTertiary = Color(0xFF00344F),
    tertiaryContainer = Color(0xFF004B70),
    onTertiaryContainer = Color(0xFFCDE5FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF131916),
    onBackground = Color(0xFFE2EAE5),
    surface = Color(0xFF131916),
    onSurface = Color(0xFFE2EAE5),
    surfaceVariant = Color(0xFF1F2823),
    onSurfaceVariant = Color(0xFFA0B0A7),
    surfaceContainerLowest = Color(0xFF0D120F),
    surfaceContainerLow = Color(0xFF1B231F),
    surfaceContainer = Color(0xFF222B26),
    surfaceContainerHigh = Color(0xFF2B3530),
    surfaceContainerHighest = Color(0xFF34403A),
    outline = Color(0xFF42514A),
    outlineVariant = Color(0xFF2A3530),
    inverseSurface = Color(0xFFE2EAE5),
    inverseOnSurface = Color(0xFF1A221E),
    inversePrimary = PitchEmeraldLight,
    scrim = Color(0xFF000000),
)

/** True OLED dark scheme with pure black background and subtle dark emerald-tinted surface steps. */
val CleanGoalOledDarkColorScheme = darkColorScheme(
    primary = PitchEmeraldDark,
    onPrimary = Color(0xFF00391D),
    primaryContainer = PitchEmeraldContainerDark,
    onPrimaryContainer = PitchEmeraldOnContainerDark,
    secondary = Color(0xFFB4CCBC),
    onSecondary = Color(0xFF203529),
    secondaryContainer = Color(0xFF364B3F),
    onSecondaryContainer = Color(0xFFD0E8D8),
    tertiary = Color(0xFF8CCBFF),
    onTertiary = Color(0xFF00344F),
    tertiaryContainer = Color(0xFF004B70),
    onTertiaryContainer = Color(0xFFCDE5FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEBF2EE),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFEBF2EE),
    surfaceVariant = Color(0xFF141A18),
    onSurfaceVariant = Color(0xFF9AA9A1),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF111614),
    surfaceContainer = Color(0xFF181F1C),
    surfaceContainerHigh = Color(0xFF202825),
    surfaceContainerHighest = Color(0xFF28322E),
    outline = Color(0xFF3B4943),
    outlineVariant = Color(0xFF222B27),
    inverseSurface = Color(0xFFEBF2EE),
    inverseOnSurface = Color(0xFF141A18),
    inversePrimary = PitchEmeraldLight,
    scrim = Color(0xFF000000),
)

// 3. Morandi Sage palette (雾感苔绿)
private val MorandiSageLightColorScheme = lightColorScheme(
    primary = Color(0xFF5D7A6E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E5DE),
    onPrimaryContainer = Color(0xFF162820),
    secondary = Color(0xFF636B66),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E8E5),
    onSecondaryContainer = Color(0xFF1D231F),
    tertiary = Color(0xFF7B7364),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDE8DF),
    onTertiaryContainer = Color(0xFF28231B),
    background = Color(0xFFF6F7F5),
    onBackground = Color(0xFF1B1F1D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1F1D),
    surfaceVariant = Color(0xFFEAEDE9),
    onSurfaceVariant = Color(0xFF5C6560),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF2EE),
    surfaceContainer = Color(0xFFE9ECE8),
    surfaceContainerHigh = Color(0xFFE2E6E1),
    surfaceContainerHighest = Color(0xFFDADFD9),
    outline = Color(0xFFBCC4BE),
    outlineVariant = Color(0xFFDDE2DD),
    inverseSurface = Color(0xFF282D2A),
    inverseOnSurface = Color(0xFFF0F3F0),
    inversePrimary = Color(0xFF9AB8AA),
    scrim = Color(0xFF000000),
)

private val MorandiSageDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9AB8AA),
    onPrimary = Color(0xFF162A22),
    primaryContainer = Color(0xFF334A40),
    onPrimaryContainer = Color(0xFFD6E5DE),
    secondary = Color(0xFFB7C2BC),
    onSecondary = Color(0xFF242E29),
    secondaryContainer = Color(0xFF35403A),
    onSecondaryContainer = Color(0xFFE3E8E5),
    tertiary = Color(0xFFCBBFA9),
    onTertiary = Color(0xFF30281B),
    tertiaryContainer = Color(0xFF473F31),
    onTertiaryContainer = Color(0xFFEDE8DF),
    background = Color(0xFF171B19),
    onBackground = Color(0xFFE4E8E5),
    surface = Color(0xFF171B19),
    onSurface = Color(0xFFE4E8E5),
    surfaceVariant = Color(0xFF242A27),
    onSurfaceVariant = Color(0xFF9EA7A2),
    surfaceContainerLowest = Color(0xFF111513),
    surfaceContainerLow = Color(0xFF1F2421),
    surfaceContainer = Color(0xFF262C29),
    surfaceContainerHigh = Color(0xFF2E3531),
    surfaceContainerHighest = Color(0xFF373F3A),
    outline = Color(0xFF4A534E),
    outlineVariant = Color(0xFF2E3531),
    inverseSurface = Color(0xFFE4E8E5),
    inverseOnSurface = Color(0xFF1F2421),
    inversePrimary = Color(0xFF5D7A6E),
    scrim = Color(0xFF000000),
)

// 4. Ocean Blue palette (深海蓝月)
private val OceanBlueLightColorScheme = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4E4FF),
    onPrimaryContainer = Color(0xFF001C3A),
    secondary = Color(0xFF4A607A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E4F7),
    onSecondaryContainer = Color(0xFF0A1D31),
    tertiary = Color(0xFF00796B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB2DFDB),
    onTertiaryContainer = Color(0xFF00201C),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF101620),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101620),
    surfaceVariant = Color(0xFFE6ECF4),
    onSurfaceVariant = Color(0xFF455264),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECF1F8),
    surfaceContainer = Color(0xFFE5ECF4),
    surfaceContainerHigh = Color(0xFFDCE4EF),
    surfaceContainerHighest = Color(0xFFD3DCE8),
    outline = Color(0xFFB7C2D1),
    outlineVariant = Color(0xFFD8E0EC),
    inverseSurface = Color(0xFF1D2430),
    inverseOnSurface = Color(0xFFEDF1F7),
    inversePrimary = Color(0xFF7CB6FF),
    scrim = Color(0xFF000000),
)

private val OceanBlueDarkColorScheme = darkColorScheme(
    primary = Color(0xFF7CB6FF),
    onPrimary = Color(0xFF00315E),
    primaryContainer = Color(0xFF0B4685),
    onPrimaryContainer = Color(0xFFD4E4FF),
    secondary = Color(0xFFB6C8DF),
    onSecondary = Color(0xFF1E3249),
    secondaryContainer = Color(0xFF334962),
    onSecondaryContainer = Color(0xFFD6E4F7),
    tertiary = Color(0xFF78D6C9),
    onTertiary = Color(0xFF003731),
    tertiaryContainer = Color(0xFF005048),
    onTertiaryContainer = Color(0xFFB2DFDB),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF131822),
    onBackground = Color(0xFFE2E8F2),
    surface = Color(0xFF131822),
    onSurface = Color(0xFFE2E8F2),
    surfaceVariant = Color(0xFF1F2735),
    onSurfaceVariant = Color(0xFF9EADC2),
    surfaceContainerLowest = Color(0xFF0D1119),
    surfaceContainerLow = Color(0xFF1B222F),
    surfaceContainer = Color(0xFF222A39),
    surfaceContainerHigh = Color(0xFF2B3445),
    surfaceContainerHighest = Color(0xFF343F52),
    outline = Color(0xFF425064),
    outlineVariant = Color(0xFF2B3547),
    inverseSurface = Color(0xFFE2E8F2),
    inverseOnSurface = Color(0xFF1A222E),
    inversePrimary = Color(0xFF1565C0),
    scrim = Color(0xFF000000),
)

// 5. Nord Slate palette (北欧暮蓝)
private val NordSlateLightColorScheme = lightColorScheme(
    primary = Color(0xFF5E81AC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E3F0),
    onPrimaryContainer = Color(0xFF17273A),
    secondary = Color(0xFF5F6C7B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E7ED),
    onSecondaryContainer = Color(0xFF1E252D),
    tertiary = Color(0xFF6C8A99),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE7EC),
    onTertiaryContainer = Color(0xFF182A33),
    background = Color(0xFFF5F6F9),
    onBackground = Color(0xFF1F242B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F242B),
    surfaceVariant = Color(0xFFE9ECF1),
    onSurfaceVariant = Color(0xFF5B636E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECEFF4),
    surfaceContainer = Color(0xFFE5E9F0),
    surfaceContainerHigh = Color(0xFFDCE2EB),
    surfaceContainerHighest = Color(0xFFD3DAE5),
    outline = Color(0xFFBAC2CE),
    outlineVariant = Color(0xFFDBE0E8),
    inverseSurface = Color(0xFF2E3440),
    inverseOnSurface = Color(0xFFECEFF4),
    inversePrimary = Color(0xFF93B3D9),
    scrim = Color(0xFF000000),
)

private val NordSlateDarkColorScheme = darkColorScheme(
    primary = Color(0xFF93B3D9),
    onPrimary = Color(0xFF152940),
    primaryContainer = Color(0xFF334966),
    onPrimaryContainer = Color(0xFFD9E3F0),
    secondary = Color(0xFFB8C2CE),
    onSecondary = Color(0xFF272F38),
    secondaryContainer = Color(0xFF3A434F),
    onSecondaryContainer = Color(0xFFE2E7ED),
    tertiary = Color(0xFF95B8C7),
    onTertiary = Color(0xFF182C35),
    tertiaryContainer = Color(0xFF314B56),
    onTertiaryContainer = Color(0xFFDCE7EC),
    background = Color(0xFF1B2028),
    onBackground = Color(0xFFE5E9F0),
    surface = Color(0xFF1B2028),
    onSurface = Color(0xFFE5E9F0),
    surfaceVariant = Color(0xFF262D38),
    onSurfaceVariant = Color(0xFFA2ACB9),
    surfaceContainerLowest = Color(0xFF14181F),
    surfaceContainerLow = Color(0xFF232934),
    surfaceContainer = Color(0xFF2A313E),
    surfaceContainerHigh = Color(0xFF323A49),
    surfaceContainerHighest = Color(0xFF3B4455),
    outline = Color(0xFF4C566A),
    outlineVariant = Color(0xFF313946),
    inverseSurface = Color(0xFFE5E9F0),
    inverseOnSurface = Color(0xFF232934),
    inversePrimary = Color(0xFF5E81AC),
    scrim = Color(0xFF000000),
)

// 6. Crimson Red palette (红魔炙热)
private val CrimsonRedLightColorScheme = lightColorScheme(
    primary = Color(0xFFC62828),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFF735654),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFADBD8),
    onSecondaryContainer = Color(0xFF2B1413),
    tertiary = Color(0xFF8C6200),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE0A0),
    onTertiaryContainer = Color(0xFF2D1C00),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFAF5F5),
    onBackground = Color(0xFF1E1313),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E1313),
    surfaceVariant = Color(0xFFF3E7E6),
    onSurfaceVariant = Color(0xFF624D4C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4ECEB),
    surfaceContainer = Color(0xFFEDE4E3),
    surfaceContainerHigh = Color(0xFFE5DCDA),
    surfaceContainerHighest = Color(0xFFDDD3D1),
    outline = Color(0xFFCEBEBC),
    outlineVariant = Color(0xFFE6DCDA),
    inverseSurface = Color(0xFF2B2020),
    inverseOnSurface = Color(0xFFF6EEED),
    inversePrimary = Color(0xFFFF8A80),
    scrim = Color(0xFF000000),
)

private val CrimsonRedDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF8A80),
    onPrimary = Color(0xFF640005),
    primaryContainer = Color(0xFF8E1418),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFE1BCBA),
    onSecondary = Color(0xFF422928),
    secondaryContainer = Color(0xFF5A3F3E),
    onSecondaryContainer = Color(0xFFFADBD8),
    tertiary = Color(0xFFF4C56A),
    onTertiary = Color(0xFF473000),
    tertiaryContainer = Color(0xFF674700),
    onTertiaryContainer = Color(0xFFFFE0A0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF1C1414),
    onBackground = Color(0xFFF0E3E2),
    surface = Color(0xFF1C1414),
    onSurface = Color(0xFFF0E3E2),
    surfaceVariant = Color(0xFF2B2020),
    onSurfaceVariant = Color(0xFFC2AAA8),
    surfaceContainerLowest = Color(0xFF140E0E),
    surfaceContainerLow = Color(0xFF251C1C),
    surfaceContainer = Color(0xFF2D2222),
    surfaceContainerHigh = Color(0xFF362A2A),
    surfaceContainerHighest = Color(0xFF403333),
    outline = Color(0xFF5E4A49),
    outlineVariant = Color(0xFF3A2B2B),
    inverseSurface = Color(0xFFF0E3E2),
    inverseOnSurface = Color(0xFF251B1B),
    inversePrimary = Color(0xFFC62828),
    scrim = Color(0xFF000000),
)

// 7. Rose Ink palette (雾玫墨灰)
private val RoseInkLightColorScheme = lightColorScheme(
    primary = Color(0xFFB06772),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF3DDE0),
    onPrimaryContainer = Color(0xFF3B1A20),
    secondary = Color(0xFF6F6366),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDE5E7),
    onSecondaryContainer = Color(0xFF251E20),
    tertiary = Color(0xFF7D6B82),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDE4F0),
    onTertiaryContainer = Color(0xFF261B29),
    background = Color(0xFFFAF7F7),
    onBackground = Color(0xFF221D1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF221D1E),
    surfaceVariant = Color(0xFFF0E9EA),
    onSurfaceVariant = Color(0xFF675D5F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3EDEE),
    surfaceContainer = Color(0xFFECE5E6),
    surfaceContainerHigh = Color(0xFFE5DDE0),
    surfaceContainerHighest = Color(0xFFDDD4D7),
    outline = Color(0xFFC9BDC0),
    outlineVariant = Color(0xFFE6DFE0),
    inverseSurface = Color(0xFF30292B),
    inverseOnSurface = Color(0xFFF5F0F1),
    inversePrimary = Color(0xFFDDA1AA),
    scrim = Color(0xFF000000),
)

private val RoseInkDarkColorScheme = darkColorScheme(
    primary = Color(0xFFDDA1AA),
    onPrimary = Color(0xFF421C22),
    primaryContainer = Color(0xFF63323A),
    onPrimaryContainer = Color(0xFFF3DDE0),
    secondary = Color(0xFFC8BCBF),
    onSecondary = Color(0xFF2F2729),
    secondaryContainer = Color(0xFF42383B),
    onSecondaryContainer = Color(0xFFEDE5E7),
    tertiary = Color(0xFFC8B4CE),
    onTertiary = Color(0xFF2F2134),
    tertiaryContainer = Color(0xFF46354B),
    onTertiaryContainer = Color(0xFFEDE4F0),
    background = Color(0xFF1C1819),
    onBackground = Color(0xFFEDE6E7),
    surface = Color(0xFF1C1819),
    onSurface = Color(0xFFEDE6E7),
    surfaceVariant = Color(0xFF2A2426),
    onSurfaceVariant = Color(0xFFB0A3A6),
    surfaceContainerLowest = Color(0xFF151213),
    surfaceContainerLow = Color(0xFF252022),
    surfaceContainer = Color(0xFF2D2729),
    surfaceContainerHigh = Color(0xFF362F32),
    surfaceContainerHighest = Color(0xFF40383B),
    outline = Color(0xFF564B4E),
    outlineVariant = Color(0xFF362F31),
    inverseSurface = Color(0xFFEDE6E7),
    inverseOnSurface = Color(0xFF252022),
    inversePrimary = Color(0xFFB06772),
    scrim = Color(0xFF000000),
)

// 8. Royal Gold palette (银河鎏金)
private val RoyalGoldLightColorScheme = lightColorScheme(
    primary = Color(0xFF9A6B00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE4A8),
    onPrimaryContainer = Color(0xFF301F00),
    secondary = Color(0xFF685B40),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF0E1C1),
    onSecondaryContainer = Color(0xFF231B08),
    tertiary = Color(0xFF42598C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6E2FF),
    onTertiaryContainer = Color(0xFF001843),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFAF7F0),
    onBackground = Color(0xFF1D1A12),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D1A12),
    surfaceVariant = Color(0xFFF2ECE0),
    onSurfaceVariant = Color(0xFF5C5546),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3EFE6),
    surfaceContainer = Color(0xFFECE6DC),
    surfaceContainerHigh = Color(0xFFE5DED2),
    surfaceContainerHighest = Color(0xFFDDD5C8),
    outline = Color(0xFFCBC1AE),
    outlineVariant = Color(0xFFE3DBCB),
    inverseSurface = Color(0xFF29251D),
    inverseOnSurface = Color(0xFFF4EFE6),
    inversePrimary = Color(0xFFF2C14E),
    scrim = Color(0xFF000000),
)

private val RoyalGoldDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF2C14E),
    onPrimary = Color(0xFF462F00),
    primaryContainer = Color(0xFF6A4800),
    onPrimaryContainer = Color(0xFFFFE4A8),
    secondary = Color(0xFFD4C4A5),
    onSecondary = Color(0xFF392F17),
    secondaryContainer = Color(0xFF50452C),
    onSecondaryContainer = Color(0xFFF0E1C1),
    tertiary = Color(0xFFA9C3FA),
    onTertiary = Color(0xFF112C5D),
    tertiaryContainer = Color(0xFF2A4273),
    onTertiaryContainer = Color(0xFFD6E2FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF1B1812),
    onBackground = Color(0xFFEDE7DC),
    surface = Color(0xFF1B1812),
    onSurface = Color(0xFFEDE7DC),
    surfaceVariant = Color(0xFF29241B),
    onSurfaceVariant = Color(0xFFBDB3A1),
    surfaceContainerLowest = Color(0xFF14120D),
    surfaceContainerLow = Color(0xFF242018),
    surfaceContainer = Color(0xFF2C271E),
    surfaceContainerHigh = Color(0xFF352F25),
    surfaceContainerHighest = Color(0xFF3F382D),
    outline = Color(0xFF5B5343),
    outlineVariant = Color(0xFF363026),
    inverseSurface = Color(0xFFEDE7DC),
    inverseOnSurface = Color(0xFF231F18),
    inversePrimary = Color(0xFF9A6B00),
    scrim = Color(0xFF000000),
)

// 9. Monochrome palette (极简黑白)
private val MonochromeLightColorScheme = lightColorScheme(
    primary = Color(0xFF2E3133),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E3E6),
    onPrimaryContainer = Color(0xFF141618),
    secondary = Color(0xFF585C60),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5E7EA),
    onSecondaryContainer = Color(0xFF1C1E20),
    tertiary = Color(0xFF4F5D6B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE4EC),
    onTertiaryContainer = Color(0xFF141F2B),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6F6F7),
    onBackground = Color(0xFF141517),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141517),
    surfaceVariant = Color(0xFFECEEEF),
    onSurfaceVariant = Color(0xFF515559),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF0F2),
    surfaceContainer = Color(0xFFE7E9EC),
    surfaceContainerHigh = Color(0xFFDFE2E5),
    surfaceContainerHighest = Color(0xFFD6DADF),
    outline = Color(0xFFBEC1C5),
    outlineVariant = Color(0xFFDFE1E4),
    inverseSurface = Color(0xFF222426),
    inverseOnSurface = Color(0xFFF1F2F3),
    inversePrimary = Color(0xFFD5D9DC),
    scrim = Color(0xFF000000),
)

private val MonochromeDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD8DCE0),
    onPrimary = Color(0xFF1C1E20),
    primaryContainer = Color(0xFF3A3E42),
    onPrimaryContainer = Color(0xFFECEFF2),
    secondary = Color(0xFFBEC2C6),
    onSecondary = Color(0xFF26292C),
    secondaryContainer = Color(0xFF3E4246),
    onSecondaryContainer = Color(0xFFE5E7EA),
    tertiary = Color(0xFFB4C2D0),
    onTertiary = Color(0xFF212E3A),
    tertiaryContainer = Color(0xFF374553),
    onTertiaryContainer = Color(0xFFDCE4EC),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF16171A),
    onBackground = Color(0xFFE6E8EA),
    surface = Color(0xFF16171A),
    onSurface = Color(0xFFE6E8EA),
    surfaceVariant = Color(0xFF24262A),
    onSurfaceVariant = Color(0xFFA7ACB1),
    surfaceContainerLowest = Color(0xFF101113),
    surfaceContainerLow = Color(0xFF1F2124),
    surfaceContainer = Color(0xFF26282C),
    surfaceContainerHigh = Color(0xFF2E3136),
    surfaceContainerHighest = Color(0xFF383C42),
    outline = Color(0xFF4B4F54),
    outlineVariant = Color(0xFF2F3237),
    inverseSurface = Color(0xFFE6E8EA),
    inverseOnSurface = Color(0xFF1E2022),
    inversePrimary = Color(0xFF2E3133),
    scrim = Color(0xFF000000),
)

/**
 * Converts any Material 3 dark [ColorScheme] (including Monet dynamic color schemes) to a true
 * OLED pure-black canvas while preserving primary/secondary/tertiary hue harmonization.
 */
fun ColorScheme.toOledDarkScheme(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = lerp(Color.Black, surfaceContainerHigh, 0.28f),
    surfaceContainer = lerp(Color.Black, surfaceContainerHigh, 0.42f),
    surfaceContainerHigh = lerp(Color.Black, surfaceContainerHigh, 0.56f),
    surfaceContainerHighest = lerp(Color.Black, surfaceContainerHighest, 0.70f),
    surfaceVariant = lerp(Color.Black, surfaceVariant, 0.45f),
    outlineVariant = lerp(Color.Black, outlineVariant, 0.52f),
)

/**
 * Resolves the Material 3 [ColorScheme] for one of CleanGoal's 9 curated palettes.
 */
fun colorSchemeForPalette(
    palette: AppColorPalette,
    isDark: Boolean,
    oledPureBlack: Boolean,
): ColorScheme {
    if (!isDark) {
        return when (palette) {
            AppColorPalette.CLAUDE_WARM -> ClaudeWarmLightColorScheme
            AppColorPalette.PITCH_EMERALD -> CleanGoalLightColorScheme
            AppColorPalette.MORANDI_SAGE -> MorandiSageLightColorScheme
            AppColorPalette.OCEAN_BLUE -> OceanBlueLightColorScheme
            AppColorPalette.NORD_SLATE -> NordSlateLightColorScheme
            AppColorPalette.CRIMSON_RED -> CrimsonRedLightColorScheme
            AppColorPalette.ROSE_INK -> RoseInkLightColorScheme
            AppColorPalette.ROYAL_GOLD -> RoyalGoldLightColorScheme
            AppColorPalette.MONOCHROME -> MonochromeLightColorScheme
        }
    }
    val baseDark = when (palette) {
        AppColorPalette.CLAUDE_WARM -> ClaudeWarmDarkColorScheme
        AppColorPalette.PITCH_EMERALD -> PitchEmeraldDarkColorScheme
        AppColorPalette.MORANDI_SAGE -> MorandiSageDarkColorScheme
        AppColorPalette.OCEAN_BLUE -> OceanBlueDarkColorScheme
        AppColorPalette.NORD_SLATE -> NordSlateDarkColorScheme
        AppColorPalette.CRIMSON_RED -> CrimsonRedDarkColorScheme
        AppColorPalette.ROSE_INK -> RoseInkDarkColorScheme
        AppColorPalette.ROYAL_GOLD -> RoyalGoldDarkColorScheme
        AppColorPalette.MONOCHROME -> MonochromeDarkColorScheme
    }
    return if (oledPureBlack) {
        if (palette == AppColorPalette.PITCH_EMERALD) {
            CleanGoalOledDarkColorScheme
        } else {
            baseDark.toOledDarkScheme()
        }
    } else {
        baseDark
    }
}

@Immutable
data class CleanGoalColors(
    val liveRed: Color,
    val uclBlue: Color,
    val uelOrange: Color,
    val relegationRed: Color,
    val yellowCard: Color,
    val pitchGreen: Color,
    val winBadge: Color,
    val drawBadge: Color,
    val lossBadge: Color,
    val glassSurface: Color,
    val glassFallbackSurface: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val cardDivider: Color,
) {
    // Compatibility aliases
    val winGreen: Color get() = winBadge
    val drawAmber: Color get() = drawBadge
    val lossRed: Color get() = lossBadge
}

/**
 * Derives semantic accents, frosted-glass dock surfaces, specular borders, and dividers directly
 * from the active [ColorScheme] so Monet wallpaper colors and preset palettes stay harmonized.
 */
fun deriveCleanGoalColors(
    colorScheme: ColorScheme,
    isDark: Boolean,
): CleanGoalColors {
    val glassBase = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surface
    return if (isDark) {
        CleanGoalColors(
            liveRed = Color(0xFFFF5A5A),
            uclBlue = Color(0xFF42A5F5),
            uelOrange = Color(0xFFFFA726),
            relegationRed = Color(0xFFEF5350),
            yellowCard = Color(0xFFFFD54F),
            pitchGreen = colorScheme.primary,
            winBadge = Color(0xFF43C58A),
            drawBadge = Color(0xFF94A3AD),
            lossBadge = Color(0xFFEF6461),
            glassSurface = glassBase.copy(alpha = 0.72f),
            glassFallbackSurface = glassBase.copy(alpha = 0.92f),
            glassBorderTop = Color.White.copy(alpha = 0.18f),
            glassBorderBottom = colorScheme.outlineVariant.copy(alpha = 0.36f),
            cardDivider = colorScheme.outlineVariant,
        )
    } else {
        CleanGoalColors(
            liveRed = LiveRed,
            uclBlue = UclBlue,
            uelOrange = UelOrange,
            relegationRed = RelegationRed,
            yellowCard = YellowCard,
            pitchGreen = colorScheme.primary,
            winBadge = Color(0xFF00894B),
            drawBadge = Color(0xFF607D8B),
            lossBadge = Color(0xFFD32F2F),
            glassSurface = glassBase.copy(alpha = 0.76f),
            glassFallbackSurface = glassBase.copy(alpha = 0.93f),
            glassBorderTop = Color.White.copy(alpha = 0.90f),
            glassBorderBottom = colorScheme.outlineVariant.copy(alpha = 0.65f),
            cardDivider = colorScheme.outlineVariant,
        )
    }
}

val LightCleanGoalColors = deriveCleanGoalColors(CleanGoalLightColorScheme, isDark = false)

val DarkCleanGoalColors = deriveCleanGoalColors(CleanGoalOledDarkColorScheme, isDark = true)

val LocalCleanGoalColors = staticCompositionLocalOf { LightCleanGoalColors }
