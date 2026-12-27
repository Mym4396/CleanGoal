package com.cleangoal.app.feature.matches

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleangoal.app.core.preferences.FeedCardStyle
import com.cleangoal.app.core.theme.LocalFeedCardStyle
import com.cleangoal.app.core.theme.LocalListDensity
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.MatchRowScoreStyle
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.domain.model.MatchStatus
import com.cleangoal.app.domain.model.MatchSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val KICKOFF_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

enum class MatchCardGroupPosition {
    STANDALONE,
    SINGLE,
    FIRST,
    MIDDLE,
    LAST,
}

@Composable
fun MatchCard(
    match: MatchSummary,
    modifier: Modifier = Modifier,
    showScores: Boolean = true,
    onRevealScore: (() -> Unit)? = null,
    highlightTeamId: String? = null,
    showDatePrefix: Boolean = false,
    positionInGroup: MatchCardGroupPosition = MatchCardGroupPosition.STANDALONE,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f
    val isLive = match.status == MatchStatus.PLAYING
    val cardStyle = LocalFeedCardStyle.current
    val density = LocalListDensity.current
    val verticalPad = (density.itemVerticalPaddingDp - 2).coerceAtLeast(8).dp

    val cardBg = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface
    val isGroupedMode = cardStyle != FeedCardStyle.FLOATING && positionInGroup != MatchCardGroupPosition.STANDALONE

    val cardShape = if (isGroupedMode) {
        when (positionInGroup) {
            MatchCardGroupPosition.SINGLE -> RoundedCornerShape(20.dp)
            MatchCardGroupPosition.FIRST -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            MatchCardGroupPosition.MIDDLE -> RoundedCornerShape(0.dp)
            MatchCardGroupPosition.LAST -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
            MatchCardGroupPosition.STANDALONE -> RoundedCornerShape(16.dp)
        }
    } else {
        RoundedCornerShape(16.dp)
    }

    val showBottomHairline = isGroupedMode &&
        (positionInGroup == MatchCardGroupPosition.FIRST || positionInGroup == MatchCardGroupPosition.MIDDLE)

    val border = if (cardStyle == FeedCardStyle.FLOATING && !isDark) {
        BorderStroke(0.5.dp, colorScheme.outlineVariant.copy(alpha = 0.35f))
    } else {
        null
    }

    val localTime = formatMatchKickoff(match.startTimeEpochMillis, includeDate = showDatePrefix)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "${match.competitionName} ${match.homeTeamName} 对阵 ${match.awayTeamName}"
            },
        shape = cardShape,
        color = cardBg,
        border = border,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle vertical live accent bar instead of a jarring red box border.
            if (isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(3.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                        .background(pureColors.liveRed),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = verticalPad),
            ) {
            // Top meta row: Competition + Round | Status / Live minute / Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val metaTitle = buildString {
                    append(match.competitionName)
                    if (match.roundLabel.isNotBlank()) {
                        append(" · ")
                        append(match.roundLabel)
                    }
                }
                Text(
                    text = metaTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(8.dp))

                MatchStatusBadge(
                    status = match.status,
                    minuteDisplay = match.minuteDisplay,
                    kickoffDisplay = localTime,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main 3-column score row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Home team (right aligned)
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (match.homeRedCards > 0) {
                        RedCardBadge(count = match.homeRedCards)
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = match.homeTeamName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (match.homeTeamId == highlightTeamId) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (match.homeTeamId == highlightTeamId) colorScheme.primary else colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SafeAsyncImage(
                        url = match.homeTeamLogo,
                        contentDescription = match.homeTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(28.dp),
                    )
                }

                // Center score column (fixed width for vertical tabular alignment)
                Box(
                    modifier = Modifier
                        .width(82.dp)
                        .padding(horizontal = 4.dp)
                        .then(
                            if (!showScores && match.status != MatchStatus.FIXTURE && onRevealScore != null) {
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onRevealScore)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val hasNumericScore = match.homeScore != null && match.awayScore != null
                    when {
                        match.status == MatchStatus.FIXTURE || match.status == MatchStatus.POSTPONED || !hasNumericScore -> {
                            Text(
                                text = "VS",
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        !showScores -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "• - •",
                                    style = MatchRowScoreStyle,
                                    color = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = "${match.homeScore} - ${match.awayScore}",
                                style = MatchRowScoreStyle,
                                color = if (isLive) pureColors.liveRed else colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Away team (left aligned)
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SafeAsyncImage(
                        url = match.awayTeamLogo,
                        contentDescription = match.awayTeamName,
                        contentScale = ContentScale.Fit,
                        bypassDataSaver = true,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = match.awayTeamName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (match.awayTeamId == highlightTeamId) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (match.awayTeamId == highlightTeamId) colorScheme.primary else colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (match.awayRedCards > 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        RedCardBadge(count = match.awayRedCards)
                    }
                }
            }

            // Optional halftime / penalty sub-row
            if (showScores && (match.homeHalftimeScore != null || match.homePenaltyScore != null)) {
                val subText = buildList {
                    if (match.homeHalftimeScore != null && match.awayHalftimeScore != null) {
                        add("半场 ${match.homeHalftimeScore}-${match.awayHalftimeScore}")
                    }
                    if (match.homePenaltyScore != null && match.awayPenaltyScore != null) {
                        add("点球 ${match.homePenaltyScore}-${match.awayPenaltyScore}")
                    }
                }.joinToString(" · ")

                if (subText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            }

            if (showBottomHairline) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colorScheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
fun MatchStatusBadge(
    status: MatchStatus,
    minuteDisplay: String?,
    kickoffDisplay: String,
    modifier: Modifier = Modifier,
) {
    val pureColors = LocalCleanGoalColors.current
    val colorScheme = MaterialTheme.colorScheme

    when (status) {
        MatchStatus.PLAYING -> {
            val pulse = rememberInfiniteTransition(label = "live_dot_pulse")
            val dotAlpha by pulse.animateFloat(
                initialValue = 1f,
                targetValue = 0.25f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 750),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "live_dot_alpha",
            )
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(999.dp),
                color = pureColors.liveRed.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(pureColors.liveRed),
                    )
                    Text(
                        text = minuteDisplay?.takeIf { it.isNotBlank() } ?: "进行中",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = pureColors.liveRed,
                    )
                }
            }
        }
        MatchStatus.FIXTURE -> {
            Text(
                text = kickoffDisplay,
                style = MaterialTheme.typography.labelSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.primary,
                modifier = modifier,
            )
        }
        MatchStatus.PLAYED -> {
            Text(
                text = "已结束",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                modifier = modifier,
            )
        }
        MatchStatus.POSTPONED -> {
            Surface(
                modifier = modifier,
                shape = RoundedCornerShape(6.dp),
                color = colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = "推迟",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun RedCardBadge(count: Int) {
    val pureColors = LocalCleanGoalColors.current
    Box(
        modifier = Modifier
            .size(width = 10.dp, height = 13.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(pureColors.relegationRed),
        contentAlignment = Alignment.Center,
    ) {
        if (count > 1) {
            Text(
                text = count.toString(),
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 9.sp,
            )
        }
    }
}

private val DATE_TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.US)

fun formatMatchKickoff(
    epochMillis: Long,
    includeDate: Boolean = false,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    if (epochMillis <= 0L) return "--:--"
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
    return if (includeDate) zdt.format(DATE_TIME_FMT) else zdt.format(KICKOFF_TIME_FMT)
}
