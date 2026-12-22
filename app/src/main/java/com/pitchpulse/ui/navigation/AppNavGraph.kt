package com.pitchpulse.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchpulse.data.local.AppSettings
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.components.OledAmbientBackground
import com.pitchpulse.ui.components.glassChromeSurface
import com.pitchpulse.ui.screens.detail.MatchDetailScreen
import com.pitchpulse.ui.screens.detail.MatchDetailViewModel
import com.pitchpulse.ui.screens.favorites.FavoritesScreen
import com.pitchpulse.ui.screens.favorites.FavoritesViewModel
import com.pitchpulse.ui.screens.foryou.ForYouScreen
import com.pitchpulse.ui.screens.foryou.ForYouViewModel
import com.pitchpulse.ui.screens.leagues.LeagueDetailScreen
import com.pitchpulse.ui.screens.leagues.LeagueManagerScreen
import com.pitchpulse.ui.screens.leagues.LeaguesScreen
import com.pitchpulse.ui.screens.leagues.LeaguesViewModel
import com.pitchpulse.ui.screens.matches.MatchesScreen
import com.pitchpulse.ui.screens.matches.MatchesViewModel
import com.pitchpulse.ui.screens.onboarding.OnboardingScreen
import com.pitchpulse.ui.screens.settings.SettingsScreen
import com.pitchpulse.ui.screens.settings.SettingsViewModel
import com.pitchpulse.ui.theme.AccentPreset
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze

private val BottomNavShape = RoundedCornerShape(50)
private val SlidingPillShape = RoundedCornerShape(50)

private enum class BottomTab(val index: Int, val label: String, val icon: ImageVector) {
    ForYou(0, "For You", Icons.Filled.AutoAwesome),
    Matches(1, "Matches", Icons.Filled.SportsSoccer),
    Leagues(2, "Leagues", Icons.Filled.EmojiEvents),
    Favorites(3, "Favorites", Icons.Filled.Star),
    Settings(4, "Settings", Icons.Filled.Settings),
}

private sealed interface OverlayRoute {
    data class MatchDetail(val matchId: String) : OverlayRoute
    data class LeagueDetail(val leagueKey: String) : OverlayRoute
    data object LeagueManager : OverlayRoute
    data object EditPersonalization : OverlayRoute
}

@Composable
fun PitchPulseNavHost(
    repository: FootballRepository,
    deepLinkMatchId: String? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    val settings by repository.settings.settingsFlow.collectAsState(initial = null)
    val favTeams by repository.favoriteTeamsFlow.collectAsState(initial = emptyList())
    val favLeagues by repository.favoriteLeagueKeysFlow.collectAsState(initial = emptySet())

    // Brief pure-black splash while DataStore loads onboarding flag
    val loadedSettings: AppSettings = settings ?: run {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black))
        return
    }

    if (!loadedSettings.onboardingCompleted) {
        OnboardingScreen(
            repository = repository,
            initialName = loadedSettings.userName,
            initialAddedLeagues = loadedSettings.addedLeagueKeys,
            isEditing = false,
            onComplete = { /* DataStore flow updates automatically */ },
        )
        return
    }

    var selectedTab by remember { mutableStateOf(BottomTab.Matches) }
    var overlay by remember { mutableStateOf<OverlayRoute?>(null) }

    LaunchedEffect(deepLinkMatchId) {
        if (!deepLinkMatchId.isNullOrBlank()) {
            overlay = OverlayRoute.MatchDetail(deepLinkMatchId)
            onConsumeDeepLink()
        }
    }

    val forYouVm = remember(repository) { ForYouViewModel(repository) }
    val matchesVm = remember(repository) { MatchesViewModel(repository) }
    val leaguesVm = remember(repository) { LeaguesViewModel(repository) }
    val favoritesVm = remember(repository) { FavoritesViewModel(repository) }
    val settingsVm = remember(repository) { SettingsViewModel(repository) }
    val accentPreset = remember(loadedSettings.accentThemeKey) {
        AccentPreset.fromKey(loadedSettings.accentThemeKey)
    }

    // Single HazeState captures ambient glows + scrolling screens for floating bars only (UNTOUCHED)
    val chromeHazeState = remember { HazeState() }
    // Separate HazeState captures ONLY the background wallpaper + ambient glow for frosted match cards
    val backdropHazeState = remember { HazeState() }

    CompositionLocalProvider(
        LocalChromeHazeState provides chromeHazeState,
        com.pitchpulse.ui.components.LocalBackdropHazeState provides backdropHazeState,
        LocalContentColor provides MaterialTheme.colorScheme.onBackground,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Layer 1: Pure OLED ambient backdrop (or custom wallpaper) + AnimatedContent tab host
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .haze(state = chromeHazeState),
            ) {
                OledAmbientBackground(
                    modifier = Modifier.haze(state = backdropHazeState),
                    wallpaperPath = loadedSettings.wallpaperPath,
                    wallpaperScrimAlpha = loadedSettings.wallpaperScrimAlpha,
                    accentPreset = accentPreset,
                )

                AnimatedContent(
                    targetState = overlay,
                    transitionSpec = {
                        if (targetState != null) {
                            (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 6 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(180)))
                        }
                    },
                    label = "overlay_transition",
                ) { activeOverlay ->
                    when (activeOverlay) {
                        is OverlayRoute.MatchDetail -> {
                            val detailVm = remember(activeOverlay.matchId) {
                                MatchDetailViewModel(activeOverlay.matchId, repository)
                            }
                            MatchDetailScreen(
                                viewModel = detailVm,
                                onBack = { overlay = null },
                            )
                        }
                        is OverlayRoute.LeagueDetail -> {
                            LeagueDetailScreen(
                                leagueKey = activeOverlay.leagueKey,
                                viewModel = leaguesVm,
                                onBack = { overlay = null },
                                onMatchClick = { matchId -> overlay = OverlayRoute.MatchDetail(matchId) },
                            )
                        }
                        OverlayRoute.LeagueManager -> {
                            LeagueManagerScreen(
                                repository = repository,
                                onBack = { overlay = null },
                            )
                        }
                        OverlayRoute.EditPersonalization -> {
                            OnboardingScreen(
                                repository = repository,
                                initialName = loadedSettings.userName,
                                initialAddedLeagues = loadedSettings.addedLeagueKeys,
                                initialFavoriteLeagues = favLeagues.ifEmpty {
                                    com.pitchpulse.domain.model.LeagueRegistry.DEFAULT_LEAGUES.map { it.key }.toSet()
                                },
                                initialFavoriteTeamIds = favTeams.map { it.teamId }.toSet(),
                                isEditing = true,
                                onComplete = { overlay = null },
                                onCancel = { overlay = null },
                            )
                        }
                        null -> {
                            // Fluid horizontal slide + fade between main bottom-nav tabs
                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    val forward = targetState.index > initialState.index
                                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) it / 4 else -it / 4 } +
                                        fadeIn(tween(220, easing = FastOutSlowInEasing))) togetherWith
                                        (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) -it / 4 else it / 4 } +
                                            fadeOut(tween(180, easing = FastOutSlowInEasing)))
                                },
                                label = "tab_transition",
                            ) { tab ->
                                when (tab) {
                                    BottomTab.ForYou -> ForYouScreen(
                                        viewModel = forYouVm,
                                        onMatchClick = { id -> overlay = OverlayRoute.MatchDetail(id) },
                                        onEditPersonalization = { overlay = OverlayRoute.EditPersonalization },
                                    )
                                    BottomTab.Matches -> MatchesScreen(
                                        viewModel = matchesVm,
                                        onMatchClick = { id -> overlay = OverlayRoute.MatchDetail(id) },
                                        onOpenSettings = { selectedTab = BottomTab.Settings },
                                        onAddLeagueClick = { overlay = OverlayRoute.LeagueManager },
                                    )
                                    BottomTab.Leagues -> LeaguesScreen(
                                        viewModel = leaguesVm,
                                        onLeagueClick = { key -> overlay = OverlayRoute.LeagueDetail(key) },
                                        onManageLeaguesClick = { overlay = OverlayRoute.LeagueManager },
                                    )
                                    BottomTab.Favorites -> FavoritesScreen(
                                        viewModel = favoritesVm,
                                        onLeagueClick = { key -> overlay = OverlayRoute.LeagueDetail(key) },
                                    )
                                    BottomTab.Settings -> SettingsScreen(
                                        viewModel = settingsVm,
                                        onEditPersonalization = { overlay = OverlayRoute.EditPersonalization },
                                        onManageLeagues = { overlay = OverlayRoute.LeagueManager },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Layer 2: Floating frosted glass pill bottom bar with SMOOTH SLIDING active pill
            if (overlay == null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .glassChromeSurface(
                                hazeState = chromeHazeState,
                                shape = BottomNavShape,
                                borderWidth = 1.dp,
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        val tabWidth = maxWidth / BottomTab.entries.size
                        val pillOffset by animateDpAsState(
                            targetValue = tabWidth * selectedTab.index,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            label = "sliding_pill_offset",
                        )

                        // Sliding accent glass indicator pill
                        Box(
                            modifier = Modifier
                                .offset(x = pillOffset)
                                .width(tabWidth)
                                .fillMaxHeight()
                                .clip(SlidingPillShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                        )

                        Row(modifier = Modifier.fillMaxSize()) {
                            BottomTab.entries.forEach { tab ->
                                GlassNavItem(
                                    tab = tab,
                                    selected = selectedTab == tab,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    onClick = { selectedTab = tab },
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
private fun GlassNavItem(
    tab: BottomTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "nav_scale",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "nav_color",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}
