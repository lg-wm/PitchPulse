package com.pitchpulse.ui.screens.leagues

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.domain.model.LeagueConfig
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.LeagueStandingsBundle
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.ui.components.FormPills
import com.pitchpulse.ui.components.GlassCard
import com.pitchpulse.ui.components.GlassFloatingTopBar
import com.pitchpulse.ui.components.InfoBanner
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.components.MatchCard
import com.pitchpulse.ui.components.TeamCrest
import com.pitchpulse.ui.theme.CardAmber
import com.pitchpulse.ui.theme.CobaltBlue
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LeagueDetailUiState(
    val standings: LeagueStandingsBundle? = null,
    val fixtures: List<MatchSummary> = emptyList(),
    val addedLeagueKeys: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val errorBanner: String? = null,
    val favoriteLeagues: Set<String> = emptySet(),
)

class LeaguesViewModel(private val repository: FootballRepository) : ViewModel() {
    private val _state = MutableStateFlow(LeagueDetailUiState())
    val state: StateFlow<LeagueDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.favoriteLeagueKeysFlow.collect { favs ->
                _state.update { it.copy(favoriteLeagues = favs) }
            }
        }
        viewModelScope.launch {
            repository.settings.settingsFlow.collect { s ->
                _state.update { it.copy(addedLeagueKeys = s.addedLeagueKeys) }
            }
        }
    }

    fun loadLeague(leagueKey: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorBanner = null) }
            val standingsRes = repository.getStandings(leagueKey, forceRefresh)
            val fixturesRes = repository.getLeagueFixturesPreview(leagueKey)
            _state.update {
                it.copy(
                    standings = standingsRes.data,
                    fixtures = fixturesRes.data,
                    isLoading = false,
                    errorBanner = standingsRes.errorBanner ?: fixturesRes.errorBanner,
                )
            }
        }
    }

    fun toggleFavoriteLeague(leagueKey: String) {
        viewModelScope.launch {
            val isFav = leagueKey in _state.value.favoriteLeagues
            repository.toggleFavoriteLeague(leagueKey, isFav)
        }
    }
}

@Composable
fun LeaguesScreen(
    viewModel: LeaguesViewModel,
    onLeagueClick: (String) -> Unit,
    onManageLeaguesClick: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    var query by remember { androidx.compose.runtime.mutableStateOf("") }
    val activeLeagues = remember(state.addedLeagueKeys, query) {
        val base = LeagueRegistry.activeLeagues(state.addedLeagueKeys)
        val norm = query.trim().lowercase()
        if (norm.isEmpty()) base
        else base.filter {
            it.name.lowercase().contains(norm) ||
                it.shortName.lowercase().contains(norm) ||
                it.code.lowercase().contains(norm) ||
                it.country.lowercase().contains(norm)
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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
            item(key = "league_search", contentType = "search") {
                com.pitchpulse.ui.components.GlassSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search leagues, codes, or countries...",
                )
            }
            if (activeLeagues.isEmpty()) {
                item(key = "empty_search", contentType = "empty") {
                    Text(
                        text = "No matching leagues found. Tap + to add more tournaments.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 24.dp),
                    )
                }
            }
            items(
                items = activeLeagues,
                key = { it.key },
                contentType = { "league_card" },
            ) { league ->
                LeagueCardRow(
                    league = league,
                    isFavorite = league.key in state.favoriteLeagues,
                    onClick = { onLeagueClick(league.key) },
                    onToggleFavorite = { viewModel.toggleFavoriteLeague(league.key) },
                    modifier = Modifier.animateItem(),
                )
            }
        }

        CompositionLocalProvider(LocalChromeHazeState provides topBarHaze) {
            GlassFloatingTopBar(
                modifier = Modifier.align(Alignment.TopCenter),
                title = { Text("Leagues", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground) },
                actions = {
                    IconButton(onClick = onManageLeaguesClick) {
                        Icon(Icons.Filled.Add, contentDescription = "Add League / Tournament", tint = accent)
                    }
                },
            )
        }
    }
}

@Composable
private fun LeagueCardRow(
    league: LeagueConfig,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(league.accentHex)
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.20f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = league.code,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = accent,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(league.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                Text(league.country, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite league",
                    tint = if (isFavorite) CardAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun LeagueDetailScreen(
    leagueKey: String,
    viewModel: LeaguesViewModel,
    onBack: () -> Unit,
    onMatchClick: (String) -> Unit,
) {
    val cfg = remember(leagueKey) { LeagueRegistry.byKey(leagueKey) }
    val state by viewModel.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LaunchedEffect(leagueKey) {
        viewModel.loadLeague(leagueKey, forceRefresh = false)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .haze(state = topBarHaze)
                .padding(top = statusTop + 76.dp),
        ) {
            TabRow(
                selectedTabIndex = tab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                divider = {},
            ) {
                listOf("Standings", "Matches", "Top Scorers").forEachIndexed { idx, label ->
                    Tab(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        selectedContentColor = CobaltBlue,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (tab == idx) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (tab == idx) CobaltBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }
            }

            state.errorBanner?.let {
                InfoBanner(text = it, isWarning = true, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }

            if (state.isLoading && state.standings == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CobaltBlue)
                }
            } else {
                when (tab) {
                    0 -> {
                        val bundle = state.standings
                        if (bundle == null || bundle.rows.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("No standings available yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                cfg?.formatNote?.let { note ->
                                    item(key = "format_note", contentType = "banner") {
                                        InfoBanner(text = note, modifier = Modifier.padding(bottom = 4.dp))
                                    }
                                }
                                item(key = "table_header", contentType = "table_header") {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
                                        Text("#", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp))
                                        Text("Club", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                        Text("P", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                                        Text("GD", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                                        Text("Pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                                    }
                                }
                                items(items = bundle.rows, key = { "${it.rank}_${it.team.id}" }, contentType = { "standing_row" }) { row ->
                                    val zoneColor = row.zoneColorHex?.let { Color(it) }
                                    GlassCard(shape = RoundedCornerShape(18.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(end = 12.dp, top = 10.dp, bottom = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(30.dp)
                                                    .background(zoneColor ?: Color.Transparent),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(row.rank.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(22.dp))
                                            TeamCrest(row.team, size = 28.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(row.team.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                if (row.form.isNotEmpty()) {
                                                    Spacer(Modifier.height(4.dp))
                                                    FormPills(row.form)
                                                }
                                            }
                                            Text(row.played.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                                            Text(if (row.goalDifference >= 0) "+${row.goalDifference}" else "${row.goalDifference}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                                            Text(row.points.toString(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                                        }
                                    }
                                }
                                if (!cfg?.zones.isNullOrEmpty()) {
                                    item(key = "zones_legend", contentType = "legend") {
                                        Spacer(Modifier.height(6.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            cfg!!.zones.forEach { z ->
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(Modifier.size(10.dp).background(Color(z.colorHex), RoundedCornerShape(3.dp)))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("${z.label} (${z.fromRank}–${z.toRank})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (state.fixtures.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("No fixtures available for this league.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(items = state.fixtures, key = { it.id }, contentType = { "match_card" }) { m ->
                                    MatchCard(
                                        m,
                                        isFavoriteTeamInMatch = false,
                                        onClick = { onMatchClick(m.id) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                    2 -> {
                        val bundle = state.standings
                        val scorers = bundle?.topScorers.orEmpty()
                        if (scorers.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                                InfoBanner(bundle?.topScorersUnavailableNote ?: "Top scorers are not available for this competition.")
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navBottom + 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(items = scorers, key = { "${it.rank}_${it.playerName}" }, contentType = { "scorer_row" }) { s ->
                                    GlassCard(shape = RoundedCornerShape(20.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("${s.rank}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(26.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(s.playerName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                                                Text(s.teamName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text("${s.goals} G", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = CobaltBlue)
                                                s.assists?.let {
                                                    Text("$it A", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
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
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                title = {
                    Column {
                        Text(cfg?.name ?: leagueKey, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            state.standings?.seasonLabel ?: cfg?.country.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadLeague(leagueKey, forceRefresh = true) }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
            )
        }
    }
}
