package com.cleangoal.app.feature.settings

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.rounded.FormatLineSpacing
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.preferences.AppColorPalette
import com.cleangoal.app.core.preferences.AppIconStyle
import com.cleangoal.app.core.preferences.DockBackdropStyle
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.preferences.ListDensity
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.CleanGoalBrandLogo
import com.cleangoal.app.core.ui.applyAppIconStyle
import com.cleangoal.app.core.ui.queryMaxSupportedRefreshRate
import com.cleangoal.app.core.ui.resolveAdaptiveGoalIconStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenMutedKeywords: () -> Unit,
    onOpenDataSourceConfig: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val systemDark = isSystemInDarkTheme()
    val maxRefreshRateHz = remember(context) {
        (context as? Activity)?.queryMaxSupportedRefreshRate()?.roundToInt() ?: 60
    }
    val effectiveIsDark = when (state.preferences.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.OLED_DARK -> true
    }

    LaunchedEffect(state.cacheClearedMessage) {
        val message = state.cacheClearedMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeCacheClearedMessage()
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeStatusMessage()
    }

    Scaffold(
        containerColor = colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "应用设置",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "section_data_source") {
                SettingsSectionCard(title = "数据源") {
                    SettingsNavigationRow(
                        icon = Icons.Outlined.Dns,
                        title = "数据源配置",
                        subtitle = if (state.preferences.isDataSourceConfigured) {
                            "已配置 · ${state.preferences.dataSourceEndpoints.displayHostSummary}"
                        } else {
                            "未配置（点击填写或导入 JSON）"
                        },
                        onClick = onOpenDataSourceConfig,
                    )
                }
            }

            item(key = "section_appearance_reading") {
                SettingsSectionCard(title = "外观与排版") {
                    ThemeModeSelectorBlock(
                        selected = state.preferences.themeMode,
                        onSelect = { mode ->
                            viewModel.setThemeMode(mode)
                            if (state.preferences.autoSyncIconWithTheme) {
                                val nextDark = when (mode) {
                                    ThemeMode.SYSTEM -> systemDark
                                    ThemeMode.LIGHT -> false
                                    ThemeMode.OLED_DARK -> true
                                }
                                val targetIcon = resolveAdaptiveGoalIconStyle(
                                    palette = state.preferences.colorPalette,
                                    isDark = nextDark,
                                )
                                applyAppIconStyle(context, targetIcon)
                                viewModel.setAppIconStyle(targetIcon)
                            }
                        },
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 54.dp),
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.DarkMode,
                        title = "纯黑 OLED 深色背景",
                        subtitle = "关闭时保留 Claude 暖黑/柔和灰黑层次；开启后压至纯黑 #000000",
                        checked = state.preferences.oledPureBlack,
                        onCheckedChange = viewModel::setOledPureBlack,
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 54.dp),
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Material You 动态取色",
                        subtitle = if (supportsDynamicColor) {
                            "跟随系统壁纸自动生成全站主题色与磨砂底栏色调"
                        } else {
                            "需要 Android 12 及以上系统，当前设备自动使用下方预设配色"
                        },
                        checked = supportsDynamicColor && state.preferences.dynamicColor,
                        enabled = supportsDynamicColor,
                        onCheckedChange = viewModel::setDynamicColor,
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    ColorPaletteSelectorBlock(
                        selected = state.preferences.colorPalette,
                        dynamicColorActive = supportsDynamicColor && state.preferences.dynamicColor,
                        onSelect = { palette ->
                            viewModel.setColorPalette(palette)
                            if (state.preferences.autoSyncIconWithTheme) {
                                val targetIcon = resolveAdaptiveGoalIconStyle(
                                    palette = palette,
                                    isDark = effectiveIsDark,
                                )
                                applyAppIconStyle(context, targetIcon)
                                viewModel.setAppIconStyle(targetIcon)
                            }
                        },
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    FeedCardStyleSelectorBlock(
                        selected = state.preferences.feedCardStyle,
                        onSelect = viewModel::setFeedCardStyle,
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    ListDensitySelectorBlock(
                        selected = state.preferences.listDensity,
                        onSelect = viewModel::setListDensity,
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    DockBackdropSelectorBlock(
                        selected = state.preferences.dockBackdropStyle,
                        onSelect = viewModel::setDockBackdropStyle,
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 54.dp),
                    )
                    SettingsSwitchRow(
                        icon = Icons.AutoMirrored.Rounded.Label,
                        title = "显示悬浮底栏文字",
                        subtitle = "关闭后收紧为极简纯图标胶囊底栏",
                        checked = state.preferences.showNavBarLabels,
                        onCheckedChange = viewModel::setShowNavBarLabels,
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    AppIconSelectorBlock(
                        selected = state.preferences.appIconStyle,
                        autoSync = state.preferences.autoSyncIconWithTheme,
                        onAutoSyncChange = viewModel::setAutoSyncIconWithTheme,
                        onSelect = { style ->
                            applyAppIconStyle(context, style)
                            viewModel.setAppIconStyle(style)
                        },
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    ArticleFontScaleBlock(
                        fontScale = state.preferences.articleFontScale,
                        onFontScaleChange = viewModel::setArticleFontScale,
                    )
                }
            }

            item(key = "section_motion_fluidity") {
                SettingsSectionCard(title = "流畅度与交互") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Speed,
                        title = "解锁高刷新率",
                        subtitle = "自动请求屏幕最高刷新率（本机最高 ${maxRefreshRateHz}Hz，支持 120Hz/165Hz）",
                        checked = state.preferences.highRefreshRate,
                        onCheckedChange = viewModel::setHighRefreshRate,
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 54.dp),
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.SwipeVertical,
                        title = "浏览时自动隐藏悬浮底栏",
                        subtitle = "下滑浏览列表时自动隐去磨砂底栏并释放渲染开销，上滑即时浮现",
                        checked = state.preferences.autoHideBottomBarOnScroll,
                        onCheckedChange = viewModel::setAutoHideBottomBarOnScroll,
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 54.dp),
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.UnfoldLess,
                        title = "浏览时自动隐藏顶栏",
                        subtitle = "下滑浏览列表时收起顶部栏扩展阅读视野，上滑即时恢复",
                        checked = state.preferences.autoHideTopBarOnScroll,
                        onCheckedChange = viewModel::setAutoHideTopBarOnScroll,
                    )
                }
            }

            item(key = "section_purification_filter") {
                SettingsSectionCard(title = "内容筛选") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Security,
                        title = "强化非赛事内容筛选",
                        subtitle = "开启后将按更严格的关键词与类别规则过滤非足球赛事相关内容",
                        checked = state.preferences.strictAntiBettingFilter,
                        onCheckedChange = viewModel::setStrictAntiBettingFilter,
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 54.dp),
                    )
                    SettingsNavigationRow(
                        icon = Icons.Rounded.Block,
                        title = "自定义屏蔽词",
                        subtitle = "添加或删除你想隐藏的资讯关键词",
                        onClick = onOpenMutedKeywords,
                    )
                }
            }

            item(key = "section_match_experience") {
                SettingsSectionCard(title = "比赛体验") {
                    LiveAutoRefreshBlock(
                        selectedSeconds = state.preferences.liveAutoRefreshSeconds,
                        onSelectSeconds = viewModel::setLiveAutoRefreshSeconds,
                    )
                    HorizontalDivider(color = colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "默认防剧透模式（隐藏比分）",
                        subtitle = "比赛列表与主队赛程将默认隐藏已开始或已结束比赛的比分",
                        checked = state.spoilerFreeMode,
                        onCheckedChange = viewModel::setSpoilerFreeMode,
                    )
                }
            }

            item(key = "section_data_storage") {
                SettingsSectionCard(title = "流量与存储") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.DataSaverOn,
                        title = "省流量无图模式",
                        subtitle = "隐藏资讯列表缩略图，正文图片点击后再加载（球队队徽除外）",
                        checked = state.preferences.dataSaverNoImages,
                        onCheckedChange = viewModel::setDataSaverNoImages,
                    )
                    HorizontalDivider(
                        color = colorScheme.outlineVariant,
                        modifier = Modifier.padding(start = 54.dp),
                    )
                    CacheManagementRow(
                        cacheSizeText = if (state.isLoadingCacheSize) "计算中…" else state.formattedCacheSize,
                        isClearing = state.isClearingCache,
                        onClearCache = viewModel::clearCaches,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
            border = BorderStroke(
                width = if (isDark) 1.dp else 0.5.dp,
                color = colorScheme.outlineVariant,
            ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeModeSelectorBlock(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to "跟随系统",
        ThemeMode.LIGHT to "浅色",
        ThemeMode.OLED_DARK to "深色",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIconBox(icon = Icons.Rounded.Palette)
            Column {
                Text(
                    text = "主题外观",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "可自由切换浅色、深色或跟随系统；纯黑 OLED 可在下方独立开关",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = mode == selected,
                    onClick = { onSelect(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun ArticleFontScaleBlock(
    fontScale: Float,
    onFontScaleChange: (Float) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val persistedScale = fontScale.coerceIn(
        SettingsUiState.MIN_SLIDER_FONT_SCALE,
        SettingsUiState.MAX_SLIDER_FONT_SCALE,
    )
    var previewScale by remember(persistedScale) { mutableFloatStateOf(persistedScale) }
    val percent = (previewScale * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsIconBox(icon = Icons.Rounded.TextFields)
                Column {
                    Text(
                        text = "正文阅读字号",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "范围 85% – 135%",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colorScheme.primaryContainer,
            ) {
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        Slider(
            value = previewScale,
            onValueChange = { raw ->
                previewScale = (raw * 20f).roundToInt() / 20f
            },
            onValueChangeFinished = {
                onFontScaleChange(previewScale)
            },
            valueRange = SettingsUiState.MIN_SLIDER_FONT_SCALE..SettingsUiState.MAX_SLIDER_FONT_SCALE,
            steps = 9,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "实时预览 · 欧冠淘汰赛战术复盘",
                    fontSize = (17f * previewScale).sp,
                    lineHeight = (24f * previewScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = "下半场主队通过高位逼抢迅速夺回中场控制权，边路连续倒三角传中撕开防线，最终在补时阶段锁定胜局。",
                    fontSize = (14.5f * previewScale).sp,
                    lineHeight = (24f * previewScale).sp,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveAutoRefreshBlock(
    selectedSeconds: Int,
    onSelectSeconds: (Int) -> Unit,
) {
    val options = SettingsUiState.REFRESH_INTERVAL_OPTIONS

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIconBox(icon = Icons.Rounded.Timer)
            Column {
                Text(
                    text = "比赛实时自动刷新",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "仅在前台浏览进行中的比赛时生效，后台自动暂停",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, seconds ->
                val label = if (seconds == 0) "关闭" else "${seconds}秒"
                SegmentedButton(
                    selected = seconds == selectedSeconds,
                    onClick = { onSelectSeconds(seconds) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedCardStyleSelectorBlock(
    selected: FeedCardStyle,
    onSelect: (FeedCardStyle) -> Unit,
) {
    val options = FeedCardStyle.entries
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIconBox(icon = Icons.Rounded.ViewAgenda)
            Column {
                Text(
                    text = "列表衔接风格",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = selected.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, style ->
                SegmentedButton(
                    selected = style == selected,
                    onClick = { onSelect(style) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = {
                        Text(
                            text = style.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListDensitySelectorBlock(
    selected: ListDensity,
    onSelect: (ListDensity) -> Unit,
) {
    val options = ListDensity.entries
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIconBox(icon = Icons.Rounded.FormatLineSpacing)
            Column {
                Text(
                    text = "列表信息密度",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "调节资讯与比赛卡片的纵向留白，匹配大屏或一屏多看习惯",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, density ->
                SegmentedButton(
                    selected = density == selected,
                    onClick = { onSelect(density) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = {
                        Text(
                            text = density.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DockBackdropSelectorBlock(
    selected: DockBackdropStyle,
    onSelect: (DockBackdropStyle) -> Unit,
) {
    val options = DockBackdropStyle.entries
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsIconBox(icon = Icons.Rounded.BlurOn)
            Column {
                Text(
                    text = "悬浮底栏材质",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "实时磨砂更有通透层次，通透纯色在低配机型更省电稳帧",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, style ->
                SegmentedButton(
                    selected = style == selected,
                    onClick = { onSelect(style) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = {
                        Text(
                            text = style.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun AppIconSelectorBlock(
    selected: AppIconStyle,
    autoSync: Boolean,
    onAutoSyncChange: (Boolean) -> Unit,
    onSelect: (AppIconStyle) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "桌面图标风格",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = "默认弧线射门；站内徽章随主题实时染色，桌面可选 6 款主题弧线与 3 款创意图标",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = autoSync,
                onCheckedChange = onAutoSyncChange,
            )
        }

        Text(
            text = if (autoSync) "已开启「切换主题自动联动桌面弧线图标」" else "已关闭自动联动，可自由固定任意一款图标",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.primary,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIconStyle.entries.forEach { style ->
                val isSelected = style == selected
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) {
                                colorScheme.primaryContainer.copy(alpha = 0.42f)
                            } else {
                                colorScheme.surfaceContainerLow
                            },
                        )
                        .border(
                            width = if (isSelected) 1.5.dp else 0.5.dp,
                            color = if (isSelected) {
                                colorScheme.primary
                            } else {
                                colorScheme.outlineVariant.copy(alpha = 0.5f)
                            },
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onSelect(style) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CleanGoalBrandLogo(
                        size = 48.dp,
                        iconStyle = style,
                        adaptiveTint = false,
                    )
                    Text(
                        text = style.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorPaletteSelectorBlock(
    selected: AppColorPalette,
    dynamicColorActive: Boolean,
    onSelect: (AppColorPalette) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val contentAlpha = if (dynamicColorActive) 0.48f else 1f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "预设主题色板（9 套）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            Text(
                text = if (dynamicColorActive) {
                    "已开启系统动态取色，关闭后可自由切换 Claude 暖纸陶土等 9 套色板"
                } else {
                    "精选低对比耐看色板，含 Claude 同款暖白/暖黑与莫兰迪系列"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .alpha(contentAlpha),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppColorPalette.entries.forEach { palette ->
                val isSelected = palette == selected
                val primarySwatch = Color(palette.previewColorArgb)
                val paperSwatch = Color(palette.secondaryPreviewArgb)
                Column(
                    modifier = Modifier
                        .width(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected && !dynamicColorActive) {
                                colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .clickable(enabled = !dynamicColorActive) { onSelect(palette) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(paperSwatch)
                            .border(
                                width = if (isSelected) 2.2.dp else 1.dp,
                                color = if (isSelected) primarySwatch else colorScheme.outlineVariant,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(primarySwatch),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = palette.displayName,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = palette.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) colorScheme.primary else colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = palette.subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.56f)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBox(icon = icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBox(icon = icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CacheManagementRow(
    cacheSizeText: String,
    isClearing: Boolean,
    onClearCache: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBox(icon = Icons.Rounded.CleaningServices)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "网络与图片缓存",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "当前占用：$cacheSizeText（不会影响收藏、历史与主队设置）",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        FilledTonalButton(
            onClick = onClearCache,
            enabled = !isClearing,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (isClearing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = "清理缓存",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun SettingsIconBox(icon: ImageVector) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
    }
}
