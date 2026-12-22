package com.pitchpulse

import com.pitchpulse.data.remote.GoalApiMapper
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.domain.model.MatchStatus
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class GoalApiMapperTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parseFixture_usesMatchPeriodAndIgnoresLegacyMatchLiveFlag() {
        val raw = """
            {
              "id": "fx_101",
              "leagueName": "Saudi League",
              "country": "Saudi Arabia",
              "homeTeam": { "id": "t1", "name": "Al-Hilal" },
              "awayTeam": { "id": "t2", "name": "Al-Nassr" },
              "homeScore": 2,
              "awayScore": 1,
              "match_live": "1",
              "matchPeriod": "FINISHED",
              "matchElapsed": 90,
              "kickoffUtc": "2026-12-21T17:00:00.000Z"
            }
        """.trimIndent()

        val parsed = GoalApiMapper.parseFixture(json.parseToJsonElement(raw) as kotlinx.serialization.json.JsonObject)
        assertNotNull(parsed)
        assertEquals("spl", parsed!!.leagueKey)
        assertEquals(MatchStatus.FINISHED, parsed.status)
        assertEquals("FT", parsed.clockDisplay)
    }

    @Test
    fun formatLocalKickoffTime_convertsUtcToIst() {
        val formatted = GoalApiMapper.formatLocalKickoffTime("2026-12-21T14:00:00.000Z", ZoneId.of("Asia/Kolkata"))
        assertEquals("19:30", formatted)
    }

    @Test
    fun matchLeagueByName_disambiguatesUclAndSaudiAndIsl() {
        assertEquals("ucl", LeagueRegistry.matchLeagueByName("UEFA Champions League", "International")?.key)
        assertEquals("acle", LeagueRegistry.matchLeagueByName("AFC Champions League Elite", "International")?.key)
        assertNull(LeagueRegistry.matchLeagueByName("CAF Champions League", "International"))
        assertEquals("spl", LeagueRegistry.matchLeagueByName("Saudi League", "Saudi Arabia")?.key)
        assertEquals("isl", LeagueRegistry.matchLeagueByName("Indian Super League", "India")?.key)
        assertEquals("ligue1", LeagueRegistry.matchLeagueByName("Ligue 1", "France")?.key)
    }

    @Test
    fun unwrapArray_readsPaginationHasMore() {
        val raw = """
            { "success": true, "data": [ { "id": "1" } ], "pagination": { "total": 120, "limit": 50, "offset": 0, "hasMore": true } }
        """.trimIndent()
        val payload = GoalApiMapper.unwrapArray(json.parseToJsonElement(raw))
        assertTrue(payload.hasMore)
        assertEquals(120, payload.total)
        assertEquals(1, payload.items.size)
    }
}
