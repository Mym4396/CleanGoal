package com.cleangoal.app.feature.myteam

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.SearchTeamItem

@Composable
fun TeamPickerContent(
    searchQuery: String,
    isSearching: Boolean,
    searchResults: List<SearchTeamItem>,
    searchError: String?,
    selectedLeague: String,
    popularClubs: List<PopularClubPreset>,
    selectedTeamId: String?,
    onSearchQueryChange: (String) -> Unit,
    onRetrySearch: () -> Unit,
    onSelectLeague: (String) -> Unit,
    onSelectTeam: (teamId: String, teamName: String, logoUrl: String?) -> Unit,
    bottomPadding: Dp,
    showWelcomeHeader: Boolean = true,
    headerSlot: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val filteredClubs = MyTeamUiState.filterClubsByLeague(popularClubs, selectedLeague)
    val clubRows = filteredClubs.chunked(3)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = bottomPadding + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showWelcomeHeader) {
            item(key = "welcome_banner") {
                TeamPickerWelcomeBanner(
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        if (headerSlot != null) {
            item(key = "custom_header_slot") {
                headerSlot()
            }
        }

        item(key = "team_search_bar") {
            TeamSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                onSearchDone = { keyboardController?.hide() },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (searchQuery.isNotBlank()) {
            when {
                isSearching -> {
                    item(key = "search_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp,
                            )
                        }
                    }
                }

                !searchError.isNullOrBlank() -> {
                    item(key = "search_error") {
                        ErrorRetryView(
                            message = searchError,
                            onRetry = onRetrySearch,
                            modifier = Modifier.height(220.dp),
                        )
                    }
                }

                searchResults.isEmpty() -> {
                    item(key = "search_empty") {
                        EmptyStateView(
                            title = "未找到相关球队",
                            subtitle = "试试输入球队中文全称或简称，如“皇家马德里”、“阿森纳”",
                            icon = Icons.Rounded.Search,
                            modifier = Modifier.height(220.dp),
                        )
                    }
                }

                else -> {
                    item(key = "search_result_header") {
                        Text(
                            text = "搜索结果 (${searchResults.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    items(
                        items = searchResults,
                        key = { "search_${it.teamId}" },
                    ) { team ->
                        SearchTeamResultCard(
                            team = team,
                            isSelected = team.teamId == selectedTeamId,
                            onClick = { onSelectTeam(team.teamId, team.name, team.logoUrl) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        } else {
            item(key = "league_filter_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = MyTeamUiState.LEAGUE_FILTERS,
                        key = { it },
                    ) { league ->
                        val selected = league == selectedLeague
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLeague(league) },
                            label = {
                                Text(
                                    text = league,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }

            if (clubRows.isEmpty()) {
                item(key = "clubs_empty") {
                    EmptyStateView(
                        title = "该分类暂无预设球队",
                        subtitle = "可使用上方搜索框查找全球任意俱乐部",
                        icon = Icons.Rounded.Shield,
                        modifier = Modifier.height(200.dp),
                    )
                }
            } else {
                items(
                    items = clubRows,
                    key = { row -> row.joinToString("_") { it.teamId } },
                ) { rowClubs ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowClubs.forEach { club ->
                            PopularClubGridCard(
                                club = club,
                                isSelected = club.teamId == selectedTeamId,
                                onClick = { onSelectTeam(club.teamId, club.name, club.logoUrl) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowClubs.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamPickerWelcomeBanner(
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(
            width = if (isDark) 1.dp else 0.5.dp,
            color = colorScheme.outlineVariant,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.10f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "定制你的专属主队主页",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "一键掌握主队赛程、近期战绩、纯净新闻与阵容数据，零广告免登录",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TeamSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        placeholder = {
            Text(
                text = "搜索球队（如：皇马、阿森纳、申花…）",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "搜索球队",
                tint = colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空搜索",
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colorScheme.surfaceContainer,
            unfocusedContainerColor = colorScheme.surfaceContainer,
            focusedBorderColor = colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun PopularClubGridCard(
    club: PopularClubPreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = when {
            isSelected -> colorScheme.primaryContainer.copy(alpha = if (isDark) 0.35f else 0.5f)
            isDark -> colorScheme.surfaceContainerLow
            else -> colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else if (isDark) 1.dp else 0.5.dp,
            color = if (isSelected) colorScheme.primary else colorScheme.outlineVariant,
        ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!club.logoUrl.isNullOrBlank()) {
                    SafeAsyncImage(
                        url = club.logoUrl,
                        contentDescription = club.name,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(42.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.85f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = club.name.take(2),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = club.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = club.league,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "当前主队",
                        tint = colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTeamResultCard(
    team: SearchTeamItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else if (isDark) 1.dp else 0.5.dp,
            color = if (isSelected) colorScheme.primary else colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SafeAsyncImage(
                url = team.logoUrl,
                contentDescription = team.name,
                contentScale = ContentScale.Fit,
                bypassDataSaver = true,
                placeholderColor = Color.Transparent,
                modifier = Modifier.size(38.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = team.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (team.country.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = team.country,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) colorScheme.primary else colorScheme.primaryContainer,
            ) {
                Text(
                    text = if (isSelected) "当前主队" else "设为主队",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) colorScheme.onPrimary else colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}
