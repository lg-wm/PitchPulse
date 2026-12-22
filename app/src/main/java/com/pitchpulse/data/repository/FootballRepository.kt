package com.pitchpulse.data.repository

import com.pitchpulse.data.demo.DemoDataSource
import com.pitchpulse.data.local.CachedFixtureDayEntity
import com.pitchpulse.data.local.CachedMatchDetailEntity
import com.pitchpulse.data.local.CachedStandingsEntity
import com.pitchpulse.data.local.FavoriteLeagueEntity
import com.pitchpulse.data.local.FavoriteTeamEntity
import com.pitchpulse.data.local.PitchPulseDao
import com.pitchpulse.data.local.ResolvedLeagueEntity
import com.pitchpulse.data.local.SettingsRepository
import com.pitchpulse.data.remote.GoalApiClientFactory
import com.pitchpulse.data.remote.GoalApiMapper
import com.pitchpulse.data.remote.GoalApiService
import com.pitchpulse.domain.analysis.AnalysisEngine
import com.pitchpulse.domain.model.DataResult
import com.pitchpulse.domain.model.DataSourceMode
import com.pitchpulse.domain.model.FavoriteTeam
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.LeagueStandingsBundle
import com.pitchpulse.domain.model.MatchDetail
import com.pitchpulse.domain.model.MatchStatus
import com.pitchpulse.domain.model.MatchSummary
import com.pitchpulse.domain.model.QuotaStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ConnectionTestResult(
    val success: Boolean,
    val message: String,
    val resolvedLeagues: Map<String, String> = emptyMap(),
    val quota: QuotaStatus? = null,
)

class FootballRepository(
    private val dao: PitchPulseDao,
    val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json: Json = GoalApiClientFactory.json

    @Volatile private var lastQuota = QuotaStatus()

    private val api: GoalApiService by lazy {
        GoalApiClientFactory.create(
            apiKeyProvider = { settings.getApiKey() },
            onQuotaUpdated = { quota ->
                lastQuota = quota
                scope.launch { settings.saveQuota(quota) }
            },
        )
    }

    val favoriteTeamsFlow: Flow<List<FavoriteTeam>> = dao.observeFavoriteTeams().map { list ->
        list.map {
            FavoriteTeam(
                teamId = it.teamId,
                teamName = it.teamName,
                shortName = it.shortName,
                leagueKey = it.leagueKey,
                primaryColorHex = it.primaryColorHex,
            )
        }
    }

    val favoriteLeagueKeysFlow: Flow<Set<String>> = dao.observeFavoriteLeagues().map { it.toSet() }

    suspend fun toggleFavoriteTeam(team: FavoriteTeam, isCurrentlyFavorite: Boolean) {
        if (isCurrentlyFavorite) {
            dao.removeFavoriteTeam(team.teamId)
        } else {
            dao.addFavoriteTeam(
                FavoriteTeamEntity(
                    teamId = team.teamId,
                    teamName = team.teamName,
                    shortName = team.shortName,
                    leagueKey = team.leagueKey,
                    primaryColorHex = team.primaryColorHex,
                ),
            )
        }
    }

    suspend fun toggleFavoriteLeague(leagueKey: String, isCurrentlyFavorite: Boolean) {
        if (isCurrentlyFavorite) dao.removeFavoriteLeague(leagueKey)
        else dao.addFavoriteLeague(FavoriteLeagueEntity(leagueKey))
    }

    suspend fun getFixturesForDate(
        date: LocalDate,
        forceRefresh: Boolean = false,
    ): DataResult<List<MatchSummary>> = withContext(Dispatchers.IO) {
        val currentSettings = settings.settingsFlow.first()
        val activeKeys = LeagueRegistry.activeLeagues(currentSettings.addedLeagueKeys).map { it.key }.toSet()
        if (currentSettings.dataSourceMode == DataSourceMode.DEMO) {
            return@withContext DataResult(
                data = DemoDataSource.getFixturesForDate(date).filter { it.leagueKey in activeKeys },
                isFromCache = false,
            )
        }

        val dateIso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val cached = dao.getFixtureDay(dateIso)
        val now = System.currentTimeMillis()
        val isPast = date.isBefore(LocalDate.now())

        if (!forceRefresh && cached != null && CachePolicy.isFixturesCacheFresh(cached.fetchedAtMs, now, cached.hasLive, isPast)) {
            val decoded = decodeList<MatchSummary>(cached.payloadJson).filter { it.leagueKey in activeKeys }
            return@withContext DataResult(decoded, isFromCache = true, lastUpdatedMs = cached.fetchedAtMs)
        }

        runCatching {
            val leagueMap = ensureLeagueIdsResolved()
            val idToKey = leagueMap.entries.associate { (k, v) -> v to k }
            val allMatches = mutableListOf<MatchSummary>()
            var offset = 0
            var page = 0
            do {
                val resp = api.getFixturesByDate(dateIso = dateIso, limit = 100, offset = offset)
                val payload = GoalApiMapper.unwrapArray(resp)
                payload.items.mapNotNullTo(allMatches) { GoalApiMapper.parseFixture(it, idToKey) }
                offset += payload.items.size
                page++
            } while (payload.hasMore && payload.items.isNotEmpty() && page < 5)

            val filtered = allMatches
                .filter { it.leagueKey in activeKeys }
                .sortedWith(compareBy<MatchSummary>({ statusPriority(it.status) }, { it.leagueKey }, { it.kickoffUtcIso }))

            val hasLive = filtered.any { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
            dao.saveFixtureDay(
                CachedFixtureDayEntity(
                    dateIso = dateIso,
                    payloadJson = json.encodeToString(filtered),
                    hasLive = hasLive,
                    fetchedAtMs = now,
                ),
            )
            DataResult(filtered, isFromCache = false, lastUpdatedMs = now)
        }.getOrElse { err ->
            val msg = friendlyErrorMessage(err)
            if (cached != null) {
                val decoded = decodeList<MatchSummary>(cached.payloadJson).map { it.copy(isFromCache = true) }
                DataResult(decoded, isFromCache = true, errorBanner = "$msg Showing cached data.", lastUpdatedMs = cached.fetchedAtMs)
            } else {
                DataResult(emptyList(), isFromCache = false, errorBanner = msg)
            }
        }
    }

    suspend fun getMatchDetail(
        matchId: String,
        forceRefresh: Boolean = false,
    ): DataResult<MatchDetail?> = withContext(Dispatchers.IO) {
        val currentSettings = settings.settingsFlow.first()
        if (currentSettings.dataSourceMode == DataSourceMode.DEMO || matchId.startsWith("demo_")) {
            return@withContext DataResult(DemoDataSource.getMatchDetail(matchId), isFromCache = false)
        }

        val cached = dao.getMatchDetail(matchId)
        val now = System.currentTimeMillis()
        if (cached != null) {
            val decoded = runCatching { json.decodeFromString<MatchDetail>(cached.payloadJson) }.getOrNull()
            if (decoded != null && !forceRefresh && CachePolicy.isMatchDetailCacheFresh(decoded.summary.status, cached.isImmutable, cached.fetchedAtMs, now)) {
                return@withContext DataResult(decoded.copy(isFromCache = true), isFromCache = true, lastUpdatedMs = cached.fetchedAtMs)
            }
        }

        runCatching {
            val idToKey = ensureLeagueIdsResolved().entries.associate { (k, v) -> v to k }
            val fixtureObj = GoalApiMapper.unwrapObject(api.getFixtureDetail(matchId))
                ?: error("Fixture not found")
            val summary = GoalApiMapper.parseFixture(fixtureObj, idToKey)
                ?: error("Unable to parse fixture details")

            val events = runCatching {
                GoalApiMapper.parseEvents(api.getFixtureEvents(matchId), summary.homeTeam.id, summary.homeTeam.name)
            }.getOrDefault(emptyList())
            val cards = runCatching {
                GoalApiMapper.parseCards(api.getFixtureCards(matchId), summary.homeTeam.id, summary.homeTeam.name)
            }.getOrDefault(emptyList())
            val subs = runCatching {
                GoalApiMapper.parseSubstitutions(api.getFixtureSubstitutions(matchId), summary.homeTeam.id, summary.homeTeam.name)
            }.getOrDefault(emptyList())
            val mergedEvents = (events + cards + subs)
                .distinctBy { "${it.type}_${it.minute}_${it.playerName}" }
                .sortedWith(compareBy({ it.minute }, { it.extraMinute ?: 0 }))

            val (homeLineup, awayLineup) = runCatching {
                GoalApiMapper.parseLineups(api.getFixtureLineups(matchId), summary.homeTeam.name, summary.awayTeam.name)
            }.getOrDefault(null to null)

            val stats = runCatching {
                GoalApiMapper.parseStatistics(api.getFixtureStatistics(matchId))
            }.getOrDefault(emptyList())

            val h2h = runCatching {
                GoalApiMapper.parseH2h(api.getHeadToHead(summary.homeTeam.id, summary.awayTeam.id), summary.homeTeam.name, summary.awayTeam.name)
            }.getOrDefault(emptyList())

            val apiPrediction = runCatching {
                GoalApiMapper.parsePrediction(api.getFixturePredictions(matchId))
            }.getOrNull()

            val analysis = AnalysisEngine.enrichAnalysis(
                existing = apiPrediction?.let {
                    com.pitchpulse.domain.model.MatchAnalysis(
                        homeForm = emptyList(),
                        awayForm = emptyList(),
                        winProbability = it,
                        h2hSummary = "",
                        h2hMatches = h2h,
                        insights = emptyList(),
                    )
                },
                homeName = summary.homeTeam.name,
                awayName = summary.awayTeam.name,
                stats = stats,
                homeScore = summary.homeScore,
                awayScore = summary.awayScore,
                h2hMatches = h2h,
            )

            val detail = MatchDetail(
                summary = summary,
                events = mergedEvents,
                homeLineup = homeLineup,
                awayLineup = awayLineup,
                statistics = stats,
                analysis = analysis,
                note = if (mergedEvents.isEmpty() && summary.status == MatchStatus.FINISHED) {
                    "Minute-by-minute events are not available for this fixture."
                } else null,
                fetchedAtMs = now,
                isFromCache = false,
            )

            dao.saveMatchDetail(
                CachedMatchDetailEntity(
                    matchId = matchId,
                    payloadJson = json.encodeToString(detail),
                    isImmutable = summary.status == MatchStatus.FINISHED,
                    fetchedAtMs = now,
                ),
            )
            DataResult<MatchDetail?>(detail, isFromCache = false, lastUpdatedMs = now)
        }.getOrElse { err ->
            val msg = friendlyErrorMessage(err)
            val fallback = cached?.let { runCatching { json.decodeFromString<MatchDetail>(it.payloadJson) }.getOrNull() }
            DataResult<MatchDetail?>(
                data = fallback?.copy(isFromCache = true),
                isFromCache = fallback != null,
                errorBanner = if (fallback != null) "$msg Showing cached data." else msg,
                lastUpdatedMs = cached?.fetchedAtMs ?: now,
            )
        }
    }

    suspend fun getStandings(
        leagueKey: String,
        forceRefresh: Boolean = false,
    ): DataResult<LeagueStandingsBundle> = withContext(Dispatchers.IO) {
        val currentSettings = settings.settingsFlow.first()
        if (currentSettings.dataSourceMode == DataSourceMode.DEMO) {
            return@withContext DataResult(DemoDataSource.getStandings(leagueKey), isFromCache = false)
        }

        val cached = dao.getStandings(leagueKey)
        val now = System.currentTimeMillis()
        if (!forceRefresh && cached != null && CachePolicy.isStandingsCacheFresh(cached.fetchedAtMs, now)) {
            val decoded = runCatching { json.decodeFromString<LeagueStandingsBundle>(cached.payloadJson) }.getOrNull()
            if (decoded != null) {
                return@withContext DataResult(decoded.copy(isFromCache = true), isFromCache = true, lastUpdatedMs = cached.fetchedAtMs)
            }
        }

        runCatching {
            val leagueMap = ensureLeagueIdsResolved()
            val leagueId = leagueMap[leagueKey]
                ?: error("Could not resolve GOAL API league ID for $leagueKey. Open Settings → Test Connection.")
            val cfg = LeagueRegistry.byKey(leagueKey)

            val (seasonLabel, rows) = GoalApiMapper.parseStandings(api.getLeagueStandings(leagueId), leagueKey)
            val scorers = if (cfg?.supportsTopScorers == false) {
                emptyList()
            } else {
                runCatching { GoalApiMapper.parseTopScorers(api.getLeagueTopScorers(leagueId)) }.getOrDefault(emptyList())
            }
            val scorersNote = when {
                cfg?.supportsTopScorers == false -> "Top scorers aren't published on GOAL API for ${cfg.name}."
                scorers.isEmpty() -> "No top scorer records returned for this season yet."
                else -> null
            }

            val bundle = LeagueStandingsBundle(
                leagueKey = leagueKey,
                seasonLabel = seasonLabel,
                rows = rows,
                topScorers = scorers,
                topScorersUnavailableNote = scorersNote,
                fetchedAtMs = now,
                isFromCache = false,
            )
            dao.saveStandings(
                CachedStandingsEntity(
                    leagueKey = leagueKey,
                    payloadJson = json.encodeToString(bundle),
                    fetchedAtMs = now,
                ),
            )
            DataResult(bundle, isFromCache = false, lastUpdatedMs = now)
        }.getOrElse { err ->
            val msg = friendlyErrorMessage(err)
            val fallback = cached?.let { runCatching { json.decodeFromString<LeagueStandingsBundle>(it.payloadJson) }.getOrNull() }
            if (fallback != null) {
                DataResult(fallback.copy(isFromCache = true), isFromCache = true, errorBanner = "$msg Showing cached table.", lastUpdatedMs = cached.fetchedAtMs)
            } else {
                DataResult(
                    LeagueStandingsBundle(leagueKey, "Unavailable", emptyList(), emptyList(), topScorersUnavailableNote = msg),
                    isFromCache = false,
                    errorBanner = msg,
                )
            }
        }
    }

    suspend fun getLeagueFixturesPreview(leagueKey: String): DataResult<List<MatchSummary>> = withContext(Dispatchers.IO) {
        val currentSettings = settings.settingsFlow.first()
        if (currentSettings.dataSourceMode == DataSourceMode.DEMO) {
            return@withContext DataResult(DemoDataSource.getFixturesForLeague(leagueKey), isFromCache = false)
        }
        runCatching {
            val leagueMap = ensureLeagueIdsResolved()
            val id = leagueMap[leagueKey] ?: return@runCatching emptyList()
            val idToKey = leagueMap.entries.associate { (k, v) -> v to k }
            val resp = api.getLeagueFixtures(id, limit = 30)
            GoalApiMapper.unwrapArray(resp).items.mapNotNull { GoalApiMapper.parseFixture(it, idToKey) }
        }.fold(
            onSuccess = { DataResult(it) },
            onFailure = { DataResult(emptyList(), errorBanner = friendlyErrorMessage(it)) },
        )
    }

    suspend fun testConnection(candidateKey: String): ConnectionTestResult = withContext(Dispatchers.IO) {
        val previous = settings.getApiKey()
        settings.saveApiKey(candidateKey)
        try {
            val resolved = resolveAllLeagueIds(force = true)
            ConnectionTestResult(
                success = true,
                message = "Connected! Resolved ${resolved.size}/${LeagueRegistry.DEFAULT_LEAGUES.size} leagues.",
                resolvedLeagues = resolved,
                quota = lastQuota,
            )
        } catch (err: Exception) {
            if (previous.isNotEmpty() && previous != candidateKey.trim()) {
                settings.saveApiKey(previous)
            }
            ConnectionTestResult(
                success = false,
                message = friendlyErrorMessage(err),
                quota = lastQuota,
            )
        }
    }

    suspend fun clearAllCaches() = withContext(Dispatchers.IO) {
        dao.clearFixtureDays()
        dao.clearMatchDetails()
        dao.clearStandings()
        dao.clearResolvedLeagues()
    }

    suspend fun savePersonalization(
        userName: String,
        addedOptionalLeagueKeys: Set<String>,
        favoriteLeagueKeys: Set<String>,
        favoriteTeams: List<FavoriteTeam>,
    ) = withContext(Dispatchers.IO) {
        settings.setUserName(userName)
        settings.setAddedLeagues(addedOptionalLeagueKeys)

        val currentFavLeagues = dao.observeFavoriteLeagues().first().toSet()
        (currentFavLeagues - favoriteLeagueKeys).forEach { dao.removeFavoriteLeague(it) }
        (favoriteLeagueKeys - currentFavLeagues).forEach { dao.addFavoriteLeague(FavoriteLeagueEntity(it)) }

        val currentFavTeams = dao.observeFavoriteTeams().first().map { it.teamId }.toSet()
        val desiredIds = favoriteTeams.map { it.teamId }.toSet()
        (currentFavTeams - desiredIds).forEach { dao.removeFavoriteTeam(it) }
        favoriteTeams.forEach { t ->
            dao.addFavoriteTeam(FavoriteTeamEntity(t.teamId, t.teamName, t.shortName, t.leagueKey, t.primaryColorHex))
        }
        settings.setOnboardingCompleted(true)
    }

    suspend fun getForYouMatches(): List<MatchSummary> = withContext(Dispatchers.IO) {
        val currentSettings = settings.settingsFlow.first()
        val favTeams = dao.observeFavoriteTeams().first().map { it.teamId }.toSet()
        val favLeagues = dao.observeFavoriteLeagues().first().toSet()
        val activeKeys = LeagueRegistry.activeLeagues(currentSettings.addedLeagueKeys).map { it.key }.toSet()

        val source = if (currentSettings.dataSourceMode == DataSourceMode.DEMO) {
            DemoDataSource.getAllDemoMatches().filter { it.leagueKey in activeKeys }
        } else {
            val todayRes = getFixturesForDate(LocalDate.now(), forceRefresh = false).data
            val tomorrowRes = getFixturesForDate(LocalDate.now().plusDays(1), forceRefresh = false).data
            (todayRes + tomorrowRes).distinctBy { it.id }
        }

        val matching = source.filter { m ->
            m.homeTeam.id in favTeams ||
                m.awayTeam.id in favTeams ||
                m.leagueKey in favLeagues
        }
        val base = if (matching.isNotEmpty()) matching else source
        base.sortedWith(compareBy<MatchSummary>({ statusPriority(it.status) }, { it.kickoffUtcIso }))
    }

    suspend fun getLatestDetailForTeam(teamId: String): MatchDetail? = withContext(Dispatchers.IO) {
        val currentSettings = settings.settingsFlow.first()
        if (currentSettings.dataSourceMode == DataSourceMode.DEMO) {
            return@withContext DemoDataSource.getLatestMatchDetailForTeam(teamId)
        }
        val matches = getForYouMatches()
        val target = matches.firstOrNull { it.homeTeam.id == teamId || it.awayTeam.id == teamId } ?: return@withContext null
        getMatchDetail(target.id, forceRefresh = false).data
    }

    private suspend fun ensureLeagueIdsResolved(): Map<String, String> {
        val cached = dao.getResolvedLeagues()
        val activeCount = LeagueRegistry.activeLeagues(settings.settingsFlow.first().addedLeagueKeys).size
        if (cached.size >= activeCount) {
            return cached.associate { it.leagueKey to it.goalApiId }
        }
        return resolveAllLeagueIds(force = false)
    }

    private suspend fun resolveAllLeagueIds(force: Boolean): Map<String, String> {
        val existing = if (force) emptyMap() else dao.getResolvedLeagues().associateBy { it.leagueKey }
        val result = mutableMapOf<String, String>()
        val toSave = mutableListOf<ResolvedLeagueEntity>()
        val now = System.currentTimeMillis()
        val targets = LeagueRegistry.activeLeagues(settings.settingsFlow.first().addedLeagueKeys)

        for (cfg in targets) {
            val alreadyResolved = existing[cfg.key]
            if (alreadyResolved != null) {
                result[cfg.key] = alreadyResolved.goalApiId
                continue
            }
            if (cfg.preknownGoalApiId != null && !force) {
                result[cfg.key] = cfg.preknownGoalApiId
                toSave += ResolvedLeagueEntity(cfg.key, cfg.preknownGoalApiId, cfg.name, cfg.country, now)
                continue
            }
            val resp = api.getLeagues(search = cfg.searchQuery, limit = 25)
            val discovered = GoalApiMapper.parseDiscoveredLeagues(resp)
            val matched = discovered.firstOrNull { d ->
                LeagueRegistry.matchLeagueByName(d.name, d.country)?.key == cfg.key
            } ?: cfg.preknownGoalApiId?.let { pre ->
                discovered.firstOrNull { it.id == pre }
            }
            if (matched != null) {
                result[cfg.key] = matched.id
                toSave += ResolvedLeagueEntity(cfg.key, matched.id, matched.name, matched.country, now)
            } else if (cfg.preknownGoalApiId != null) {
                result[cfg.key] = cfg.preknownGoalApiId
                toSave += ResolvedLeagueEntity(cfg.key, cfg.preknownGoalApiId, cfg.name, cfg.country, now)
            }
        }
        if (toSave.isNotEmpty()) dao.saveResolvedLeagues(toSave)
        return result
    }

    private inline fun <reified T> decodeList(raw: String): List<T> =
        runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())

    private fun statusPriority(status: MatchStatus): Int = when (status) {
        MatchStatus.LIVE, MatchStatus.HALFTIME -> 0
        MatchStatus.UPCOMING -> 1
        MatchStatus.FINISHED -> 2
        MatchStatus.POSTPONED -> 3
    }

    private fun friendlyErrorMessage(err: Throwable): String = when (err) {
        is HttpException -> when (err.code()) {
            401 -> "Invalid or missing GOAL API key (401). Check Settings."
            429 -> "Daily GOAL API rate limit reached (429)."
            404 -> "Match or league endpoint not found (404)."
            else -> "GOAL API returned HTTP ${err.code()}."
        }
        is java.net.UnknownHostException -> "No internet connection."
        is java.net.SocketTimeoutException -> "GOAL API request timed out."
        else -> err.message ?: "Unable to reach GOAL API."
    }
}
