package com.cleangoal.app.feature.favorites

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.BuildConfig
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.LocalFloatingNavBarBottomPadding
import com.cleangoal.app.core.ui.CleanGoalBrandLogo
import com.cleangoal.app.core.ui.ObserveTabReselect
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.TabReselectAction
import com.cleangoal.app.core.ui.decideTabReselectAction
import com.cleangoal.app.core.ui.rememberTabAutoScrollController

@Composable
fun MineScreen(
    viewModel: MineViewModel,
    onNavigateToMyTeamTab: () -> Unit,
    onOpenTeamDetail: (teamId: String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenMutedKeywords: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bottomPadding = LocalFloatingNavBarBottomPadding.current
    val colorScheme = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val autoScrollController = rememberTabAutoScrollController()

    ObserveTabReselect(route = Routes.Mine) {
        val action = decideTabReselectAction(
            firstVisibleItemIndex = listState.firstVisibleItemIndex,
            firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
            canScrollBackward = listState.canScrollBackward,
            canScrollForward = listState.canScrollForward,
            targetTopIndex = 0,
            topBarHeightOffset = 0f,
            isAutoScrollingToTop = autoScrollController.isAutoScrollingToTop,
            isRefreshing = false,
            hasScrollableItems = true,
        )
        if (action == TabReselectAction.SCROLL_TO_TOP) {
            autoScrollController.scrollToTop(
                listState = listState,
                targetIndex = 0,
            )
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 14.dp,
            bottom = bottomPadding + 14.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "pure_identity_header") {
            CleanGoalIdentityHeaderCard(
                purifiedCount = state.sessionPurifiedCount,
                strictFilterEnabled = state.strictAntiBettingFilter,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "primary_team_quick_card") {
            PrimaryTeamQuickCard(
                teamId = state.primaryTeamId,
                teamName = state.primaryTeamName,
                teamLogoUrl = state.primaryTeamLogoUrl,
                onOpenTeam = { id -> onOpenTeamDetail(id) },
                onPickOrManagePrimaryTeam = onNavigateToMyTeamTab,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        item(key = "followed_teams_strip") {
            FollowedTeamsStripSection(
                followedTeams = state.followedTeams,
                primaryTeamId = state.primaryTeamId,
                onOpenTeamDetail = onOpenTeamDetail,
                onAddTeam = onOpenSearch,
            )
        }

        item(key = "local_library_group") {
            GroupedActionCard(
                title = "本地收藏与筛选",
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                MineActionRow(
                    icon = Icons.Outlined.Bookmarks,
                    title = "我的收藏",
                    subtitle = "离线保存的足球资讯与深度好文",
                    badgeText = state.bookmarkCount.takeIf { it > 0 }?.toString(),
                    onClick = onOpenBookmarks,
                )
                HorizontalDivider(
                    color = colorScheme.outlineVariant,
                    modifier = Modifier.padding(start = 56.dp),
                )
                MineActionRow(
                    icon = Icons.Rounded.History,
                    title = "浏览历史",
                    subtitle = "最近阅读记录，保存在本地",
                    badgeText = null,
                    onClick = onOpenHistory,
                )
                HorizontalDivider(
                    color = colorScheme.outlineVariant,
                    modifier = Modifier.padding(start = 56.dp),
                )
                MineActionRow(
                    icon = Icons.Rounded.Block,
                    title = "屏蔽词管理",
                    subtitle = "自定义屏蔽关键词，实时生效",
                    badgeText = state.mutedKeywordCount.takeIf { it > 0 }?.toString(),
                    onClick = onOpenMutedKeywords,
                )
            }
        }

        item(key = "app_settings_group") {
            val themeLabel = when (state.themeMode) {
                ThemeMode.SYSTEM -> "跟随系统"
                ThemeMode.LIGHT -> "浅色"
                ThemeMode.OLED_DARK -> "纯黑 OLED"
            }
            GroupedActionCard(
                title = "应用与开源",
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                MineActionRow(
                    icon = Icons.Rounded.Settings,
                    title = "应用设置",
                    subtitle = "外观主题 ($themeLabel) · 字号 · 省流量 · 缓存",
                    badgeText = null,
                    onClick = onOpenSettings,
                )
                HorizontalDivider(
                    color = colorScheme.outlineVariant,
                    modifier = Modifier.padding(start = 56.dp),
                )
                MineActionRow(
                    icon = Icons.Outlined.Info,
                    title = "关于与开源许可",
                    subtitle = "CleanGoal v${BuildConfig.VERSION_NAME} · GPL-3.0 开源协议",
                    badgeText = null,
                    onClick = onOpenAbout,
                )
            }
        }
    }
}

@Composable
private fun CleanGoalIdentityHeaderCard(
    purifiedCount: Int,
    strictFilterEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(
            width = if (isDark) 1.dp else 0.5.dp,
            color = colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = if (isDark) 0.20f else 0.10f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CleanGoalBrandLogo(size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CleanGoal 净球 · 极简足球阅读",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "免登录 · 本地优先 · 极简阅读体验",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.65f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "筛选状态",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "本次阅读已按偏好过滤 $purifiedCount 条非关注内容",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (strictFilterEnabled) {
                                "强化内容筛选规则已开启"
                            } else {
                                "基础足球内容筛选持续运行中"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryTeamQuickCard(
    teamId: String?,
    teamName: String?,
    teamLogoUrl: String?,
    onOpenTeam: (teamId: String) -> Unit,
    onPickOrManagePrimaryTeam: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f
    val hasPrimary = !teamId.isNullOrBlank() && !teamName.isNullOrBlank()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable {
                if (hasPrimary) {
                    onOpenTeam(teamId!!)
                } else {
                    onPickOrManagePrimaryTeam()
                }
            },
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(
            width = if (isDark) 1.dp else 0.5.dp,
            color = colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                if (hasPrimary && !teamLogoUrl.isNullOrBlank()) {
                    SafeAsyncImage(
                        url = teamLogoUrl,
                        contentDescription = teamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(34.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "主队",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasPrimary) teamName!! else "选择你的主队",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (hasPrimary) {
                        "我的主队 · 点击查看球队档案"
                    } else {
                        "定制专属赛程、近期战绩与主队资讯"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            FilledTonalButton(
                onClick = onPickOrManagePrimaryTeam,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = if (hasPrimary) "主队页" else "去选择",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun FollowedTeamsStripSection(
    followedTeams: List<FavoriteEntity>,
    primaryTeamId: String?,
    onOpenTeamDetail: (teamId: String) -> Unit,
    onAddTeam: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (followedTeams.isEmpty()) "关注的球队" else "关注的球队 (${followedTeams.size})",
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            TextButton(
                onClick = onAddTeam,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(text = "搜索添加", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (followedTeams.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onAddTeam),
                shape = RoundedCornerShape(14.dp),
                color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                border = BorderStroke(
                    width = if (isDark) 1.dp else 0.5.dp,
                    color = colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "暂未关注其他球队，去搜索发现你喜爱的俱乐部",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = followedTeams,
                    key = { it.entityKey },
                ) { team ->
                    val isPrimary = team.entityId == primaryTeamId
                    Surface(
                        modifier = Modifier
                            .width(78.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenTeamDetail(team.entityId) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                        border = BorderStroke(
                            width = if (isPrimary) 1.5.dp else if (isDark) 1.dp else 0.5.dp,
                            color = if (isPrimary) colorScheme.primary else colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            SafeAsyncImage(
                                url = team.logoUrl,
                                contentDescription = team.name,
                                contentScale = ContentScale.Fit,
                                bypassDataSaver = true,
                                placeholderColor = Color.Transparent,
                                modifier = Modifier.size(38.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = team.name,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                item(key = "add_followed_team_card") {
                    Surface(
                        modifier = Modifier
                            .width(74.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onAddTeam),
                        shape = RoundedCornerShape(14.dp),
                        color = colorScheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "添加关注",
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "添加",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedActionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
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

@Composable
private fun MineActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String?,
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.primaryContainer,
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
