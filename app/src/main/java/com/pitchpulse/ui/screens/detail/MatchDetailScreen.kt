package com.pitchpulse.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchpulse.data.remote.GoalApiMapper
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.domain.model.DataSourceMode
import com.pitchpulse.domain.model.LineupPlayer
import com.pitchpulse.domain.model.MatchDetail
import com.pitchpulse.domain.model.MatchEvent
import com.pitchpulse.domain.model.MatchEventType
import com.pitchpulse.domain.model.MatchStatus
import com.pitchpulse.domain.model.StandingRow
import com.pitchpulse.domain.model.TeamLineup
import com.pitchpulse.ui.components.FootballPitchLineup
import com.pitchpulse.ui.components.FormPills
import com.pitchpulse.ui.components.GlassCard
import com.pitchpulse.ui.components.GlassFloatingTopBar
import com.pitchpulse.ui.components.InfoBanner
import com.pitchpulse.ui.components.LivePulseBadge
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.components.StatBarRow
import com.pitchpulse.ui.components.TeamCrest
import com.pitchpulse.ui.theme.CardAmber
import com.pitchpulse.ui.theme.InfoBlue
import com.pitchpulse.ui.theme.PitchGreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class MatchDetailUiState(
    val detail: MatchDetail? = null,
    val standings: List<StandingRow> = emptyList(),
    val isLoading: Boolean = true,
    val banner: String? = null,
)

class MatchDetailViewModel(
    private val matchId: String,
    private val repository: FootballRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(MatchDetailUiState())
    val state: StateFlow<MatchDetailUiState> = _state.asStateFlow()

    init {
        load(forceRefresh = false)
        startForegroundPolling()
    }

    fun refresh() = load(forceRefresh = true)

    private fun load(forceRefresh: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = it.detail == null, banner = null) }
            val result = repository.getMatchDetail(matchId, forceRefresh = forceRefresh)
            val leagueKey = result.data?.summary?.leagueKey
            val standings = if (leagueKey != null) {
                repository.getStandings(leagueKey, forceRefresh = false).data.rows
            } else emptyList()

            _state.update {
                it.copy(
                    detail = result.data ?: it.detail,
                    standings = standings,
                    isLoading = false,
                    banner = result.errorBanner,
                )
            }
        }
    }

    private fun startForegroundPolling() {
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                val settings = repository.settings.settingsFlow.first()
                val status = _state.value.detail?.summary?.status
                val shouldPoll = settings.autoPollLiveMatches &&
                    settings.dataSourceMode == DataSourceMode.GOAL_API &&
                    (status == MatchStatus.LIVE || status == MatchStatus.HALFTIME)
                if (shouldPoll) load(forceRefresh = true)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailScreen(
    viewModel: MatchDetailViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val tabs = remember { listOf("Timeline", "Lineups", "Stats", "Analysis", "Table") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var inspectedPlayer by remember { mutableStateOf<Pair<LineupPlayer, String>?>(null) }

    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .haze(state = topBarHaze)
                .padding(top = statusTop + 76.dp),
        ) {
            if (state.isLoading && state.detail == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PitchGreen)
                }
            } else {
                val detail = state.detail
                if (detail == null) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            state.banner ?: "Unable to load match details.",
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                } else {
                    state.banner?.let {
                        InfoBanner(text = it, isWarning = true, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    }

                    HeroScoreHeader(detail)

                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        edgePadding = 16.dp,
                        divider = {},
                    ) {
                        tabs.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                selectedContentColor = PitchGreen,
                                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                text = {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (selectedTab == idx) PitchGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> TimelineTab(detail, navBottom)
                        1 -> LineupsTab(detail, navBottom, onPlayerClick = { p, team -> inspectedPlayer = p to team })
                        2 -> StatsTab(detail, navBottom)
                        3 -> AnalysisTab(detail, navBottom)
                        4 -> MatchTableTab(detail, state.standings, navBottom)
                    }
                }
            }
        }

        CompositionLocalProvider(LocalChromeHazeState provides topBarHaze) {
            GlassFloatingTopBar(
                modifier = Modifier.align(Alignment.TopCenter),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                title = {
                    Text(
                        text = state.detail?.summary?.leagueName ?: "Match Centre",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
            )
        }
    }

    inspectedPlayer?.let { (player, teamName) ->
        ModalBottomSheet(
            onDismissRequest = { inspectedPlayer = null },
            containerColor = Color(0xFF0E141C),
            contentColor = Color.White,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                Text(
                    text = "#${player.number ?: "-"} ${player.name}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$teamName • ${player.position}${if (player.isCaptain) " • Captain" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB8C2CC),
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatChip("Goals", player.goals.toString())
                    StatChip("Yellow", player.yellowCards.toString())
                    StatChip("Red", player.redCards.toString())
                    player.subbedOffMinute?.let { StatChip("Sub off", "${it}'") }
                    player.rating?.let { StatChip("Rating", String.format("%.1f", it)) }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeroScoreHeader(detail: MatchDetail) {
    val m = detail.summary
    val isLive = m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME
    val kickoffLabel = remember(m.kickoffUtcIso) { GoalApiMapper.formatLocalKickoffTime(m.kickoffUtcIso) }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        isLive = isLive,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TeamCrest(m.homeTeam, size = 50.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = m.homeTeam.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (m.homeScore != null && m.awayScore != null) "${m.homeScore} – ${m.awayScore}" else "vs",
                        style = MaterialTheme.typography.displaySmall,
                        color = if (isLive) PitchGreen else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    when (m.status) {
                        MatchStatus.LIVE -> LivePulseBadge(m.clockDisplay ?: "LIVE")
                        MatchStatus.HALFTIME -> LivePulseBadge("HT")
                        MatchStatus.FINISHED -> Text(m.halfTimeScore ?: "Full Time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MatchStatus.POSTPONED -> Text("Postponed", style = MaterialTheme.typography.bodySmall, color = CardAmber)
                        MatchStatus.UPCOMING -> Text(
                            kickoffLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PitchGreen,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TeamCrest(m.awayTeam, size = 50.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = m.awayTeam.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!m.venue.isNullOrBlank() || !detail.referee.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = listOfNotNull(m.venue, detail.referee?.let { "Ref: $it" }).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TimelineTab(detail: MatchDetail, navBottom: Dp) {
    if (detail.events.isEmpty()) {
        EmptyTabMessage(detail.note ?: "No match events recorded yet.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items = detail.events, key = { it.id }, contentType = { "event_row" }) { event ->
            EventRow(event)
        }
    }
}

@Composable
private fun EventRow(event: MatchEvent) {
    val badgeIcon = when (event.type) {
        MatchEventType.GOAL, MatchEventType.PENALTY -> "⚽"
        MatchEventType.OWN_GOAL -> "OG"
        MatchEventType.YELLOW_CARD -> "🟨"
        MatchEventType.RED_CARD -> "🟥"
        MatchEventType.SUBSTITUTION -> "⇄"
        MatchEventType.VAR -> "VAR"
    }
    GlassCard(shape = RoundedCornerShape(18.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (event.isHomeTeam) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(event.playerName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    event.secondaryPlayerName?.let {
                        Text(
                            if (event.type == MatchEventType.SUBSTITUTION) "Off: $it" else "Assist: $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(badgeIcon, modifier = Modifier.padding(horizontal = 6.dp), color = MaterialTheme.colorScheme.onSurface)
            } else {
                Spacer(Modifier.weight(1f))
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = event.minuteLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (!event.isHomeTeam) {
                Text(badgeIcon, modifier = Modifier.padding(horizontal = 6.dp), color = MaterialTheme.colorScheme.onSurface)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        event.playerName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                    )
                    event.secondaryPlayerName?.let {
                        Text(
                            if (event.type == MatchEventType.SUBSTITUTION) "Off: $it" else "Assist: $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LineupsTab(
    detail: MatchDetail,
    navBottom: Dp,
    onPlayerClick: (LineupPlayer, String) -> Unit,
) {
    val home = detail.homeLineup
    val away = detail.awayLineup
    if (home == null || away == null) {
        EmptyTabMessage("Confirmed starting lineups are usually published ~60 minutes before kickoff.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "pitch", contentType = "pitch") {
            FootballPitchLineup(
                homeLineup = home,
                awayLineup = away,
                homeColor = Color(detail.summary.homeTeam.primaryColorHex),
                awayColor = Color(detail.summary.awayTeam.primaryColorHex),
                onPlayerClick = onPlayerClick,
            )
        }
        item(key = "subs_header", contentType = "header") {
            Text("Substitutes", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
        }
        item(key = "home_bench", contentType = "bench") { BenchCard(home, Color(detail.summary.homeTeam.primaryColorHex), onPlayerClick) }
        item(key = "away_bench", contentType = "bench") { BenchCard(away, Color(detail.summary.awayTeam.primaryColorHex), onPlayerClick) }
    }
}

@Composable
private fun BenchCard(
    lineup: TeamLineup,
    accent: Color,
    onPlayerClick: (LineupPlayer, String) -> Unit,
) {
    GlassCard(shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Text(lineup.teamName, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = accent)
            Spacer(Modifier.height(6.dp))
            if (lineup.substitutes.isEmpty()) {
                Text("No substitutes listed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                lineup.substitutes.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayerClick(p, lineup.teamName) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${p.number ?: "-"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(28.dp),
                        )
                        Text(p.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Text(p.position, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsTab(detail: MatchDetail, navBottom: Dp) {
    if (detail.statistics.isEmpty()) {
        EmptyTabMessage("Match statistics will appear once kickoff data is available.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "stats_card", contentType = "stats_card") {
            GlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    detail.statistics.forEach { stat ->
                        StatBarRow(
                            stat = stat,
                            homeColor = Color(detail.summary.homeTeam.primaryColorHex),
                            awayColor = Color(detail.summary.awayTeam.primaryColorHex),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisTab(detail: MatchDetail, navBottom: Dp) {
    val analysis = detail.analysis
    if (analysis == null) {
        EmptyTabMessage("Analysis will be generated as soon as form or stats arrive.")
        return
    }
    val prob = analysis.winProbability
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "win_prob", contentType = "analysis_card") {
            GlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Win Probability", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        Text(prob.sourceLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    ) {
                        Box(Modifier.weight(prob.homePercent.coerceAtLeast(1).toFloat()).height(12.dp).background(PitchGreen))
                        Box(Modifier.weight(prob.drawPercent.coerceAtLeast(1).toFloat()).height(12.dp).background(CardAmber))
                        Box(Modifier.weight(prob.awayPercent.coerceAtLeast(1).toFloat()).height(12.dp).background(InfoBlue))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${detail.summary.homeTeam.shortName} ${prob.homePercent}%", style = MaterialTheme.typography.labelMedium, color = PitchGreen)
                        Text("Draw ${prob.drawPercent}%", style = MaterialTheme.typography.labelMedium, color = CardAmber)
                        Text("${detail.summary.awayTeam.shortName} ${prob.awayPercent}%", style = MaterialTheme.typography.labelMedium, color = InfoBlue)
                    }
                }
            }
        }

        if (analysis.homeForm.isNotEmpty() || analysis.awayForm.isNotEmpty()) {
            item(key = "form", contentType = "analysis_card") {
                GlassCard(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Recent Form (Last 5)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(detail.summary.homeTeam.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            FormPills(analysis.homeForm)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(detail.summary.awayTeam.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            FormPills(analysis.awayForm)
                        }
                    }
                }
            }
        }

        if (analysis.insights.isNotEmpty()) {
            item(key = "insights", contentType = "analysis_card") {
                GlassCard(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Key Tactical Insights", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        analysis.insights.forEach { insight ->
                            Row {
                                Text("• ", color = PitchGreen, fontWeight = FontWeight.Bold)
                                Text(insight, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }

        item(key = "h2h", contentType = "analysis_card") {
            GlassCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Head-to-Head", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    Text(analysis.h2hSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    analysis.h2hMatches.forEach { m ->
                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(m.dateIso, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(82.dp))
                            Text(
                                "${m.homeTeamName} ${m.homeScore}–${m.awayScore} ${m.awayTeamName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchTableTab(detail: MatchDetail, rows: List<StandingRow>, navBottom: Dp) {
    if (rows.isEmpty()) {
        EmptyTabMessage("League standings aren't loaded for this competition yet.")
        return
    }
    val highlightIds = remember(detail.summary.homeTeam.id, detail.summary.awayTeam.id) {
        setOf(detail.summary.homeTeam.id, detail.summary.awayTeam.id)
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "table_header", contentType = "table_header") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text("#", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                Text("Team", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("P", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                Text("GD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                Text("Pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(32.dp), textAlign = TextAlign.End)
            }
        }
        items(items = rows, key = { "${it.rank}_${it.team.id}" }, contentType = { "table_row" }) { row ->
            val highlighted = row.team.id in highlightIds ||
                row.team.name.equals(detail.summary.homeTeam.name, true) ||
                row.team.name.equals(detail.summary.awayTeam.name, true)
            GlassCard(
                shape = RoundedCornerShape(16.dp),
                isLive = highlighted,
                borderColor = if (highlighted) PitchGreen.copy(alpha = 0.65f) else null,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(row.rank.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(24.dp))
                    Text(
                        row.team.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(row.played.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                    Text(if (row.goalDifference >= 0) "+${row.goalDifference}" else "${row.goalDifference}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                    Text(row.points.toString(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(32.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C2CC))
        }
    }
}

@Composable
private fun EmptyTabMessage(message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
