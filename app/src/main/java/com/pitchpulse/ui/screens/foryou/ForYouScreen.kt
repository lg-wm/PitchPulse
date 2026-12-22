package com.pitchpulse.ui.screens.foryou

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.domain.model.FavoriteTeam
import com.pitchpulse.domain.model.MatchDetail
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.ui.components.FootballPitchLineup
import com.pitchpulse.ui.components.GlassCard
import com.pitchpulse.ui.components.GlassFloatingTopBar
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.components.MatchCard
import com.pitchpulse.ui.components.TeamCrest
import com.pitchpulse.ui.theme.CobaltBlue
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class TeamLineupSnapshot(
    val team: FavoriteTeam,
    val detail: MatchDetail,
)

@Immutable
data class ForYouUiState(
    val userName: String = "",
    val regionCode: String? = null,
    val matches: List<MatchSummary> = emptyList(),
    val teamSnapshots: List<TeamLineupSnapshot> = emptyList(),
    val isLoading: Boolean = true,
)

class ForYouViewModel(private val repository: FootballRepository) : ViewModel() {
    private val _state = MutableStateFlow(ForYouUiState())
    val state: StateFlow<ForYouUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.settings.settingsFlow,
                repository.favoriteTeamsFlow,
                repository.favoriteLeagueKeysFlow,
            ) { settings, favTeams, favLeagues ->
                Triple(settings, favTeams, favLeagues)
            }.collect { (settings, favTeams, _) ->
                _state.update { it.copy(userName = settings.userName, regionCode = settings.regionCode) }
                refresh(favTeams)
            }
        }
    }

    fun manualRefresh() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val matches = repository.getForYouMatches()
            _state.update { it.copy(matches = matches, isLoading = false) }
        }
    }

    private suspend fun refresh(favTeams: List<FavoriteTeam>) {
        _state.update { it.copy(isLoading = it.matches.isEmpty()) }
        val matches = repository.getForYouMatches()
        val snapshots = favTeams.mapNotNull { team ->
            val detail = repository.getLatestDetailForTeam(team.teamId) ?: return@mapNotNull null
            TeamLineupSnapshot(team, detail)
        }
        _state.update {
            it.copy(
                matches = matches,
                teamSnapshots = snapshots,
                isLoading = false,
            )
        }
    }
}

@Composable
fun ForYouScreen(
    viewModel: ForYouViewModel,
    onMatchClick: (String) -> Unit,
    onEditPersonalization: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val expandedLineups = remember { mutableStateMapOf<String, Boolean>() }
    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val greeting = remember(state.userName) {
        if (state.userName.isNotBlank()) "Welcome back, ${state.userName}" else "For You"
    }
    val effectiveRegion = remember(state.regionCode) {
        com.pitchpulse.data.local.RegionDetector.effectiveRegionCode(state.regionCode)
    }
    val localLeagues = remember(effectiveRegion) {
        com.pitchpulse.domain.model.LeagueRegistry.suggestedLeaguesForRegion(effectiveRegion)
    }
    val regionLabel = remember(effectiveRegion) {
        com.pitchpulse.data.local.RegionDetector.labelForCode(effectiveRegion)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .haze(state = topBarHaze),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusTop + 82.dp,
                bottom = navBottom + 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isLoading && state.matches.isEmpty()) {
                item(key = "loading", contentType = "loading") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else {
                if (localLeagues.isNotEmpty()) {
                    item(key = "local_suggestions", contentType = "local_suggestions") {
                        GlassCard(shape = RoundedCornerShape(22.dp)) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Popular in $regionLabel",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = localLeagues.joinToString(" • ") { it.name },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item(key = "hdr_matches", contentType = "header") {
                    Text(
                        text = "Your Matches",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                items(
                    items = state.matches.take(8),
                    key = { it.id },
                    contentType = { "match_card" },
                ) { match ->
                    MatchCard(
                        match = match,
                        isFavoriteTeamInMatch = false,
                        onClick = { onMatchClick(match.id) },
                        modifier = Modifier.animateItem(),
                    )
                }

                if (state.teamSnapshots.isNotEmpty()) {
                    item(key = "hdr_lineups", contentType = "header") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Followed Team Lineups",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }

                    items(
                        items = state.teamSnapshots,
                        key = { "snap_${it.team.teamId}" },
                        contentType = { "team_snapshot" },
                    ) { snap ->
                        val isExpanded = expandedLineups[snap.team.teamId] ?: false
                        val homeLineup = snap.detail.homeLineup
                        val awayLineup = snap.detail.awayLineup
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                            shape = RoundedCornerShape(26.dp),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedLineups[snap.team.teamId] = !isExpanded },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TeamCrest(
                                        TeamRef(snap.team.teamId, snap.team.teamName, snap.team.shortName, primaryColorHex = snap.team.primaryColorHex),
                                        size = 36.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = snap.team.teamName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "${snap.detail.summary.homeTeam.shortName} ${snap.detail.summary.homeScore ?: "–"} : ${snap.detail.summary.awayScore ?: "–"} ${snap.detail.summary.awayTeam.shortName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = "Toggle lineup",
                                        tint = CobaltBlue,
                                    )
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    Column(modifier = Modifier.padding(top = 12.dp)) {
                                        if (homeLineup != null && awayLineup != null) {
                                            FootballPitchLineup(
                                                homeLineup = homeLineup,
                                                awayLineup = awayLineup,
                                                homeColor = Color(snap.detail.summary.homeTeam.primaryColorHex),
                                                awayColor = Color(snap.detail.summary.awayTeam.primaryColorHex),
                                                onPlayerClick = { _, _ -> onMatchClick(snap.detail.summary.id) },
                                            )
                                        } else {
                                            Text(
                                                text = "Lineups will appear ~60 minutes before kickoff.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(LocalChromeHazeState provides topBarHaze) {
            GlassFloatingTopBar(
                modifier = Modifier.align(Alignment.TopCenter),
                title = {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                    )
                },
                actions = {
                    IconButton(onClick = onEditPersonalization) {
                        Icon(Icons.Outlined.Tune, contentDescription = "Personalize", tint = Color.White)
                    }
                    IconButton(onClick = viewModel::manualRefresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                },
            )
        }
    }
}
