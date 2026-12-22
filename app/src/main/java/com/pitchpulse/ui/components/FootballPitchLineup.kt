package com.pitchpulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pitchpulse.domain.analysis.FormationParser
import com.pitchpulse.domain.model.LineupPlayer
import com.pitchpulse.domain.model.TeamLineup
import com.pitchpulse.ui.theme.CardAmber
import com.pitchpulse.ui.theme.PitchGreenDark
import com.pitchpulse.ui.theme.PitchGreenLight
import kotlin.math.roundToInt

/**
 * Interactive full-pitch formation visualizer drawn with Compose Canvas.
 * Home team occupies the top half (GK near top goal); Away team occupies the bottom half.
 */
@Composable
fun FootballPitchLineup(
    homeLineup: TeamLineup,
    awayLineup: TeamLineup,
    homeColor: Color,
    awayColor: Color,
    onPlayerClick: (LineupPlayer, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeNodes = FormationParser.layoutTeam(homeLineup.startingXi, homeLineup.formation)
    val awayNodes = FormationParser.layoutTeam(awayLineup.startingXi, awayLineup.formation)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${homeLineup.teamName} • ${homeLineup.formation}",
                style = MaterialTheme.typography.labelMedium,
                color = homeColor,
            )
            homeLineup.coachName?.let {
                Text(
                    text = "Coach: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(540.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp)),
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()

            // Pitch markings & mowed grass stripes
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stripeCount = 10
                val stripeH = size.height / stripeCount
                for (i in 0 until stripeCount) {
                    drawRect(
                        color = if (i % 2 == 0) PitchGreenDark else PitchGreenLight,
                        topLeft = Offset(0f, i * stripeH),
                        size = Size(size.width, stripeH),
                    )
                }

                val lineColor = Color.White.copy(alpha = 0.42f)
                val stroke = Stroke(width = 2.5f)
                val pad = 12f
                val w = size.width - pad * 2
                val h = size.height - pad * 2

                // Outer touchlines
                drawRect(lineColor, Offset(pad, pad), Size(w, h), style = stroke)
                // Halfway line
                drawLine(lineColor, Offset(pad, size.height / 2f), Offset(size.width - pad, size.height / 2f), strokeWidth = 2.5f)
                // Center circle & spot
                drawCircle(lineColor, radius = w * 0.14f, center = Offset(size.width / 2f, size.height / 2f), style = stroke)
                drawCircle(lineColor, radius = 4f, center = Offset(size.width / 2f, size.height / 2f))

                // Top penalty area
                val penW = w * 0.56f
                val penH = h * 0.15f
                drawRect(lineColor, Offset((size.width - penW) / 2f, pad), Size(penW, penH), style = stroke)
                val sixW = w * 0.28f
                val sixH = h * 0.055f
                drawRect(lineColor, Offset((size.width - sixW) / 2f, pad), Size(sixW, sixH), style = stroke)

                // Bottom penalty area
                drawRect(lineColor, Offset((size.width - penW) / 2f, size.height - pad - penH), Size(penW, penH), style = stroke)
                drawRect(lineColor, Offset((size.width - sixW) / 2f, size.height - pad - sixH), Size(sixW, sixH), style = stroke)
            }

            // Home players (top half: yInHalf 0..1 maps to 0.0..0.48 of full height)
            homeNodes.forEach { node ->
                val xPx = node.x * widthPx
                val yPx = (node.yInHalf * 0.48f) * heightPx
                PlayerPitchNode(
                    player = node.player,
                    teamColor = homeColor,
                    modifier = Modifier
                        .offset { IntOffset((xPx - 32.dp.toPx()).roundToInt(), (yPx - 22.dp.toPx()).roundToInt()) }
                        .clickable { onPlayerClick(node.player, homeLineup.teamName) },
                )
            }

            // Away players (bottom half, mirrored so GK stands near bottom goal)
            awayNodes.forEach { node ->
                val mirroredX = 1f - node.x
                val xPx = mirroredX * widthPx
                val yPx = (1f - node.yInHalf * 0.48f) * heightPx
                PlayerPitchNode(
                    player = node.player,
                    teamColor = awayColor,
                    modifier = Modifier
                        .offset { IntOffset((xPx - 32.dp.toPx()).roundToInt(), (yPx - 22.dp.toPx()).roundToInt()) }
                        .clickable { onPlayerClick(node.player, awayLineup.teamName) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${awayLineup.teamName} • ${awayLineup.formation}",
                style = MaterialTheme.typography.labelMedium,
                color = awayColor,
            )
            awayLineup.coachName?.let {
                Text(
                    text = "Coach: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlayerPitchNode(
    player: LineupPlayer,
    teamColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.width(64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(teamColor)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = player.number?.toString() ?: "•",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (teamColor == Color(0xFFE2E8F0)) Color.Black else Color.White,
                )
            }
            if (player.goals > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-4).dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("⚽", fontSize = 8.sp)
                }
            } else if (player.yellowCards > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-3).dp)
                        .size(width = 7.dp, height = 10.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(CardAmber),
                )
            }
            if (player.isCaptain) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-5).dp, y = 2.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(horizontal = 3.dp),
                ) {
                    Text("C", fontSize = 7.sp, fontWeight = FontWeight.Bold, color = CardAmber)
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Surface(
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(4.dp),
        ) {
            Text(
                text = player.shortName,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
