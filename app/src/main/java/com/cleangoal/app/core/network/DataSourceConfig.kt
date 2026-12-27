package com.cleangoal.app.core.network

/**
 * Centralized, decoupled data-source endpoint configuration.
 * Forks or self-hosted deployments can swap these base URLs in one place without touching feature
 * screens, domain models, or repository logic.
 */
object DataSourceConfig {
    const val FEED_BASE_URL: String = "https://api.dongqiudi.com/"
    const val STATS_BASE_URL: String = "https://sport-data.dongqiudi.com/"
    const val WEB_BASE_URL: String = "https://www.dongqiudi.com"

    fun feedUrl(path: String): String =
        "$FEED_BASE_URL${path.removePrefix("/")}"

    fun articleShareUrl(articleId: String): String =
        "$WEB_BASE_URL/article/$articleId"

    fun matchShareUrl(matchId: String): String =
        "$WEB_BASE_URL/matchDetail/$matchId"
}
