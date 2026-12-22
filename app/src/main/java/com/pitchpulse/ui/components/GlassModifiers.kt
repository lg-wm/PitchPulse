package com.pitchpulse.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pitchpulse.ui.theme.AccentPreset
import com.pitchpulse.ui.theme.GlassBorderBottomDark
import com.pitchpulse.ui.theme.GlassBorderBottomLight
import com.pitchpulse.ui.theme.GlassBorderMidDark
import com.pitchpulse.ui.theme.GlassBorderTopDark
import com.pitchpulse.ui.theme.GlassBorderTopLight
import com.pitchpulse.ui.theme.GlassCardBorderDark
import com.pitchpulse.ui.theme.GlassCardBorderLight
import com.pitchpulse.ui.theme.GlassCardFillDark
import com.pitchpulse.ui.theme.GlassCardFillLight
import com.pitchpulse.ui.theme.GlassChipFillDark
import com.pitchpulse.ui.theme.GlassChipFillLight
import com.pitchpulse.ui.theme.GlassChromeFillDark
import com.pitchpulse.ui.theme.GlassChromeFillLight
import com.pitchpulse.ui.theme.GlassSheenBottom
import com.pitchpulse.ui.theme.GlassSheenTop
import com.pitchpulse.ui.theme.LocalAccentPreset
import com.pitchpulse.ui.theme.LocalIsDarkTheme
import com.pitchpulse.ui.theme.OledBlack
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import java.io.File

/**
 * Provides the scrolling content HazeState so ONLY the floating top bar and
 * bottom navigation pill apply live backdrop blur (28.dp) without hurting LazyColumn FPS.
 */
val LocalChromeHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Captures ONLY the static background wallpaper + ambient glow so small & large match cards
 * get genuine 18.dp frosted glass blur without blurring sibling scrolling cards.
 */
val LocalBackdropHazeState = compositionLocalOf<HazeState?> { null }

// Specular top-edge border highlight (0.35f top -> 0.14f mid -> 0.06f bottom) — used by untouched floating chrome bars
private val DarkSpecularBorderBrush: Brush = Brush.verticalGradient(
    colors = listOf(
        GlassBorderTopDark,
        GlassBorderMidDark,
        GlassBorderBottomDark,
    ),
)

private val LightSpecularBorderBrush: Brush = Brush.verticalGradient(
    colors = listOf(
        GlassBorderTopLight,
        Color.Black.copy(alpha = 0.04f),
        GlassBorderBottomLight,
    ),
)

private val DarkSheenBrush: Brush = Brush.verticalGradient(
    colors = listOf(GlassSheenTop, Color.Transparent, GlassSheenBottom),
)

private val LightSheenBrush: Brush = Brush.verticalGradient(
    colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
)

// Ultra-translucent frosted glass (alpha = 0.28f) with 28.dp live blur — UNTOUCHED
private val DarkChromeHazeStyle = HazeStyle(
    backgroundColor = OledBlack,
    tint = HazeTint(GlassChromeFillDark),
    blurRadius = 28.dp,
    noiseFactor = 0.025f,
)

private val LightChromeHazeStyle = HazeStyle(
    backgroundColor = Color(0xFFEEF2F7),
    tint = HazeTint(GlassChromeFillLight),
    blurRadius = 26.dp,
    noiseFactor = 0.02f,
)

// Flat milky frosted glass for small & large match cards (18.dp blur over backdrop)
private val DarkCardHazeStyle = HazeStyle(
    backgroundColor = OledBlack,
    tint = HazeTint(GlassCardFillDark),
    blurRadius = 18.dp,
    noiseFactor = 0.02f,
)

private val LightCardHazeStyle = HazeStyle(
    backgroundColor = Color(0xFFEEF2F7),
    tint = HazeTint(GlassCardFillLight),
    blurRadius = 16.dp,
    noiseFactor = 0.015f,
)

/**
 * Pure #000000 OLED canvas with optional user-selected wallpaper + dark scrim,
 * or subtle radial ambient glows tinted by the selected [AccentPreset].
 * Cached with drawWithCache so brushes never re-allocate during scroll.
 */
@Composable
fun OledAmbientBackground(
    modifier: Modifier = Modifier,
    wallpaperPath: String? = null,
    wallpaperScrimAlpha: Float = 0.50f,
    accentPreset: AccentPreset = LocalAccentPreset.current,
) {
    val isDark = LocalIsDarkTheme.current
    val wallpaperFile = remember(wallpaperPath) {
        wallpaperPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }

    if (wallpaperFile != null) {
        val context = LocalContext.current
        val request = remember(wallpaperFile.absolutePath, wallpaperFile.lastModified()) {
            ImageRequest.Builder(context)
                .data(wallpaperFile)
                .crossfade(true)
                .build()
        }
        Box(modifier = modifier.fillMaxSize().background(if (isDark) OledBlack else Color(0xFFEEF2F7))) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isDark) {
                            Color.Black.copy(alpha = wallpaperScrimAlpha.coerceIn(0.20f, 0.85f))
                        } else {
                            Color.White.copy(alpha = (wallpaperScrimAlpha * 0.65f).coerceIn(0.15f, 0.70f))
                        },
                    ),
            )
        }
        return
    }

    if (!isDark) {
        Spacer(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    val brush = Brush.verticalGradient(
                        listOf(
                            accentPreset.primary.copy(alpha = 0.10f),
                            Color(0xFFEEF2F7),
                            Color(0xFFE3ECF5),
                        ),
                    )
                    onDrawBehind { drawRect(brush) }
                },
        )
        return
    }

    val glowPrimary = accentPreset.glowPrimary
    val glowSecondary = accentPreset.glowSecondary

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .drawWithCache {
                val w = size.width
                val h = size.height

                val topLeftCenter = Offset(w * 0.16f, h * 0.10f)
                val topLeftRadius = w * 0.92f
                val topLeftBrush = Brush.radialGradient(
                    colors = listOf(glowPrimary.copy(alpha = 0.34f), Color.Transparent),
                    center = topLeftCenter,
                    radius = topLeftRadius,
                )

                val midRightCenter = Offset(w * 0.92f, h * 0.42f)
                val midRightRadius = w * 0.85f
                val midRightBrush = Brush.radialGradient(
                    colors = listOf(glowSecondary.copy(alpha = 0.24f), Color.Transparent),
                    center = midRightCenter,
                    radius = midRightRadius,
                )

                val bottomCenter = Offset(w * 0.36f, h * 0.88f)
                val bottomRadius = w * 0.96f
                val bottomBrush = Brush.radialGradient(
                    colors = listOf(
                        glowPrimary.copy(alpha = 0.28f),
                        glowSecondary.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = bottomCenter,
                    radius = bottomRadius,
                )

                onDrawBehind {
                    drawCircle(brush = topLeftBrush, radius = topLeftRadius, center = topLeftCenter)
                    drawCircle(brush = midRightBrush, radius = midRightRadius, center = midRightCenter)
                    drawCircle(brush = bottomBrush, radius = bottomRadius, center = bottomCenter)
                }
            },
    )
}

/**
 * Live frosted glass backdrop blur strictly for floating chrome (top bar & bottom nav pill).
 * UNTOUCHED styling as requested.
 */
fun Modifier.glassChromeSurface(
    hazeState: HazeState?,
    shape: Shape = RoundedCornerShape(50),
    borderWidth: Dp = 1.dp,
): Modifier = composed {
    val isDark = LocalIsDarkTheme.current
    val style = if (isDark) DarkChromeHazeStyle else LightChromeHazeStyle
    val borderBrush = if (isDark) DarkSpecularBorderBrush else LightSpecularBorderBrush
    val sheenBrush = if (isDark) DarkSheenBrush else LightSheenBrush

    this
        .clip(shape)
        .then(
            if (hazeState != null) {
                Modifier.hazeChild(state = hazeState, style = style)
            } else {
                Modifier.background(if (isDark) GlassChromeFillDark else GlassChromeFillLight, shape)
            },
        )
        .background(sheenBrush, shape)
        .border(width = borderWidth, brush = borderBrush, shape = shape)
}

/**
 * Flat 2D single-color translucent surface for match cards, content cards, and chips.
 * No two-tone top-to-bottom sheen gradient so cards stay uniform and let wallpapers shine through.
 */
fun Modifier.glassCardSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    isLive: Boolean = false,
    isChip: Boolean = false,
    accentBorderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    fillOverride: Color? = null,
): Modifier = composed {
    val isDark = LocalIsDarkTheme.current
    val fill = fillOverride ?: when {
        isChip && isDark -> GlassChipFillDark
        isChip && !isDark -> GlassChipFillLight
        isDark -> GlassCardFillDark
        else -> GlassCardFillLight
    }
    val uniformBorderColor = accentBorderColor ?: if (isDark) GlassCardBorderDark else GlassCardBorderLight
    val backdropHaze = LocalBackdropHazeState.current
    val cardHazeStyle = if (isDark) DarkCardHazeStyle else LightCardHazeStyle

    this
        .clip(shape)
        .then(
            if (!isChip && fillOverride == null && backdropHaze != null) {
                Modifier.hazeChild(state = backdropHaze, style = cardHazeStyle)
            } else {
                Modifier.background(fill, shape)
            },
        )
        .then(
            if (isDark && fillOverride == null && !isChip) {
                Modifier.background(com.pitchpulse.ui.theme.GlassCardFrostedTintDark, shape)
            } else {
                Modifier
            },
        )
        .border(borderWidth, uniformBorderColor, shape)
}

/**
 * Reusable translucent One UI-style rounded glass card with spring press-scale (0.97f).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    isLive: Boolean = false,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "glass_press_scale",
    )

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .glassCardSurface(
                    shape = shape,
                    isLive = isLive,
                    accentBorderColor = borderColor,
                    borderWidth = borderWidth,
                )
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                ),
            content = content,
        )
    }
}
