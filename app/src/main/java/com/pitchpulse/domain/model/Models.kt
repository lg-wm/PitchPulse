package com.pitchpulse.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class MatchStatus {
    UPCOMING,
    LIVE,
    HALFTIME,
    FINISHED,
    POSTPONED,
}

@Serializable
enum class MatchEventType {
    GOAL,
    OWN_GOAL,
    PENALTY,
    YELLOW_CARD,
    RED_CARD,
    SUBSTITUTION,
    VAR,
}

@Serializable
enum class DataSourceMode {
    DEMO,
    GOAL_API,
}

@Serializable
enum class AppThemeMode {
    DARK,
    LIGHT,
    SYSTEM,
}

@Immutable
@Serializable
data class TeamRef(
    val id: String,
    val name: String,
    val shortName: String,
    val logoUrl: String? = null,
    val primaryColorHex: Long = 0xFF334155,
    val secondaryColorHex: Long = 0xFFFFFFFF,
)

@Immutable
@Serializable
data class MatchSummary(
    val id: String,
    val leagueKey: String,
    val leagueName: String,
    val round: String? = null,
    val venue: String? = null,
    val homeTeam: TeamRef,
    val awayTeam: TeamRef,
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val status: MatchStatus,
    val kickoffUtcIso: String,
    val clockDisplay: String? = null,
    val matchElapsed: Int? = null,
    val matchExtra: Int? = null,
    val halfTimeScore: String? = null,
    val isFromCache: Boolean = false,
)

@Immutable
@Serializable
data class MatchEvent(
    val id: String,
    val minute: Int,
    val extraMinute: Int? = null,
    val type: MatchEventType,
    val isHomeTeam: Boolean,
    val playerName: String,
    val secondaryPlayerName: String? = null,
    val detail: String? = null,
) {
    val minuteLabel: String
        get() = if (extraMinute != null && extraMinute > 0) "${minute}+${extraMinute}'" else "${minute}'"
}

@Immutable
@Serializable
data class LineupPlayer(
    val id: String,
    val name: String,
    val shortName: String,
    val number: Int? = null,
    val position: String,
    val isCaptain: Boolean = false,
    val gridRow: Int? = null,
    val gridCol: Int? = null,
    val goals: Int = 0,
    val yellowCards: Int = 0,
    val redCards: Int = 0,
    val subbedOffMinute: Int? = null,
    val subbedOnMinute: Int? = null,
    val rating: Double? = null,
)

@Immutable
@Serializable
data class TeamLineup(
    val teamName: String,
    val formation: String,
    val coachName: String? = null,
    val startingXi: List<LineupPlayer>,
    val substitutes: List<LineupPlayer>,
)

@Immutable
@Serializable
data class StatComparison(
    val label: String,
    val homeValue: Double,
    val awayValue: Double,
    val homeDisplay: String,
    val awayDisplay: String,
) {
    val homeFraction: Float
        get() {
            val total = homeValue + awayValue
            return if (total <= 0.0) 0.5f else (homeValue / total).toFloat().coerceIn(0.05f, 0.95f)
        }
}

@Immutable
@Serializable
data class WinProbability(
    val homePercent: Int,
    val drawPercent: Int,
    val awayPercent: Int,
    val sourceLabel: String,
)

@Immutable
@Serializable
data class H2hMatch(
    val dateIso: String,
    val competition: String,
    val homeTeamName: String,
    val awayTeamName: String,
    val homeScore: Int,
    val awayScore: Int,
)

@Immutable
@Serializable
data class MatchAnalysis(
    val homeForm: List<String>,
    val awayForm: List<String>,
    val winProbability: WinProbability,
    val h2hSummary: String,
    val h2hMatches: List<H2hMatch>,
    val insights: List<String>,
    val homeDominanceScore: Int? = null,
    val awayDominanceScore: Int? = null,
)

@Immutable
@Serializable
data class MatchDetail(
    val summary: MatchSummary,
    val events: List<MatchEvent> = emptyList(),
    val homeLineup: TeamLineup? = null,
    val awayLineup: TeamLineup? = null,
    val statistics: List<StatComparison> = emptyList(),
    val analysis: MatchAnalysis? = null,
    val referee: String? = null,
    val note: String? = null,
    val fetchedAtMs: Long = 0L,
    val isFromCache: Boolean = false,
)

@Immutable
@Serializable
data class StandingRow(
    val rank: Int,
    val team: TeamRef,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int,
    val form: List<String> = emptyList(),
    val zoneLabel: String? = null,
    val zoneColorHex: Long? = null,
) {
    val goalDifference: Int get() = goalsFor - goalsAgainst
}

@Immutable
@Serializable
data class TopScorer(
    val rank: Int,
    val playerName: String,
    val teamName: String,
    val goals: Int,
    val assists: Int? = null,
    val appearances: Int? = null,
)

@Immutable
@Serializable
data class LeagueStandingsBundle(
    val leagueKey: String,
    val seasonLabel: String,
    val rows: List<StandingRow>,
    val topScorers: List<TopScorer>,
    val topScorersUnavailableNote: String? = null,
    val fetchedAtMs: Long = 0L,
    val isFromCache: Boolean = false,
)

@Immutable
@Serializable
data class QuotaStatus(
    val limit: Int? = null,
    val remaining: Int? = null,
    val resetEpochSeconds: Long? = null,
    val windowType: String? = null,
)

@Immutable
data class DataResult<T>(
    val data: T,
    val isFromCache: Boolean = false,
    val errorBanner: String? = null,
    val lastUpdatedMs: Long = System.currentTimeMillis(),
)

@Immutable
@Serializable
data class FavoriteTeam(
    val teamId: String,
    val teamName: String,
    val shortName: String,
    val leagueKey: String,
    val primaryColorHex: Long,
)
