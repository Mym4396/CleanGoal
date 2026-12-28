package com.cleangoal.app.core.preferences

import com.cleangoal.app.core.network.DataSourceEndpoints

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    OLED_DARK,
}

enum class AppColorPalette(
    val displayName: String,
    val subtitle: String,
    val previewColorArgb: Long,
    val secondaryPreviewArgb: Long,
) {
    CLAUDE_WARM("暖纸陶土", "Claude 暖白/暖黑", 0xFFC96442, 0xFFFAF9F5),
    PITCH_EMERALD("球场翡翠", "经典草坪绿", 0xFF00894B, 0xFFE6F4EC),
    MORANDI_SAGE("雾感苔绿", "莫兰迪低饱和", 0xFF5D7A6E, 0xFFEFF3F1),
    OCEAN_BLUE("深海蓝月", "清爽海蓝", 0xFF1565C0, 0xFFEAF2FC),
    NORD_SLATE("北欧暮蓝", "冷静石板灰蓝", 0xFF5E81AC, 0xFFEEF2F7),
    CRIMSON_RED("红魔炙热", "克制深绯红", 0xFFC62828, 0xFFFAEFEF),
    ROSE_INK("雾玫墨灰", "温柔烟粉灰", 0xFFB06772, 0xFFF8F1F2),
    ROYAL_GOLD("银河鎏金", "暖金典藏", 0xFF9A6B00, 0xFFF9F4E8),
    MONOCHROME("极简黑白", "纯粹瑞士灰", 0xFF2E3133, 0xFFF2F3F5),
}

enum class AppIconStyle(
    val displayName: String,
    val aliasClassName: String,
    val isGoalArcSeries: Boolean,
) {
    SLATE(
        displayName = "暮蓝弧线",
        aliasClassName = "com.cleangoal.app.LauncherSlate",
        isGoalArcSeries = true,
    ),
    GOAL_WARM_LIGHT(
        displayName = "暖白弧线",
        aliasClassName = "com.cleangoal.app.LauncherGoalWarmLight",
        isGoalArcSeries = true,
    ),
    GOAL_WARM_DARK(
        displayName = "暖炭弧线",
        aliasClassName = "com.cleangoal.app.LauncherGoalWarmDark",
        isGoalArcSeries = true,
    ),
    GOAL_MOSS(
        displayName = "苔绿弧线",
        aliasClassName = "com.cleangoal.app.LauncherGoalMoss",
        isGoalArcSeries = true,
    ),
    GOAL_CRIMSON(
        displayName = "绯红弧线",
        aliasClassName = "com.cleangoal.app.LauncherGoalCrimson",
        isGoalArcSeries = true,
    ),
    GOAL_GOLD(
        displayName = "鎏金弧线",
        aliasClassName = "com.cleangoal.app.LauncherGoalGold",
        isGoalArcSeries = true,
    ),
    OBSIDIAN(
        displayName = "足球小宝",
        aliasClassName = "com.cleangoal.app.LauncherObsidian",
        isGoalArcSeries = false,
    ),
    MIST(
        displayName = "暖灰开球",
        aliasClassName = "com.cleangoal.app.LauncherMist",
        isGoalArcSeries = false,
    ),
    MOSS(
        displayName = "雕塑足球",
        aliasClassName = "com.cleangoal.app.LauncherMoss",
        isGoalArcSeries = false,
    ),
}

enum class FeedCardStyle(
    val displayName: String,
    val description: String,
) {
    SEAMLESS("无框通栏", "资讯以极细线自然衔接，比赛按日期合并成柔和整卡"),
    GROUPED("柔和分组", "同区块卡片紧致圆角衔接，去除零碎黑框"),
    FLOATING("轻浮卡片", "柔和色阶独立浮卡，无粗边框"),
}

enum class ListDensity(
    val displayName: String,
    val itemVerticalPaddingDp: Int,
    val groupGapDp: Int,
) {
    COMPACT("紧凑", 10, 8),
    STANDARD("标准", 13, 12),
    COMFORTABLE("舒展", 16, 16),
}

enum class DockBackdropStyle(
    val displayName: String,
) {
    FROSTED("实时磨砂"),
    SOLID_TRANSLUCENT("通透纯色"),
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val colorPalette: AppColorPalette = AppColorPalette.CLAUDE_WARM,
    val appIconStyle: AppIconStyle = AppIconStyle.SLATE,
    val autoSyncIconWithTheme: Boolean = true,
    val oledPureBlack: Boolean = false,
    val feedCardStyle: FeedCardStyle = FeedCardStyle.SEAMLESS,
    val listDensity: ListDensity = ListDensity.STANDARD,
    val dockBackdropStyle: DockBackdropStyle = DockBackdropStyle.FROSTED,
    val showNavBarLabels: Boolean = true,
    val highRefreshRate: Boolean = true,
    val autoHideBottomBarOnScroll: Boolean = true,
    val articleFontScale: Float = 1.0f,
    val enabledNewsTabIds: List<String> = emptyList(),
    val dataSaverNoImages: Boolean = false,
    val liveAutoRefreshSeconds: Int = 30,
    val showMatchScores: Boolean = true,
    val strictAntiBettingFilter: Boolean = true,
    val primaryTeamId: String? = null,
    val primaryTeamName: String? = null,
    val primaryTeamLogoUrl: String? = null,
    val autoHideTopBarOnScroll: Boolean = true,
    val dataSourceFeedBaseUrl: String = "",
    val dataSourceStatsBaseUrl: String = "",
    val dataSourceWebBaseUrl: String = "",
) {
    val hasPrimaryTeam: Boolean
        get() = !primaryTeamId.isNullOrBlank() && !primaryTeamName.isNullOrBlank()

    val dataSourceEndpoints: DataSourceEndpoints
        get() = DataSourceEndpoints(
            feedBaseUrl = dataSourceFeedBaseUrl,
            statsBaseUrl = dataSourceStatsBaseUrl,
            webBaseUrl = dataSourceWebBaseUrl,
        )

    val isDataSourceConfigured: Boolean
        get() = dataSourceEndpoints.isConfigured

    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.45f
    }
}
