package com.cleangoal.app.domain.repository

import com.cleangoal.app.domain.model.SearchPlayerItem
import com.cleangoal.app.domain.model.SearchResult
import com.cleangoal.app.domain.model.SearchTeamItem

interface SearchRepository {
    suspend fun searchAll(query: String): Result<SearchResult>
    suspend fun searchTeams(query: String, page: Int = 1): Result<List<SearchTeamItem>>
    suspend fun searchPlayers(query: String, page: Int = 1): Result<List<SearchPlayerItem>>
}
