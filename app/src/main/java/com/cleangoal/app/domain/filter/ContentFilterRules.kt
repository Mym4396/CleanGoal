package com.cleangoal.app.domain.filter

/**
 * Pure Kotlin generic rule definitions for CleanGoal's 5-layer content filtering engine
 * (commercial promotions, sports betting/tips, and unrelated game bloat).
 * Rules rely strictly on structural flags, generic subdomain patterns, and category keywords
 * without targeting any specific brand name.
 */
object ContentFilterRules {

    // Layer 1: Generic promotional, betting, game, mall & redirect subdomain/host patterns
    val BLOCKED_HOSTS: Set<String> = setOf(
        "lottery.",
        "zc.",
        "mall.",
        "goldcoin.",
        "redirect.",
        "apk.",
        "stat.",
        "fun.",
        "immersive.",
        "pick.",
        "cc.",
        "zcsd.",
        "zf.",
        "beta-zf.",
        "cpro.baidustatic.com",
        "msite.baidu.com",
    )

    val BLOCKED_URL_PATH_FRAGMENTS: Set<String> = setOf(
        "/webapp/zc-diamond/",
        "/match/odds/",
        "/data/tab/lottery/",
        "/data/tab/lotzc/",
        "/data/tab/new/lottery",
        "/data/tab/new/zhuanjia",
    )

    val BLOCKED_SCHEME_PREFIXES: Set<String> = setOf(
        "ad://",
    )

    val BLOCKED_SCHEME_SEGMENTS: Set<String> = setOf(
        "://ad/",
    )

    // Layer 2: Channel & category allowlists / blocklists
    val ALLOWED_NEWS_TAB_IDS: Set<String> = setOf(
        "1", "104", "284", "253", "55", "3", "5", "4", "6", "12", "57", "56", "241", "11",
    )

    val ALLOWED_NEWS_TAB_TYPES: Set<String> = setOf("normal", "hot")

    val BLOCKED_NEWS_TAB_IDS: Set<String> = setOf(
        "58",      // 彩经
        "355",     // 晒单
        "257",     // 游戏
        "353",     // 剧情
        "101",     // 关注 (requires login)
        "288",     // 精选 (basement)
        "219",     // 圈子 (dsite)
        "100043",  // 视频 (empty full_video)
        "336",     // 消息
        "337",     // 花边
        "110",     // 转会 (h5)
        "247",     // 篮球
        "338",     // 网球
        "249",     // 电竞
        "248",     // 体坛
    )

    val BLOCKED_ARTICLE_TAB_IDS: Set<Int> = setOf(
        58,  // 彩经
        355, // 晒单
        257, // 游戏
        353, // 剧情
    )

    val BLOCKED_MATCH_TAB_IDS: Set<String> = setOf(
        "12",  // lottery / tips
        "125", // lottery tab
        "3",   // favor (requires login)
        "69",  // 篮球
        "107", // 网球
        "65",  // 电竞
        "106", // 体坛
        "68",  // NBA
        "67",  // CBA
    )

    val BLOCKED_MATCH_TAB_TYPES: Set<String> = setOf("lottery", "favor")

    val BLOCKED_MATCH_TAB_LABELS: Set<String> = setOf(
        "专家", "竞足", "北单", "竞北", "关注",
        "篮球", "网球", "电竞", "体坛", "NBA", "CBA",
    )

    val ALLOWED_MATCH_LEAGUE_IDS: Set<String> = setOf(
        "4",    // 英超
        "3",    // 西甲
        "5",    // 德甲
        "9",    // 意甲
        "12",   // 法甲
        "6",    // 欧冠
        "14",   // 欧联
        "3904", // 欧协联
        "43",   // 中超
        "226",  // 亚冠精英
        "228",  // 亚冠二级
        "197",  // 沙特联
        "26",   // 美职联
        "129",  // 中甲
        "257",  // 澳超
        "258",  // 世俱杯
    )

    val BLOCKED_DATA_MENU_CATEGORIES: Set<String> = setOf(
        "篮球", "网球", "电竞", "体坛", "热榜",
    )

    // Layer 3: Item-level JSON filtering rules
    val BLOCKED_ARTICLE_LABELS: Set<String> = setOf(
        "彩经", "广告", "推广", "赞助", "竞彩", "推荐", "预测", "方案",
        "红单", "游戏", "手游", "商城", "活动", "精选好物", "专业版",
    )

    val BLOCKED_AUTHOR_SUBSTRINGS: Set<String> = setOf(
        "走势分析官", "彩经", "红单", "竞彩", "足彩", "推单",
        "专家", "游戏中心", "手游推广",
    )

    // Matches generic lottery fixture codes like "周六015 ..."
    val LOTTERY_MATCH_CODE_REGEX: Regex = Regex("^周[一二三四五六日]\\d{3}(?!\\d)")

    val BETTING_KEYWORDS: Set<String> = setOf(
        "竞彩", "北单", "足彩", "亚盘", "欧赔", "赔率", "盘口",
        "让球", "大小球", "彩经", "红单", "推单", "串关", "单关",
        "稳胆", "重心单", "专业版", "专家预测", "付费方案", "晒单",
    )

    val GAME_PROMO_KEYWORDS: Set<String> = setOf(
        "游戏中心", "手游", "小游戏", "开服", "礼包码", "首充",
        "福利版", "联运", "传奇手游", "扫码下载游戏",
    )

    val NON_FOOTBALL_CATEGORIES: Set<String> = setOf(
        "篮球", "网球", "电竞", "综合",
    )

    val NON_FOOTBALL_COMPETITION_KEYWORDS: Set<String> = setOf(
        "NBA", "CBA", "NBL", "WNBA", "ATP", "WTA",
        "LPL", "KPL", "LCK", "LEC", "LCS", "VCT", "CS2", "DOTA2", "电竞", "网球", "篮球",
    )

    // Layer 5: Article HTML cleaning tokens
    val BLOCKED_HTML_CLASS_TOKENS: Set<String> = setOf(
        "ad", "ads", "advert", "banner", "download", "lottery",
        "bet", "betting", "game", "promo",
    )

    val BLOCKED_HTML_CLASS_SUBSTRINGS: Set<String> = setOf(
        "app-download", "app_download", "ad-banner", "ad_banner", "promo-card",
    )

    val BOILERPLATE_PARAGRAPH_PHRASES: Set<String> = setOf(
        "下载app",
        "打开app",
        "下载客户端",
        "打开客户端",
        "扫码玩游戏",
        "扫码下载游戏",
        "立即下载体验",
    )
}
