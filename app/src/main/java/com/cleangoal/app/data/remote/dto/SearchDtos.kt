package com.cleangoal.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Clean search DTO. Junk fields (`products`, `users`, `groups`, `feed_accounts`, `experts`)
 * are intentionally omitted and dropped at deserialization.
 */
@Serializable
data class SearchResponseDto(
    val teams: List<SearchTeamDto> = emptyList(),
    val players: List<SearchPlayerDto> = emptyList(),
    // Polymorphic: JsonObject {"title":"赛程","data":[...]} when team matches, OR empty JsonArray [].
    val matches: JsonElement? = null,
    val news: List<NewsArticleDto> = emptyList(),
)

@Serializable
data class SearchTeamDto(
    @SerialName("team_id") val teamId: JsonPrimitive? = null,
    @SerialName("_raw_id") val rawId: JsonPrimitive? = null,
    @SerialName("team_name") val teamName: String = "",
    @SerialName("team_img") val teamImg: String? = null,
    val country: String? = null,
)

@Serializable
data class SearchPlayerDto(
    @SerialName("person_id") val personId: JsonPrimitive? = null,
    @SerialName("_raw_id") val rawId: JsonPrimitive? = null,
    @SerialName("person_name") val personName: String = "",
    @SerialName("person_img") val personImg: String? = null,
    val team: String? = null,
    val position: String? = null,
)

@Serializable
data class SearchMatchesBlockDto(
    val title: String? = null,
    val data: List<MatchListItemDto> = emptyList(),
)
