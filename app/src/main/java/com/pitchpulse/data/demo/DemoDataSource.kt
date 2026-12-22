package com.pitchpulse.data.demo

import com.pitchpulse.domain.analysis.AnalysisEngine
import com.pitchpulse.domain.model.H2hMatch
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.LeagueStandingsBundle
import com.pitchpulse.domain.model.LineupPlayer
import com.pitchpulse.domain.model.MatchDetail
import com.pitchpulse.domain.model.MatchEvent
import com.pitchpulse.domain.model.MatchEventType
import com.pitchpulse.domain.model.MatchStatus
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.domain.model.StandingRow
import com.pitchpulse.domain.model.StatComparison
import com.pitchpulse.domain.model.TeamLineup
import com.pitchpulse.domain.model.TeamRef
import com.pitchpulse.domain.model.TopScorer
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Rich, self-contained demo dataset spanning all 7 leagues so the APK is immediately
 * usable before adding a GOAL API key. Dates anchor dynamically to today/yesterday/tomorrow.
 */
object DemoDataSource {

    private val today: LocalDate get() = LocalDate.now()

    fun getFixturesForDate(date: LocalDate): List<MatchSummary> {
        val offsetDays = java.time.temporal.ChronoUnit.DAYS.between(today, date).toInt()
        return buildAllMatches().filter { it.dayOffset == offsetDays }.map { it.detail.summary }
    }

    fun getLiveMatches(): List<MatchSummary> =
        buildAllMatches().map { it.detail.summary }.filter { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }

    fun getFixturesForLeague(leagueKey: String): List<MatchSummary> =
        buildAllMatches().map { it.detail.summary }.filter { it.leagueKey == leagueKey }

    fun getMatchDetail(matchId: String): MatchDetail? =
        buildAllMatches().firstOrNull { it.detail.summary.id == matchId }?.detail

    fun getStandings(leagueKey: String): LeagueStandingsBundle {
        val cfg = LeagueRegistry.byKey(leagueKey)
        val rows = standingsFor(leagueKey).mapIndexed { idx, row ->
            val rank = if (row.rank > 0) row.rank else idx + 1
            val zone = cfg?.zones?.firstOrNull { rank in it.fromRank..it.toRank }
            row.copy(
                rank = rank,
                zoneLabel = zone?.label,
                zoneColorHex = zone?.colorHex,
            )
        }
        val scorers = topScorersFor(leagueKey)
        val note = if (leagueKey == "isl") {
            "Top scorers aren't published on GOAL API for the Indian Super League."
        } else null
        return LeagueStandingsBundle(
            leagueKey = leagueKey,
            seasonLabel = "2026/27",
            rows = rows,
            topScorers = scorers,
            topScorersUnavailableNote = note,
            fetchedAtMs = System.currentTimeMillis(),
            isFromCache = false,
        )
    }

    private data class SeedMatch(val dayOffset: Int, val detail: MatchDetail)

    private fun kickoffIso(dayOffset: Int, hourUtc: Int, minuteUtc: Int): String =
        today.plusDays(dayOffset.toLong())
            .atTime(hourUtc, minuteUtc)
            .atOffset(ZoneOffset.UTC)
            .toInstant()
            .toString()

    private fun clubSecondary(id: String): Long = when (id) {
        "real_madrid" -> 0xFFD4AF37   // White & Gold
        "barcelona" -> 0xFF004D98     // Maroon & Blue
        "arsenal" -> 0xFFFFFFFF       // Red & White
        "man_city" -> 0xFF0B2E59      // Sky Blue & Navy
        "bayern" -> 0xFFFFFFFF        // Red & White
        "leverkusen" -> 0xFFE32221    // Black & Red
        "psg" -> 0xFFDA291C           // Navy & Red
        "marseille" -> 0xFFFFFFFF     // Sky Blue & White
        "liverpool" -> 0xFF00B2A9     // Red & Teal
        "inter" -> 0xFFD4AF37         // Blue & Gold
        "mohun_bagan" -> 0xFF15803D   // Maroon & Green
        "mumbai_city" -> 0xFF0B2E59   // Sky Blue & Navy
        "kerala" -> 0xFF0B3D91        // Yellow & Blue
        "bengaluru" -> 0xFFDC2626     // Blue & Red
        "al_hilal" -> 0xFFFFFFFF      // Blue & White
        "al_nassr" -> 0xFF1D4ED8      // Yellow & Blue
        "al_ittihad" -> 0xFF111827    // Gold & Black
        "al_ahli" -> 0xFFFFFFFF       // Green & White
        else -> 0xFFFFFFFF
    }

    private fun clubPrimary(id: String, fallback: Long): Long = when (id) {
        "real_madrid" -> 0xFFF8FAFC
        "barcelona" -> 0xFFA50044
        "mohun_bagan" -> 0xFF881337
        "leverkusen" -> 0xFF111827
        "al_nassr" -> 0xFFFACC15
        "al_ittihad" -> 0xFFFBBF24
        else -> fallback
    }

    private fun team(id: String, name: String, short: String, color: Long) =
        TeamRef(
            id = id,
            name = name,
            shortName = short,
            primaryColorHex = clubPrimary(id, color),
            secondaryColorHex = clubSecondary(id),
        )

    private fun lineup(
        teamName: String,
        formation: String,
        coach: String,
        xi: List<Triple<Int, String, String>>,
        subs: List<Triple<Int, String, String>>,
        captainNumber: Int,
        goalNumbers: Map<Int, Int> = emptyMap(),
        yellowNumbers: Set<Int> = emptySet(),
        subOffNumbers: Map<Int, Int> = emptyMap(),
    ): TeamLineup {
        val starters = xi.mapIndexed { idx, (num, name, pos) ->
            LineupPlayer(
                id = "${teamName}_${num}_$idx",
                name = name,
                shortName = name.substringAfterLast(" "),
                number = num,
                position = pos,
                isCaptain = num == captainNumber,
                goals = goalNumbers[num] ?: 0,
                yellowCards = if (num in yellowNumbers) 1 else 0,
                subbedOffMinute = subOffNumbers[num],
            )
        }
        val bench = subs.mapIndexed { idx, (num, name, pos) ->
            LineupPlayer(
                id = "${teamName}_sub_${num}_$idx",
                name = name,
                shortName = name.substringAfterLast(" "),
                number = num,
                position = pos,
            )
        }
        return TeamLineup(teamName, formation, coach, starters, bench)
    }

    fun getAllDemoMatches(): List<MatchSummary> = buildAllMatches().map { it.detail.summary }

    fun getLatestMatchDetailForTeam(teamId: String): MatchDetail? {
        val candidates = buildAllMatches().filter {
            it.detail.summary.homeTeam.id == teamId || it.detail.summary.awayTeam.id == teamId
        }
        return candidates
            .sortedBy {
                when (it.detail.summary.status) {
                    MatchStatus.LIVE, MatchStatus.HALFTIME -> 0
                    MatchStatus.FINISHED -> 1
                    else -> 2
                }
            }
            .firstOrNull()
            ?.detail
    }

    val POPULAR_TEAMS: List<com.pitchpulse.domain.model.FavoriteTeam> = listOf(
        com.pitchpulse.domain.model.FavoriteTeam("real_madrid", "Real Madrid", "RMA", "laliga", 0xFFF8FAFC),
        com.pitchpulse.domain.model.FavoriteTeam("barcelona", "Barcelona", "BAR", "laliga", 0xFFA50044),
        com.pitchpulse.domain.model.FavoriteTeam("arsenal", "Arsenal", "ARS", "epl", 0xFFDC2626),
        com.pitchpulse.domain.model.FavoriteTeam("man_city", "Manchester City", "MCI", "epl", 0xFF38BDF8),
        com.pitchpulse.domain.model.FavoriteTeam("liverpool", "Liverpool", "LIV", "epl", 0xFFDC2626),
        com.pitchpulse.domain.model.FavoriteTeam("chelsea", "Chelsea", "CHE", "epl", 0xFF2563EB),
        com.pitchpulse.domain.model.FavoriteTeam("bayern", "Bayern Munich", "FCB", "bundesliga", 0xFFEF4444),
        com.pitchpulse.domain.model.FavoriteTeam("leverkusen", "Bayer Leverkusen", "B04", "bundesliga", 0xFF111827),
        com.pitchpulse.domain.model.FavoriteTeam("psg", "Paris Saint-Germain", "PSG", "ligue1", 0xFF1D4ED8),
        com.pitchpulse.domain.model.FavoriteTeam("mohun_bagan", "Mohun Bagan SG", "MBSG", "isl", 0xFF881337),
        com.pitchpulse.domain.model.FavoriteTeam("mumbai_city", "Mumbai City FC", "MCFC", "isl", 0xFF0EA5E9),
        com.pitchpulse.domain.model.FavoriteTeam("bengaluru", "Bengaluru FC", "BFC", "isl", 0xFF2563EB),
        com.pitchpulse.domain.model.FavoriteTeam("kerala", "Kerala Blasters", "KBFC", "isl", 0xFFEAB308),
        com.pitchpulse.domain.model.FavoriteTeam("al_hilal", "Al-Hilal", "HIL", "spl", 0xFF1D4ED8),
        com.pitchpulse.domain.model.FavoriteTeam("al_nassr", "Al-Nassr", "NAS", "spl", 0xFFFACC15),
        com.pitchpulse.domain.model.FavoriteTeam("al_ittihad", "Al-Ittihad", "ITT", "spl", 0xFFFBBF24),
        com.pitchpulse.domain.model.FavoriteTeam("india_nt", "India NT", "IND", "friendlies", 0xFF2563EB),
        com.pitchpulse.domain.model.FavoriteTeam("inter", "Inter Milan", "INT", "seriea", 0xFF2563EB),
    )

    private fun buildAllMatches(): List<SeedMatch> = listOf(
        // 1. Premier League (LIVE)
        buildEplLive(),
        // 2. La Liga (FINISHED)
        buildLaLigaFinished(),
        // 3. Bundesliga (LIVE)
        buildBundesligaLive(),
        // 4. Ligue 1 (UPCOMING)
        buildLigue1Upcoming(),
        // 5. UEFA Champions League (FINISHED - yesterday)
        buildUclFinished(),
        // 6. Indian Super League (LIVE)
        buildIslLive(),
        // 7. Saudi Pro League (FINISHED)
        buildSplFinished(),
        // Optional Club & National Team demo matches
        buildSerieALive(),
        buildIndiaFriendlyLive(),
        buildWcqUpcoming(),
        buildMlsUpcoming(),
        // Extra fixtures for richer date strip
        buildEplTomorrow(),
        buildSplTomorrow(),
        buildIslYesterday(),
    )

    private fun buildEplLive(): SeedMatch {
        val home = team("arsenal", "Arsenal", "ARS", 0xFFDC2626)
        val away = team("man_city", "Manchester City", "MCI", 0xFF38BDF8)
        val summary = MatchSummary(
            id = "demo_epl_1",
            leagueKey = "epl",
            leagueName = "Premier League",
            round = "Matchweek 17",
            venue = "Emirates Stadium, London",
            homeTeam = home,
            awayTeam = away,
            homeScore = 2,
            awayScore = 1,
            status = MatchStatus.LIVE,
            kickoffUtcIso = kickoffIso(0, 15, 30),
            clockDisplay = "68'",
            matchElapsed = 68,
            halfTimeScore = "HT 1–1",
        )
        val stats = listOf(
            StatComparison("Possession", 48.0, 52.0, "48%", "52%"),
            StatComparison("Total Shots", 14.0, 11.0, "14", "11"),
            StatComparison("Shots on Target", 6.0, 4.0, "6", "4"),
            StatComparison("Corners", 7.0, 5.0, "7", "5"),
            StatComparison("Fouls", 9.0, 11.0, "9", "11"),
            StatComparison("Yellow Cards", 2.0, 3.0, "2", "3"),
            StatComparison("Passes", 412.0, 468.0, "412", "468"),
            StatComparison("Saves", 3.0, 4.0, "3", "4"),
        )
        val events = listOf(
            MatchEvent("e1", 19, null, MatchEventType.GOAL, true, "Bukayo Saka", "Martin Ødegaard", "Left-footed finish"),
            MatchEvent("e2", 34, null, MatchEventType.YELLOW_CARD, false, "Rúben Dias", null, "Tactical foul"),
            MatchEvent("e3", 41, null, MatchEventType.GOAL, false, "Erling Haaland", "Kevin De Bruyne", "Close-range header"),
            MatchEvent("e4", 56, null, MatchEventType.YELLOW_CARD, true, "Declan Rice", null, "Late challenge"),
            MatchEvent("e5", 62, null, MatchEventType.GOAL, true, "Kai Havertz", "Bukayo Saka", "Near-post volley"),
            MatchEvent("e6", 65, null, MatchEventType.SUBSTITUTION, false, "Jérémy Doku", "Phil Foden", "Substitution"),
        )
        val homeLineup = lineup(
            home.name, "4-3-3", "Mikel Arteta",
            listOf(
                Triple(22, "David Raya", "GK"),
                Triple(4, "Ben White", "DF"), Triple(2, "William Saliba", "DF"), Triple(6, "Gabriel Magalhães", "DF"), Triple(12, "Jurriën Timber", "DF"),
                Triple(8, "Martin Ødegaard", "MF"), Triple(41, "Declan Rice", "MF"), Triple(23, "Mikel Merino", "MF"),
                Triple(7, "Bukayo Saka", "FW"), Triple(29, "Kai Havertz", "FW"), Triple(11, "Gabriel Martinelli", "FW"),
            ),
            listOf(Triple(32, "Neto", "GK"), Triple(15, "Jakub Kiwior", "DF"), Triple(19, "Leandro Trossard", "FW"), Triple(20, "Jorginho", "MF")),
            captainNumber = 8, goalNumbers = mapOf(7 to 1, 29 to 1), yellowNumbers = setOf(41),
        )
        val awayLineup = lineup(
            away.name, "4-2-3-1", "Pep Guardiola",
            listOf(
                Triple(31, "Ederson", "GK"),
                Triple(2, "Kyle Walker", "DF"), Triple(3, "Rúben Dias", "DF"), Triple(24, "Joško Gvardiol", "DF"), Triple(25, "Manuel Akanji", "DF"),
                Triple(8, "Mateo Kovačić", "MF"), Triple(20, "Bernardo Silva", "MF"),
                Triple(47, "Phil Foden", "MF"), Triple(17, "Kevin De Bruyne", "MF"), Triple(10, "Jack Grealish", "MF"),
                Triple(9, "Erling Haaland", "FW"),
            ),
            listOf(Triple(18, "Stefan Ortega", "GK"), Triple(11, "Jérémy Doku", "FW"), Triple(19, "İlkay Gündoğan", "MF"), Triple(5, "John Stones", "DF")),
            captainNumber = 17, goalNumbers = mapOf(9 to 1), yellowNumbers = setOf(3), subOffNumbers = mapOf(47 to 65),
        )
        val h2h = listOf(
            H2hMatch("2026-03-31", "Premier League", "Manchester City", "Arsenal", 1, 1),
            H2hMatch("2025-10-08", "Premier League", "Arsenal", "Manchester City", 2, 0),
            H2hMatch("2025-04-21", "Premier League", "Manchester City", "Arsenal", 3, 2),
        )
        val analysis = AnalysisEngine.enrichAnalysis(
            existing = AnalysisEngine.estimateWinProbability(listOf("W", "W", "D", "W", "W"), listOf("W", "D", "W", "L", "W"), home.name, h2h).let {
                com.pitchpulse.domain.model.MatchAnalysis(
                    homeForm = listOf("W", "W", "D", "W", "W"),
                    awayForm = listOf("W", "D", "W", "L", "W"),
                    winProbability = it,
                    h2hSummary = "",
                    h2hMatches = h2h,
                    insights = emptyList(),
                )
            },
            homeName = home.name, awayName = away.name, stats = stats, homeScore = 2, awayScore = 1, h2hMatches = h2h,
        )
        return SeedMatch(0, MatchDetail(summary, events, homeLineup, awayLineup, stats, analysis, referee = "Michael Oliver"))
    }

    private fun buildLaLigaFinished(): SeedMatch {
        val home = team("real_madrid", "Real Madrid", "RMA", 0xFFE2E8F0)
        val away = team("barcelona", "Barcelona", "BAR", 0xFF2563EB)
        val summary = MatchSummary(
            id = "demo_laliga_1",
            leagueKey = "laliga",
            leagueName = "La Liga",
            round = "Matchday 18",
            venue = "Santiago Bernabéu, Madrid",
            homeTeam = home,
            awayTeam = away,
            homeScore = 3,
            awayScore = 2,
            status = MatchStatus.FINISHED,
            kickoffUtcIso = kickoffIso(0, 12, 0),
            clockDisplay = "FT",
            matchElapsed = 90,
            halfTimeScore = "HT 1–1",
        )
        val stats = listOf(
            StatComparison("Possession", 43.0, 57.0, "43%", "57%"),
            StatComparison("Total Shots", 16.0, 13.0, "16", "13"),
            StatComparison("Shots on Target", 8.0, 5.0, "8", "5"),
            StatComparison("Corners", 6.0, 8.0, "6", "8"),
            StatComparison("Fouls", 12.0, 10.0, "12", "10"),
            StatComparison("Passes", 388.0, 514.0, "388", "514"),
            StatComparison("Saves", 3.0, 5.0, "3", "5"),
        )
        val events = listOf(
            MatchEvent("ll1", 12, null, MatchEventType.GOAL, false, "Lamine Yamal", "Pedri", "Curled far post"),
            MatchEvent("ll2", 27, null, MatchEventType.GOAL, true, "Kylian Mbappé", "Jude Bellingham", "Counter attack"),
            MatchEvent("ll3", 58, null, MatchEventType.GOAL, true, "Vinícius Júnior", "Federico Valverde", "Low drive"),
            MatchEvent("ll4", 71, null, MatchEventType.GOAL, false, "Robert Lewandowski", "Raphinha", "Header"),
            MatchEvent("ll5", 89, 2, MatchEventType.GOAL, true, "Jude Bellingham", "Luka Modrić", "Back-post tap-in"),
        )
        val hLineup = lineup(
            home.name, "4-3-1-2", "Carlo Ancelotti",
            listOf(
                Triple(1, "Thibaut Courtois", "GK"),
                Triple(2, "Dani Carvajal", "DF"), Triple(3, "Éder Militão", "DF"), Triple(22, "Antonio Rüdiger", "DF"), Triple(23, "Ferland Mendy", "DF"),
                Triple(8, "Federico Valverde", "MF"), Triple(14, "Aurélien Tchouaméni", "MF"), Triple(6, "Eduardo Camavinga", "MF"),
                Triple(5, "Jude Bellingham", "MF"),
                Triple(9, "Kylian Mbappé", "FW"), Triple(7, "Vinícius Júnior", "FW"),
            ),
            listOf(Triple(13, "Andriy Lunin", "GK"), Triple(10, "Luka Modrić", "MF"), Triple(11, "Rodrygo", "FW"), Triple(15, "Arda Güler", "MF")),
            captainNumber = 2, goalNumbers = mapOf(9 to 1, 7 to 1, 5 to 1),
        )
        val aLineup = lineup(
            away.name, "4-2-3-1", "Hansi Flick",
            listOf(
                Triple(1, "Marc-André ter Stegen", "GK"),
                Triple(23, "Jules Koundé", "DF"), Triple(2, "Pau Cubarsí", "DF"), Triple(5, "Iñigo Martínez", "DF"), Triple(3, "Alejandro Balde", "DF"),
                Triple(17, "Marc Casadó", "MF"), Triple(8, "Pedri", "MF"),
                Triple(19, "Lamine Yamal", "MF"), Triple(20, "Dani Olmo", "MF"), Triple(11, "Raphinha", "MF"),
                Triple(9, "Robert Lewandowski", "FW"),
            ),
            listOf(Triple(13, "Iñaki Peña", "GK"), Triple(6, "Gavi", "MF"), Triple(7, "Ferran Torres", "FW"), Triple(21, "Frenkie de Jong", "MF")),
            captainNumber = 1, goalNumbers = mapOf(19 to 1, 9 to 1),
        )
        val h2h = listOf(
            H2hMatch("2026-04-12", "La Liga", "Barcelona", "Real Madrid", 2, 1),
            H2hMatch("2025-11-02", "La Liga", "Real Madrid", "Barcelona", 2, 2),
        )
        val analysis = AnalysisEngine.enrichAnalysis(
            existing = com.pitchpulse.domain.model.MatchAnalysis(
                homeForm = listOf("W", "W", "W", "D", "W"),
                awayForm = listOf("W", "L", "W", "W", "D"),
                winProbability = AnalysisEngine.estimateWinProbability(listOf("W", "W", "W", "D", "W"), listOf("W", "L", "W", "W", "D"), home.name, h2h),
                h2hSummary = "",
                h2hMatches = h2h,
                insights = emptyList(),
            ),
            homeName = home.name, awayName = away.name, stats = stats, homeScore = 3, awayScore = 2, h2hMatches = h2h,
        )
        return SeedMatch(0, MatchDetail(summary, events, hLineup, aLineup, stats, analysis, referee = "Jesús Gil Manzano"))
    }

    private fun buildBundesligaLive(): SeedMatch {
        val home = team("bayern", "Bayern Munich", "FCB", 0xFFEF4444)
        val away = team("leverkusen", "Bayer Leverkusen", "B04", 0xFFF97316)
        val summary = MatchSummary(
            id = "demo_bun_1",
            leagueKey = "bundesliga",
            leagueName = "Bundesliga",
            round = "Matchday 15",
            venue = "Allianz Arena, Munich",
            homeTeam = home,
            awayTeam = away,
            homeScore = 1,
            awayScore = 1,
            status = MatchStatus.HALFTIME,
            kickoffUtcIso = kickoffIso(0, 14, 30),
            clockDisplay = "HT",
            matchElapsed = 45,
            halfTimeScore = "HT 1–1",
        )
        val stats = listOf(
            StatComparison("Possession", 58.0, 42.0, "58%", "42%"),
            StatComparison("Total Shots", 9.0, 6.0, "9", "6"),
            StatComparison("Shots on Target", 4.0, 3.0, "4", "3"),
            StatComparison("Corners", 4.0, 2.0, "4", "2"),
            StatComparison("Fouls", 5.0, 7.0, "5", "7"),
        )
        val events = listOf(
            MatchEvent("b1", 21, null, MatchEventType.GOAL, true, "Harry Kane", "Jamal Musiala", "Penalty box strike"),
            MatchEvent("b2", 39, null, MatchEventType.GOAL, false, "Florian Wirtz", "Álex Grimaldo", "Through ball finish"),
        )
        val hLineup = lineup(
            home.name, "4-2-3-1", "Vincent Kompany",
            listOf(
                Triple(1, "Manuel Neuer", "GK"),
                Triple(27, "Konrad Laimer", "DF"), Triple(2, "Dayot Upamecano", "DF"), Triple(3, "Kim Min-jae", "DF"), Triple(19, "Alphonso Davies", "DF"),
                Triple(6, "Joshua Kimmich", "MF"), Triple(45, "Aleksandar Pavlović", "MF"),
                Triple(17, "Michael Olise", "MF"), Triple(42, "Jamal Musiala", "MF"), Triple(7, "Serge Gnabry", "MF"),
                Triple(9, "Harry Kane", "FW"),
            ),
            listOf(Triple(26, "Sven Ulreich", "GK"), Triple(10, "Leroy Sané", "FW"), Triple(25, "Thomas Müller", "FW")),
            captainNumber = 1, goalNumbers = mapOf(9 to 1),
        )
        val aLineup = lineup(
            away.name, "3-4-2-1", "Xabi Alonso",
            listOf(
                Triple(1, "Lukáš Hrádecký", "GK"),
                Triple(12, "Edmond Tapsoba", "DF"), Triple(4, "Jonathan Tah", "DF"), Triple(3, "Piero Hincapié", "DF"),
                Triple(30, "Jeremie Frimpong", "MF"), Triple(34, "Granit Xhaka", "MF"), Triple(8, "Robert Andrich", "MF"), Triple(20, "Álex Grimaldo", "MF"),
                Triple(10, "Florian Wirtz", "MF"), Triple(11, "Martin Terrier", "MF"),
                Triple(22, "Victor Boniface", "FW"),
            ),
            listOf(Triple(17, "Matěj Kovář", "GK"), Triple(14, "Patrik Schick", "FW"), Triple(25, "Exequiel Palacios", "MF")),
            captainNumber = 1, goalNumbers = mapOf(10 to 1),
        )
        val analysis = AnalysisEngine.enrichAnalysis(null, home.name, away.name, stats, 1, 1, emptyList())
        return SeedMatch(0, MatchDetail(summary, events, hLineup, aLineup, stats, analysis, referee = "Felix Zwayer"))
    }

    private fun buildLigue1Upcoming(): SeedMatch {
        val home = team("psg", "Paris Saint-Germain", "PSG", 0xFF1D4ED8)
        val away = team("marseille", "Olympique Marseille", "OM", 0xFF38BDF8)
        val summary = MatchSummary(
            id = "demo_l1_1",
            leagueKey = "ligue1",
            leagueName = "Ligue 1",
            round = "Matchday 16",
            venue = "Parc des Princes, Paris",
            homeTeam = home,
            awayTeam = away,
            status = MatchStatus.UPCOMING,
            kickoffUtcIso = kickoffIso(0, 19, 45),
        )
        val h2h = listOf(
            H2hMatch("2026-03-16", "Ligue 1", "Olympique Marseille", "Paris Saint-Germain", 0, 2),
            H2hMatch("2025-10-27", "Ligue 1", "Paris Saint-Germain", "Olympique Marseille", 3, 1),
        )
        val analysis = AnalysisEngine.enrichAnalysis(
            existing = com.pitchpulse.domain.model.MatchAnalysis(
                homeForm = listOf("W", "W", "W", "D", "W"),
                awayForm = listOf("W", "D", "W", "L", "W"),
                winProbability = AnalysisEngine.estimateWinProbability(listOf("W", "W", "W", "D", "W"), listOf("W", "D", "W", "L", "W"), home.name, h2h),
                h2hSummary = "",
                h2hMatches = h2h,
                insights = listOf("PSG unbeaten at Parc des Princes across last 11 Ligue 1 outings.", "Lineups typically lock 60 minutes before kickoff."),
            ),
            homeName = home.name, awayName = away.name, stats = emptyList(), homeScore = null, awayScore = null, h2hMatches = h2h,
        )
        return SeedMatch(0, MatchDetail(summary, analysis = analysis, note = "Confirmed lineups appear ~60 min before kickoff."))
    }

    private fun buildIslLive(): SeedMatch {
        val home = team("mohun_bagan", "Mohun Bagan SG", "MBSG", 0xFF15803D)
        val away = team("mumbai_city", "Mumbai City FC", "MCFC", 0xFF0EA5E9)
        val summary = MatchSummary(
            id = "demo_isl_1",
            leagueKey = "isl",
            leagueName = "Indian Super League",
            round = "League Stage • R12",
            venue = "Vivekananda Yuba Bharati Krirangan, Kolkata",
            homeTeam = home,
            awayTeam = away,
            homeScore = 2,
            awayScore = 0,
            status = MatchStatus.LIVE,
            kickoffUtcIso = kickoffIso(0, 14, 0),
            clockDisplay = "74'",
            matchElapsed = 74,
            halfTimeScore = "HT 1–0",
        )
        val stats = listOf(
            StatComparison("Possession", 54.0, 46.0, "54%", "46%"),
            StatComparison("Total Shots", 13.0, 8.0, "13", "8"),
            StatComparison("Shots on Target", 6.0, 2.0, "6", "2"),
            StatComparison("Corners", 6.0, 3.0, "6", "3"),
            StatComparison("Fouls", 10.0, 13.0, "10", "13"),
            StatComparison("Yellow Cards", 1.0, 2.0, "1", "2"),
        )
        val events = listOf(
            MatchEvent("i1", 28, null, MatchEventType.GOAL, true, "Jamie Maclaren", "Liston Colaco", "Low finish"),
            MatchEvent("i2", 52, null, MatchEventType.YELLOW_CARD, false, "Yoëll van Nieff", null, "Foul"),
            MatchEvent("i3", 69, null, MatchEventType.GOAL, true, "Dimitri Petratos", "Greg Stewart", "Edge of the box"),
        )
        val hLineup = lineup(
            home.name, "4-4-2", "José Molina",
            listOf(
                Triple(1, "Vishal Kaith", "GK"),
                Triple(44, "Ashish Rai", "DF"), Triple(21, "Alberto Rodríguez", "DF"), Triple(5, "Tom Aldred", "DF"), Triple(15, "Subhasish Bose", "DF"),
                Triple(17, "Liston Colaco", "MF"), Triple(16, "Abhishek Suryavanshi", "MF"), Triple(10, "Greg Stewart", "MF"), Triple(7, "Manvir Singh", "MF"),
                Triple(29, "Jamie Maclaren", "FW"), Triple(9, "Dimitri Petratos", "FW"),
            ),
            listOf(Triple(24, "Dheeraj Singh", "GK"), Triple(18, "Sahal Abdul Samad", "MF"), Triple(35, "Jason Cummings", "FW")),
            captainNumber = 15, goalNumbers = mapOf(29 to 1, 9 to 1),
        )
        val aLineup = lineup(
            away.name, "4-3-3", "Petr Kratky",
            listOf(
                Triple(1, "Phurba Lachenpa", "GK"),
                Triple(3, "Valpuia", "DF"), Triple(4, "Tiri", "DF"), Triple(18, "Mehtab Singh", "DF"), Triple(31, "Akash Mishra", "DF"),
                Triple(10, "Yoëll van Nieff", "MF"), Triple(16, "Jayesh Rane", "MF"), Triple(8, "Brandon Fernandes", "MF"),
                Triple(7, "Lallianzuala Chhangte", "FW"), Triple(9, "Nikos Karelis", "FW"), Triple(14, "Vikram Partap Singh", "FW"),
            ),
            listOf(Triple(32, "Rehenesh TP", "GK"), Triple(6, "Bipin Singh", "FW"), Triple(23, "Hitesh Sharma", "MF")),
            captainNumber = 7, yellowNumbers = setOf(10),
        )
        val h2h = listOf(
            H2hMatch("2026-02-19", "ISL", "Mumbai City FC", "Mohun Bagan SG", 1, 2),
            H2hMatch("2025-11-04", "ISL", "Mohun Bagan SG", "Mumbai City FC", 2, 2),
        )
        val analysis = AnalysisEngine.enrichAnalysis(
            existing = com.pitchpulse.domain.model.MatchAnalysis(
                homeForm = listOf("W", "W", "D", "W", "W"),
                awayForm = listOf("W", "L", "W", "D", "L"),
                winProbability = AnalysisEngine.estimateWinProbability(listOf("W", "W", "D", "W", "W"), listOf("W", "L", "W", "D", "L"), home.name, h2h),
                h2hSummary = "",
                h2hMatches = h2h,
                insights = emptyList(),
            ),
            homeName = home.name, awayName = away.name, stats = stats, homeScore = 2, awayScore = 0, h2hMatches = h2h,
        )
        return SeedMatch(0, MatchDetail(summary, events, hLineup, aLineup, stats, analysis, referee = "Harish Kundu"))
    }

    private fun buildSplFinished(): SeedMatch {
        val home = team("al_hilal", "Al-Hilal", "HIL", 0xFF1D4ED8)
        val away = team("al_nassr", "Al-Nassr", "NAS", 0xFFEAB308)
        val summary = MatchSummary(
            id = "demo_spl_1",
            leagueKey = "spl",
            leagueName = "Saudi Pro League",
            round = "Round 16",
            venue = "Kingdom Arena, Riyadh",
            homeTeam = home,
            awayTeam = away,
            homeScore = 2,
            awayScore = 2,
            status = MatchStatus.FINISHED,
            kickoffUtcIso = kickoffIso(0, 17, 0),
            clockDisplay = "FT",
            matchElapsed = 90,
            halfTimeScore = "HT 1–1",
        )
        val stats = listOf(
            StatComparison("Possession", 56.0, 44.0, "56%", "44%"),
            StatComparison("Total Shots", 15.0, 12.0, "15", "12"),
            StatComparison("Shots on Target", 6.0, 5.0, "6", "5"),
            StatComparison("Corners", 8.0, 4.0, "8", "4"),
            StatComparison("Fouls", 11.0, 14.0, "11", "14"),
        )
        val events = listOf(
            MatchEvent("s1", 15, null, MatchEventType.GOAL, false, "Cristiano Ronaldo", "Sadio Mané", "Low angled shot"),
            MatchEvent("s2", 38, null, MatchEventType.GOAL, true, "Aleksandar Mitrović", "Salem Al-Dawsari", "Header"),
            MatchEvent("s3", 61, null, MatchEventType.GOAL, true, "Sergej Milinković-Savić", "Rúben Neves", "Corner header"),
            MatchEvent("s4", 84, null, MatchEventType.PENALTY, false, "Cristiano Ronaldo", null, "Penalty kick"),
        )
        val hLineup = lineup(
            home.name, "4-2-3-1", "Jorge Jesus",
            listOf(
                Triple(37, "Yassine Bounou", "GK"),
                Triple(20, "João Cancelo", "DF"), Triple(3, "Kalidou Koulibaly", "DF"), Triple(5, "Ali Al-Bulayhi", "DF"), Triple(6, "Renan Lodi", "DF"),
                Triple(8, "Rúben Neves", "MF"), Triple(22, "Sergej Milinković-Savić", "MF"),
                Triple(77, "Malcom", "MF"), Triple(10, "Neymar Jr.", "MF"), Triple(29, "Salem Al-Dawsari", "MF"),
                Triple(9, "Aleksandar Mitrović", "FW"),
            ),
            listOf(Triple(21, "Mohammed Al-Owais", "GK"), Triple(28, "Mohamed Kanno", "MF"), Triple(11, "Marcos Leonardo", "FW")),
            captainNumber = 29, goalNumbers = mapOf(9 to 1, 22 to 1),
        )
        val aLineup = lineup(
            away.name, "4-2-3-1", "Stefano Pioli",
            listOf(
                Triple(24, "Bento", "GK"),
                Triple(2, "Sultan Al-Ghannam", "DF"), Triple(3, "Mohamed Simakan", "DF"), Triple(27, "Aymeric Laporte", "DF"), Triple(12, "Nawaf Boushal", "DF"),
                Triple(11, "Marcelo Brozović", "MF"), Triple(25, "Otávio", "MF"),
                Triple(20, "Angelo", "MF"), Triple(94, "Anderson Talisca", "MF"), Triple(10, "Sadio Mané", "MF"),
                Triple(7, "Cristiano Ronaldo", "FW"),
            ),
            listOf(Triple(36, "Raghed Al-Najjar", "GK"), Triple(17, "Abdullah Al-Khaibari", "MF"), Triple(29, "Abdulrahman Ghareeb", "FW")),
            captainNumber = 7, goalNumbers = mapOf(7 to 2),
        )
        val h2h = listOf(
            H2hMatch("2026-05-02", "Saudi Pro League", "Al-Nassr", "Al-Hilal", 1, 1),
            H2hMatch("2025-12-01", "Saudi Pro League", "Al-Hilal", "Al-Nassr", 3, 0),
        )
        val analysis = AnalysisEngine.enrichAnalysis(
            existing = com.pitchpulse.domain.model.MatchAnalysis(
                homeForm = listOf("W", "W", "W", "D", "W"),
                awayForm = listOf("W", "W", "D", "W", "W"),
                winProbability = AnalysisEngine.estimateWinProbability(listOf("W", "W", "W", "D", "W"), listOf("W", "W", "D", "W", "W"), home.name, h2h),
                h2hSummary = "",
                h2hMatches = h2h,
                insights = emptyList(),
            ),
            homeName = home.name, awayName = away.name, stats = stats, homeScore = 2, awayScore = 2, h2hMatches = h2h,
        )
        return SeedMatch(0, MatchDetail(summary, events, hLineup, aLineup, stats, analysis, referee = "Slavko Vinčić"))
    }

    private fun buildUclFinished(): SeedMatch {
        val home = team("liverpool", "Liverpool", "LIV", 0xFFDC2626)
        val away = team("inter", "Inter Milan", "INT", 0xFF2563EB)
        val summary = MatchSummary(
            id = "demo_ucl_1",
            leagueKey = "ucl",
            leagueName = "UEFA Champions League",
            round = "League Phase • MD6",
            venue = "Anfield, Liverpool",
            homeTeam = home,
            awayTeam = away,
            homeScore = 2,
            awayScore = 0,
            status = MatchStatus.FINISHED,
            kickoffUtcIso = kickoffIso(-1, 20, 0),
            clockDisplay = "FT",
            matchElapsed = 90,
            halfTimeScore = "HT 1–0",
        )
        val stats = listOf(
            StatComparison("Possession", 55.0, 45.0, "55%", "45%"),
            StatComparison("Total Shots", 17.0, 9.0, "17", "9"),
            StatComparison("Shots on Target", 7.0, 3.0, "7", "3"),
            StatComparison("Corners", 9.0, 4.0, "9", "4"),
        )
        val events = listOf(
            MatchEvent("u1", 31, null, MatchEventType.GOAL, true, "Mohamed Salah", "Trent Alexander-Arnold", "Far-post curler"),
            MatchEvent("u2", 78, null, MatchEventType.GOAL, true, "Dominik Szoboszlai", "Alexis Mac Allister", "Low strike"),
        )
        val analysis = AnalysisEngine.enrichAnalysis(null, home.name, away.name, stats, 2, 0, emptyList())
        return SeedMatch(-1, MatchDetail(summary, events, statistics = stats, analysis = analysis, referee = "Clément Turpin"))
    }

    private fun buildEplTomorrow(): SeedMatch {
        val summary = MatchSummary(
            id = "demo_epl_2",
            leagueKey = "epl",
            leagueName = "Premier League",
            round = "Matchweek 17",
            venue = "Stamford Bridge, London",
            homeTeam = team("chelsea", "Chelsea", "CHE", 0xFF2563EB),
            awayTeam = team("spurs", "Tottenham Hotspur", "TOT", 0xFFE2E8F0),
            status = MatchStatus.UPCOMING,
            kickoffUtcIso = kickoffIso(1, 16, 30),
        )
        return SeedMatch(1, MatchDetail(summary, analysis = AnalysisEngine.enrichAnalysis(null, "Chelsea", "Tottenham Hotspur", emptyList(), null, null, emptyList())))
    }

    private fun buildSplTomorrow(): SeedMatch {
        val summary = MatchSummary(
            id = "demo_spl_2",
            leagueKey = "spl",
            leagueName = "Saudi Pro League",
            round = "Round 16",
            venue = "King Abdullah Sports City, Jeddah",
            homeTeam = team("al_ittihad", "Al-Ittihad", "ITT", 0xFFEAB308),
            awayTeam = team("al_ahli", "Al-Ahli", "AHL", 0xFF16A34A),
            status = MatchStatus.UPCOMING,
            kickoffUtcIso = kickoffIso(1, 18, 0),
        )
        return SeedMatch(1, MatchDetail(summary, analysis = AnalysisEngine.enrichAnalysis(null, "Al-Ittihad", "Al-Ahli", emptyList(), null, null, emptyList())))
    }

    private fun buildIslYesterday(): SeedMatch {
        val summary = MatchSummary(
            id = "demo_isl_2",
            leagueKey = "isl",
            leagueName = "Indian Super League",
            round = "League Stage • R12",
            venue = "JLN Stadium, Kochi",
            homeTeam = team("kerala", "Kerala Blasters", "KBFC", 0xFFEAB308),
            awayTeam = team("bengaluru", "Bengaluru FC", "BFC", 0xFF2563EB),
            homeScore = 1,
            awayScore = 2,
            status = MatchStatus.FINISHED,
            kickoffUtcIso = kickoffIso(-1, 14, 0),
            clockDisplay = "FT",
            matchElapsed = 90,
            halfTimeScore = "HT 1–1",
        )
        val stats = listOf(
            StatComparison("Possession", 49.0, 51.0, "49%", "51%"),
            StatComparison("Total Shots", 11.0, 12.0, "11", "12"),
            StatComparison("Shots on Target", 4.0, 5.0, "4", "5"),
        )
        val analysis = AnalysisEngine.enrichAnalysis(null, "Kerala Blasters", "Bengaluru FC", stats, 1, 2, emptyList())
        return SeedMatch(-1, MatchDetail(summary, statistics = stats, analysis = analysis))
    }

    private fun standingsFor(leagueKey: String): List<StandingRow> = when (leagueKey) {
        "epl" -> listOf(
            row("liverpool", "Liverpool", "LIV", 0xFFDC2626, 16, 12, 3, 1, 35, 14, 39, "WWDWW"),
            row("arsenal", "Arsenal", "ARS", 0xFFDC2626, 16, 11, 3, 2, 32, 15, 36, "WWWDW"),
            row("chelsea", "Chelsea", "CHE", 0xFF2563EB, 16, 10, 4, 2, 33, 17, 34, "WDWWW"),
            row("man_city", "Manchester City", "MCI", 0xFF38BDF8, 16, 10, 3, 3, 31, 19, 33, "WDWLW"),
            row("newcastle", "Newcastle United", "NEW", 0xFF475569, 16, 8, 5, 3, 24, 16, 29, "DWWLD"),
            row("spurs", "Tottenham Hotspur", "TOT", 0xFFE2E8F0, 16, 8, 3, 5, 30, 20, 27, "LWWDW"),
        )
        "laliga" -> listOf(
            row("real_madrid", "Real Madrid", "RMA", 0xFFE2E8F0, 18, 13, 3, 2, 41, 16, 42, "WWWDW"),
            row("barcelona", "Barcelona", "BAR", 0xFF2563EB, 18, 12, 3, 3, 46, 20, 39, "WLWWD"),
            row("atletico", "Atlético Madrid", "ATM", 0xFFDC2626, 18, 11, 5, 2, 31, 13, 38, "WWWWW"),
            row("athletic", "Athletic Club", "ATH", 0xFFEF4444, 18, 10, 4, 4, 27, 17, 34, "DWWLW"),
        )
        "bundesliga" -> listOf(
            row("bayern", "Bayern Munich", "FCB", 0xFFEF4444, 14, 11, 2, 1, 41, 12, 35, "WWWWD"),
            row("leverkusen", "Bayer Leverkusen", "B04", 0xFFF97316, 14, 9, 4, 1, 32, 17, 31, "DWWWW"),
            row("frankfurt", "Eintracht Frankfurt", "SGE", 0xFFDC2626, 14, 8, 3, 3, 31, 19, 27, "WWDLL"),
            row("leipzig", "RB Leipzig", "RBL", 0xFFEF4444, 14, 8, 3, 3, 24, 16, 27, "LWWWD"),
        )
        "ligue1" -> listOf(
            row("psg", "Paris Saint-Germain", "PSG", 0xFF1D4ED8, 15, 12, 3, 0, 41, 12, 39, "WWWDW"),
            row("monaco", "AS Monaco", "ASM", 0xFFDC2626, 15, 10, 2, 3, 28, 15, 32, "WWLDW"),
            row("marseille", "Olympique Marseille", "OM", 0xFF38BDF8, 15, 9, 3, 3, 31, 18, 30, "WDWLW"),
            row("lille", "LOSC Lille", "LIL", 0xFFEF4444, 15, 8, 4, 3, 24, 14, 28, "DWWWD"),
        )
        "ucl" -> listOf(
            row("liverpool", "Liverpool", "LIV", 0xFFDC2626, 6, 6, 0, 0, 14, 1, 18, "WWWWW"),
            row("barcelona", "Barcelona", "BAR", 0xFF2563EB, 6, 5, 0, 1, 19, 7, 15, "WWWWW"),
            row("arsenal", "Arsenal", "ARS", 0xFFDC2626, 6, 4, 1, 1, 11, 3, 13, "WWLWW"),
            row("inter", "Inter Milan", "INT", 0xFF2563EB, 6, 4, 1, 1, 9, 3, 13, "WWWWD"),
            row("bayern", "Bayern Munich", "FCB", 0xFFEF4444, 6, 4, 0, 2, 16, 8, 12, "WLWWW"),
            row("real_madrid", "Real Madrid", "RMA", 0xFFE2E8F0, 6, 3, 0, 3, 11, 10, 9, "LWLLW").copy(rank = 14),
        )
        "isl" -> listOf(
            row("mohun_bagan", "Mohun Bagan SG", "MBSG", 0xFF15803D, 11, 8, 2, 1, 22, 9, 26, "WWDWW"),
            row("bengaluru", "Bengaluru FC", "BFC", 0xFF2563EB, 11, 7, 2, 2, 20, 11, 23, "WWLDW"),
            row("goa", "FC Goa", "FCG", 0xFFF97316, 11, 6, 3, 2, 19, 13, 21, "DWWLW"),
            row("mumbai_city", "Mumbai City FC", "MCFC", 0xFF0EA5E9, 11, 5, 3, 3, 16, 14, 18, "WLWDL"),
            row("jamshedpur", "Jamshedpur FC", "JFC", 0xFFDC2626, 11, 5, 1, 5, 15, 16, 16, "LWWLL"),
            row("kerala", "Kerala Blasters", "KBFC", 0xFFEAB308, 11, 4, 2, 5, 15, 17, 14, "LDWLL"),
        )
        "spl" -> listOf(
            row("al_hilal", "Al-Hilal", "HIL", 0xFF1D4ED8, 16, 12, 3, 1, 40, 12, 39, "WWWDW"),
            row("al_nassr", "Al-Nassr", "NAS", 0xFFEAB308, 16, 12, 2, 2, 35, 15, 38, "WWDWW"),
            row("al_ittihad", "Al-Ittihad", "ITT", 0xFFEAB308, 16, 11, 3, 2, 34, 14, 36, "WWWWW"),
            row("al_ahli", "Al-Ahli", "AHL", 0xFF16A34A, 16, 10, 3, 3, 33, 18, 33, "DWWWL"),
            row("al_qadsiah", "Al-Qadsiah", "QAD", 0xFFDC2626, 16, 9, 4, 3, 28, 16, 31, "WWLDW"),
        )
        "seriea" -> listOf(
            row("inter", "Inter Milan", "INT", 0xFF2563EB, 16, 11, 4, 1, 36, 14, 37, "WWWDW"),
            row("napoli", "Napoli", "NAP", 0xFF0EA5E9, 16, 11, 2, 3, 26, 11, 35, "WLWWW"),
            row("atalanta", "Atalanta", "ATA", 0xFF1D4ED8, 16, 11, 1, 4, 39, 17, 34, "WWWWW"),
            row("ac_milan", "AC Milan", "ACM", 0xFFDC2626, 16, 8, 5, 3, 27, 16, 29, "DWWLD"),
        )
        else -> emptyList()
    }

    private fun buildSerieALive(): SeedMatch {
        val home = team("inter", "Inter Milan", "INT", 0xFF2563EB)
        val away = team("ac_milan", "AC Milan", "ACM", 0xFFDC2626)
        val summary = MatchSummary(
            id = "demo_seriea_1",
            leagueKey = "seriea",
            leagueName = "Serie A",
            round = "Matchday 17",
            venue = "San Siro, Milan",
            homeTeam = home,
            awayTeam = away,
            homeScore = 1,
            awayScore = 0,
            status = MatchStatus.LIVE,
            kickoffUtcIso = kickoffIso(0, 19, 30),
            clockDisplay = "54'",
            matchElapsed = 54,
            halfTimeScore = "HT 1–0",
        )
        val stats = listOf(
            StatComparison("Possession", 53.0, 47.0, "53%", "47%"),
            StatComparison("Total Shots", 10.0, 7.0, "10", "7"),
            StatComparison("Shots on Target", 4.0, 2.0, "4", "2"),
        )
        val analysis = AnalysisEngine.enrichAnalysis(null, home.name, away.name, stats, 1, 0, emptyList())
        return SeedMatch(0, MatchDetail(summary, statistics = stats, analysis = analysis))
    }

    private fun buildIndiaFriendlyLive(): SeedMatch {
        val home = team("india_nt", "India NT", "IND", 0xFF2563EB)
        val away = team("thailand_nt", "Thailand NT", "THA", 0xFF1E3A8A)
        val summary = MatchSummary(
            id = "demo_friendlies_1",
            leagueKey = "friendlies",
            leagueName = "International Friendlies",
            round = "FIFA Window",
            venue = "Sree Kanteerava Stadium, Bengaluru",
            homeTeam = home,
            awayTeam = away,
            homeScore = 1,
            awayScore = 0,
            status = MatchStatus.LIVE,
            kickoffUtcIso = kickoffIso(0, 13, 30),
            clockDisplay = "61'",
            matchElapsed = 61,
            halfTimeScore = "HT 0–0",
        )
        val events = listOf(
            MatchEvent("ind1", 53, null, MatchEventType.GOAL, true, "Sunil Chhetri", "Lallianzuala Chhangte", "Header inside six-yard box"),
        )
        val hLineup = lineup(
            home.name, "4-2-3-1", "Manolo Márquez",
            listOf(
                Triple(1, "Gurpreet Singh Sandhu", "GK"),
                Triple(21, "Nikhil Poojary", "DF"), Triple(5, "Sandesh Jhingan", "DF"), Triple(2, "Rahul Bheke", "DF"), Triple(3, "Subhasish Bose", "DF"),
                Triple(14, "Apuia Ralte", "MF"), Triple(8, "Suresh Singh", "MF"),
                Triple(17, "Liston Colaco", "MF"), Triple(10, "Brandon Fernandes", "MF"), Triple(7, "Lallianzuala Chhangte", "MF"),
                Triple(11, "Sunil Chhetri", "FW"),
            ),
            listOf(Triple(13, "Vishal Kaith", "GK"), Triple(9, "Manvir Singh", "FW"), Triple(18, "Sahal Abdul Samad", "MF")),
            captainNumber = 1, goalNumbers = mapOf(11 to 1),
        )
        val aLineup = lineup(
            away.name, "4-4-2", "Masatada Ishii",
            listOf(
                Triple(1, "Patiwat Khammai", "GK"),
                Triple(12, "Nicholas Mickelson", "DF"), Triple(4, "Elias Dolah", "DF"), Triple(17, "Pansa Hemviboon", "DF"), Triple(3, "Theerathon Bunmathan", "DF"),
                Triple(7, "Supachok Sarachat", "MF"), Triple(6, "Sarach Yooyen", "MF"), Triple(18, "Chanathip Songkrasin", "MF"), Triple(11, "Bordin Phala", "MF"),
                Triple(9, "Supachai Chaided", "FW"), Triple(10, "Teerasil Dangda", "FW"),
            ),
            listOf(Triple(20, "Saranon Anuin", "GK"), Triple(14, "Worachit", "MF")),
            captainNumber = 3,
        )
        val stats = listOf(
            StatComparison("Possession", 48.0, 52.0, "48%", "52%"),
            StatComparison("Total Shots", 9.0, 8.0, "9", "8"),
            StatComparison("Shots on Target", 4.0, 2.0, "4", "2"),
        )
        val analysis = AnalysisEngine.enrichAnalysis(null, home.name, away.name, stats, 1, 0, emptyList())
        return SeedMatch(0, MatchDetail(summary, events, hLineup, aLineup, stats, analysis))
    }

    private fun buildWcqUpcoming(): SeedMatch {
        val summary = MatchSummary(
            id = "demo_wcq_1",
            leagueKey = "wcq",
            leagueName = "World Cup Qualifiers",
            round = "CONMEBOL • MD13",
            venue = "Estadio Monumental, Buenos Aires",
            homeTeam = team("argentina_nt", "Argentina NT", "ARG", 0xFF38BDF8),
            awayTeam = team("brazil_nt", "Brazil NT", "BRA", 0xFFFACC15),
            status = MatchStatus.UPCOMING,
            kickoffUtcIso = kickoffIso(0, 23, 0),
        )
        return SeedMatch(0, MatchDetail(summary, analysis = AnalysisEngine.enrichAnalysis(null, "Argentina NT", "Brazil NT", emptyList(), null, null, emptyList())))
    }

    private fun buildMlsUpcoming(): SeedMatch {
        val summary = MatchSummary(
            id = "demo_mls_1",
            leagueKey = "mls",
            leagueName = "Major League Soccer",
            round = "Regular Season",
            venue = "Chase Stadium, Fort Lauderdale",
            homeTeam = team("inter_miami", "Inter Miami", "MIA", 0xFFF472B6),
            awayTeam = team("lafc", "LAFC", "LAFC", 0xFF111827),
            status = MatchStatus.UPCOMING,
            kickoffUtcIso = kickoffIso(0, 22, 30),
        )
        return SeedMatch(0, MatchDetail(summary, analysis = AnalysisEngine.enrichAnalysis(null, "Inter Miami", "LAFC", emptyList(), null, null, emptyList())))
    }

    private fun topScorersFor(leagueKey: String): List<TopScorer> = when (leagueKey) {
        "epl" -> listOf(
            TopScorer(1, "Erling Haaland", "Manchester City", 15, 2, 16),
            TopScorer(2, "Mohamed Salah", "Liverpool", 13, 8, 16),
            TopScorer(3, "Bukayo Saka", "Arsenal", 9, 9, 16),
        )
        "laliga" -> listOf(
            TopScorer(1, "Robert Lewandowski", "Barcelona", 16, 3, 18),
            TopScorer(2, "Kylian Mbappé", "Real Madrid", 13, 4, 17),
            TopScorer(3, "Raphinha", "Barcelona", 11, 7, 18),
        )
        "bundesliga" -> listOf(
            TopScorer(1, "Harry Kane", "Bayern Munich", 15, 6, 14),
            TopScorer(2, "Omar Marmoush", "Eintracht Frankfurt", 13, 7, 14),
            TopScorer(3, "Florian Wirtz", "Bayer Leverkusen", 8, 8, 14),
        )
        "ligue1" -> listOf(
            TopScorer(1, "Bradley Barcola", "Paris Saint-Germain", 11, 4, 15),
            TopScorer(2, "Mason Greenwood", "Olympique Marseille", 10, 3, 15),
            TopScorer(3, "Jonathan David", "LOSC Lille", 10, 2, 15),
        )
        "ucl" -> listOf(
            TopScorer(1, "Robert Lewandowski", "Barcelona", 7, 0, 6),
            TopScorer(2, "Raphinha", "Barcelona", 6, 3, 6),
            TopScorer(3, "Harry Kane", "Bayern Munich", 6, 2, 6),
        )
        "spl" -> listOf(
            TopScorer(1, "Aleksandar Mitrović", "Al-Hilal", 14, 2, 16),
            TopScorer(2, "Cristiano Ronaldo", "Al-Nassr", 13, 4, 15),
            TopScorer(3, "Karim Benzema", "Al-Ittihad", 11, 5, 14),
        )
        else -> emptyList() // ISL explicitly returns empty list + unavailable note
    }

    private fun row(
        id: String, name: String, short: String, color: Long,
        p: Int, w: Int, d: Int, l: Int, gf: Int, ga: Int, pts: Int, form: String,
    ) = StandingRow(
        rank = 0,
        team = team(id, name, short, color),
        played = p, won = w, drawn = d, lost = l,
        goalsFor = gf, goalsAgainst = ga, points = pts,
        form = form.map { it.toString() },
    )
}
