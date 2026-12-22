package com.pitchpulse.data.repository

import com.pitchpulse.domain.model.MatchStatus

/**
 * Adaptive cache TTL rules tuned for GOAL API's 1,000 req/day free tier.
 */
object CachePolicy {
    const val UPCOMING_FIXTURES_TTL_MS = 2 * 60 * 60 * 1000L   // 2 hours
    const val ACTIVE_DAY_FIXTURES_TTL_MS = 2 * 60 * 1000L      // 2 minutes when live games exist
    const val PAST_DAY_FIXTURES_TTL_MS = 24 * 60 * 60 * 1000L  // 24 hours
    const val LIVE_DETAIL_TTL_MS = 60 * 1000L                  // 1 minute
    const val UPCOMING_DETAIL_TTL_MS = 30 * 60 * 1000L         // 30 minutes
    const val STANDINGS_TTL_MS = 6 * 60 * 60 * 1000L           // 6 hours

    fun isFixturesCacheFresh(
        fetchedAtMs: Long,
        nowMs: Long,
        hasLiveMatches: Boolean,
        isPastDate: Boolean,
    ): Boolean {
        if (fetchedAtMs <= 0L) return false
        val age = (nowMs - fetchedAtMs).coerceAtLeast(0L)
        val ttl = when {
            hasLiveMatches -> ACTIVE_DAY_FIXTURES_TTL_MS
            isPastDate -> PAST_DAY_FIXTURES_TTL_MS
            else -> UPCOMING_FIXTURES_TTL_MS
        }
        return age < ttl
    }

    fun isMatchDetailCacheFresh(
        status: MatchStatus,
        isImmutable: Boolean,
        fetchedAtMs: Long,
        nowMs: Long,
    ): Boolean {
        if (fetchedAtMs <= 0L) return false
        if (isImmutable || status == MatchStatus.FINISHED) return true
        val age = (nowMs - fetchedAtMs).coerceAtLeast(0L)
        val ttl = when (status) {
            MatchStatus.LIVE, MatchStatus.HALFTIME -> LIVE_DETAIL_TTL_MS
            else -> UPCOMING_DETAIL_TTL_MS
        }
        return age < ttl
    }

    fun isStandingsCacheFresh(fetchedAtMs: Long, nowMs: Long): Boolean {
        if (fetchedAtMs <= 0L) return false
        return (nowMs - fetchedAtMs).coerceAtLeast(0L) < STANDINGS_TTL_MS
    }
}
