package com.pitchpulse.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.pitchpulse.data.demo.DemoDataSource
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.domain.model.FavoriteTeam
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.ui.components.GlassCard
import com.pitchpulse.ui.components.OledAmbientBackground
import com.pitchpulse.ui.components.TeamCrest
import com.pitchpulse.ui.components.glassCardSurface
import com.pitchpulse.ui.theme.CobaltBlue
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    repository: FootballRepository,
    initialName: String = "",
    initialAddedLeagues: Set<String> = emptySet(),
    initialFavoriteLeagues: Set<String> = LeagueRegistry.DEFAULT_LEAGUES.map { it.key }.toSet(),
    initialFavoriteTeamIds: Set<String> = emptySet(),
    isEditing: Boolean = false,
    onComplete: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    var name by remember(initialName) { mutableStateOf(initialName) }
    var favLeagues by remember(initialFavoriteLeagues) { mutableStateOf(initialFavoriteLeagues) }
    var addedOptional by remember(initialAddedLeagues) { mutableStateOf(initialAddedLeagues) }
    var selectedTeamIds by remember(initialFavoriteTeamIds) { mutableStateOf(initialFavoriteTeamIds) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        OledAmbientBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = statusTop + 16.dp,
                    bottom = navBottom + 20.dp,
                    start = 20.dp,
                    end = 20.dp,
                ),
        ) {
            // Header + progress dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (isEditing && onCancel != null) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                } else {
                    Text(
                        text = "PitchPulse",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { idx ->
                        val active = idx == step
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 24.dp else 8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) CobaltBlue else Color.White.copy(alpha = 0.22f)),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Animated 3-step content
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) it / 3 else -it / 3 } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { if (forward) -it / 3 else it / 3 } +
                            fadeOut(tween(180)))
                },
                label = "onboarding_step",
            ) { currentStep ->
                when (currentStep) {
                    0 -> StepName(
                        name = name,
                        onNameChange = { name = it },
                        isEditing = isEditing,
                        repository = repository,
                    )
                    1 -> StepLeagues(
                        favoriteLeagues = favLeagues,
                        addedOptional = addedOptional,
                        onToggleFavoriteLeague = { key ->
                            favLeagues = if (key in favLeagues) favLeagues - key else favLeagues + key
                        },
                        onToggleInternationalQuickAdd = { enabled ->
                            addedOptional = if (enabled) {
                                addedOptional + LeagueRegistry.INTERNATIONAL_KEYS
                            } else {
                                addedOptional - LeagueRegistry.INTERNATIONAL_KEYS
                            }
                        },
                        onToggleOptional = { key ->
                            addedOptional = if (key in addedOptional) addedOptional - key else addedOptional + key
                        },
                    )
                    else -> StepTeams(
                        teams = DemoDataSource.POPULAR_TEAMS,
                        selectedIds = selectedTeamIds,
                        onToggleTeam = { teamId ->
                            selectedTeamIds = if (teamId in selectedTeamIds) selectedTeamIds - teamId else selectedTeamIds + teamId
                        },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        shape = RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text("Back", fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = {
                        if (step < 2) {
                            step += 1
                        } else {
                            scope.launch {
                                val chosenTeams = DemoDataSource.POPULAR_TEAMS.filter { it.teamId in selectedTeamIds }
                                repository.savePersonalization(
                                    userName = name,
                                    addedOptionalLeagueKeys = addedOptional,
                                    favoriteLeagueKeys = favLeagues,
                                    favoriteTeams = chosenTeams,
                                )
                                onComplete()
                            }
                        }
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CobaltBlue,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .weight(if (step > 0) 1.5f else 1f)
                        .height(52.dp),
                ) {
                    Text(
                        text = if (step < 2) "Continue" else if (isEditing) "Save Changes" else "Get Started",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepName(
    name: String,
    onNameChange: (String) -> Unit,
    isEditing: Boolean,
    repository: FootballRepository,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var notifGranted by remember {
        mutableStateOf(com.pitchpulse.notifications.LiveMatchNotificationManager.hasPostNotificationPermission(context))
    }
    var notifDenied by remember { mutableStateOf(false) }
    var detectedRegion by remember {
        mutableStateOf(com.pitchpulse.data.local.RegionDetector.effectiveRegionCode(null))
    }

    val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted
        notifDenied = !granted
    }

    val locationLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { _ ->
        scope.launch {
            val code = com.pitchpulse.data.local.RegionDetector.detectCountryCode(context)
            detectedRegion = code
            repository.settings.setRegionCode(code)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (isEditing) "Edit Your Profile" else "Your Football Hub,\nPersonalized.",
            style = MaterialTheme.typography.displaySmall,
            color = Color.White,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Live scores, pitch lineups, and match analysis tailored to the clubs and leagues you follow.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(22.dp))
        GlassCard(shape = RoundedCornerShape(26.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "What should we call you?",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = { Text("Enter your name", color = Color(0xFF9CA3AF)) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                        cursorColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }

        if (!isEditing) {
            Spacer(Modifier.height(14.dp))
            GlassCard(shape = RoundedCornerShape(24.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Optional Permissions",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = "Enable live match notifications for Now Bar, or share approximate region (${com.pitchpulse.data.local.RegionDetector.labelForCode(detectedRegion)}) for local league suggestions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !notifGranted) {
                                    notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                } else if (notifDenied) {
                                    com.pitchpulse.notifications.LiveMatchNotificationManager.openAppNotificationSettings(context)
                                }
                            },
                            shape = RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (notifGranted) "Alerts On" else if (notifDenied) "Open Settings" else "Live Alerts")
                        }
                        OutlinedButton(
                            onClick = {
                                locationLauncher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            shape = RoundedCornerShape(50),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Region: $detectedRegion")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepLeagues(
    favoriteLeagues: Set<String>,
    addedOptional: Set<String>,
    onToggleFavoriteLeague: (String) -> Unit,
    onToggleInternationalQuickAdd: (Boolean) -> Unit,
    onToggleOptional: (String) -> Unit,
) {
    val hasInternational = LeagueRegistry.INTERNATIONAL_KEYS.any { it in addedOptional }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") {
            Column {
                Text("Favorite Leagues", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Your 7 core leagues are always included. Pick which ones to highlight in For You.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "core_leagues") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LeagueRegistry.DEFAULT_LEAGUES.forEach { league ->
                    val selected = league.key in favoriteLeagues
                    SelectablePill(
                        label = league.name,
                        selected = selected,
                        onClick = { onToggleFavoriteLeague(league.key) },
                    )
                }
            }
        }

        item(key = "intl_toggle") {
            GlassCard(shape = RoundedCornerShape(24.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "National Team Games",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            "World Cup, Qualifiers, Euro, Copa América, Asian Cup & Friendlies (incl. India NT)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = hasInternational,
                        onCheckedChange = onToggleInternationalQuickAdd,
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

        item(key = "extra_clubs") {
            Text(
                "Add Extra Club Leagues",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LeagueRegistry.OPTIONAL_LEAGUES
                    .filter { it.category == com.pitchpulse.domain.model.LeagueCategory.CLUB }
                    .forEach { league ->
                        SelectablePill(
                            label = league.name,
                            selected = league.key in addedOptional,
                            onClick = { onToggleOptional(league.key) },
                        )
                    }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepTeams(
    teams: List<FavoriteTeam>,
    selectedIds: Set<String>,
    onToggleTeam: (String) -> Unit,
) {
    var teamQuery by remember { mutableStateOf("") }
    val filteredTeams = remember(teams, teamQuery) {
        val norm = teamQuery.trim().lowercase()
        if (norm.isEmpty()) teams
        else teams.filter {
            it.teamName.lowercase().contains(norm) || it.shortName.lowercase().contains(norm)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") {
            Column {
                Text("Favorite Teams", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Pick clubs & national teams to see their live scores, form, and lineups right in For You.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "team_search") {
            com.pitchpulse.ui.components.GlassSearchBar(
                query = teamQuery,
                onQueryChange = { teamQuery = it },
                placeholder = "Search clubs or national teams (e.g. RMA, IND)...",
            )
        }
        item(key = "teams_grid") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                filteredTeams.forEach { team ->
                    val selected = team.teamId in selectedIds
                    Box(
                        modifier = Modifier
                            .glassCardSurface(
                                shape = RoundedCornerShape(50),
                                isChip = true,
                                accentBorderColor = if (selected) CobaltBlue else null,
                                fillOverride = if (selected) CobaltBlue.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                            )
                            .clickable { onToggleTeam(team.teamId) }
                            .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TeamCrest(
                                TeamRef(
                                    id = team.teamId,
                                    name = team.teamName,
                                    shortName = team.shortName,
                                    primaryColorHex = team.primaryColorHex,
                                ),
                                size = 26.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = team.teamName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = Color.White,
                            )
                            if (selected) {
                                Spacer(Modifier.width(5.dp))
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = CobaltBlue,
                                    modifier = Modifier.size(14.dp),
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
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .glassCardSurface(
                shape = RoundedCornerShape(50),
                isChip = true,
                accentBorderColor = if (selected) CobaltBlue else null,
                fillOverride = if (selected) CobaltBlue.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(CobaltBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                }
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = Color.White,
            )
        }
    }
}
