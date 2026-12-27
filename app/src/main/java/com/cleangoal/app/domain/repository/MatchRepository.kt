package com.cleangoal.app.domain.repository

import com.cleangoal.app.domain.model.MatchAnalysis
import com.cleangoal.app.domain.model.MatchHighlights
import com.cleangoal.app.domain.model.MatchLineups
import com.cleangoal.app.domain.model.MatchPage
import com.cleangoal.app.domain.model.MatchSituation
import com.cleangoal.app.domain.model.MatchSummary
import com.cleangoal.app.domain.model.MatchTab
import com.cleangoal.app.domain.model.NewsArticle

interface MatchRepository {
    suspend fun getCleanMatchTabs(): Result<List<MatchTab>>
    suspend fun getMatches(tab: MatchTab, startParam: String? = null): Result<MatchPage>
    suspend fun getLiveSoccerScores(): Result<List<MatchSummary>>
    suspend fun getMatchSituation(matchId: String): Result<MatchSituation>
    suspend fun getMatchLineups(matchId: String): Result<MatchLineups>
    suspend fun getMatchAnalysis(matchId: String): Result<MatchAnalysis>
    suspend fun getMatchHighlights(matchId: String): Result<MatchHighlights>
    suspend fun getMatchRelatedNews(homeTeamId: String, awayTeamId: String): Result<List<NewsArticle>>
}
