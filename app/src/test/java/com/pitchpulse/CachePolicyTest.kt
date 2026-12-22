package com.pitchpulse

import com.pitchpulse.data.repository.CachePolicy
import com.pitchpulse.domain.model.MatchStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CachePolicyTest {

    @Test
    fun finishedMatchesRemainImmutableForever() {
        val longAgo = 1_000L
        val now = longAgo + 365L * 24 * 60 * 60 * 1000L
        assertTrue(CachePolicy.isMatchDetailCacheFresh(MatchStatus.FINISHED, isImmutable = true, fetchedAtMs = longAgo, nowMs = now))
        assertTrue(CachePolicy.isMatchDetailCacheFresh(MatchStatus.FINISHED, isImmutable = false, fetchedAtMs = longAgo, nowMs = now))
    }

    @Test
    fun liveMatchesExpireAfterOneMinute() {
        val now = 10_000_000L
        assertTrue(CachePolicy.isMatchDetailCacheFresh(MatchStatus.LIVE, isImmutable = false, fetchedAtMs = now - 30_000L, nowMs = now))
        assertFalse(CachePolicy.isMatchDetailCacheFresh(MatchStatus.LIVE, isImmutable = false, fetchedAtMs = now - 90_000L, nowMs = now))
    }

    @Test
    fun fixturesDayUsesShorterTtlWhenLiveGamesPresent() {
        val now = 50_000_000L
        assertFalse(CachePolicy.isFixturesCacheFresh(fetchedAtMs = now - 5 * 60_000L, nowMs = now, hasLiveMatches = true, isPastDate = false))
        assertTrue(CachePolicy.isFixturesCacheFresh(fetchedAtMs = now - 5 * 60_000L, nowMs = now, hasLiveMatches = false, isPastDate = false))
    }

    @Test
    fun standingsStayFreshForSixHours() {
        val now = 100_000_000L
        assertTrue(CachePolicy.isStandingsCacheFresh(now - 5 * 60 * 60 * 1000L, now))
        assertFalse(CachePolicy.isStandingsCacheFresh(now - 7 * 60 * 60 * 1000L, now))
    }
}
