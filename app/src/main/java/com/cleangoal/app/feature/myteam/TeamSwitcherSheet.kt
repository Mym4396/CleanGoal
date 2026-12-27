package com.cleangoal.app.feature.myteam

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.database.FavoriteEntity
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.domain.model.PopularClubPreset
import com.cleangoal.app.domain.model.SearchTeamItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamSwitcherSheet(
    primaryTeamId: String?,
    followedTeams: List<FavoriteEntity>,
    popularClubs: List<PopularClubPreset>,
    selectedLeague: String,
    searchQuery: String,
    isSearching: Boolean,
    searchResults: List<SearchTeamItem>,
    searchError: String?,
    onDismiss: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRetrySearch: () -> Unit,
    onSelectLeague: (String) -> Unit,
    onSelectPrimaryTeam: (teamId: String, teamName: String, logoUrl: String?) -> Unit,
    onToggleFollowTeam: (teamId: String, teamName: String, logoUrl: String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorScheme = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "切换主队",
                        style = MaterialTheme.typography.titleLarge,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = "选择你的主队，或管理已关注俱乐部",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭",
                    )
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            TeamPickerContent(
                searchQuery = searchQuery,
                isSearching = isSearching,
                searchResults = searchResults,
                searchError = searchError,
                selectedLeague = selectedLeague,
                popularClubs = popularClubs,
                selectedTeamId = primaryTeamId,
                onSearchQueryChange = onSearchQueryChange,
                onRetrySearch = onRetrySearch,
                onSelectLeague = onSelectLeague,
                onSelectTeam = onSelectPrimaryTeam,
                bottomPadding = 16.dp,
                showWelcomeHeader = false,
                headerSlot = if (followedTeams.isNotEmpty()) {
                    {
                        FollowedTeamsQuickSection(
                            primaryTeamId = primaryTeamId,
                            followedTeams = followedTeams,
                            onSelectPrimaryTeam = onSelectPrimaryTeam,
                            onUnfollowTeam = onToggleFollowTeam,
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FollowedTeamsQuickSection(
    primaryTeamId: String?,
    followedTeams: List<FavoriteEntity>,
    onSelectPrimaryTeam: (teamId: String, teamName: String, logoUrl: String?) -> Unit,
    onUnfollowTeam: (teamId: String, teamName: String, logoUrl: String?) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "已关注球队 (${followedTeams.size})",
            style = MaterialTheme.typography.titleSmall,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = followedTeams,
                key = { it.entityKey },
            ) { fav ->
                val isPrimary = fav.entityId == primaryTeamId
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isPrimary) {
                        colorScheme.primaryContainer.copy(alpha = if (isDark) 0.4f else 0.65f)
                    } else if (isDark) {
                        colorScheme.surfaceContainerLow
                    } else {
                        colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isPrimary) 1.5.dp else 0.75.dp,
                        color = if (isPrimary) colorScheme.primary else colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onSelectPrimaryTeam(fav.entityId, fav.name, fav.logoUrl)
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SafeAsyncImage(
                            url = fav.logoUrl,
                            contentDescription = fav.name,
                            contentScale = ContentScale.Fit,
                            bypassDataSaver = true,
                            placeholderColor = Color.Transparent,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = fav.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isPrimary) "当前主队" else "点击设为主队",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPrimary) colorScheme.primary else colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isPrimary) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "当前主队",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { onUnfollowTeam(fav.entityId, fav.name, fav.logoUrl) },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "取消关注${fav.name}",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
