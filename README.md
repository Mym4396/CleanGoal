# 净球 (CleanGoal)

一款使用 **Kotlin + Jetpack Compose + Material 3** 编写的开源 Android 足球资讯与赛程阅读客户端，用于探索现代 Android 架构、流畅动效、动态配色与多层级内容过滤实践。

> **重要声明**：本项目仅用于个人学习与技术交流，与任何商业体育平台无隶属或合作关系。请勿用于商业盈利、规模化分发或抓取用途。详情见下方 [免责声明与版权/DMCA 处理](#免责声明与版权--dmca-处理)。

## 功能亮点

- **5 大精简主导航**：`资讯` / `比赛` / `主队` / `数据` / `我的`，专注纯足球内容，无多余商业与游戏模块。
- **Material 3 + 悬浮胶囊底栏**：
  - 基于 `Haze` 在 Android 12+（API 31+）提供实时背景磨砂模糊（低版本优雅降级为通透纯色玻璃）；
  - 液态连续滑动指示胶囊 + 浏览下滑自动隐藏并释放渲染开销；
  - 支持在「实时磨砂 / 通透纯色」与「显示 / 隐藏底栏文字」之间自由切换。
- **丰富外观与排版（9 套低对比主题色板 + 动态取色）**：
  - 支持 Android 12+ Material You（Monet）壁纸动态取色；
  - 内置 **暖纸陶土（暖白 `#FAF9F5` / 暖黑 `#1C1B19`）**、球场翡翠、雾感苔绿、深海蓝月、北欧暮蓝、红魔炙热、雾玫墨灰、银河鎏金、极简黑白等 9 套主题色板；
  - 独立「纯黑 OLED 背景」开关、列表衔接风格（`无框通栏` / `柔和分组` / `轻浮卡片`）与信息密度（`紧凑` / `标准` / `舒展`）。
- **默认「弧线射门」自适应图标 + 9 套可切换桌面图标**：
  - 默认启用低对比「暮蓝弧线」，站内徽章随当前主题实时染色；
  - 设置内支持开启「切换主题自动联动桌面弧线图标」（6 款主题色弧线 + 3 款创意足球图标），并适配 Android 13+ 单色主题图标。
- **120Hz / 144Hz / 165Hz 高刷新率与统一物理动效**：
  - 自动匹配当前分辨率下的最高 `Display.Mode` 刷新率；
  - 全站统一强调缓动与阻尼弹簧动效，支持 Android 13+ 预测性返回手势。
- **顺滑阅读与数据浏览**：
  - **资讯**：自定义频道、原生块级文章阅读器（点击缩放相册、GIF、Media3 视频、热评/最新评论与楼中楼、字体缩放、原文归属与跳转链接）。
  - **比赛**：跨联赛左右滑动、首屏直达「今天」、基于 Compose 原生 key 锚点的零闪烁双向连续时间轴（前插更早赛果 / 自动续载后续赛程）、防剧透开关。
  - **数据**：扁平化 `联赛 × 子页签` 跨联赛连锁滑动（积分榜 / 射手榜 / 助攻榜 / 赛程）。
  - **主队 & 本地管理**：专属主队主页、本地收藏、阅读历史、实时自定义屏蔽词、省流量无图模式与缓存清理。
- **顶栏与频道横栏联动隐藏**：资讯、比赛、数据页的标题栏与频道/联赛胶囊横栏在下滑浏览时一起收起，上滑一起恢复（可在设置中关闭）。
- **检查更新与应用内更新**：入口位于「我的 → 关于与开源许可」，检查本项目 GitHub Releases 最新版本；当发行版提供 APK 与 `SHA256SUMS` 资产时，支持应用内直接下载、实时进度显示与 SHA-256 完整性核验后调起系统安装器（需用户开启系统「安装未知应用」权限并确认），也支持浏览器打开发布页下载。

## 数据源配置解耦

应用本身不内置任何抓取样本、第三方图床静态链接或商业接口文档。运行时内容数据源请求的基础地址集中定义于单个配置文件：

- [`app/src/main/java/com/cleangoal/app/core/network/DataSourceConfig.kt`](app/src/main/java/com/cleangoal/app/core/network/DataSourceConfig.kt)

如需替换为自建服务或其他兼容数据源，仅需修改该文件即可，无需改动任何界面或领域模型。应用自身的版本更新检查独立于内容数据源，固定请求本项目 GitHub Releases API（配置见 `app/src/main/java/com/cleangoal/app/core/update/UpdateChecker.kt` 中的 `DEFAULT_LATEST_URL`）。

## 技术栈

- Kotlin 2.0.21 · Jetpack Compose (BOM 2024.12.01) · Material 3 · Navigation Compose 2.8.5 · Haze 1.2.2
- OkHttp 4.12 · Retrofit 2.11 · Kotlinx Serialization 1.7.3 · Jsoup 1.18.3
- Coil 2.7 (+ GIF) · AndroidX Media3 ExoPlayer 1.5.1 · Room 2.6.1 (KSP) · DataStore Preferences 1.1.1
- JUnit 4 · Coroutines Test · MockWebServer · Turbine

## 构建与测试

环境要求：**JDK 17**、**Android SDK (API 35)**。

```bash
# 运行全部 JVM 单元测试（全部采用纯虚构合成 JSON 夹具）
./gradlew testDebugUnitTest

# 运行 Android Lint 静态检查
./gradlew lintDebug

# 构建 Release APK（启用 R8 混淆与资源压缩）
./gradlew assembleRelease
```

> 说明：Windows PowerShell 下请使用 `.\gradlew.bat`。若未配置正式签名，Release 构建默认回退使用 debug keystore；如需正式签名，请通过环境变量或 Gradle 属性传入 `RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`。

## 版本与签名说明

- 本项目以**源码学习与技术交流**为主，请勿用于商业盈利、上架应用商店或规模化分发。
- GitHub [Releases](https://github.com/Mym4396/CleanGoal/releases) 页面仅存档对应版本源码快照及个人学习测试用的构建产物，附 SHA-256 校验值；请优先自行拉取源码编译。
- 正式版（v1.0.1 起）使用项目独立 Release 证书签名，证书 SHA-256 指纹：
  `7B:49:EC:46:1F:1B:EE:86:BD:68:DF:9C:62:62:2F:13:27:2B:2D:44:26:9B:B3:59:25:C0:5F:1B:02:12:17:37`
- **升级提示**：早期本地构建版默认使用 Android debug 测试证书签名。从 debug 签名旧版本升级到正式签名版本时，Android 不允许直接覆盖安装，需先卸载旧版（卸载会清除应用内收藏、历史与设置等本地数据）后重新安装。

## 隐私与安全

仅申请 `INTERNET`、`ACCESS_NETWORK_STATE` 以及用于用户主动安装更新的 `REQUEST_INSTALL_PACKAGES` 三项必要权限，禁用明文 HTTP（`usesCleartextTraffic="false"`），零统计/广告 SDK，零登录。收藏、历史与设置存储在设备本地应用空间；下载的更新安装包目录已通过备份规则排除系统云备份与设备迁移。完整说明（含系统云备份行为与应用内更新请求的 GitHub 网络访问披露）见 [PRIVACY.md](PRIVACY.md)。

## 免责声明与版权 / DMCA 处理

1. 本项目为独立、非盈利的开源学习项目，与任何商业体育媒体、赛事运营方或平台无任何隶属、授权或合作关系。
2. 应用仅作为只读客户端实时请求公开网络内容，**不自建服务端、不存储、不修改、不转售**任何第三方内容或赛事数据；所有文章、图片、视频及商标版权均归原权利人所有。
3. 请勿将本项目用于商业化用途、恶意爬取或大规模分发。
4. 如任何权利人认为本仓库内容侵犯了您的合法权益，请参见 [SECURITY.md](SECURITY.md) 中的联系指引告知我们，我们将在收到核实通知后的 **24 小时内**立即响应并删除相关内容或下架仓库。

## 开源协议

本项目基于 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 发布。第三方开源组件致谢详见 [NOTICE](NOTICE)。
