package com.pitchpulse.domain.analysis

import com.pitchpulse.domain.model.H2hMatch
import com.pitchpulse.domain.model.MatchAnalysis
import com.pitchpulse.domain.model.StatComparison
import com.pitchpulse.domain.model.WinProbability
import kotlin.math.abs
import kotlin.math.roundToInt

object AnalysisEngine {

    /** Computes a 0..100 points-per-match strength score from recent form codes ("W", "D", "L"). */
    fun formPointsRatio(form: List<String>): Double {
        if (form.isEmpty()) return 0.5
        val totalPoints: Int = form.sumOf {
            when (it.uppercase()) {
                "W" -> 3
                "D" -> 1
                else -> 0
            }.toInt()
        }
        return totalPoints.toDouble() / (form.size * 3.0)
    }

    /**
     * Estimates home/draw/away probabilities from recent form and optional H2H history.
     * Always sums to exactly 100%.
     */
    fun estimateWinProbability(
        homeForm: List<String>,
        awayForm: List<String>,
        homeTeamName: String,
        h2hMatches: List<H2hMatch> = emptyList(),
        sourceLabel: String = "Form & H2H Model",
    ): WinProbability {
        val homeStrength = formPointsRatio(homeForm) + 0.08 // modest home advantage
        val awayStrength = formPointsRatio(awayForm)

        val h2hHomeBonus = if (h2hMatches.isNotEmpty()) {
            val homeWins = h2hMatches.count {
                (it.homeTeamName.equals(homeTeamName, ignoreCase = true) && it.homeScore > it.awayScore) ||
                    (it.awayTeamName.equals(homeTeamName, ignoreCase = true) && it.awayScore > it.homeScore)
            }
            val awayWins = h2hMatches.count {
                (it.homeTeamName.equals(homeTeamName, ignoreCase = true) && it.homeScore < it.awayScore) ||
                    (it.awayTeamName.equals(homeTeamName, ignoreCase = true) && it.awayScore < it.homeScore)
            }
            ((homeWins - awayWins).toDouble() / h2hMatches.size.toDouble()) * 0.12
        } else {
            0.0
        }

        val diff = (homeStrength - awayStrength + h2hHomeBonus).coerceIn(-0.9, 0.9)
        val drawPct = (28.0 - abs(diff) * 14.0).roundToInt().coerceIn(14, 32)
        val remaining = 100 - drawPct
        val homeShare = (0.5 + diff * 0.42).coerceIn(0.15, 0.85)
        val homePct = (remaining * homeShare).roundToInt()
        val awayPct = remaining - homePct

        return WinProbability(
            homePercent = homePct,
            drawPercent = drawPct,
            awayPercent = awayPct,
            sourceLabel = sourceLabel,
        )
    }

    /** Generates concise human-readable tactical insights and dominance scores from match stats. */
    fun buildInsights(
        homeName: String,
        awayName: String,
        stats: List<StatComparison>,
        homeScore: Int?,
        awayScore: Int?,
    ): Triple<List<String>, Int?, Int?> {
        if (stats.isEmpty()) {
            return Triple(
                listOf("Detailed match statistics will appear once kickoff data is published."),
                null,
                null,
            )
        }

        fun find(vararg keywords: String): StatComparison? = stats.firstOrNull { stat ->
            val lower = stat.label.lowercase()
            keywords.any { lower.contains(it) }
        }

        val insights = mutableListOf<String>()
        var homeDominance = 50.0

        find("possession")?.let { poss ->
            val diff = poss.homeValue - poss.awayValue
            homeDominance += diff * 0.35
            when {
                diff >= 10 -> insights += "$homeName controlled possession (${poss.homeDisplay} vs ${poss.awayDisplay})."
                diff <= -10 -> insights += "$awayName controlled possession (${poss.awayDisplay} vs ${poss.homeDisplay})."
                else -> insights += "Even territorial battle with possession split ${poss.homeDisplay} / ${poss.awayDisplay}."
            }
        }

        val shots = find("total shots", "shots")
        val onTarget = find("shots on target", "on target")
        if (shots != null && (shots.homeValue + shots.awayValue) > 0) {
            val ratio = (shots.homeValue - shots.awayValue) / (shots.homeValue + shots.awayValue)
            homeDominance += ratio * 22.0
            if (shots.homeValue >= shots.awayValue + 4) {
                insights += "$homeName out-shot $awayName (${shots.homeDisplay} to ${shots.awayDisplay})."
            } else if (shots.awayValue >= shots.homeValue + 4) {
                insights += "$awayName generated more shot volume (${shots.awayDisplay} to ${shots.homeDisplay})."
            }
        }

        if (onTarget != null && shots != null && shots.homeValue > 0 && shots.awayValue > 0) {
            val hAcc = (onTarget.homeValue / shots.homeValue * 100.0).roundToInt()
            val aAcc = (onTarget.awayValue / shots.awayValue * 100.0).roundToInt()
            if (abs(hAcc - aAcc) >= 12) {
                val leader = if (hAcc > aAcc) "$homeName ($hAcc%)" else "$awayName ($aAcc%)"
                insights += "Higher shot accuracy from $leader."
            }
        }

        if (homeScore != null && awayScore != null && onTarget != null) {
            if (homeScore > awayScore && onTarget.awayValue > onTarget.homeValue + 2) {
                insights += "$homeName stayed clinical despite fewer shots on target."
            } else if (awayScore > homeScore && onTarget.homeValue > onTarget.awayValue + 2) {
                insights += "$awayName stayed clinical despite facing more shots on target."
            }
        }

        find("corner")?.let { c ->
            val diff = c.homeValue - c.awayValue
            if (diff >= 3) insights += "$homeName won the set-piece pressure (${c.homeDisplay} corners to ${c.awayDisplay})."
            else if (diff <= -3) insights += "$awayName won the set-piece pressure (${c.awayDisplay} corners to ${c.homeDisplay})."
        }

        find("yellow", "foul")?.let { f ->
            if (f.homeValue + f.awayValue >= 22) {
                insights += "Physical contest with ${f.homeValue.toInt() + f.awayValue.toInt()} total ${f.label.lowercase()}."
            }
        }

        if (insights.isEmpty()) {
            insights += "Tightly balanced contest across key attacking and possession metrics."
        }

        val hDom = homeDominance.roundToInt().coerceIn(15, 85)
        return Triple(insights.take(4), hDom, 100 - hDom)
    }

    fun enrichAnalysis(
        existing: MatchAnalysis?,
        homeName: String,
        awayName: String,
        stats: List<StatComparison>,
        homeScore: Int?,
        awayScore: Int?,
        h2hMatches: List<H2hMatch>,
    ): MatchAnalysis {
        val homeForm = existing?.homeForm.orEmpty()
        val awayForm = existing?.awayForm.orEmpty()
        val h2h = existing?.h2hMatches?.ifEmpty { h2hMatches } ?: h2hMatches
        val (computedInsights, hDom, aDom) = buildInsights(homeName, awayName, stats, homeScore, awayScore)
        val mergedInsights = existing?.insights?.takeIf { it.isNotEmpty() } ?: computedInsights
        val winProb = existing?.winProbability ?: estimateWinProbability(homeForm, awayForm, homeName, h2h)
        val summary = existing?.h2hSummary?.takeIf { it.isNotBlank() } ?: summarizeH2h(homeName, awayName, h2h)

        return MatchAnalysis(
            homeForm = homeForm,
            awayForm = awayForm,
            winProbability = winProb,
            h2hSummary = summary,
            h2hMatches = h2h,
            insights = mergedInsights,
            homeDominanceScore = existing?.homeDominanceScore ?: hDom,
            awayDominanceScore = existing?.awayDominanceScore ?: aDom,
        )
    }

    fun summarizeH2h(homeName: String, awayName: String, matches: List<H2hMatch>): String {
        if (matches.isEmpty()) return "No recent head-to-head history recorded."
        var homeWins = 0
        var awayWins = 0
        var draws = 0
        matches.forEach { m ->
            val isHomeFirst = m.homeTeamName.equals(homeName, ignoreCase = true)
            val h = if (isHomeFirst) m.homeScore else m.awayScore
            val a = if (isHomeFirst) m.awayScore else m.homeScore
            when {
                h > a -> homeWins++
                a > h -> awayWins++
                else -> draws++
            }
        }
        return "Last ${matches.size}: $homeName $homeWins W • $draws D • $awayName $awayWins W"
    }
}
