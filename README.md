# 净球 (CleanGoal)

一款使用 **Kotlin + Jetpack Compose + Material 3** 编写的开源通用 Android 足球资讯与赛程阅读器，用于探索现代 Android 架构、流畅动效、动态配色、可插拔数据源路由与本地关键词筛选实践。

> **重要声明**：本项目为独立、非盈利的开源学习工具，**不内置任何第三方商业体育平台域名或接口地址**，与任何商业体育平台无隶属或合作关系。所有运行时数据源地址均由用户自行配置或自建。详情见下方 [免责声明与版权 / DMCA 处理](#免责声明与版权--dmca-处理)。

## 功能亮点

- **5 大精简主导航**：`资讯` / `比赛` / `主队` / `数据` / `我的`，专注足球阅读、赛程与数据排版；再次点击当前底栏按钮会先自动回到顶部，已位于顶部时再次点击即刷新当前页。
- **零内置商业数据源（运行时可配置）**：
  - 应用默认不包含任何第三方商业域名，首次使用需在「设置 → 数据源配置」中手动填写 HTTPS 接口或一键导入 JSON 配置；
  - 配置采用「DataStore + 原子备份镜像」双层本地持久化，存储损坏时可自动恢复，并由系统备份规则在覆盖安装与换机时保留；
  - 支持将配置导出为 JSON 文件（SAF）并在新设备或重装后导入，保存后立即在资讯、比赛、主队与数据页热生效，无需重启。
- **Material 3 + 悬浮胶囊底栏**：
  - 基于 `Haze` 在 Android 12+（API 31+）提供实时背景磨砂模糊（低版本自动降级为通透纯色玻璃）；
  - 液态连续滑动指示胶囊 + 跟手 1:1 隐藏悬浮底栏（完全隐藏后自动卸载模糊层降低 GPU 开销）；
  - 支持在「实时磨砂 / 通透纯色」与「显示 / 隐藏底栏文字」之间自由切换。
- **丰富外观与排版（9 套低对比主题色板 + 动态取色）**：
  - 支持 Android 12+ Material You（Monet）壁纸动态取色；
  - 内置 **暖纸陶土（暖白 `#FAF9F5` / 暖黑 `#1C1B19`）**、球场翡翠、雾感苔绿、深海蓝月、北欧暮蓝、红魔炙热、雾玫墨灰、银河鎏金、极简黑白等 9 套主题色板；
  - 独立「纯黑 OLED 背景」开关、列表衔接风格（`无框通栏` / `柔和分组` / `轻浮卡片`）与信息密度（`紧凑` / `标准` / `舒展`）。
- **默认「弧线射门」自适应图标 + 9 套可切换桌面图标**：
  - 默认启用低对比「暮蓝弧线」，站内徽章随当前主题实时染色；
  - 支持「切换主题自动联动桌面弧线图标」（6 款主题色弧线 + 3 款创意足球图标），切后台安全收敛且适配 Android 13+ 单色主题图标。
- **120Hz / 144Hz / 165Hz 高刷新率与统一物理动效**：
  - 自动匹配当前分辨率下的最高 `Display.Mode` 刷新率；
  - 全站统一强调缓动与阻尼弹簧动效，详情页支持同规格全宽耦合推拉与预测性返回手势。
- **顺滑阅读与数据浏览**：
  - **资讯**：自定义频道顺序、原生块级文章阅读器（点击缩放相册、GIF、Media3 视频、热评/最新评论与楼中楼、字体缩放、原文跳转）。
  - **比赛**：跨联赛左右滑动、首屏直达「今天」、基于 Compose 原生 key 锚点的零闪烁双向连续时间轴、防剧透开关。
  - **数据**：扁平化 `联赛 × 子页签` 跨联赛连锁滑动（积分榜 / 射手榜 / 助攻榜 / 赛程）。
  - **主队 & 本地管理**：专属主队主页、本地收藏、阅读历史、自定义关键词筛选、省流量无图模式与缓存清理。
- **顶栏与频道横栏联动隐藏**：资讯、比赛、数据页的标题栏与频道/联赛胶囊横栏随列表下滑一起收起、上滑一起恢复（可在设置中关闭）。
- **轻量版本检查（仅浏览器打开）**：入口位于「我的 → 关于与开源许可」，仅在手动点击时查询本项目 GitHub Releases 元数据；发现新版本后交由系统浏览器打开发布页查看或手动下载，不申请 `REQUEST_INSTALL_PACKAGES` 权限，不包含应用内 APK 下载安装器。

## 数据源配置

本项目代码仓库与预编译安装包均**不内置任何第三方商业站点域名**。运行时网络层仅使用内部 `.invalid` 占位主机（见 [`DataSourceConfig.kt`](app/src/main/java/com/cleangoal/app/core/network/DataSourceConfig.kt)），通过 OkHttp `DataSourceRoutingInterceptor` 路由至你在本机配置的 HTTPS 接口。

打开应用后，点击空白提示页上的「配置数据源」，或前往 **我的 → 应用设置 → 数据源配置**，手动填写或粘贴以下 JSON 格式一键导入：

```json
{
  "feedBaseUrl": "https://api.example.com/",
  "statsBaseUrl": "https://stats.example.com/",
  "webBaseUrl": "https://www.example.com"
}
```

- `feedBaseUrl`（必填，HTTPS）：兼容资讯、频道、赛程与比赛详情接口的基础地址；
- `statsBaseUrl`（必填，HTTPS）：兼容积分榜、球员榜与实时统计接口的基础地址；
- `webBaseUrl`（可选，HTTPS）：用于在外部浏览器打开文章或比赛原文的网页基址。

所有接口地址仅存储在设备本地（DataStore + 原子备份镜像），不随版本更新丢失；可在设置页使用「导出文件 / 导入文件」备份或迁移配置。开发者不运营任何后端服务器，也无法获取你的配置。

## 技术栈

- Kotlin 2.0.21 · Jetpack Compose (BOM 2024.12.01) · Material 3 · Navigation Compose 2.8.5 · Haze 1.2.2
- OkHttp 4.12 · Retrofit 2.11 · Kotlinx Serialization 1.7.3 · Jsoup 1.18.3
- Coil 2.7 (+ GIF) · AndroidX Media3 ExoPlayer 1.5.1 · Room 2.6.1 (KSP) · DataStore Preferences 1.1.1
- JUnit 4 · Coroutines Test · MockWebServer · Turbine · Robolectric

## 构建与测试

环境要求：**JDK 17**、**Android SDK (API 35)**。

```bash
# 运行全部 JVM 与 Robolectric 单元测试（全部采用纯虚构合成 JSON 夹具）
./gradlew testDebugUnitTest

# 运行 Android Lint 静态检查
./gradlew lintDebug

# 构建 Release APK（启用 R8 混淆与资源压缩）
./gradlew assembleRelease
```

> 说明：Windows PowerShell 下请使用 `.\gradlew.bat`。若未配置正式签名，Release 构建默认回退使用 debug keystore；如需正式签名，请通过环境变量或 Gradle 属性传入 `RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`。

## 版本与签名说明

- 本项目以**源码学习与技术交流**为主，请勿用于商业盈利、上架应用商店或违规用途。
- GitHub [Releases](https://github.com/Mym4396/CleanGoal/releases) 页面存档对应版本源码快照及构建产物，附 SHA-256 校验值；亦欢迎自行拉取源码编译。
- 正式版（v1.0.1 起）使用项目独立 Release 证书签名，证书 SHA-256 指纹：
  `7B:49:EC:46:1F:1B:EE:86:BD:68:DF:9C:62:62:2F:13:27:2B:2D:44:26:9B:B3:59:25:C0:5F:1B:02:12:17:37`
- **升级提示**：从 v1.0.1–v1.1.1 正式版升级至 v1.2.0 时支持直接覆盖安装；因 v1.2.0 改为无默认数据源架构，升级后请在「设置 → 数据源配置」填写或导入接口地址即可继续使用。从 v1.2.0 升级至 v1.2.1 支持直接覆盖安装，已配置的数据源自动保留、无需重新配置。

## 隐私与安全

仅申请 `INTERNET` 与 `ACCESS_NETWORK_STATE` **两项**必要网络权限（**不申请** `REQUEST_INSTALL_PACKAGES`、定位、存储或通讯录权限），禁用明文 HTTP（`usesCleartextTraffic="false"`），零统计 SDK，零登录。完整说明见 [PRIVACY.md](PRIVACY.md)。

## 免责声明与版权 / DMCA 处理

1. 本项目为独立、非盈利的开源学习项目，与任何商业体育媒体、赛事运营方或平台无任何隶属、授权或合作关系。
2. 应用作为通用本地阅读器框架，不内置、不托管、不存储、不修改、不转售任何第三方受版权保护的内容或接口；所有通过用户自行配置数据源浏览到的内容版权均归原权利人所有。
3. 请勿将本项目用于商业化用途、恶意爬取或违规分发。
4. 如任何权利人认为本仓库内容侵犯了您的合法权益，请参见 [SECURITY.md](SECURITY.md) 中的联系指引告知我们，我们将在收到核实通知后的 **24 小时内**立即响应并删除相关内容或下架仓库。

## 开源协议

本项目基于 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 发布。第三方开源组件致谢详见 [NOTICE](NOTICE)。
