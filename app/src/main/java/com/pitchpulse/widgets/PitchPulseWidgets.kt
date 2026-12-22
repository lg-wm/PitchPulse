package com.pitchpulse.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.pitchpulse.MainActivity
import com.pitchpulse.PitchPulseApp
import com.pitchpulse.data.demo.DemoDataSource
import com.pitchpulse.data.remote.GoalApiMapper
import com.pitchpulse.domain.model.MatchStatus
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.notifications.LiveMatchNotificationManager
import com.pitchpulse.ui.theme.AccentPreset
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private data class WidgetSnapshot(
    val match: MatchSummary?,
    val accentPreset: AccentPreset,
    val primaryFavTeamName: String?,
)

private suspend fun loadWidgetSnapshot(context: Context): WidgetSnapshot {
    val app = context.applicationContext as? PitchPulseApp
    val settings = runCatching { app?.container?.settings?.settingsFlow?.first() }.getOrNull()
    val favTeams = runCatching { app?.container?.repository?.favoriteTeamsFlow?.first() }.getOrNull().orEmpty()
    val favTeamIds = favTeams.map { it.teamId }.toSet()
    val accentPreset = AccentPreset.fromKey(settings?.accentThemeKey)

    val live = DemoDataSource.getLiveMatches()
    val todayFixtures = DemoDataSource.getFixturesForDate(LocalDate.now())
    val tomorrowFixtures = DemoDataSource.getFixturesForDate(LocalDate.now().plusDays(1))
    val pool = (live + todayFixtures + tomorrowFixtures).distinctBy { it.id }

    val preferredMatch = pool.firstOrNull {
        (it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME) &&
            (it.homeTeam.id in favTeamIds || it.awayTeam.id in favTeamIds)
    } ?: pool.firstOrNull { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
        ?: pool.firstOrNull {
            it.status == MatchStatus.UPCOMING &&
                (it.homeTeam.id in favTeamIds || it.awayTeam.id in favTeamIds)
        }
        ?: pool.firstOrNull()

    return WidgetSnapshot(
        match = preferredMatch,
        accentPreset = accentPreset,
        primaryFavTeamName = favTeams.firstOrNull()?.teamName,
    )
}

private fun openMatchIntent(context: Context, matchId: String?): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (!matchId.isNullOrBlank()) {
            putExtra(LiveMatchNotificationManager.EXTRA_OPEN_MATCH_ID, matchId)
        }
    }

suspend fun refreshPitchPulseWidgets(context: Context) {
    runCatching {
        LiveScoreWidget().updateAll(context)
        NextMatchPillWidget().updateAll(context)
        GlanceAppWidgetManager(context).getGlanceIds(LiveScoreWidget::class.java)
    }
}

class LiveScoreWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LiveScoreWidget()
}

class NextMatchPillWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextMatchPillWidget()
}

/**
 * 4x2 Live Score / Matchday Card widget matching PitchPulse's flat dark OLED translucent aesthetic.
 */
class LiveScoreWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadWidgetSnapshot(context)
        provideContent {
            LiveScoreWidgetContent(context, snapshot)
        }
    }
}

@Composable
private fun LiveScoreWidgetContent(context: Context, snapshot: WidgetSnapshot) {
    val bgColor = Color(0xCC0D1117)
    val accentColor = snapshot.accentPreset.primary
    val textPrimary = ColorProvider(Color.White, Color.White)
    val textSecondary = ColorProvider(Color(0xFF9CA3AF), Color(0xFF9CA3AF))
    val accentProvider = ColorProvider(accentColor, accentColor)
    val liveRedProvider = ColorProvider(Color(0xFFEF4444), Color(0xFFEF4444))
    val match = snapshot.match

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(ColorProvider(bgColor, bgColor))
            .clickable(actionStartActivity(openMatchIntent(context, match?.id)))
            .padding(14.dp),
    ) {
        if (match == null) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "PitchPulse",
                    style = TextStyle(color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = "Tap to open live scores",
                    style = TextStyle(color = textSecondary, fontSize = 12.sp),
                )
            }
        } else {
            val isLive = match.status == MatchStatus.LIVE || match.status == MatchStatus.HALFTIME
            val statusLabel = when (match.status) {
                MatchStatus.LIVE -> match.clockDisplay ?: "LIVE"
                MatchStatus.HALFTIME -> "HT"
                MatchStatus.FINISHED -> "FT"
                MatchStatus.POSTPONED -> "PPD"
                MatchStatus.UPCOMING -> GoalApiMapper.formatLocalKickoffTime(match.kickoffUtcIso)
            }

            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = match.leagueName,
                        style = TextStyle(color = textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1,
                    )
                    Text(
                        text = if (isLive) "● $statusLabel" else statusLabel,
                        style = TextStyle(
                            color = if (isLive) liveRedProvider else accentProvider,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Spacer(GlanceModifier.height(10.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    WidgetTeamColumn(team = match.homeTeam, modifier = GlanceModifier.defaultWeight())

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = GlanceModifier.padding(horizontal = 8.dp),
                    ) {
                        val scoreText = if (match.homeScore != null && match.awayScore != null) {
                            "${match.homeScore}  –  ${match.awayScore}"
                        } else {
                            "VS"
                        }
                        Text(
                            text = scoreText,
                            style = TextStyle(
                                color = if (isLive) accentProvider else textPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }

                    WidgetTeamColumn(team = match.awayTeam, modifier = GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
private fun WidgetTeamColumn(team: TeamRef, modifier: GlanceModifier) {
    val badgeBg = Color(team.primaryColorHex)
    val textDark = (badgeBg.red * 0.299f + badgeBg.green * 0.587f + badgeBg.blue * 0.114f) > 0.6f
    val badgeFg = if (textDark) Color(0xFF0F172A) else Color.White

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = GlanceModifier
                .size(34.dp)
                .cornerRadius(17.dp)
                .background(ColorProvider(badgeBg, badgeBg)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = team.shortName.take(3).uppercase(),
                style = TextStyle(
                    color = ColorProvider(badgeFg, badgeFg),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = team.shortName.ifBlank { team.name.take(3) }.uppercase(),
            style = TextStyle(
                color = ColorProvider(Color.White, Color.White),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

/**
 * 4x1 Next Followed Match Pill widget showing the primary favorite team's next kickoff or live score.
 */
class NextMatchPillWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadWidgetSnapshot(context)
        provideContent {
            NextMatchPillContent(context, snapshot)
        }
    }
}

@Composable
private fun NextMatchPillContent(context: Context, snapshot: WidgetSnapshot) {
    val bgColor = Color(0xCC0D1117)
    val accent = snapshot.accentPreset.primary
    val textPrimary = ColorProvider(Color.White, Color.White)
    val textSecondary = ColorProvider(Color(0xFF9CA3AF), Color(0xFF9CA3AF))
    val accentProvider = ColorProvider(accent, accent)
    val match = snapshot.match

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ColorProvider(bgColor, bgColor))
            .clickable(actionStartActivity(openMatchIntent(context, match?.id)))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (match == null) {
            Text(
                text = "PitchPulse • Tap for matches",
                style = TextStyle(color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            )
        } else {
            val isLive = match.status == MatchStatus.LIVE || match.status == MatchStatus.HALFTIME
            val badge = when (match.status) {
                MatchStatus.LIVE -> "● ${match.clockDisplay ?: "LIVE"}"
                MatchStatus.HALFTIME -> "● HT"
                MatchStatus.FINISHED -> "FT"
                MatchStatus.POSTPONED -> "PPD"
                MatchStatus.UPCOMING -> GoalApiMapper.formatLocalKickoffTime(match.kickoffUtcIso)
            }
            val scoreOrVs = if (match.homeScore != null && match.awayScore != null) {
                "${match.homeScore}-${match.awayScore}"
            } else {
                "vs"
            }

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "${match.homeTeam.shortName.uppercase()} $scoreOrVs ${match.awayTeam.shortName.uppercase()}",
                        style = TextStyle(color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Text(
                        text = snapshot.primaryFavTeamName ?: match.leagueName,
                        style = TextStyle(color = textSecondary, fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = badge,
                    style = TextStyle(
                        color = if (isLive) ColorProvider(Color(0xFFEF4444), Color(0xFFEF4444)) else accentProvider,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}
