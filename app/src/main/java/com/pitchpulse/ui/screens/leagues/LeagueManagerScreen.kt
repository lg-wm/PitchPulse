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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pitchpulse.data.local.AppSettings
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.domain.model.LeagueCategory
import com.pitchpulse.domain.model.LeagueConfig
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.ui.components.GlassCard
import com.pitchpulse.ui.components.GlassFloatingTopBar
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.theme.CobaltBlue
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.launch

@Composable
fun LeagueManagerScreen(
    repository: FootballRepository,
    onBack: () -> Unit,
) {
    val settings by repository.settings.settingsFlow.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }

    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val norm = query.trim().lowercase()
    val regionCode = remember(settings.regionCode) {
        com.pitchpulse.data.local.RegionDetector.effectiveRegionCode(settings.regionCode)
    }
    val regionLabel = remember(regionCode) {
        com.pitchpulse.data.local.RegionDetector.labelForCode(regionCode)
    }
    val suggestedFiltered = remember(regionCode, norm) {
        LeagueRegistry.suggestedLeaguesForRegion(regionCode).filter {
            norm.isEmpty() ||
                it.name.lowercase().contains(norm) ||
                it.shortName.lowercase().contains(norm) ||
                it.code.lowercase().contains(norm) ||
                it.country.lowercase().contains(norm)
        }
    }
    val coreFiltered = remember(norm) {
        LeagueRegistry.DEFAULT_LEAGUES.filter {
            norm.isEmpty() ||
                it.name.lowercase().contains(norm) ||
                it.shortName.lowercase().contains(norm) ||
                it.code.lowercase().contains(norm) ||
                it.country.lowercase().contains(norm)
        }
    }
    val clubFiltered = remember(norm) {
        LeagueRegistry.OPTIONAL_LEAGUES.filter {
            it.category == LeagueCategory.CLUB &&
                (norm.isEmpty() ||
                    it.name.lowercase().contains(norm) ||
                    it.shortName.lowercase().contains(norm) ||
                    it.code.lowercase().contains(norm) ||
                    it.country.lowercase().contains(norm))
        }
    }
    val intlFiltered = remember(norm) {
        LeagueRegistry.OPTIONAL_LEAGUES.filter {
            it.category == LeagueCategory.INTERNATIONAL &&
                (norm.isEmpty() ||
                    it.name.lowercase().contains(norm) ||
                    it.shortName.lowercase().contains(norm) ||
                    it.code.lowercase().contains(norm) ||
                    it.country.lowercase().contains(norm))
        }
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
                bottom = navBottom + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "search", contentType = "search") {
                com.pitchpulse.ui.components.GlassSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search leagues, codes, or countries...",
                )
            }

            if (suggestedFiltered.isNotEmpty()) {
                item(key = "hdr_suggested", contentType = "header") {
                    SectionLabel("Suggested for $regionLabel")
                }
                items(suggestedFiltered, key = { "sug_${it.key}" }, contentType = { "league_row" }) { league ->
                    LeagueToggleRow(
                        league = league,
                        enabled = league.isPrimary || league.key in settings.addedLeagueKeys,
                        locked = league.isPrimary,
                        onToggle = {
                            if (!league.isPrimary) {
                                scope.launch { repository.settings.toggleAddedLeague(league.key) }
                            }
                        },
                    )
                }
            }

            if (coreFiltered.isNotEmpty()) {
                item(key = "hdr_core", contentType = "header") {
                    SectionLabel("Core 7 Leagues (Always Pinned)")
                }
                items(coreFiltered, key = { "core_${it.key}" }, contentType = { "league_row" }) { league ->
                    LeagueToggleRow(league = league, enabled = true, locked = true, onToggle = {})
                }
            }

            if (intlFiltered.isNotEmpty()) {
                item(key = "hdr_intl", contentType = "header") {
                    SectionLabel("National Teams & International")
                }
                items(intlFiltered, key = { "intl_${it.key}" }, contentType = { "league_row" }) { league ->
                    LeagueToggleRow(
                        league = league,
                        enabled = league.key in settings.addedLeagueKeys,
                        locked = false,
                        onToggle = { scope.launch { repository.settings.toggleAddedLeague(league.key) } },
                    )
                }
            }

            if (clubFiltered.isNotEmpty()) {
                item(key = "hdr_club", contentType = "header") {
                    SectionLabel("Additional Club Leagues")
                }
                items(clubFiltered, key = { "club_${it.key}" }, contentType = { "league_row" }) { league ->
                    LeagueToggleRow(
                        league = league,
                        enabled = league.key in settings.addedLeagueKeys,
                        locked = false,
                        onToggle = { scope.launch { repository.settings.toggleAddedLeague(league.key) } },
                    )
                }
            }
        }

        CompositionLocalProvider(LocalChromeHazeState provides topBarHaze) {
            GlassFloatingTopBar(
                modifier = Modifier.align(Alignment.TopCenter),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                title = { Text("Manage Competitions", style = MaterialTheme.typography.titleMedium, color = Color.White) },
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
    )
}

@Composable
private fun LeagueToggleRow(
    league: LeagueConfig,
    enabled: Boolean,
    locked: Boolean,
    onToggle: () -> Unit,
) {
    val accent = Color(league.accentHex)
    GlassCard(shape = RoundedCornerShape(24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = league.code,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = accent,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(league.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Text(league.country, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (locked) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = CobaltBlue, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PINNED", style = MaterialTheme.typography.labelSmall, color = CobaltBlue)
                }
            } else {
                Switch(
                    checked = enabled,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CobaltBlue,
                        uncheckedThumbColor = Color(0xFF9CA3AF),
                        uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                    ),
                )
            }
        }
    }
}
