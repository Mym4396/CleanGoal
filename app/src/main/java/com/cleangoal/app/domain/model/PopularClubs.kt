package com.cleangoal.app.domain.model

/**
 * Curated club preset identifiers (no hardcoded external third-party CDN image URLs).
 * Club crests load dynamically at runtime once selected or retrieved from the active feed.
 */
object PopularClubs {
    val all: List<PopularClubPreset> = listOf(
        PopularClubPreset(teamId = "50000513", name = "阿森纳", league = "英超"),
        PopularClubPreset(teamId = "50000529", name = "曼城", league = "英超"),
        PopularClubPreset(teamId = "50000516", name = "利物浦", league = "英超"),
        PopularClubPreset(teamId = "50000515", name = "曼联", league = "英超"),
        PopularClubPreset(teamId = "50000514", name = "切尔西", league = "英超"),
        PopularClubPreset(teamId = "50000528", name = "托特纳姆热刺", league = "英超"),
        PopularClubPreset(teamId = "50000518", name = "阿斯顿维拉", league = "英超"),
        PopularClubPreset(teamId = "50001755", name = "皇家马德里", league = "西甲"),
        PopularClubPreset(teamId = "50001756", name = "巴塞罗那", league = "西甲"),
        PopularClubPreset(teamId = "50001759", name = "马德里竞技", league = "西甲"),
        PopularClubPreset(teamId = "50000804", name = "拜仁慕尼黑", league = "德甲"),
        PopularClubPreset(teamId = "50000807", name = "多特蒙德", league = "德甲"),
        PopularClubPreset(teamId = "50000806", name = "勒沃库森", league = "德甲"),
        PopularClubPreset(teamId = "50001042", name = "国际米兰", league = "意甲"),
        PopularClubPreset(teamId = "50001038", name = "AC米兰", league = "意甲"),
        PopularClubPreset(teamId = "50001040", name = "尤文图斯", league = "意甲"),
        PopularClubPreset(teamId = "50001068", name = "那不勒斯", league = "意甲"),
        PopularClubPreset(teamId = "50000731", name = "巴黎圣日耳曼", league = "法甲"),
        PopularClubPreset(teamId = "50007190", name = "上海海港", league = "中超"),
        PopularClubPreset(teamId = "50000334", name = "上海申花", league = "中超"),
        PopularClubPreset(teamId = "50000330", name = "北京国安", league = "中超"),
        PopularClubPreset(teamId = "50000335", name = "山东泰山", league = "中超"),
        PopularClubPreset(teamId = "50076899", name = "成都蓉城", league = "中超"),
        PopularClubPreset(teamId = "50079983", name = "迈阿密国际", league = "美职联"),
        PopularClubPreset(teamId = "50002899", name = "利雅得胜利", league = "沙特联"),
        PopularClubPreset(teamId = "50000344", name = "中国男足", league = "国家队"),
    )

    fun findById(teamId: String): PopularClubPreset? = all.firstOrNull { it.teamId == teamId }
}
