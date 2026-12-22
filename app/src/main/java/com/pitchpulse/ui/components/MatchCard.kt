package com.pitchpulse.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchpulse.data.remote.GoalApiMapper
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.MatchStatus
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.ui.theme.CardAmber
import com.pitchpulse.ui.theme.GoogleSansFlex

private val MatchCardShape = RoundedCornerShape(24.dp)
private val CompactCardShape = RoundedCornerShape(22.dp)

@Composable
fun MatchCard(
    match: MatchSummary,
    isFavoriteTeamInMatch: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    isPinnedLive: Boolean = false,
    onTogglePinLive: (() -> Unit)? = null,
    isNotificationsEnabled: Boolean = true,
    onToggleNotifications: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isLive = match.status == MatchStatus.LIVE || match.status == MatchStatus.HALFTIME
    val accentColor = MaterialTheme.colorScheme.primary
    val kickoffLabel = remember(match.kickoffUtcIso) {
        GoalApiMapper.formatLocalKickoffTime(match.kickoffUtcIso)
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = MatchCardShape,
        isLive = isLive,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = match.round ?: match.leagueName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                when (match.status) {
                    MatchStatus.LIVE -> LivePulseBadge(match.clockDisplay ?: "LIVE")
                    MatchStatus.HALFTIME -> LivePulseBadge("HT")
                    MatchStatus.FINISHED -> Text(
                        text = "FT",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MatchStatus.POSTPONED -> Text(
                        text = "PPD",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = CardAmber,
                    )
                    MatchStatus.UPCOMING -> Text(
                        text = kickoffLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = accentColor,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TeamScoreRow(
                        name = match.homeTeam.name,
                        team = match.homeTeam,
                        score = match.homeScore,
                        isLive = isLive,
                        isLeadingOrTied = (match.homeScore ?: 0) >= (match.awayScore ?: 0) && match.homeScore != null,
                    )
                    TeamScoreRow(
                        name = match.awayTeam.name,
                        team = match.awayTeam,
                        score = match.awayScore,
                        isLive = isLive,
                        isLeadingOrTied = (match.awayScore ?: 0) >= (match.homeScore ?: 0) && match.awayScore != null,
                    )
                }

                if (onToggleFavorite != null || onToggleNotifications != null || (isLive && onTogglePinLive != null)) {
                    Spacer(Modifier.width(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        if (onToggleNotifications != null) {
                            IconButton(onClick = onToggleNotifications, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (isNotificationsEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                    contentDescription = if (isNotificationsEnabled) "Mute match notifications" else "Enable match notifications",
                                    tint = if (isNotificationsEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (isLive && onTogglePinLive != null) {
                            IconButton(onClick = onTogglePinLive, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (isPinnedLive) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (isPinnedLive) "Unpin live update" else "Pin live match to Now Bar",
                                    tint = if (isPinnedLive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (onToggleFavorite != null) {
                            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (isFavoriteTeamInMatch) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isFavoriteTeamInMatch) CardAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact frosted-glass match card (~172.dp wide) for the top horizontal carousel on MatchesScreen.
 */
@Composable
fun CompactMatchCard(
    match: MatchSummary,
    isNotificationsEnabled: Boolean,
    onClick: () -> Unit,
    onToggleNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLive = match.status == MatchStatus.LIVE || match.status == MatchStatus.HALFTIME
    val accentColor = MaterialTheme.colorScheme.primary
    val leagueCode = remember(match.leagueKey) {
        LeagueRegistry.byKey(match.leagueKey)?.shortName ?: match.leagueName.take(8)
    }
    val kickoffLabel = remember(match.kickoffUtcIso) {
        GoalApiMapper.formatLocalKickoffTime(match.kickoffUtcIso)
    }

    GlassCard(
        modifier = modifier.width(172.dp),
        shape = CompactCardShape,
        isLive = isLive,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLive) {
                    LivePulseBadge(match.clockDisplay ?: "LIVE")
                } else {
                    Text(
                        text = "$leagueCode • ${if (match.status == MatchStatus.FINISHED) "FT" else kickoffLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (match.status == MatchStatus.UPCOMING) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                IconButton(
                    onClick = onToggleNotifications,
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = if (isNotificationsEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        contentDescription = if (isNotificationsEnabled) "Mute match" else "Notify match",
                        tint = if (isNotificationsEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactTeamColumn(team = match.homeTeam)
                Text(
                    text = if (match.homeScore != null && match.awayScore != null) {
                        "${match.homeScore}-${match.awayScore}"
                    } else {
                        "VS"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (isLive) accentColor else MaterialTheme.colorScheme.onSurface,
                )
                CompactTeamColumn(team = match.awayTeam)
            }
        }
    }
}

@Composable
private fun CompactTeamColumn(team: TeamRef) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        TeamCrest(team = team, size = 30.dp)
        Spacer(Modifier.height(4.dp))
        Text(
            text = team.shortName.take(3).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun TeamScoreRow(
    name: String,
    team: TeamRef,
    score: Int?,
    isLive: Boolean,
    isLeadingOrTied: Boolean,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamCrest(team = team, size = 34.dp)
        Spacer(Modifier.width(11.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isLeadingOrTied || score == null) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (score == null || isLeadingOrTied) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = score?.toString() ?: "–",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = GoogleSansFlex,
                fontSize = if (isLive) 22.sp else 19.sp,
                fontWeight = if (isLeadingOrTied || isLive) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = when {
                score == null -> MaterialTheme.colorScheme.onSurfaceVariant
                isLive && isLeadingOrTied -> accentColor
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
