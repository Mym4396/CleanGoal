package com.cleangoal.app.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cleangoal.app.BuildConfig
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.CleanGoalBrandLogo
import com.cleangoal.app.core.update.UpdateCheckRow

private data class OpenSourceCredit(
    val name: String,
    val description: String,
    val license: String,
)

private val ThirdPartyCredits = listOf(
    OpenSourceCredit(
        name = "Jetpack Compose & Material 3",
        description = "现代化声明式 Android UI 与 Material Design 3 组件库",
        license = "Apache-2.0",
    ),
    OpenSourceCredit(
        name = "Haze",
        description = "实时背景磨砂玻璃模糊引擎，用于悬浮底栏毛玻璃效果",
        license = "Apache-2.0",
    ),
    OpenSourceCredit(
        name = "OkHttp",
        description = "高效 HTTP/2 网络客户端与本地磁盘缓存",
        license = "Apache-2.0",
    ),
    OpenSourceCredit(
        name = "Retrofit",
        description = "类型安全的声明式 REST API 客户端框架",
        license = "Apache-2.0",
    ),
    OpenSourceCredit(
        name = "Coil",
        description = "基于 Kotlin 协程的轻量级图片与动图 GIF 加载库",
        license = "Apache-2.0",
    ),
    OpenSourceCredit(
        name = "Room & AndroidX DataStore",
        description = "本地 SQLite 持久化（收藏、历史、关注、屏蔽词）与偏好设置",
        license = "Apache-2.0",
    ),
    OpenSourceCredit(
        name = "Jsoup",
        description = "安全 HTML 清洗与结构化正文排版解析",
        license = "MIT",
    ),
    OpenSourceCredit(
        name = "AndroidX Media3 (ExoPlayer)",
        description = "原生内嵌比赛集锦与视频播放引擎",
        license = "Apache-2.0",
    ),
    OpenSourceCredit(
        name = "Kotlinx Serialization & Coroutines",
        description = "高性能 JSON 容错解析与结构化并发框架",
        license = "Apache-2.0",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Scaffold(
        containerColor = colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "关于与开源许可",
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "about_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = colorScheme.outlineVariant,
                    ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f),
                                            Color.Transparent,
                                        ),
                                    ),
                                )
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CleanGoalBrandLogo(size = 60.dp)
                            Text(
                                text = "CleanGoal 净球",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "版本 v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = "开源、可自定义数据源的 Android 足球阅读器",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(
                            color = colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        UpdateCheckRow()
                    }
                }
            }

            item(key = "privacy_guarantee") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PrivacyTip,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "本地优先与隐私说明",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )
                        }

                        PrivacyBulletRow("无统计与追踪 SDK：不采集设备 ID，不接入任何第三方统计或商业 SDK。")
                        PrivacyBulletRow("本地存储无需登录：收藏、阅读历史、屏蔽词与偏好设置仅保存在设备本地。")
                        PrivacyBulletRow("不内置商业站点地址：运行时仅连接你在「设置 → 数据源配置」中主动填写或导入的接口。")
                        PrivacyBulletRow("极简足球阅读视图：专注赛程、资讯与数据排版，支持自定义关键词过滤与手动跳转浏览器查看更新。")
                    }
                }
            }

            item(key = "gpl_license_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = colorScheme.outlineVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "开源协议与免责声明",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "CleanGoal (净球) 遵循 GNU General Public License v3.0 (GPL-3.0) 开源协议发布。你可以自由学习、修改并在相同协议下再分发本项目的源代码。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "免责声明：本项目为社区驱动的独立开源学习项目，与任何商业体育平台无隶属或合作关系。所有公开内容与赛事数据版权均归原权利人所有。若权利人认为存在侵权，请通过项目仓库 SECURITY.md 联系，我们将在第一时间下架处理。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "third_party_credits") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                    border = BorderStroke(
                        width = if (isDark) 1.dp else 0.5.dp,
                        color = colorScheme.outlineVariant,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "第三方开源项目致谢",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        ThirdPartyCredits.forEachIndexed { index, credit ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = colorScheme.outlineVariant,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = credit.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = credit.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colorScheme.surfaceContainer,
                                ) {
                                    Text(
                                        text = credit.license,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun PrivacyBulletRow(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}
