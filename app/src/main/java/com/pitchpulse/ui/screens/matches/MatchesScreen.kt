package com.pitchpulse.ui.screens.matches

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.domain.model.DataSourceMode
import com.pitchpulse.domain.model.FavoriteTeam
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.ui.components.DateStrip
import com.pitchpulse.ui.components.GlassFloatingTopBar
import com.pitchpulse.ui.components.InfoBanner
import com.pitchpulse.ui.components.LeagueFilterChips
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.components.MatchCard
import com.pitchpulse.ui.theme.CardAmber
import com.pitchpulse.ui.theme.CobaltBlue
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import android.content.Context
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.pitchpulse.notifications.LiveMatchNotificationManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

private val PillShape = RoundedCornerShape(50)
private val AccentBarShape = RoundedCornerShape(2.dp)

@Immutable
data class MatchesUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedLeagueKey: String? = null,
    val matches: List<MatchSummary> = emptyList(),
    val addedLeagueKeys: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isFromCache: Boolean = false,
    val bannerMessage: String? = null,
    val dataMode: DataSourceMode = DataSourceMode.DEMO,
    val favoriteTeamIds: Set<String> = emptySet(),
    val pinnedLiveMatchId: String? = null,
    val notifyAllLiveMatches: Boolean = true,
    val mutedClubIds: Set<String> = emptySet(),
    val mutedMatchIds: Set<String> = emptySet(),
    val enabledMatchIds: Set<String> = emptySet(),
) {
    fun isNotifyEnabled(match: MatchSummary): Boolean {
        if (match.id in mutedMatchIds) return false
        if (match.id in enabledMatchIds) return true
        if (!notifyAllLiveMatches) return false
        return !(match.homeTeam.id in mutedClubIds && match.awayTeam.id in mutedClubIds)
    }
}

class MatchesViewModel(private val repository: FootballRepository) : ViewModel() {
    private val _state = MutableStateFlow(MatchesUiState())
    val state: StateFlow<MatchesUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.settings.settingsFlow.collect { s ->
                val changed = _state.value.dataMode != s.dataSourceMode ||
                    _state.value.addedLeagueKeys != s.addedLeagueKeys
                _state.update {
                    it.copy(
                        dataMode = s.dataSourceMode,
                        addedLeagueKeys = s.addedLeagueKeys,
                        pinnedLiveMatchId = s.pinnedLiveMatchId,
                        notifyAllLiveMatches = s.notifyAllLiveMatches,
                        mutedClubIds = s.mutedClubIds,
                        mutedMatchIds = s.mutedMatchIds,
                        enabledMatchIds = s.enabledMatchIds,
                    )
                }
                if (changed) loadMatches(_state.value.selectedDate, forceRefresh = false)
            }
        }
        viewModelScope.launch {
            repository.favoriteTeamsFlow.collect { favs ->
                _state.update { it.copy(favoriteTeamIds = favs.map { f -> f.teamId }.toSet()) }
            }
        }
        loadMatches(LocalDate.now(), forceRefresh = false)
    }

    fun selectDate(date: LocalDate) {
        _state.update { it.copy(selectedDate = date) }
        loadMatches(date, forceRefresh = false)
    }

    fun selectLeague(leagueKey: String?) {
        _state.update { it.copy(selectedLeagueKey = leagueKey) }
    }

    fun refresh() {
        loadMatches(_state.value.selectedDate, forceRefresh = true)
    }

    fun toggleFavoriteMatch(match: MatchSummary) {
        viewModelScope.launch {
            val favs = _state.value.favoriteTeamIds
            val target = if (match.homeTeam.id in favs) match.homeTeam else if (match.awayTeam.id in favs) match.awayTeam else match.homeTeam
            val isFav = target.id in favs
            repository.toggleFavoriteTeam(
                FavoriteTeam(target.id, target.name, target.shortName, match.leagueKey, target.primaryColorHex),
                isCurrentlyFavorite = isFav,
            )
        }
    }

    fun toggleMatchNotifications(context: Context, match: MatchSummary) {
        viewModelScope.launch {
            val nextEnabled = !_state.value.isNotifyEnabled(match)
            repository.settings.setMatchNotificationEnabled(match.id, nextEnabled)
            if (nextEnabled) {
                if (match.status == com.pitchpulse.domain.model.MatchStatus.LIVE || match.status == com.pitchpulse.domain.model.MatchStatus.HALFTIME) {
                    LiveMatchNotificationManager.showLiveMatchNotification(context, match)
                }
                Toast.makeText(context, "Alerts enabled for ${match.homeTeam.shortName} vs ${match.awayTeam.shortName}", Toast.LENGTH_SHORT).show()
            } else {
                LiveMatchNotificationManager.cancelMatchNotification(context, match.id)
                Toast.makeText(context, "Alerts muted for ${match.homeTeam.shortName} vs ${match.awayTeam.shortName}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun togglePinLiveMatch(context: Context, match: MatchSummary) {
        viewModelScope.launch {
            val currentlyPinned = _state.value.pinnedLiveMatchId == match.id
            if (currentlyPinned) {
                LiveMatchNotificationManager.cancelLiveMatchNotification(context)
                repository.settings.setPinnedLiveMatchId(null)
                Toast.makeText(context, "Unpinned live match update", Toast.LENGTH_SHORT).show()
            } else {
                val posted = LiveMatchNotificationManager.showLiveMatchNotification(context, match)
                if (posted) {
                    repository.settings.setPinnedLiveMatchId(match.id)
                    Toast.makeText(context, "Pinned to Live Updates / Now Bar", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Allow notifications in Settings to pin live matches", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadMatches(date: LocalDate, forceRefresh: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, bannerMessage = null) }
            val result = repository.getFixturesForDate(date, forceRefresh = forceRefresh)
            _state.update {
                it.copy(
                    matches = result.data,
                    isLoading = false,
                    isFromCache = result.isFromCache,
                    bannerMessage = result.errorBanner,
                )
            }
        }
    }
}

@Composable
fun MatchesScreen(
    viewModel: MatchesViewModel,
    onMatchClick: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onAddLeagueClick: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    var pendingPinMatch by remember { mutableStateOf<MatchSummary?>(null) }
    var showNotifDeniedBanner by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val target = pendingPinMatch
        pendingPinMatch = null
        if (granted) {
            showNotifDeniedBanner = false
            if (target != null) {
                viewModel.togglePinLiveMatch(context, target)
            }
        } else {
            showNotifDeniedBanner = true
        }
    }

    val activeLeagues = remember(state.addedLeagueKeys) {
        LeagueRegistry.activeLeagues(state.addedLeagueKeys)
    }
    val filtered = remember(state.matches, state.selectedLeagueKey) {
        state.selectedLeagueKey?.let { key ->
            state.matches.filter { it.leagueKey == key }
        } ?: state.matches
    }
    val grouped = remember(filtered) { filtered.groupBy { it.leagueKey } }

    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .haze(state = topBarHaze),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = statusTop + 82.dp,
                    bottom = navBottom + 104.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "date_strip", contentType = "date_strip") {
                    DateStrip(selectedDate = state.selectedDate, onSelectDate = viewModel::selectDate)
                }
                item(key = "league_chips", contentType = "league_chips") {
                    LeagueFilterChips(
                        leagues = activeLeagues,
                        selectedKey = state.selectedLeagueKey,
                        onSelect = viewModel::selectLeague,
                        onAddLeagueClick = onAddLeagueClick,
                    )
                }

                val spotlightMatches = filtered.sortedBy {
                    when (it.status) {
                        com.pitchpulse.domain.model.MatchStatus.LIVE,
                        com.pitchpulse.domain.model.MatchStatus.HALFTIME,
                        -> 0
                        com.pitchpulse.domain.model.MatchStatus.UPCOMING -> 1
                        else -> 2
                    }
                }.take(6)

                if (spotlightMatches.isNotEmpty()) {
                    item(key = "spotlight_carousel", contentType = "carousel") {
                        androidx.compose.foundation.lazy.LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = spotlightMatches,
                                key = { "spot_${it.id}" },
                                contentType = { "compact_match" },
                            ) { match ->
                                com.pitchpulse.ui.components.CompactMatchCard(
                                    match = match,
                                    isNotificationsEnabled = state.isNotifyEnabled(match),
                                    onClick = { onMatchClick(match.id) },
                                    onToggleNotifications = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !LiveMatchNotificationManager.hasPostNotificationPermission(context)
                                        ) {
                                            pendingPinMatch = match
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            showNotifDeniedBanner = false
                                            viewModel.toggleMatchNotifications(context, match)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (showNotifDeniedBanner) {
                    item(key = "banner_notif_denied", contentType = "banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            InfoBanner(
                                text = "Notifications disabled. Enable them to pin live matches to Now Bar.",
                                isWarning = true,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    LiveMatchNotificationManager.openAppNotificationSettings(context)
                                    showNotifDeniedBanner = false
                                },
                            ) {
                                Text("Settings", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else if (state.bannerMessage != null) {
                    item(key = "banner_err", contentType = "banner") {
                        InfoBanner(
                            text = state.bannerMessage!!,
                            isWarning = true,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else if (state.isFromCache && state.dataMode == DataSourceMode.GOAL_API) {
                    item(key = "banner_cache", contentType = "banner") {
                        InfoBanner(
                            text = "Showing cached scores to conserve your daily GOAL API quota. Tap refresh for latest.",
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }

                when {
                    state.isLoading && state.matches.isEmpty() -> {
                        item(key = "loading", contentType = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 80.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = CobaltBlue)
                            }
                        }
                    }
                    filtered.isEmpty() -> {
                        item(key = "empty", contentType = "empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 32.dp, vertical = 72.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "No matches scheduled",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (state.dataMode == DataSourceMode.DEMO) {
                                            "Try Today, Yesterday, or Tomorrow — or add more leagues with + Add."
                                        } else {
                                            "No fixtures found for your active competitions on this date."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        grouped.forEach { (leagueKey, matches) ->
                            val cfg = LeagueRegistry.byKey(leagueKey)
                            val accent = Color(cfg?.accentHex ?: 0xFF3B82F6)
                            item(key = "header_$leagueKey", contentType = "league_header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 18.dp, top = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 4.dp, height = 16.dp)
                                            .clip(AccentBarShape)
                                            .background(accent),
                                    )
                                    Spacer(Modifier.width(9.dp))
                                    Text(
                                        text = cfg?.name ?: matches.first().leagueName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = cfg?.country.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            items(
                                items = matches,
                                key = { it.id },
                                contentType = { "match_card" },
                            ) { match ->
                                val isFav = match.homeTeam.id in state.favoriteTeamIds || match.awayTeam.id in state.favoriteTeamIds
                                MatchCard(
                                    match = match,
                                    isFavoriteTeamInMatch = isFav,
                                    onClick = { onMatchClick(match.id) },
                                    onToggleFavorite = { viewModel.toggleFavoriteMatch(match) },
                                    isNotificationsEnabled = state.isNotifyEnabled(match),
                                    onToggleNotifications = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !LiveMatchNotificationManager.hasPostNotificationPermission(context)
                                        ) {
                                            pendingPinMatch = match
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            showNotifDeniedBanner = false
                                            viewModel.toggleMatchNotifications(context, match)
                                        }
                                    },
                                    isPinnedLive = state.pinnedLiveMatchId == match.id,
                                    onTogglePinLive = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !LiveMatchNotificationManager.hasPostNotificationPermission(context)
                                        ) {
                                            pendingPinMatch = match
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            showNotifDeniedBanner = false
                                            viewModel.togglePinLiveMatch(context, match)
                                        }
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .animateItem(),
                                )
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "PitchPulse",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.width(10.dp))
                        val badgeColor = if (state.dataMode == DataSourceMode.DEMO) CardAmber else CobaltBlue
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(badgeColor.copy(alpha = 0.18f))
                                .border(1.dp, badgeColor.copy(alpha = 0.50f), PillShape)
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (state.dataMode == DataSourceMode.DEMO) "DEMO" else "LIVE API",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = badgeColor,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
            )
        }
    }
}
