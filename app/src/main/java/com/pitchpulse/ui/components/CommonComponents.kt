package com.pitchpulse.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.pitchpulse.domain.model.LeagueConfig
import com.pitchpulse.domain.model.StatComparison
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.ui.theme.CardAmber
import com.pitchpulse.ui.theme.GlassChipFillDark
import com.pitchpulse.ui.theme.LiveRed
import com.pitchpulse.ui.theme.PitchGreen
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val DatePillShape = RoundedCornerShape(22.dp)
private val PillShape = RoundedCornerShape(50)
private val TopBarShape = RoundedCornerShape(50)
private val InfoShape = RoundedCornerShape(20.dp)
private val FormPillShape = RoundedCornerShape(6.dp)
private val LivePulseRingSpec = infiniteRepeatable<Float>(
    tween(1100, easing = FastOutSlowInEasing),
    RepeatMode.Restart,
)
private val LivePulseDotSpec = infiniteRepeatable<Float>(
    tween(700),
    RepeatMode.Reverse,
)

@Composable
fun GlassFloatingTopBar(
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val chromeHaze = LocalChromeHazeState.current
    val scrimColor = if (com.pitchpulse.ui.theme.LocalIsDarkTheme.current) Color.Black else Color(0xFFEEF2F7)
    val scrimBrush = remember(scrimColor) {
        Brush.verticalGradient(
            0f to scrimColor.copy(alpha = 0.92f),
            0.55f to scrimColor.copy(alpha = 0.65f),
            1f to Color.Transparent,
        )
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(scrimBrush)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .glassChromeSurface(
                        hazeState = chromeHaze,
                        shape = TopBarShape,
                        borderWidth = 1.dp,
                    )
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Box(modifier = Modifier.weight(1f)) {
                    title()
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

/**
 * Fixed-size Coil crest loader (memory + disk cached) with an instant two-tone circular
 * club fallback badge so match cards never look blank or jitter during scroll.
 */
@Composable
fun TeamCrest(
    team: TeamRef,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val primary = remember(team.primaryColorHex) { Color(team.primaryColorHex) }
    val secondary = remember(team.secondaryColorHex) { Color(team.secondaryColorHex) }
    val bgBrush = remember(primary, secondary) {
        Brush.linearGradient(
            listOf(primary.copy(alpha = 0.90f), primary.copy(alpha = 0.58f)),
        )
    }
    val textColor = remember(primary) {
        if (primary.luminance() > 0.58f) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    }
    val borderBrush = remember(secondary) {
        Brush.linearGradient(
            listOf(secondary.copy(alpha = 0.92f), secondary.copy(alpha = 0.35f)),
        )
    }

    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val hasUrl = !team.logoUrl.isNullOrBlank()

    val fallbackBadge: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(bgBrush, CircleShape)
                .border(1.5.dp, borderBrush, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = team.shortName.take(3),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = textColor,
                maxLines = 1,
            )
        }
    }

    if (!hasUrl) {
        Box(modifier = modifier.size(size)) {
            fallbackBadge()
        }
    } else {
        val request = remember(team.logoUrl, sizePx) {
            ImageRequest.Builder(context)
                .data(team.logoUrl)
                .size(sizePx)
                .crossfade(true)
                .build()
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = team.name,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f), CircleShape)
                .border(1.dp, borderBrush, CircleShape)
                .padding(3.dp),
            loading = { fallbackBadge() },
            error = { fallbackBadge() },
        )
    }
}

/**
 * Isolated leaf composable for live match pulse animation so surrounding MatchCards
 * never recompose on animation frames.
 */
@Composable
fun LivePulseBadge(label: String, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val ringScale by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 2.0f,
        animationSpec = LivePulseRingSpec,
        label = "ring_scale",
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 0f,
        animationSpec = LivePulseRingSpec,
        label = "ring_alpha",
    )
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = LivePulseDotSpec,
        label = "dot_alpha",
    )
    Box(
        modifier = modifier
            .clip(PillShape)
            .background(LiveRed.copy(alpha = 0.20f))
            .border(1.dp, LiveRed.copy(alpha = 0.55f), PillShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer {
                            scaleX = ringScale
                            scaleY = ringScale
                            alpha = ringAlpha
                        }
                        .clip(CircleShape)
                        .background(LiveRed),
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .clip(CircleShape)
                        .background(LiveRed),
                )
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                color = LiveRed,
            )
        }
    }
}

@Composable
fun FormPills(form: List<String>, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        form.takeLast(5).forEach { result ->
            val bg = when (result.uppercase()) {
                "W" -> com.pitchpulse.ui.theme.FormWin
                "D" -> CardAmber
                else -> LiveRed
            }
            Box(
                modifier = Modifier
                    .size(19.dp)
                    .clip(FormPillShape)
                    .background(bg.copy(alpha = 0.22f))
                    .border(0.75.dp, bg.copy(alpha = 0.72f), FormPillShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = result.uppercase().take(1),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = bg,
                )
            }
        }
    }
}

@Composable
fun StatBarRow(
    stat: StatComparison,
    homeColor: Color = PitchGreen,
    awayColor: Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier,
) {
    val homeBrush = remember(homeColor) {
        Brush.horizontalGradient(listOf(homeColor.copy(alpha = 0.75f), homeColor))
    }
    val awayBrush = remember(awayColor) {
        Brush.horizontalGradient(listOf(awayColor, awayColor.copy(alpha = 0.75f)))
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stat.homeDisplay,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stat.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stat.awayDisplay,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(PillShape)
                .background(Color.White.copy(alpha = 0.10f)),
        ) {
            Box(
                modifier = Modifier
                    .weight(stat.homeFraction.coerceAtLeast(0.05f))
                    .height(8.dp)
                    .background(homeBrush),
            )
            Spacer(Modifier.width(3.dp))
            Box(
                modifier = Modifier
                    .weight((1f - stat.homeFraction).coerceAtLeast(0.05f))
                    .height(8.dp)
                    .background(awayBrush),
            )
        }
    }
}

@Composable
fun DateStrip(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val dates = remember(today) { (-3..3).map { today.plusDays(it.toLong()) } }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = dates,
            key = { it.toEpochDay() },
            contentType = { "date_pill" },
        ) { date ->
            val selected = date == selectedDate
            val topLabel = remember(date, today) {
                when (date) {
                    today -> "TODAY"
                    today.minusDays(1) -> "YEST"
                    today.plusDays(1) -> "TMR"
                    else -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase()
                }
            }
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.92f else 1f,
                animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                label = "date_scale",
            )
            val accentColor = MaterialTheme.colorScheme.primary
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .glassCardSurface(
                        shape = DatePillShape,
                        isChip = true,
                        accentBorderColor = if (selected) accentColor.copy(alpha = 0.80f) else null,
                        fillOverride = if (selected) accentColor.copy(alpha = 0.22f) else GlassChipFillDark,
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelectDate(date) },
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = topLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = "${date.dayOfMonth}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
fun LeagueFilterChips(
    leagues: List<LeagueConfig>,
    selectedKey: String?,
    onSelect: (String?) -> Unit,
    onAddLeagueClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterPill(
            label = "All",
            accent = MaterialTheme.colorScheme.primary,
            selected = selectedKey == null,
            onClick = { onSelect(null) },
        )
        leagues.forEach { league ->
            FilterPill(
                label = league.shortName,
                accent = Color(league.accentHex),
                selected = selectedKey == league.key,
                onClick = { onSelect(league.key) },
            )
        }
        if (onAddLeagueClick != null) {
            FilterPill(
                label = "+ Add",
                accent = MaterialTheme.colorScheme.primary,
                selected = false,
                onClick = onAddLeagueClick,
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "chip_scale",
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glassCardSurface(
                shape = PillShape,
                isChip = true,
                accentBorderColor = if (selected) accent.copy(alpha = 0.80f) else null,
                fillOverride = if (selected) accent.copy(alpha = 0.22f) else GlassChipFillDark,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun InfoBanner(
    text: String,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val accent = if (isWarning) CardAmber else MaterialTheme.colorScheme.secondary
    Box(
        modifier = modifier
            .fillMaxWidth()
            .glassCardSurface(
                shape = InfoShape,
                accentBorderColor = accent.copy(alpha = 0.45f),
                fillOverride = accent.copy(alpha = 0.14f),
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isWarning) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassCardSurface(
                shape = PillShape,
                isChip = true,
                accentBorderColor = if (query.isNotBlank()) accent.copy(alpha = 0.60f) else null,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = androidx.compose.material.icons.Icons.Outlined.Search,
            contentDescription = "Search",
            tint = if (query.isNotBlank()) accent else mutedColor,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = textColor),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Outlined.Close,
                contentDescription = "Clear search",
                tint = mutedColor,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") },
            )
        }
    }
}
