package com.cleangoal.app.data.remote

import com.cleangoal.app.data.remote.dto.ArticleDetailResponseDto
import com.cleangoal.app.data.remote.dto.ChannelFeedsResponseDto
import com.cleangoal.app.data.remote.dto.CommentRepliesResponseDto
import com.cleangoal.app.data.remote.dto.CommentsResponseDto
import com.cleangoal.app.data.remote.dto.DataMenuResponseDto
import com.cleangoal.app.data.remote.dto.IndexMenuResponseDto
import com.cleangoal.app.data.remote.dto.MatchAnalysisResponseDto
import com.cleangoal.app.data.remote.dto.MatchHighlightsResponseDto
import com.cleangoal.app.data.remote.dto.MatchLineupResponseDto
import com.cleangoal.app.data.remote.dto.MatchListResponseDto
import com.cleangoal.app.data.remote.dto.MatchMenuResponseDto
import com.cleangoal.app.data.remote.dto.MatchSituationResponseDto
import com.cleangoal.app.data.remote.dto.NewsFeedResponseDto
import com.cleangoal.app.data.remote.dto.RelativeArticlesResponseDto
import com.cleangoal.app.data.remote.dto.SearchResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

/**
 * Retrofit service for the configured feed base URL (`DataSourceConfig.FEED_BASE_URL`).
 * Strictly read-only, anonymous, and football-only.
 */
interface FeedApiService {
    @GET("v2/config/index_menu?platform=android&version=830")
    suspend fun getIndexMenu(): IndexMenuResponseDto

    @GET
    suspend fun getNewsFeedByUrl(@Url url: String): NewsFeedResponseDto

    @GET("v2/article/detail/{articleId}")
    suspend fun getArticleDetail(@Path("articleId") articleId: String): ArticleDetailResponseDto

    @GET("v2/article/relative/{articleId}")
    suspend fun getRelatedArticles(@Path("articleId") articleId: String): RelativeArticlesResponseDto

    // `/hot` only returns a 3-item preview with no next page; full lists come from `/comment?sort=...`.
    @GET("v2/article/{articleId}/comment")
    suspend fun getArticleComments(
        @Path("articleId") articleId: String,
        @Query("size") size: Int = 20,
        @Query("sort") sort: String = "down",
        @Query("platform") platform: String = "web",
    ): CommentsResponseDto

    @GET
    suspend fun getCommentsByUrl(@Url url: String): CommentsResponseDto

    @GET("v2/comment/{commentId}")
    suspend fun getCommentReplies(
        @Path("commentId") commentId: String,
        @Query("sort") sort: String = "up",
        @Query("platform") platform: String = "web",
    ): CommentRepliesResponseDto

    @GET
    suspend fun getCommentRepliesByUrl(@Url url: String): CommentRepliesResponseDto

    @GET("v2/config/match_menu?platform=android&version=830")
    suspend fun getMatchMenu(): MatchMenuResponseDto

    @GET("data/tab/new/soccer")
    suspend fun getSoccerMatches(
        @Query("start", encoded = true) start: String? = null,
        @Query("init") init: Int? = null,
    ): MatchListResponseDto

    @GET("data/tab/new/important")
    suspend fun getImportantMatches(
        @Query("start", encoded = true) start: String? = null,
        @Query("init") init: Int? = null,
    ): MatchListResponseDto

    @GET("data/tab/league/new/{leagueId}")
    suspend fun getLeagueMatches(
        @Path("leagueId") leagueId: String,
        @Query("start", encoded = true) start: String? = null,
        @Query("init") init: Int? = null,
    ): MatchListResponseDto

    @GET
    suspend fun getMatchesByUrl(@Url url: String): MatchListResponseDto

    @GET("mobile/match/situation/{matchId}")
    suspend fun getMatchSituation(@Path("matchId") matchId: String): MatchSituationResponseDto

    @GET("mobile/match/lineup/{matchId}")
    suspend fun getMatchLineup(@Path("matchId") matchId: String): MatchLineupResponseDto

    @GET("mobile/match/analysis/{matchId}")
    suspend fun getMatchAnalysis(@Path("matchId") matchId: String): MatchAnalysisResponseDto

    @GET("mobile/match/highlights/{matchId}")
    suspend fun getMatchHighlights(@Path("matchId") matchId: String): MatchHighlightsResponseDto

    @GET("v2/config/data_menu?mark=gif&platform=iphone&version=714&install_time=1565782412")
    suspend fun getDataMenu(): DataMenuResponseDto

    @GET("v3/archive/app/channel/feeds")
    suspend fun getChannelFeeds(
        @Query("id") entityId: String,
        @Query("type") type: String,
    ): ChannelFeedsResponseDto

    @GET
    suspend fun getChannelFeedsByUrl(@Url url: String): ChannelFeedsResponseDto

    @GET("search")
    suspend fun search(
        @Query("keywords") keywords: String,
        @Query("type") type: String = "all",
        @Query("page") page: Int = 1,
    ): SearchResponseDto
}
