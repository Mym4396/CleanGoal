package com.cleangoal.app.feature.competition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.CompetitionSchedule
import com.cleangoal.app.feature.matches.MatchCard

@Composable
fun ScheduleFixturesTab(
    scheduleState: UiState<CompetitionSchedule>,
    isSwitchingRound: Boolean,
    bottomContentPadding: Dp,
    onSelectRound: (Int) -> Unit,
    onMatchClick: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val colorScheme = MaterialTheme.colorScheme

    when (scheduleState) {
        is UiState.Loading -> LoadingView(message = "正在加载赛程…", modifier = modifier)
        is UiState.Error -> ErrorRetryView(
            message = scheduleState.message,
            onRetry = onRetry,
            modifier = modifier.padding(bottom = bottomContentPadding),
        )
        is UiState.Empty -> EmptyStateView(
            title = scheduleState.message ?: "暂无赛程数据",
            icon = Icons.Rounded.CalendarMonth,
            modifier = modifier.padding(bottom = bottomContentPadding),
        )
        is UiState.Success -> {
            val schedule = scheduleState.data
            val roundsListState = rememberLazyListState()
            val selectedIdx = schedule.selectedRoundIndex.coerceIn(
                0,
                (schedule.rounds.size - 1).coerceAtLeast(0),
            )

            LaunchedEffect(selectedIdx, schedule.rounds.size) {
                if (schedule.rounds.isNotEmpty()) {
                    roundsListState.animateScrollToItem(selectedIdx)
                }
            }

            Column(modifier = modifier.fillMaxSize()) {
                if (schedule.rounds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onSelectRound(selectedIdx - 1) },
                            enabled = selectedIdx > 0 && !isSwitchingRound,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = "上一轮",
                            )
                        }

                        LazyRow(
                            state = roundsListState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(
                                items = schedule.rounds,
                                key = { idx, round -> "${idx}_${round.roundId}_${round.gameweek}_${round.name}" },
                            ) { idx, round ->
                                val isSelected = idx == selectedIdx
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectRound(idx) },
                                    label = {
                                        Text(
                                            text = round.name.ifBlank { "第${round.gameweek}轮" },
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colorScheme.primaryContainer,
                                        selectedLabelColor = colorScheme.onPrimaryContainer,
                                    ),
                                )
                            }
                        }

                        IconButton(
                            onClick = { onSelectRound(selectedIdx + 1) },
                            enabled = selectedIdx < schedule.rounds.lastIndex && !isSwitchingRound,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "下一轮",
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colorScheme.outlineVariant)
                }

                if (isSwitchingRound) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (schedule.matches.isEmpty()) {
                    EmptyStateView(
                        title = "本轮暂无比赛",
                        icon = Icons.Rounded.CalendarMonth,
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = bottomContentPadding),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 10.dp,
                            bottom = bottomContentPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(
                            items = schedule.matches,
                            key = { idx, m -> "${idx}_${m.matchId}" },
                        ) { _, match ->
                            MatchCard(
                                match = match,
                                showDatePrefix = true,
                                onClick = {
                                    if (match.matchId.isNotBlank()) onMatchClick(match.matchId)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
