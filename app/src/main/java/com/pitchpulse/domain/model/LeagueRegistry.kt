package com.pitchpulse.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class LeagueCategory {
    CLUB,
    INTERNATIONAL,
}

@Immutable
@Serializable
data class ZoneRule(
    val label: String,
    val fromRank: Int,
    val toRank: Int,
    val colorHex: Long,
)

@Immutable
@Serializable
data class LeagueConfig(
    val key: String,
    val code: String,
    val name: String,
    val shortName: String,
    val country: String,
    val accentHex: Long,
    val searchQuery: String,
    val countryHint: String,
    val matchAliases: List<String>,
    val preknownGoalApiId: String? = null,
    val supportsTopScorers: Boolean = true,
    val formatNote: String? = null,
    val zones: List<ZoneRule> = emptyList(),
    val isPrimary: Boolean = true,
    val category: LeagueCategory = LeagueCategory.CLUB,
)

object LeagueRegistry {
    /** 7 core competitions — always pinned, cannot be removed by the user. */
    val DEFAULT_LEAGUES: List<LeagueConfig> = listOf(
        LeagueConfig(
            key = "epl",
            code = "EPL",
            name = "Premier League",
            shortName = "EPL",
            country = "England",
            accentHex = 0xFF60A5FA,
            searchQuery = "premier league",
            countryHint = "england",
            matchAliases = listOf("premier league", "english premier league", "epl"),
            zones = listOf(
                ZoneRule("Champions League", 1, 4, 0xFF3B82F6),
                ZoneRule("Europa League", 5, 5, 0xFFF59E0B),
                ZoneRule("Relegation", 18, 20, 0xFFEF4444),
            ),
        ),
        LeagueConfig(
            key = "laliga",
            code = "LAL",
            name = "La Liga",
            shortName = "La Liga",
            country = "Spain",
            accentHex = 0xFFF97316,
            searchQuery = "la liga",
            countryHint = "spain",
            matchAliases = listOf("la liga", "laliga", "primera division"),
            zones = listOf(
                ZoneRule("Champions League", 1, 4, 0xFF3B82F6),
                ZoneRule("Europa League", 5, 5, 0xFFF59E0B),
                ZoneRule("Conference League", 6, 6, 0xFFA855F7),
                ZoneRule("Relegation", 18, 20, 0xFFEF4444),
            ),
        ),
        LeagueConfig(
            key = "bundesliga",
            code = "BUN",
            name = "Bundesliga",
            shortName = "BUN",
            country = "Germany",
            accentHex = 0xFFEF4444,
            searchQuery = "bundesliga",
            countryHint = "germany",
            matchAliases = listOf("bundesliga", "1. bundesliga"),
            zones = listOf(
                ZoneRule("Champions League", 1, 4, 0xFF3B82F6),
                ZoneRule("Europa League", 5, 5, 0xFFF59E0B),
                ZoneRule("Conference League", 6, 6, 0xFFA855F7),
                ZoneRule("Relegation Playoff", 16, 16, 0xFFF59E0B),
                ZoneRule("Relegation", 17, 18, 0xFFEF4444),
            ),
        ),
        LeagueConfig(
            key = "ligue1",
            code = "L1",
            name = "Ligue 1",
            shortName = "Ligue 1",
            country = "France",
            accentHex = 0xFF3B82F6,
            searchQuery = "ligue 1",
            countryHint = "france",
            matchAliases = listOf("ligue 1", "french ligue 1"),
            zones = listOf(
                ZoneRule("Champions League", 1, 3, 0xFF3B82F6),
                ZoneRule("UCL Qualifiers", 4, 4, 0xFF60A5FA),
                ZoneRule("Europa League", 5, 5, 0xFFF59E0B),
                ZoneRule("Relegation Playoff", 16, 16, 0xFFF59E0B),
                ZoneRule("Relegation", 17, 18, 0xFFEF4444),
            ),
        ),
        LeagueConfig(
            key = "ucl",
            code = "UCL",
            name = "UEFA Champions League",
            shortName = "UCL",
            country = "International",
            accentHex = 0xFF818CF8,
            searchQuery = "champions league",
            countryHint = "international",
            matchAliases = listOf("uefa champions league", "champions league"),
            formatNote = "36-team league phase: Top 8 reach Round of 16, 9th–24th enter knockout playoffs.",
            zones = listOf(
                ZoneRule("Round of 16", 1, 8, 0xFF3B82F6),
                ZoneRule("Knockout Playoffs", 9, 24, 0xFF60A5FA),
                ZoneRule("Eliminated", 25, 36, 0xFFEF4444),
            ),
        ),
        LeagueConfig(
            key = "isl",
            code = "ISL",
            name = "Indian Super League",
            shortName = "ISL",
            country = "India",
            accentHex = 0xFF38BDF8,
            searchQuery = "indian super league",
            countryHint = "india",
            matchAliases = listOf("indian super league", "isl"),
            preknownGoalApiId = "cmr77dvry008arx06q35z3h2m",
            supportsTopScorers = false,
            formatNote = "1st wins the League Winners Shield; top 6 advance to ISL Cup playoffs. Top scorers aren't published on GOAL API for ISL.",
            zones = listOf(
                ZoneRule("Shield + Semis", 1, 2, 0xFF3B82F6),
                ZoneRule("ISL Cup Playoffs", 3, 6, 0xFF60A5FA),
            ),
        ),
        LeagueConfig(
            key = "spl",
            code = "SPL",
            name = "Saudi Pro League",
            shortName = "SPL",
            country = "Saudi Arabia",
            accentHex = 0xFFEAB308,
            searchQuery = "saudi",
            countryHint = "saudi",
            matchAliases = listOf("saudi league", "saudi pro league", "roshn saudi league", "saudi professional league"),
            zones = listOf(
                ZoneRule("AFC Champions League Elite", 1, 2, 0xFF3B82F6),
                ZoneRule("Relegation", 16, 18, 0xFFEF4444),
            ),
        ),
    )

    /** Curated optional club leagues & national team competitions users can toggle ON/OFF. */
    val OPTIONAL_LEAGUES: List<LeagueConfig> = listOf(
        // Optional Club Leagues
        LeagueConfig(
            key = "seriea",
            code = "SA",
            name = "Serie A",
            shortName = "Serie A",
            country = "Italy",
            accentHex = 0xFF38BDF8,
            searchQuery = "serie a",
            countryHint = "italy",
            matchAliases = listOf("serie a", "italian serie a"),
            isPrimary = false,
            category = LeagueCategory.CLUB,
            zones = listOf(
                ZoneRule("Champions League", 1, 4, 0xFF3B82F6),
                ZoneRule("Europa League", 5, 5, 0xFFF59E0B),
                ZoneRule("Relegation", 18, 20, 0xFFEF4444),
            ),
        ),
        LeagueConfig(
            key = "uel",
            code = "UEL",
            name = "UEFA Europa League",
            shortName = "UEL",
            country = "International",
            accentHex = 0xFFF97316,
            searchQuery = "europa league",
            countryHint = "international",
            matchAliases = listOf("uefa europa league", "europa league"),
            isPrimary = false,
            category = LeagueCategory.CLUB,
        ),
        LeagueConfig(
            key = "efl",
            code = "EFL",
            name = "EFL Championship",
            shortName = "Champ",
            country = "England",
            accentHex = 0xFF94A3B8,
            searchQuery = "championship",
            countryHint = "england",
            matchAliases = listOf("efl championship", "championship"),
            isPrimary = false,
            category = LeagueCategory.CLUB,
        ),
        LeagueConfig(
            key = "mls",
            code = "MLS",
            name = "Major League Soccer",
            shortName = "MLS",
            country = "USA",
            accentHex = 0xFF60A5FA,
            searchQuery = "mls",
            countryHint = "usa",
            matchAliases = listOf("major league soccer", "mls"),
            isPrimary = false,
            category = LeagueCategory.CLUB,
        ),
        LeagueConfig(
            key = "eredivisie",
            code = "ERE",
            name = "Eredivisie",
            shortName = "ERE",
            country = "Netherlands",
            accentHex = 0xFFFB923C,
            searchQuery = "eredivisie",
            countryHint = "netherlands",
            matchAliases = listOf("eredivisie"),
            isPrimary = false,
            category = LeagueCategory.CLUB,
        ),
        LeagueConfig(
            key = "primeira",
            code = "LP",
            name = "Primeira Liga",
            shortName = "Liga PT",
            country = "Portugal",
            accentHex = 0xFF38BDF8,
            searchQuery = "primeira liga",
            countryHint = "portugal",
            matchAliases = listOf("primeira liga", "liga portugal"),
            isPrimary = false,
            category = LeagueCategory.CLUB,
        ),
        LeagueConfig(
            key = "acle",
            code = "ACLE",
            name = "AFC Champions League Elite",
            shortName = "AFC Elite",
            country = "International",
            accentHex = 0xFFF59E0B,
            searchQuery = "afc champions league elite",
            countryHint = "international",
            matchAliases = listOf("afc champions league elite"),
            isPrimary = false,
            category = LeagueCategory.CLUB,
        ),
        // National Team & International Competitions
        LeagueConfig(
            key = "wc",
            code = "WC",
            name = "FIFA World Cup",
            shortName = "World Cup",
            country = "International",
            accentHex = 0xFFFBBF24,
            searchQuery = "world cup",
            countryHint = "world",
            matchAliases = listOf("fifa world cup", "world cup"),
            isPrimary = false,
            category = LeagueCategory.INTERNATIONAL,
            formatNote = "Premier global national team tournament.",
        ),
        LeagueConfig(
            key = "wcq",
            code = "WCQ",
            name = "World Cup Qualifiers",
            shortName = "WCQ",
            country = "International",
            accentHex = 0xFF60A5FA,
            searchQuery = "world cup qualification",
            countryHint = "international",
            matchAliases = listOf("world cup qualification", "world cup qualifiers"),
            isPrimary = false,
            category = LeagueCategory.INTERNATIONAL,
        ),
        LeagueConfig(
            key = "euro",
            code = "EURO",
            name = "UEFA Euro",
            shortName = "Euro",
            country = "International",
            accentHex = 0xFF3B82F6,
            searchQuery = "european championship",
            countryHint = "international",
            matchAliases = listOf("uefa euro", "european championship", "euro championship"),
            isPrimary = false,
            category = LeagueCategory.INTERNATIONAL,
        ),
        LeagueConfig(
            key = "copa",
            code = "COPA",
            name = "Copa América",
            shortName = "Copa",
            country = "International",
            accentHex = 0xFF38BDF8,
            searchQuery = "copa america",
            countryHint = "international",
            matchAliases = listOf("copa america", "copa américa"),
            isPrimary = false,
            category = LeagueCategory.INTERNATIONAL,
        ),
        LeagueConfig(
            key = "asian_cup",
            code = "AFC",
            name = "AFC Asian Cup",
            shortName = "Asian Cup",
            country = "International",
            accentHex = 0xFF818CF8,
            searchQuery = "afc asian cup",
            countryHint = "international",
            matchAliases = listOf("afc asian cup", "asian cup"),
            isPrimary = false,
            category = LeagueCategory.INTERNATIONAL,
        ),
        LeagueConfig(
            key = "friendlies",
            code = "INT",
            name = "International Friendlies",
            shortName = "Friendlies",
            country = "International",
            accentHex = 0xFF94A3B8,
            searchQuery = "friendly",
            countryHint = "world",
            matchAliases = listOf("international friendlies", "friendlies"),
            isPrimary = false,
            category = LeagueCategory.INTERNATIONAL,
            formatNote = "Includes national team friendlies such as India NT fixtures.",
        ),
    )

    val ALL_LEAGUES: List<LeagueConfig> = DEFAULT_LEAGUES + OPTIONAL_LEAGUES

    val INTERNATIONAL_KEYS: Set<String> = OPTIONAL_LEAGUES
        .filter { it.category == LeagueCategory.INTERNATIONAL }
        .map { it.key }
        .toSet()

    fun activeLeagues(addedOptionalKeys: Set<String>): List<LeagueConfig> =
        DEFAULT_LEAGUES + OPTIONAL_LEAGUES.filter { it.key in addedOptionalKeys }

    fun byKey(key: String): LeagueConfig? = ALL_LEAGUES.firstOrNull { it.key == key }

    fun suggestedLeagueKeysForRegion(regionCode: String?): List<String> {
        return when (regionCode?.trim()?.uppercase()) {
            "IN" -> listOf("isl", "asian_cup", "friendlies", "acle")
            "GB" -> listOf("epl", "efl", "ucl", "euro")
            "ES" -> listOf("laliga", "ucl", "uel", "euro")
            "DE" -> listOf("bundesliga", "ucl", "uel", "euro")
            "FR" -> listOf("ligue1", "ucl", "uel", "euro")
            "IT" -> listOf("seriea", "ucl", "uel", "euro")
            "SA" -> listOf("spl", "acle", "asian_cup", "friendlies")
            "US" -> listOf("mls", "copa", "wc", "friendlies")
            "NL" -> listOf("eredivisie", "ucl", "euro")
            "PT" -> listOf("primeira", "ucl", "euro")
            else -> listOf("ucl", "epl", "laliga", "wc")
        }
    }

    fun suggestedLeaguesForRegion(regionCode: String?): List<LeagueConfig> =
        suggestedLeagueKeysForRegion(regionCode).mapNotNull { byKey(it) }

    fun zoneColorForRank(leagueKey: String, rank: Int): Long? {
        val league = byKey(leagueKey) ?: return null
        return league.zones.firstOrNull { rank in it.fromRank..it.toRank }?.colorHex
    }

    fun matchLeagueByName(name: String?, country: String?): LeagueConfig? {
        if (name.isNullOrBlank()) return null
        val normName = name.trim().lowercase()
        val normCountry = country?.trim()?.lowercase().orEmpty()

        // Prefer exact alias + country hint match to avoid colliding with similarly named leagues
        val exactWithCountry = ALL_LEAGUES.firstOrNull { cfg ->
            val countryMatches = normCountry.isEmpty() ||
                cfg.countryHint == "world" ||
                normCountry.contains(cfg.countryHint)
            val nameMatches = cfg.matchAliases.any { alias -> normName == alias }
            countryMatches && nameMatches
        }
        if (exactWithCountry != null) return exactWithCountry

        // Fall back to substring alias with strict country & confederation disambiguation
        if (normCountry.isNotEmpty()) {
            val partialWithCountry = ALL_LEAGUES.firstOrNull { cfg ->
                val isExcludedCompetitor = normName.contains("women") ||
                    normName.contains("u19") ||
                    normName.contains("u21") ||
                    normName.contains("2") ||
                    (cfg.key == "ucl" && (
                        normName.contains("afc") ||
                            normName.contains("caf") ||
                            normName.contains("concacaf") ||
                            normName.contains("ofc")
                        )) ||
                    (cfg.key == "wc" && (normName.contains("qualif") || normName.contains("club")))
                val countryMatches = cfg.countryHint == "world" || normCountry.contains(cfg.countryHint)
                countryMatches &&
                    cfg.matchAliases.any { alias -> normName.contains(alias) } &&
                    !isExcludedCompetitor
            }
            if (partialWithCountry != null) return partialWithCountry
        }
        return null
    }
}
