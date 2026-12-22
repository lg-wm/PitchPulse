package com.pitchpulse

import com.pitchpulse.domain.analysis.AnalysisEngine
import com.pitchpulse.domain.model.H2hMatch
import com.pitchpulse.domain.model.StatComparison
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisEngineTest {

    @Test
    fun estimateWinProbability_sumsToHundred() {
        val prob = AnalysisEngine.estimateWinProbability(
            homeForm = listOf("W", "W", "W", "D", "W"),
            awayForm = listOf("L", "D", "L", "W", "L"),
            homeTeamName = "Arsenal",
            h2hMatches = listOf(H2hMatch("2026-01-01", "EPL", "Arsenal", "Chelsea", 2, 0)),
        )
        assertEquals(100, prob.homePercent + prob.drawPercent + prob.awayPercent)
        assertTrue(prob.homePercent > prob.awayPercent)
    }

    @Test
    fun buildInsights_detectsPossessionAndShotDominance() {
        val stats = listOf(
            StatComparison("Possession", 65.0, 35.0, "65%", "35%"),
            StatComparison("Total Shots", 18.0, 6.0, "18", "6"),
            StatComparison("Shots on Target", 8.0, 2.0, "8", "2"),
            StatComparison("Corners", 9.0, 2.0, "9", "2"),
        )
        val (insights, homeDom, awayDom) = AnalysisEngine.buildInsights("Liverpool", "Inter", stats, 2, 0)
        assertTrue(insights.isNotEmpty())
        assertTrue(insights.any { it.contains("possession", ignoreCase = true) })
        assertNotNull(homeDom)
        assertNotNull(awayDom)
        assertEquals(100, homeDom!! + awayDom!!)
        assertTrue(homeDom > awayDom)
    }

    @Test
    fun summarizeH2h_countsWinsRegardlessOfVenue() {
        val matches = listOf(
            H2hMatch("2026-01-01", "SPL", "Al-Hilal", "Al-Nassr", 2, 1),
            H2hMatch("2025-10-01", "SPL", "Al-Nassr", "Al-Hilal", 0, 3),
            H2hMatch("2025-05-01", "SPL", "Al-Hilal", "Al-Nassr", 1, 1),
        )
        val summary = AnalysisEngine.summarizeH2h("Al-Hilal", "Al-Nassr", matches)
        assertTrue(summary.contains("Al-Hilal 2 W"))
        assertTrue(summary.contains("1 D"))
        assertTrue(summary.contains("Al-Nassr 0 W"))
    }
}
