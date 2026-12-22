package com.pitchpulse.ui.screens.favorites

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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.ui.components.GlassCard
import com.pitchpulse.ui.components.GlassFloatingTopBar
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.components.TeamCrest
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FavoritesViewModel(private val repository: FootballRepository) : ViewModel() {
    val favoriteTeams: StateFlow<List<FavoriteTeam>> = repository.favoriteTeamsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteLeagues: StateFlow<Set<String>> = repository.favoriteLeagueKeysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val settings: StateFlow<com.pitchpulse.data.local.AppSettings> = repository.settings.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.pitchpulse.data.local.AppSettings())

    fun removeTeam(team: FavoriteTeam) {
        viewModelScope.launch { repository.toggleFavoriteTeam(team, isCurrentlyFavorite = true) }
    }

    fun removeLeague(leagueKey: String) {
        viewModelScope.launch { repository.toggleFavoriteLeague(leagueKey, isCurrentlyFavorite = true) }
    }

    fun toggleClubNotification(clubId: String) {
        viewModelScope.launch { repository.settings.toggleClubNotification(clubId) }
    }
}

@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    onLeagueClick: (String) -> Unit,
) {
    val teams by viewModel.favoriteTeams.collectAsState()
    val leagues by viewModel.favoriteLeagues.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val leagueList = remember(leagues) { leagues.toList() }
    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        if (teams.isEmpty() && leagueList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .haze(state = topBarHaze)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Tap the star on any match or league to pin it here for quick access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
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
                if (leagueList.isNotEmpty()) {
                    item(key = "hdr_leagues", contentType = "header") {
                        Text("Pinned Leagues", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
                    }
                    items(items = leagueList, key = { "lg_$it" }, contentType = { "fav_league" }) { key ->
                        val cfg = LeagueRegistry.byKey(key) ?: return@items
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            onClick = { onLeagueClick(key) },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(cfg.code, color = Color(cfg.accentHex), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cfg.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                                    Text(cfg.country, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { viewModel.removeLeague(key) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                if (teams.isNotEmpty()) {
                    item(key = "hdr_teams", contentType = "header") {
                        Spacer(Modifier.height(4.dp))
                        Text("Pinned Clubs", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
                    }
                    items(items = teams, key = { "tm_${it.teamId}" }, contentType = { "fav_team" }) { team ->
                        val notifyOn = settings.isClubNotificationEnabled(team.teamId)
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            onClick = { onLeagueClick(team.leagueKey) },
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TeamCrest(
                                    TeamRef(team.teamId, team.teamName, team.shortName, primaryColorHex = team.primaryColorHex),
                                    size = 36.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(team.teamName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                                    Text(LeagueRegistry.byKey(team.leagueKey)?.name ?: team.leagueKey, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { viewModel.toggleClubNotification(team.teamId) }) {
                                    Icon(
                                        imageVector = if (notifyOn) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                        contentDescription = if (notifyOn) "Mute club alerts" else "Enable club alerts",
                                        tint = if (notifyOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { viewModel.removeTeam(team) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                title = { Text("Favorites", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground) },
            )
        }
    }
}
