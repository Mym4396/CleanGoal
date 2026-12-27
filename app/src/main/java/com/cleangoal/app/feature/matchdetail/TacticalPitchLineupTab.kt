package com.cleangoal.app.feature.matchdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.EmptyStateView
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.LoadingView
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.domain.model.LineupPlayer
import com.cleangoal.app.domain.model.MatchDetailHeader
import com.cleangoal.app.domain.model.MatchEventType
import com.cleangoal.app.domain.model.MatchLineups
import kotlin.math.max

@Composable
fun TacticalPitchLineupTab(
    header: MatchDetailHeader,
    lineupsState: UiState<MatchLineups>,
    onPlayerClick: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (lineupsState) {
        is UiState.Loading -> LoadingView(message = "正在加载首发与替补阵容…", modifier = modifier)
        is UiState.Error -> ErrorRetryView(message = lineupsState.message, onRetry = onRetry, modifier = modifier)
        is UiState.Empty -> EmptyStateView(
            title = lineupsState.message ?: "首发阵容尚未公布",
            subtitle = "通常于赛前 1 小时左右更新",
            icon = Icons.Rounded.Groups,
            modifier = modifier,
        )
        is UiState.Success -> {
            LineupContent(
                header = header,
                lineups = lineupsState.data,
                onPlayerClick = onPlayerClick,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun LineupContent(
    header: MatchDetailHeader,
    lineups: MatchLineups,
    onPlayerClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.25f

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Team color legend bar
        item(key = "pitch_team_legend") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TeamColorKey(
                    name = header.homeTeamName,
                    logoUrl = header.homeTeamLogo,
                    jerseyColor = colorScheme.primary,
                )
                TeamColorKey(
                    name = header.awayTeamName,
                    logoUrl = header.awayTeamLogo,
                    jerseyColor = colorScheme.tertiary,
                )
            }
        }

        // Visual football tactical pitch Canvas + Starting XI overlays
        if (lineups.homeStarters.isNotEmpty() || lineups.awayStarters.isNotEmpty()) {
            item(key = "tactical_pitch") {
                FootballTacticalPitch(
                    homeStarters = lineups.homeStarters,
                    awayStarters = lineups.awayStarters,
                    homeJerseyColor = colorScheme.primary,
                    awayJerseyColor = colorScheme.tertiary,
                    isDark = isDark,
                    onPlayerClick = onPlayerClick,
                )
            }
        }

        // Substitutes section
        if (lineups.homeSubs.isNotEmpty() || lineups.awaySubs.isNotEmpty()) {
            item(key = "subs_header") {
                Text(
                    text = "替补阵容",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                )
            }

            item(key = "subs_columns") {
                val maxSubs = max(lineups.homeSubs.size, lineups.awaySubs.size)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDark) colorScheme.surfaceContainerLow else colorScheme.surface,
                    border = BorderStroke(if (isDark) 1.dp else 0.5.dp, colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        for (index in 0 until maxSubs) {
                            val homeSub = lineups.homeSubs.getOrNull(index)
                            val awaySub = lineups.awaySubs.getOrNull(index)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (homeSub != null) {
                                        SubstitutePlayerItem(
                                            player = homeSub,
                                            alignEnd = false,
                                            accentColor = colorScheme.primary,
                                            onClick = { onPlayerClick(homeSub.playerId) },
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (awaySub != null) {
                                        SubstitutePlayerItem(
                                            player = awaySub,
                                            alignEnd = true,
                                            accentColor = colorScheme.tertiary,
                                            onClick = { onPlayerClick(awaySub.playerId) },
                                        )
                                    }
                                }
                            }
                            if (index < maxSubs - 1) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp)
                                        .height(0.5.dp)
                                        .background(colorScheme.outlineVariant),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamColorKey(
    name: String,
    logoUrl: String?,
    jerseyColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(jerseyColor),
        )
        SafeAsyncImage(
            url = logoUrl,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            bypassDataSaver = true,
            placeholderColor = Color.Transparent,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class PositionedPlayer(
    val player: LineupPlayer,
    val xFraction: Float, // 0f..1f left to right
    val yFraction: Float, // 0f..1f top to bottom
    val isHome: Boolean,
)

@Composable
private fun FootballTacticalPitch(
    homeStarters: List<LineupPlayer>,
    awayStarters: List<LineupPlayer>,
    homeJerseyColor: Color,
    awayJerseyColor: Color,
    isDark: Boolean,
    onPlayerClick: (String) -> Unit,
) {
    val pitchBase = if (isDark) Color(0xFF0F4F2B) else Color(0xFF1B7A43)
    val pitchStripe = if (isDark) Color(0xFF0C4223) else Color(0xFF166E3B)
    val pitchLine = Color.White.copy(alpha = if (isDark) 0.34f else 0.48f)

    val positionedHome = remember(homeStarters) {
        layoutHalfPitch(players = homeStarters, isHome = true)
    }
    val positionedAway = remember(awayStarters) {
        layoutHalfPitch(players = awayStarters, isHome = false)
    }

    val pitchHeight = 580.dp
    val nodeWidth = 64.dp
    val nodeHeight = 52.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(pitchHeight)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, pitchLine.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
    ) {
        val boxWidth = maxWidth
        val boxHeight = maxHeight

        // Draw authentic mowed green pitch markings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val stripeCount = 10
            val stripeH = h / stripeCount
            for (i in 0 until stripeCount) {
                drawRect(
                    color = if (i % 2 == 0) pitchBase else pitchStripe,
                    topLeft = Offset(0f, i * stripeH),
                    size = Size(w, stripeH + 1f),
                )
            }

            val pad = 14.dp.toPx()
            val innerW = w - pad * 2f
            val innerH = h - pad * 2f
            val stroke = Stroke(width = 1.6.dp.toPx())

            // Outer boundary
            drawRect(
                color = pitchLine,
                topLeft = Offset(pad, pad),
                size = Size(innerW, innerH),
                style = stroke,
            )

            // Halfway line
            drawLine(
                color = pitchLine,
                start = Offset(pad, h / 2f),
                end = Offset(w - pad, h / 2f),
                strokeWidth = 1.6.dp.toPx(),
            )

            // Center circle & spot
            val centerRadius = innerW * 0.145f
            drawCircle(
                color = pitchLine,
                radius = centerRadius,
                center = Offset(w / 2f, h / 2f),
                style = stroke,
            )
            drawCircle(
                color = pitchLine,
                radius = 3.dp.toPx(),
                center = Offset(w / 2f, h / 2f),
            )

            // Top penalty box & 6-yard goal box
            val box18W = innerW * 0.56f
            val box18H = innerH * 0.14f
            val box6W = innerW * 0.28f
            val box6H = innerH * 0.055f

            drawRect(
                color = pitchLine,
                topLeft = Offset((w - box18W) / 2f, pad),
                size = Size(box18W, box18H),
                style = stroke,
            )
            drawRect(
                color = pitchLine,
                topLeft = Offset((w - box6W) / 2f, pad),
                size = Size(box6W, box6H),
                style = stroke,
            )
            drawCircle(
                color = pitchLine,
                radius = 2.5.dp.toPx(),
                center = Offset(w / 2f, pad + box18H * 0.72f),
            )

            // Bottom penalty box & 6-yard goal box
            drawRect(
                color = pitchLine,
                topLeft = Offset((w - box18W) / 2f, h - pad - box18H),
                size = Size(box18W, box18H),
                style = stroke,
            )
            drawRect(
                color = pitchLine,
                topLeft = Offset((w - box6W) / 2f, h - pad - box6H),
                size = Size(box6W, box6H),
                style = stroke,
            )
            drawCircle(
                color = pitchLine,
                radius = 2.5.dp.toPx(),
                center = Offset(w / 2f, h - pad - box18H * 0.72f),
            )
        }

        // Render players on pitch
        (positionedHome + positionedAway).forEach { positioned ->
            val offsetX = (boxWidth * positioned.xFraction - nodeWidth / 2f)
                .coerceIn(2.dp, (boxWidth - nodeWidth - 2.dp).coerceAtLeast(2.dp))
            val offsetY = (boxHeight * positioned.yFraction - nodeHeight / 2f)
                .coerceIn(2.dp, (boxHeight - nodeHeight - 2.dp).coerceAtLeast(2.dp))

            PitchPlayerNode(
                player = positioned.player,
                jerseyColor = if (positioned.isHome) homeJerseyColor else awayJerseyColor,
                onClick = { onPlayerClick(positioned.player.playerId) },
                modifier = Modifier
                    .offset(x = offsetX, y = offsetY)
                    .width(nodeWidth),
            )
        }
    }
}

@Composable
private fun PitchPlayerNode(
    player: LineupPlayer,
    jerseyColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pureColors = LocalCleanGoalColors.current
    val hasGoal = player.events.any {
        it.type == MatchEventType.GOAL || it.type == MatchEventType.PENALTY_GOAL
    }
    val hasRed = player.events.any {
        it.type == MatchEventType.RED_CARD || it.type == MatchEventType.SECOND_YELLOW
    }
    val hasYellow = !hasRed && player.events.any { it.type == MatchEventType.YELLOW_CARD }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = player.playerId.isNotBlank(), onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(jerseyColor)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = player.shirtNumber.ifBlank { "•" },
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 11.sp,
                )
            }

            if (player.isCaptain) {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(pureColors.yellowCard)
                        .border(0.8.dp, Color.Black.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "C",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.Black,
                        lineHeight = 9.sp,
                    )
                }
            }

            if (hasGoal) {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .align(Alignment.TopStart)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsSoccer,
                        contentDescription = "进球",
                        tint = Color(0xFF006B3A),
                        modifier = Modifier.size(11.dp),
                    )
                }
            }

            if (hasRed || hasYellow) {
                Box(
                    modifier = Modifier
                        .size(width = 7.dp, height = 10.dp)
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(if (hasRed) pureColors.relegationRed else pureColors.yellowCard)
                        .border(0.5.dp, Color.White, RoundedCornerShape(1.5.dp)),
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.52f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        ) {
            Text(
                text = player.name.substringAfterLast("·").substringAfterLast("-"),
                color = Color.White,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SubstitutePlayerItem(
    player: LineupPlayer,
    alignEnd: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = player.playerId.isNotBlank(), onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!alignEnd) {
            ShirtNumberPill(number = player.shirtNumber, color = accentColor)
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier.weight(1f, fill = false),
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
        ) {
            Text(
                text = player.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (player.positionLabel.isNotBlank() || player.events.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (player.positionLabel.isNotBlank()) {
                        Text(
                            text = player.positionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    player.events.take(2).forEach { ev ->
                        EventTypeIcon(type = ev.type, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }

        if (alignEnd) {
            Spacer(modifier = Modifier.width(8.dp))
            ShirtNumberPill(number = player.shirtNumber, color = accentColor)
        }
    }
}

@Composable
private fun ShirtNumberPill(
    number: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number.ifBlank { "-" },
            style = MaterialTheme.typography.labelSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

/**
 * Maps up to 11 starting players cleanly onto their half of the pitch using `positionX` / `positionY`
 * with automatic collision-free horizontal spacing when multiple players share the same line.
 */
private fun layoutHalfPitch(
    players: List<LineupPlayer>,
    isHome: Boolean,
): List<PositionedPlayer> {
    if (players.isEmpty()) return emptyList()

    // Group players by normalized longitudinal depth bucket (0 = GK, 1 = DEF, 2 = DM, 3 = MID, 4 = AM, 5 = FWD)
    val buckets = players.groupBy { resolveDepthBucket(it) }
    val sortedBuckets = buckets.keys.sorted()

    // Evenly distribute active depth lines in each half-pitch so lines never overlap vertically
    val lineCount = sortedBuckets.size
    val yMin = if (isHome) 0.065f else 0.935f
    val yMax = if (isHome) 0.445f else 0.555f

    val result = mutableListOf<PositionedPlayer>()
    sortedBuckets.forEachIndexed { lineIdx, bucket ->
        val progress = if (lineCount <= 1) 0.5f else lineIdx.toFloat() / (lineCount - 1).toFloat()
        val yFraction = yMin + (yMax - yMin) * progress
        val linePlayers = buckets[bucket].orEmpty()
            .sortedBy { resolveHorizontalOrder(it.positionY, isHome) }

        val count = linePlayers.size
        linePlayers.forEachIndexed { idx, player ->
            val explicitX = resolveExplicitHorizontalFraction(player.positionY, isHome)
            val evenX = (idx + 1f) / (count + 1f)
            // Blend explicit coordinate with even spacing when multiple players share the line
            val xFraction = if (count == 1 && explicitX != null) {
                explicitX
            } else if (explicitX != null && count <= 5) {
                val minGap = 0.16f
                val adjusted = evenX.coerceIn(0.11f, 0.89f)
                // Prefer even spacing if explicit coordinates would collide
                val explicitValues = linePlayers.mapNotNull { resolveExplicitHorizontalFraction(it.positionY, isHome) }
                val hasCollision = explicitValues.size != count ||
                    explicitValues.zipWithNext().any { (a, b) -> kotlin.math.abs(b - a) < minGap }
                if (hasCollision) adjusted else explicitX
            } else {
                evenX.coerceIn(0.11f, 0.89f)
            }
            result += PositionedPlayer(
                player = player,
                xFraction = xFraction,
                yFraction = yFraction,
                isHome = isHome,
            )
        }
    }
    return result
}

private fun resolveDepthBucket(player: LineupPlayer): Int {
    val px = player.positionX?.trim()?.uppercase().orEmpty()
    return when {
        px == "GK" -> 0
        px.startsWith("D") && px != "DM" -> 1
        px == "DM" -> 2
        px == "M" || px == "MC" || px == "ML" || px == "MR" -> 3
        px == "AM" -> 4
        px.startsWith("A") || px == "F" || px == "ST" -> 5
        player.positionLabel.contains("门将") -> 0
        player.positionLabel.contains("后卫") -> 1
        player.positionLabel.contains("中场") -> 3
        player.positionLabel.contains("前锋") -> 5
        player.formationPlace == 1 -> 0
        player.formationPlace in 2..5 -> 1
        player.formationPlace in 6..8 -> 3
        else -> 5
    }
}

private fun resolveHorizontalOrder(positionY: String?, isHome: Boolean): Float {
    val raw = when (positionY?.trim()?.uppercase()) {
        "L", "LM", "LB", "LW" -> 0.14f
        "CL", "LC" -> 0.34f
        "C" -> 0.50f
        "CR", "RC" -> 0.66f
        "R", "RM", "RB", "RW" -> 0.86f
        else -> 0.50f
    }
    return if (isHome) raw else (1f - raw)
}

private fun resolveExplicitHorizontalFraction(positionY: String?, isHome: Boolean): Float? {
    val raw = when (positionY?.trim()?.uppercase()) {
        "L" -> 0.15f
        "CL", "LC" -> 0.34f
        "C" -> 0.50f
        "CR", "RC" -> 0.66f
        "R" -> 0.85f
        else -> null
    } ?: return null
    return if (isHome) raw else (1f - raw)
}
