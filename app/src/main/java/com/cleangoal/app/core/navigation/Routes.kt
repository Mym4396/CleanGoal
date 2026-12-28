package com.cleangoal.app.core.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Jetpack Navigation Compose route definitions shared across all feature modules.
 * Strictly 5 clean top-level tabs: 资讯 (News), 比赛 (Matches), 主队 (MyTeam), 数据 (DataHub), 我的 (Mine).
 */
object Routes {
    // 5-tab top-level destinations
    @Serializable
    data object News

    @Serializable
    data object Matches

    @Serializable
    data object MyTeam

    @Serializable
    data object DataHub

    @Serializable
    data object Mine

    // Detail & secondary destinations
    @Serializable
    data class ArticleDetail(val id: String)

    @Serializable
    data class MatchDetail(val id: String)

    @Serializable
    data class CompetitionDetail(val id: String, val name: String = "")

    @Serializable
    data class TeamDetail(val id: String)

    @Serializable
    data class PlayerDetail(val id: String)

    @Serializable
    data object Search

    @Serializable
    data object Bookmarks

    @Serializable
    data object History

    @Serializable
    data object MutedKeywords

    @Serializable
    data object Settings

    @Serializable
    data object DataSourceConfig

    @Serializable
    data object About
}
