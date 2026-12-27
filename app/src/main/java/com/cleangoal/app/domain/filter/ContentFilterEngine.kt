package com.cleangoal.app.domain.filter

import com.cleangoal.app.domain.model.NewsArticle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.URLDecoder

data class ArticleFilterInput(
    val title: String,
    val description: String = "",
    val label: String? = null,
    val authorName: String? = null,
    val scheme: String? = null,
    val url: String? = null,
    val category: String? = null,
    val isBusinessAd: Int = 0,
    val isBrand: Int = 0,
    val isPayShow: Int = 0,
    val isRedirectH5: Boolean = false,
    val tabIds: List<Int> = emptyList(),
)

/**
 * Pure Kotlin 5-layer Anti-Ad, Anti-Betting (预测/推单), and Anti-Game (游戏/手游) Filter Engine.
 * Tracks strictly local session purification counts with zero telemetry.
 */
class ContentFilterEngine {
    private val _sessionPurifiedCount = MutableStateFlow(0)
    val sessionPurifiedCount: StateFlow<Int> = _sessionPurifiedCount.asStateFlow()

    fun recordPurified(count: Int = 1) {
        if (count > 0) {
            _sessionPurifiedCount.update { it + count }
        }
    }

    /**
     * Layer 1 check: verifies whether a URL or deep-link scheme belongs to any blocked host or ad scheme.
     */
    fun isBlockedUrlOrScheme(urlOrScheme: String?): Boolean {
        if (urlOrScheme.isNullOrBlank()) return false
        val rawLower = urlOrScheme.trim().lowercase()
        val decodedLower = runCatching {
            URLDecoder.decode(rawLower, "UTF-8")
        }.getOrDefault(rawLower)

        if (ContentFilterRules.BLOCKED_SCHEME_PREFIXES.any { rawLower.startsWith(it) || decodedLower.startsWith(it) }) {
            return true
        }
        if (ContentFilterRules.BLOCKED_SCHEME_SEGMENTS.any { rawLower.contains(it) || decodedLower.contains(it) }) {
            return true
        }
        if (ContentFilterRules.BLOCKED_URL_PATH_FRAGMENTS.any { rawLower.contains(it) || decodedLower.contains(it) }) {
            return true
        }
        return ContentFilterRules.BLOCKED_HOSTS.any { hostPattern ->
            if (hostPattern.endsWith(".")) {
                rawLower.contains("://$hostPattern") ||
                    decodedLower.contains("://$hostPattern") ||
                    rawLower.contains(".$hostPattern") ||
                    decodedLower.contains(".$hostPattern")
            } else {
                rawLower.contains(hostPattern) || decodedLower.contains(hostPattern)
            }
        }
    }

    /**
     * Layer 2 check for `/v2/config/index_menu` tabs.
     */
    fun isAllowedNewsTab(
        id: String,
        type: String?,
        apiUrl: String?,
        label: String? = null,
    ): Boolean {
        val cleanId = id.trim()
        if (cleanId in ContentFilterRules.BLOCKED_NEWS_TAB_IDS) return false
        if (cleanId !in ContentFilterRules.ALLOWED_NEWS_TAB_IDS) return false
        val cleanType = type?.trim()?.lowercase().orEmpty()
        if (cleanType !in ContentFilterRules.ALLOWED_NEWS_TAB_TYPES) return false
        if (isBlockedUrlOrScheme(apiUrl)) return false
        val cleanLabel = label?.trim().orEmpty()
        if (cleanLabel in setOf("彩经", "晒单", "游戏", "剧情")) return false
        return true
    }

    /**
     * Layer 2 check for `/v2/config/match_menu` tabs.
     */
    fun isAllowedMatchTab(
        id: String,
        type: String?,
        apiUrl: String?,
        label: String?,
        leagueId: String? = null,
    ): Boolean {
        val cleanId = id.trim()
        val cleanType = type?.trim()?.lowercase().orEmpty()
        val cleanLabel = label?.trim().orEmpty()

        if (cleanId in ContentFilterRules.BLOCKED_MATCH_TAB_IDS) return false
        if (cleanType in ContentFilterRules.BLOCKED_MATCH_TAB_TYPES) return false
        if (cleanLabel in ContentFilterRules.BLOCKED_MATCH_TAB_LABELS) return false
        if (isBlockedUrlOrScheme(apiUrl)) return false

        val normalizedLeague = leagueId?.takeIf { it.isNotBlank() }?.let(IdNormalizer::toRawCompetitionId)
        if (normalizedLeague != null) {
            return normalizedLeague in ContentFilterRules.ALLOWED_MATCH_LEAGUE_IDS
        }

        val lowerUrl = apiUrl?.lowercase().orEmpty()
        return lowerUrl.contains("/data/tab/new/soccer") || lowerUrl.contains("/data/tab/new/important")
    }

    /**
     * Layer 2 check for `/v2/config/data_menu` competition categories.
     */
    fun isAllowedDataCategory(categoryName: String?): Boolean {
        val clean = categoryName?.trim().orEmpty()
        if (clean.isEmpty()) return false
        return clean !in ContentFilterRules.BLOCKED_DATA_MENU_CATEGORIES
    }

    /**
     * Layer 3 check for any raw article/feed item before entering domain models.
     */
    fun shouldFilterArticle(
        candidate: ArticleFilterInput,
        strictAntiBettingFilter: Boolean = true,
        footballOnly: Boolean = true,
        mutedKeywords: Set<String> = emptySet(),
    ): Boolean {
        if (candidate.isBusinessAd != 0 ||
            candidate.isBrand != 0 ||
            candidate.isPayShow != 0 ||
            candidate.isRedirectH5
        ) {
            return true
        }

        val trimmedLabel = candidate.label?.trim().orEmpty()
        if (trimmedLabel.isNotEmpty() && trimmedLabel in ContentFilterRules.BLOCKED_ARTICLE_LABELS) {
            return true
        }

        if (isBlockedUrlOrScheme(candidate.scheme) || isBlockedUrlOrScheme(candidate.url)) {
            return true
        }

        val author = candidate.authorName?.trim().orEmpty()
        if (author.isNotEmpty()) {
            if (author.startsWith("#")) return true
            if (ContentFilterRules.BLOCKED_AUTHOR_SUBSTRINGS.any { author.contains(it, ignoreCase = true) }) {
                return true
            }
        }

        if (footballOnly) {
            val category = candidate.category?.trim().orEmpty()
            if (category.isNotEmpty() && category in ContentFilterRules.NON_FOOTBALL_CATEGORIES) {
                return true
            }
        }

        val title = candidate.title.trim()
        val description = candidate.description.trim()

        if (strictAntiBettingFilter) {
            if (candidate.tabIds.any { it in ContentFilterRules.BLOCKED_ARTICLE_TAB_IDS }) {
                return true
            }
            if (ContentFilterRules.LOTTERY_MATCH_CODE_REGEX.containsMatchIn(title)) {
                return true
            }
            if (ContentFilterRules.BETTING_KEYWORDS.any {
                    title.contains(it, ignoreCase = true) || description.contains(it, ignoreCase = true)
                }
            ) {
                return true
            }
            if (ContentFilterRules.GAME_PROMO_KEYWORDS.any {
                    title.contains(it, ignoreCase = true) || description.contains(it, ignoreCase = true)
                }
            ) {
                return true
            }
        }

        if (matchesMutedKeywords(title, description, mutedKeywords)) {
            return true
        }

        return false
    }

    /**
     * Convenience check for already-mapped [NewsArticle] items (e.g., reactive Room muted keywords in UI).
     */
    fun shouldFilterNewsArticle(
        article: NewsArticle,
        strictAntiBettingFilter: Boolean = true,
        footballOnly: Boolean = true,
        mutedKeywords: Set<String> = emptySet(),
    ): Boolean = shouldFilterArticle(
        candidate = ArticleFilterInput(
            title = article.title,
            description = article.description,
            label = article.label,
            authorName = article.authorName,
            category = article.category,
        ),
        strictAntiBettingFilter = strictAntiBettingFilter,
        footballOnly = footballOnly,
        mutedKeywords = mutedKeywords,
    )

    fun matchesMutedKeywords(
        title: String,
        description: String = "",
        mutedKeywords: Set<String>,
    ): Boolean {
        if (mutedKeywords.isEmpty()) return false
        return mutedKeywords.any { rawKeyword ->
            val keyword = rawKeyword.trim()
            keyword.isNotEmpty() &&
                (title.contains(keyword, ignoreCase = true) || description.contains(keyword, ignoreCase = true))
        }
    }

    fun filterMutedArticles(
        articles: List<NewsArticle>,
        mutedKeywords: Set<String>,
    ): List<NewsArticle> {
        if (mutedKeywords.isEmpty()) return articles
        return articles.filterNot { matchesMutedKeywords(it.title, it.description, mutedKeywords) }
    }

    /**
     * Returns only clean editorial badges (never blocked ad/betting/game labels).
     */
    fun sanitizeEditorialLabel(rawLabel: String?): String? {
        val trimmed = rawLabel?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed in ContentFilterRules.BLOCKED_ARTICLE_LABELS) return null
        return trimmed
    }

    /**
     * Filters out non-football competitions (e.g., NBA/CBA/ATP mixed into `/data/tab/new/important`).
     */
    fun isFootballCompetition(competitionName: String?, competitionId: String? = null): Boolean {
        val rawCompId = competitionId?.let(IdNormalizer::toRawCompetitionId)
        if (rawCompId in setOf("3010", "3027")) return false
        val name = competitionName?.trim().orEmpty()
        if (name.isEmpty()) return true
        return ContentFilterRules.NON_FOOTBALL_COMPETITION_KEYWORDS.none { keyword ->
            name.contains(keyword, ignoreCase = true)
        }
    }
}
