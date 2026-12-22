package com.pitchpulse.data.remote

import com.pitchpulse.domain.analysis.AnalysisEngine
import com.pitchpulse.domain.model.H2hMatch
import com.pitchpulse.domain.model.LeagueConfig
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.LineupPlayer
import com.pitchpulse.domain.model.MatchEvent
import com.pitchpulse.domain.model.MatchEventType
import com.pitchpulse.domain.model.MatchStatus
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.domain.model.StandingRow
import com.pitchpulse.domain.model.StatComparison
import com.pitchpulse.domain.model.TeamLineup
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.domain.model.TopScorer
import com.pitchpulse.domain.model.WinProbability
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class DiscoveredLeague(
    val id: String,
    val name: String,
    val country: String,
    val season: String?,
)

data class PaginatedPayload(
    val items: List<JsonObject>,
    val hasMore: Boolean,
    val total: Int?,
)

/**
 * Defensive mapper for GOAL API v1 responses.
 * Uses documented keys (`kickoffUtc`, `matchPeriod`, `matchElapsed`, `matchExtra`, `matchMinute`,
 * `pagination.hasMore`) while tolerating minor naming variations across endpoints and leagues.
 * Explicitly ignores the legacy `match_live` flag as recommended by GOAL API documentation.
 */
object GoalApiMapper {

    fun unwrapArray(root: JsonElement): PaginatedPayload {
        val obj = root as? JsonObject
        val pagination = obj?.get("pagination") as? JsonObject
        val hasMore = pagination?.bool("hasMore") ?: false
        val total = pagination?.int("total")

        val dataElem = obj?.get("data") ?: root
        val array = when (dataElem) {
            is JsonArray -> dataElem
            is JsonObject -> {
                listOf("fixtures", "matches", "leagues", "standings", "table", "items", "results", "events", "scorers", "rows")
                    .firstNotNullOfOrNull { key -> dataElem[key] as? JsonArray }
                    ?: JsonArray(emptyList())
            }
            else -> JsonArray(emptyList())
        }
        return PaginatedPayload(
            items = array.mapNotNull { it as? JsonObject },
            hasMore = hasMore,
            total = total,
        )
    }

    fun unwrapObject(root: JsonElement): JsonObject? {
        val obj = root as? JsonObject ?: return null
        return (obj["data"] as? JsonObject) ?: obj
    }

    fun parseDiscoveredLeagues(root: JsonElement): List<DiscoveredLeague> {
        return unwrapArray(root).items.mapNotNull { obj ->
            val id = obj.str("id", "leagueId", "apiId") ?: return@mapNotNull null
            val name = obj.str("name", "leagueName", "title") ?: return@mapNotNull null
            val country = obj.obj("country")?.str("name")
                ?: obj.str("countryName", "country")
                .orEmpty()
            val season = obj.str("season", "currentSeason")
            DiscoveredLeague(id = id, name = name, country = country, season = season)
        }
    }

    fun parseFixture(
        obj: JsonObject,
        leagueIdToKey: Map<String, String> = emptyMap(),
    ): MatchSummary? {
        val id = obj.str("id", "fixtureId", "matchId", "match_id") ?: return null
        val apiLeagueId = obj.str("leagueId", "league_id") ?: obj.obj("league")?.str("id")
        val leagueNameRaw = obj.str("leagueName", "league_name")
            ?: obj.obj("league")?.str("name")
            .orEmpty()
        val countryRaw = obj.str("countryName", "country")
            ?: obj.obj("league")?.str("country")
            ?: obj.obj("country")?.str("name")

        val resolvedConfig: LeagueConfig? = apiLeagueId?.let { leagueIdToKey[it] }?.let { LeagueRegistry.byKey(it) }
            ?: LeagueRegistry.matchLeagueByName(leagueNameRaw, countryRaw)

        val homeObj = obj.obj("homeTeam", "home", "home_team")
        val awayObj = obj.obj("awayTeam", "away", "away_team")

        val homeName = homeObj?.str("name", "shortName")
            ?: obj.str("homeTeamName", "match_hometeam_name")
            ?: "Home"
        val awayName = awayObj?.str("name", "shortName")
            ?: obj.str("awayTeamName", "match_awayteam_name")
            ?: "Away"

        val homeId = homeObj?.str("id") ?: obj.str("homeTeamId", "match_hometeam_id") ?: homeName.slug()
        val awayId = awayObj?.str("id") ?: obj.str("awayTeamId", "match_awayteam_id") ?: awayName.slug()

        val homeTeam = TeamRef(
            id = homeId,
            name = homeName,
            shortName = homeObj?.str("shortName", "code") ?: abbreviate(homeName),
            logoUrl = homeObj?.str("logo", "logoUrl", "badge", "crest"),
            primaryColorHex = teamColor(homeName),
        )
        val awayTeam = TeamRef(
            id = awayId,
            name = awayName,
            shortName = awayObj?.str("shortName", "code") ?: abbreviate(awayName),
            logoUrl = awayObj?.str("logo", "logoUrl", "badge", "crest"),
            primaryColorHex = teamColor(awayName),
        )

        val scoreObj = obj.obj("score", "scores")
        val homeScore = obj.int("homeScore", "match_hometeam_score", "homeGoals")
            ?: scoreObj?.int("home")
            ?: scoreObj?.obj("fulltime")?.int("home")
        val awayScore = obj.int("awayScore", "match_awayteam_score", "awayGoals")
            ?: scoreObj?.int("away")
            ?: scoreObj?.obj("fulltime")?.int("away")

        val period = obj.str("matchPeriod", "period")
            ?: obj.obj("clock")?.str("period")
        val rawStatus = obj.str("matchMinute", "status", "match_status", "matchStatus")
            ?: obj.obj("clock")?.str("minute")
        val elapsed = obj.int("matchElapsed", "elapsed")
            ?: obj.obj("clock")?.int("elapsed")
        val extra = obj.int("matchExtra", "extra")
            ?: obj.obj("clock")?.int("extra")

        val status = parseMatchStatus(period, rawStatus)
        val clockDisplay = when (status) {
            MatchStatus.HALFTIME -> "HT"
            MatchStatus.FINISHED -> "FT"
            MatchStatus.POSTPONED -> "PPD"
            MatchStatus.UPCOMING -> null
            MatchStatus.LIVE -> formatLiveClock(rawStatus, elapsed, extra)
        }

        val kickoffIso = obj.str("kickoffUtc", "kickoff_utc", "dateUtc")
            ?: buildIsoFromDateTime(obj.str("matchDate", "date"), obj.str("matchTime", "time"))
            ?: Instant.now().toString()

        val halfTimeHome = obj.int("homeHalftimeScore", "match_hometeam_halftime_score")
            ?: scoreObj?.obj("halftime")?.int("home")
        val halfTimeAway = obj.int("awayHalftimeScore", "match_awayteam_halftime_score")
            ?: scoreObj?.obj("halftime")?.int("away")
        val ht = if (halfTimeHome != null && halfTimeAway != null) "HT $halfTimeHome–$halfTimeAway" else null

        return MatchSummary(
            id = id,
            leagueKey = resolvedConfig?.key ?: (apiLeagueId ?: "other"),
            leagueName = resolvedConfig?.name ?: leagueNameRaw.ifBlank { "Football" },
            round = obj.str("round", "match_round", "stage"),
            venue = obj.str("venue", "stadium", "match_stadium") ?: obj.obj("venue")?.str("name"),
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            homeScore = if (status == MatchStatus.UPCOMING && homeScore == 0 && awayScore == 0) null else homeScore,
            awayScore = if (status == MatchStatus.UPCOMING && homeScore == 0 && awayScore == 0) null else awayScore,
            status = status,
            kickoffUtcIso = kickoffIso,
            clockDisplay = clockDisplay,
            matchElapsed = elapsed,
            matchExtra = extra,
            halfTimeScore = ht,
        )
    }

    /** Explicitly resolves status from `matchPeriod` first, ignoring legacy `match_live`. */
    fun parseMatchStatus(period: String?, rawStatus: String?): MatchStatus {
        when (period?.trim()?.uppercase()) {
            "FIRST_HALF", "SECOND_HALF", "EXTRA_TIME", "PENALTIES", "LIVE", "IN_PLAY" -> return MatchStatus.LIVE
            "HALF_TIME", "HALFTIME", "HT" -> return MatchStatus.HALFTIME
            "FINISHED", "FULL_TIME", "FT", "AFTER_PENALTIES", "AET" -> return MatchStatus.FINISHED
            "POSTPONED", "CANCELLED", "SUSPENDED", "ABANDONED" -> return MatchStatus.POSTPONED
            "NOT_STARTED", "SCHEDULED", "UPCOMING" -> return MatchStatus.UPCOMING
        }

        val s = rawStatus?.trim()?.lowercase().orEmpty()
        return when {
            s.isEmpty() || s == "ns" || s == "not started" || s == "scheduled" || s == "tbd" -> MatchStatus.UPCOMING
            s == "ht" || s == "half time" || s == "halftime" -> MatchStatus.HALFTIME
            s == "ft" || s == "finished" || s == "aet" || s == "pen" || s == "after pen." || s == "ended" -> MatchStatus.FINISHED
            s.contains("postpon") || s.contains("cancel") || s.contains("abandon") -> MatchStatus.POSTPONED
            s.any { it.isDigit() } || s == "live" || s == "et" -> MatchStatus.LIVE
            else -> MatchStatus.UPCOMING
        }
    }

    private fun formatLiveClock(rawStatus: String?, elapsed: Int?, extra: Int?): String {
        if (elapsed != null && elapsed > 0) {
            return if (extra != null && extra > 0) "${elapsed}+${extra}'" else "${elapsed}'"
        }
        val cleaned = rawStatus?.trim().orEmpty()
        return when {
            cleaned.isEmpty() -> "LIVE"
            cleaned.endsWith("'") -> cleaned
            cleaned.any { it.isDigit() } -> "${cleaned}'"
            else -> "LIVE"
        }
    }

    fun parseEvents(root: JsonElement, homeTeamId: String, homeTeamName: String): List<MatchEvent> {
        return unwrapArray(root).items.mapIndexedNotNull { idx, obj ->
            val minuteRaw = obj.str("minute", "time", "elapsed")
            val (min, extra) = parseMinute(minuteRaw, obj.int("elapsed", "minute"), obj.int("extra", "extraMinute"))
            val typeStr = (obj.str("type", "eventType", "kind") ?: "goal").lowercase()
            val detail = obj.str("detail", "description", "info")
            val type = when {
                typeStr.contains("own") || detail?.lowercase()?.contains("own") == true -> MatchEventType.OWN_GOAL
                typeStr.contains("pen") -> MatchEventType.PENALTY
                typeStr.contains("yellow") -> MatchEventType.YELLOW_CARD
                typeStr.contains("red") -> MatchEventType.RED_CARD
                typeStr.contains("sub") -> MatchEventType.SUBSTITUTION
                typeStr.contains("var") -> MatchEventType.VAR
                else -> MatchEventType.GOAL
            }
            val player = obj.str("playerName", "player", "scorer", "home_scorer", "away_scorer", "name")
                ?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            val secondary = obj.str("assistName", "assist", "secondaryPlayer", "home_assist", "away_assist")
                ?.takeIf { it.isNotBlank() }

            val isHome = determineIsHome(obj, homeTeamId, homeTeamName)
            MatchEvent(
                id = obj.str("id") ?: "ev_$idx",
                minute = min,
                extraMinute = extra,
                type = type,
                isHomeTeam = isHome,
                playerName = player,
                secondaryPlayerName = secondary,
                detail = detail,
            )
        }
    }

    fun parseCards(root: JsonElement, homeTeamId: String, homeTeamName: String): List<MatchEvent> {
        return unwrapArray(root).items.mapIndexedNotNull { idx, obj ->
            val (min, extra) = parseMinute(obj.str("minute", "time"), obj.int("elapsed", "minute"), obj.int("extra"))
            val cardType = (obj.str("card", "type", "cardType") ?: "yellow").lowercase()
            val type = if (cardType.contains("red")) MatchEventType.RED_CARD else MatchEventType.YELLOW_CARD
            val player = obj.str("playerName", "player", "home_fault", "away_fault", "name")
                ?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            MatchEvent(
                id = obj.str("id") ?: "card_$idx",
                minute = min,
                extraMinute = extra,
                type = type,
                isHomeTeam = determineIsHome(obj, homeTeamId, homeTeamName),
                playerName = player,
                detail = if (type == MatchEventType.RED_CARD) "Red Card" else "Yellow Card",
            )
        }
    }

    fun parseSubstitutions(root: JsonElement, homeTeamId: String, homeTeamName: String): List<MatchEvent> {
        return unwrapArray(root).items.mapIndexedNotNull { idx, obj ->
            val (min, extra) = parseMinute(obj.str("minute", "time"), obj.int("elapsed", "minute"), obj.int("extra"))
            val playerIn = obj.str("playerIn", "playerOn", "inName", "substitution", "playerName")
                ?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            val playerOut = obj.str("playerOut", "playerOff", "outName", "secondaryPlayer")
                ?.takeIf { it.isNotBlank() }
            MatchEvent(
                id = obj.str("id") ?: "sub_$idx",
                minute = min,
                extraMinute = extra,
                type = MatchEventType.SUBSTITUTION,
                isHomeTeam = determineIsHome(obj, homeTeamId, homeTeamName),
                playerName = playerIn,
                secondaryPlayerName = playerOut,
                detail = "Substitution",
            )
        }
    }

    fun parseLineups(root: JsonElement, homeTeamName: String, awayTeamName: String): Pair<TeamLineup?, TeamLineup?> {
        val obj = unwrapObject(root) ?: return null to null

        // Shape 1: { home: { ... }, away: { ... } }
        val homeObj = obj.obj("home", "homeTeam", "home_lineup")
        val awayObj = obj.obj("away", "awayTeam", "away_lineup")
        if (homeObj != null || awayObj != null) {
            return parseSingleLineup(homeObj, homeTeamName) to parseSingleLineup(awayObj, awayTeamName)
        }

        // Shape 2: { data: [ { side/team, ... }, { ... } ] }
        val arr = unwrapArray(root).items
        if (arr.size >= 2) {
            val first = arr[0]
            val second = arr[1]
            val firstIsHome = first.str("side")?.lowercase() == "home" ||
                first.obj("team")?.str("name")?.equals(homeTeamName, ignoreCase = true) == true
            val h = if (firstIsHome) first else second
            val a = if (firstIsHome) second else first
            return parseSingleLineup(h, homeTeamName) to parseSingleLineup(a, awayTeamName)
        }

        return null to null
    }

    private fun parseSingleLineup(obj: JsonObject?, fallbackTeamName: String): TeamLineup? {
        if (obj == null) return null
        val startArr = listOf("startingXi", "startingXI", "starting_lineups", "starters", "lineup", "players")
            .firstNotNullOfOrNull { obj[it] as? JsonArray }
            ?: return null
        val subArr = listOf("substitutes", "subs", "bench")
            .firstNotNullOfOrNull { obj[it] as? JsonArray }
            ?: JsonArray(emptyList())

        val starting = startArr.mapIndexedNotNull { idx, elem ->
            parsePlayer(elem as? JsonObject ?: return@mapIndexedNotNull null, idx)
        }
        val subs = subArr.mapIndexedNotNull { idx, elem ->
            parsePlayer(elem as? JsonObject ?: return@mapIndexedNotNull null, idx + 100)
        }
        if (starting.isEmpty()) return null

        val coach = obj.obj("coach")?.str("name")
            ?: obj.str("coachName", "coach", "manager")
        val formation = obj.str("formation", "system") ?: "4-3-3"
        val name = obj.obj("team")?.str("name") ?: obj.str("teamName") ?: fallbackTeamName

        return TeamLineup(
            teamName = name,
            formation = formation,
            coachName = coach,
            startingXi = starting,
            substitutes = subs,
        )
    }

    private fun parsePlayer(obj: JsonObject, fallbackIdx: Int): LineupPlayer? {
        val name = obj.str("name", "playerName", "lineup_player", "player")
            ?.takeIf { it.isNotBlank() } ?: return null
        val grid = obj.str("grid")
        val (gRow, gCol) = if (grid != null && grid.contains(":")) {
            val parts = grid.split(":")
            parts.getOrNull(0)?.toIntOrNull() to parts.getOrNull(1)?.toIntOrNull()
        } else {
            obj.int("gridRow") to obj.int("gridCol")
        }
        return LineupPlayer(
            id = obj.str("id", "playerId", "player_key") ?: "p_$fallbackIdx",
            name = name,
            shortName = shortenPlayerName(name),
            number = obj.int("number", "shirtNumber", "lineup_number", "jerseyNumber"),
            position = obj.str("position", "pos", "lineup_position") ?: "M",
            isCaptain = obj.bool("isCaptain", "captain") ?: false,
            gridRow = gRow,
            gridCol = gCol,
            rating = obj.double("rating"),
        )
    }

    fun parseStatistics(root: JsonElement): List<StatComparison> {
        val items = unwrapArray(root).items
        if (items.isNotEmpty()) {
            return items.mapNotNull { obj ->
                val label = obj.str("label", "type", "name", "stat") ?: return@mapNotNull null
                val hStr = obj.str("home", "homeValue", "home_value") ?: return@mapNotNull null
                val aStr = obj.str("away", "awayValue", "away_value") ?: return@mapNotNull null
                val hVal = hStr.replace("%", "").trim().toDoubleOrNull() ?: return@mapNotNull null
                val aVal = aStr.replace("%", "").trim().toDoubleOrNull() ?: return@mapNotNull null
                StatComparison(label, hVal, aVal, hStr, aStr)
            }
        }
        val obj = unwrapObject(root) ?: return emptyList()
        val homeStats = obj.obj("home", "homeTeam") ?: return emptyList()
        val awayStats = obj.obj("away", "awayTeam") ?: return emptyList()
        val mapped = listOf(
            "possession" to "Possession",
            "shots" to "Total Shots",
            "shotsOnTarget" to "Shots on Target",
            "corners" to "Corners",
            "fouls" to "Fouls",
            "offsides" to "Offsides",
            "yellowCards" to "Yellow Cards",
            "redCards" to "Red Cards",
            "passes" to "Passes",
            "saves" to "Saves",
        )
        return mapped.mapNotNull { (key, label) ->
            val hStr = homeStats.str(key) ?: return@mapNotNull null
            val aStr = awayStats.str(key) ?: return@mapNotNull null
            val hVal = hStr.replace("%", "").trim().toDoubleOrNull() ?: return@mapNotNull null
            val aVal = aStr.replace("%", "").trim().toDoubleOrNull() ?: return@mapNotNull null
            StatComparison(label, hVal, aVal, hStr, aStr)
        }
    }

    fun parseStandings(root: JsonElement, leagueKey: String): Pair<String, List<StandingRow>> {
        val obj = unwrapObject(root)
        val seasonLabel = obj?.str("season", "seasonName") ?: "Current Season"
        val items = unwrapArray(root).items
        val rows = items.mapIndexedNotNull { idx, row ->
            val teamObj = row.obj("team")
            val teamName = teamObj?.str("name") ?: row.str("teamName", "team_name") ?: return@mapIndexedNotNull null
            val rank = row.int("rank", "position", "overall_league_position") ?: (idx + 1)
            val played = row.int("played", "matchesPlayed", "overall_league_payed") ?: 0
            val won = row.int("won", "wins", "overall_league_W") ?: 0
            val drawn = row.int("drawn", "draws", "overall_league_D") ?: 0
            val lost = row.int("lost", "losses", "overall_league_L") ?: 0
            val gf = row.int("goalsFor", "gf", "overall_league_GF") ?: 0
            val ga = row.int("goalsAgainst", "ga", "overall_league_GA") ?: 0
            val pts = row.int("points", "pts", "overall_league_PTS") ?: (won * 3 + drawn)
            val formRaw = row.str("form", "recentForm")
            val formList = formRaw
                ?.filter { it.uppercaseChar() in listOf('W', 'D', 'L') }
                ?.map { it.uppercaseChar().toString() }
                ?.takeLast(5)
                .orEmpty()
            val zone = LeagueRegistry.byKey(leagueKey)?.zones?.firstOrNull { rank in it.fromRank..it.toRank }
            StandingRow(
                rank = rank,
                team = TeamRef(
                    id = teamObj?.str("id") ?: row.str("teamId", "team_id") ?: teamName.slug(),
                    name = teamName,
                    shortName = teamObj?.str("shortName") ?: abbreviate(teamName),
                    logoUrl = teamObj?.str("logo", "logoUrl", "badge") ?: row.str("teamLogo", "team_badge"),
                    primaryColorHex = teamColor(teamName),
                ),
                played = played,
                won = won,
                drawn = drawn,
                lost = lost,
                goalsFor = gf,
                goalsAgainst = ga,
                points = pts,
                form = formList,
                zoneLabel = zone?.label,
                zoneColorHex = zone?.colorHex,
            )
        }.sortedBy { it.rank }
        return seasonLabel to rows
    }

    fun parseTopScorers(root: JsonElement): List<TopScorer> {
        return unwrapArray(root).items.mapIndexedNotNull { idx, obj ->
            val name = obj.str("playerName", "name", "player_name")
                ?: obj.obj("player")?.str("name")
                ?: return@mapIndexedNotNull null
            val team = obj.str("teamName", "team_name")
                ?: obj.obj("team")?.str("name")
                .orEmpty()
            val goals = obj.int("goals", "totalGoals") ?: return@mapIndexedNotNull null
            TopScorer(
                rank = obj.int("rank", "position") ?: (idx + 1),
                playerName = name,
                teamName = team,
                goals = goals,
                assists = obj.int("assists"),
                appearances = obj.int("appearances", "matches"),
            )
        }
    }

    fun parsePrediction(root: JsonElement): WinProbability? {
        val obj = unwrapObject(root) ?: return null
        val h = obj.double("homeWin", "home", "prob_HW")?.let { if (it <= 1.0) it * 100 else it } ?: return null
        val d = obj.double("draw", "prob_D")?.let { if (it <= 1.0) it * 100 else it } ?: return null
        val a = obj.double("awayWin", "away", "prob_AW")?.let { if (it <= 1.0) it * 100 else it } ?: return null
        val sum = h + d + a
        if (sum <= 0) return null
        val hPct = ((h / sum) * 100).toInt()
        val dPct = ((d / sum) * 100).toInt()
        return WinProbability(hPct, dPct, (100 - hPct - dPct).coerceAtLeast(0), "GOAL API Model")
    }

    fun parseH2h(root: JsonElement, homeName: String, awayName: String): List<H2hMatch> {
        val arr = unwrapArray(root).items
        return arr.take(5).mapNotNull { obj ->
            val h = obj.obj("homeTeam")?.str("name") ?: obj.str("homeTeamName", "match_hometeam_name") ?: return@mapNotNull null
            val a = obj.obj("awayTeam")?.str("name") ?: obj.str("awayTeamName", "match_awayteam_name") ?: return@mapNotNull null
            val hs = obj.int("homeScore", "match_hometeam_score") ?: return@mapNotNull null
            val `as` = obj.int("awayScore", "match_awayteam_score") ?: return@mapNotNull null
            H2hMatch(
                dateIso = obj.str("kickoffUtc", "matchDate", "date")?.take(10).orEmpty(),
                competition = obj.obj("league")?.str("name") ?: obj.str("leagueName") ?: "League",
                homeTeamName = h,
                awayTeamName = a,
                homeScore = hs,
                awayScore = `as`,
            )
        }
    }

    fun formatLocalKickoffTime(kickoffUtcIso: String, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return runCatching {
            val instant = Instant.parse(kickoffUtcIso)
            val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()).withZone(zoneId)
            formatter.format(instant)
        }.getOrElse { "--:--" }
    }

    fun abbreviate(name: String): String {
        val cleaned = name.replace(Regex("^(FC|CF|AC|AS|SC|SV|VfB|VfL|RB|Al-|Al )"), "").trim()
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size >= 2 -> "${words[0].take(2)}${words[1].take(1)}".uppercase()
            cleaned.length >= 3 -> cleaned.take(3).uppercase()
            else -> name.take(3).uppercase()
        }
    }

    fun shortenPlayerName(name: String): String {
        val parts = name.trim().split(Regex("\\s+"))
        return if (parts.size >= 2) parts.last() else name
    }

    private fun determineIsHome(obj: JsonObject, homeTeamId: String, homeTeamName: String): Boolean {
        obj.bool("isHome", "isHomeTeam")?.let { return it }
        val side = obj.str("side", "teamSide")?.lowercase()
        if (side == "home") return true
        if (side == "away") return false
        val teamId = obj.str("teamId", "team_id") ?: obj.obj("team")?.str("id")
        if (teamId != null && teamId == homeTeamId) return true
        val teamName = obj.str("teamName") ?: obj.obj("team")?.str("name")
        if (teamName != null && teamName.equals(homeTeamName, ignoreCase = true)) return true
        if (!obj.str("home_scorer", "home_fault").isNullOrBlank()) return true
        if (!obj.str("away_scorer", "away_fault").isNullOrBlank()) return false
        return true
    }

    private fun parseMinute(raw: String?, elapsed: Int?, extra: Int?): Pair<Int, Int?> {
        if (elapsed != null && elapsed > 0) return elapsed to extra
        if (raw.isNullOrBlank()) return 0 to null
        val cleaned = raw.replace("'", "").trim()
        return if (cleaned.contains("+")) {
            val parts = cleaned.split("+")
            (parts.getOrNull(0)?.toIntOrNull() ?: 0) to parts.getOrNull(1)?.toIntOrNull()
        } else {
            (cleaned.toIntOrNull() ?: 0) to null
        }
    }

    private fun buildIsoFromDateTime(date: String?, time: String?): String? {
        if (date.isNullOrBlank()) return null
        val t = time?.take(5)?.ifBlank { "00:00" } ?: "00:00"
        return "${date.take(10)}T${t}:00.000Z"
    }

    private fun teamColor(name: String): Long {
        val palette = listOf(
            0xFF2563EB, 0xFFDC2626, 0xFF16A34A, 0xFFD97706,
            0xFF7C3AED, 0xFF0891B2, 0xFFDB2777, 0xFF4F46E5,
            0xFF059669, 0xFFEA580C,
        )
        return palette[abs(name.hashCode()) % palette.size]
    }

    private fun String.slug(): String = lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private fun JsonObject.str(vararg keys: String): String? {
        for (k in keys) {
            val el = this[k]
            if (el is JsonPrimitive && el !is JsonNull) {
                val content = el.content
                if (content.isNotBlank() && content != "null") return content
            }
        }
        return null
    }

    private fun JsonObject.int(vararg keys: String): Int? {
        for (k in keys) {
            val el = this[k]
            if (el is JsonPrimitive && el !is JsonNull) {
                el.intOrNull?.let { return it }
                el.content.trim().toIntOrNull()?.let { return it }
            }
        }
        return null
    }

    private fun JsonObject.double(vararg keys: String): Double? {
        for (k in keys) {
            val el = this[k]
            if (el is JsonPrimitive && el !is JsonNull) {
                el.doubleOrNull?.let { return it }
                el.content.replace("%", "").trim().toDoubleOrNull()?.let { return it }
            }
        }
        return null
    }

    private fun JsonObject.bool(vararg keys: String): Boolean? {
        for (k in keys) {
            val el = this[k]
            if (el is JsonPrimitive && el !is JsonNull) {
                el.booleanOrNull?.let { return it }
                if (el.content.equals("true", ignoreCase = true) || el.content == "1") return true
                if (el.content.equals("false", ignoreCase = true) || el.content == "0") return false
            }
        }
        return null
    }

    private fun JsonObject.obj(vararg keys: String): JsonObject? {
        for (k in keys) {
            val el = this[k]
            if (el is JsonObject) return el
        }
        return null
    }
}
