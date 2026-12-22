package com.pitchpulse.domain.analysis

import com.pitchpulse.domain.model.LineupPlayer

data class PositionedPlayer(
    val player: LineupPlayer,
    /** Horizontal coordinate normalized to 0f (left touchline) .. 1f (right touchline). */
    val x: Float,
    /** Vertical coordinate within the team's own half: 0f (own goal line) .. 1f (halfway line). */
    val yInHalf: Float,
)

object FormationParser {
    private val KNOWN_FORMATIONS = setOf(
        listOf(4, 3, 3),
        listOf(4, 2, 3, 1),
        listOf(4, 4, 2),
        listOf(3, 5, 2),
        listOf(3, 4, 3),
        listOf(5, 3, 2),
        listOf(4, 1, 4, 1),
        listOf(4, 3, 1, 2),
        listOf(4, 2, 2, 2),
        listOf(3, 4, 2, 1),
        listOf(5, 4, 1),
    )

    /**
     * Parses a formation string like "4-2-3-1" or "4-3-3" into outfield row counts from defense to attack.
     * Falls back cleanly to [4, 3, 3] (or matches outfield player count) when malformed.
     */
    fun parseRows(formation: String?, outfieldCount: Int = 10): List<Int> {
        val parsed = formation
            ?.replace(" ", "")
            ?.split("-", "/", ":")
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in 1..6 }
            .orEmpty()

        if (parsed.isNotEmpty() && parsed.sum() == outfieldCount) {
            return parsed
        }
        if (parsed.isNotEmpty() && parsed in KNOWN_FORMATIONS) {
            return parsed
        }
        return when (outfieldCount) {
            10 -> listOf(4, 3, 3)
            9 -> listOf(4, 3, 2)
            8 -> listOf(3, 3, 2)
            else -> listOf(outfieldCount.coerceAtLeast(1))
        }
    }

    /**
     * Computes normalized coordinates inside a team's half (yInHalf = 0 near own goal, 1 near halfway line).
     * Uses explicit grid coordinates when all players supply valid ones; otherwise distributes by formation rows.
     */
    fun layoutTeam(players: List<LineupPlayer>, formation: String?): List<PositionedPlayer> {
        if (players.isEmpty()) return emptyList()

        val allHaveGrid = players.all { (it.gridRow ?: 0) > 0 && (it.gridCol ?: 0) > 0 }
        if (allHaveGrid) {
            return layoutFromGrid(players)
        }

        val gkIndex = players.indexOfFirst {
            val pos = it.position.trim().lowercase()
            pos == "g" || pos == "gk" || pos.contains("goalkeeper") || pos.contains("keeper")
        }.takeIf { it >= 0 } ?: 0

        val goalkeeper = players[gkIndex]
        val outfield = players.filterIndexed { idx, _ -> idx != gkIndex }
        val rows = parseRows(formation, outfield.size)

        val result = mutableListOf<PositionedPlayer>()
        result += PositionedPlayer(goalkeeper, x = 0.5f, yInHalf = 0.14f)

        var cursor = 0
        val rowCount = rows.size
        rows.forEachIndexed { rowIdx, countInRow ->
            if (cursor >= outfield.size) return@forEachIndexed
            val end = (cursor + countInRow).coerceAtMost(outfield.size)
            val rowPlayers = outfield.subList(cursor, end)
            cursor = end

            // Spread rows comfortably between 0.34f (defense) and 0.88f (striker line)
            val y = if (rowCount == 1) {
                0.60f
            } else {
                0.34f + (rowIdx.toFloat() / (rowCount - 1).toFloat()) * 0.54f
            }

            rowPlayers.forEachIndexed { colIdx, player ->
                val x = evenlySpacedX(colIdx, rowPlayers.size)
                result += PositionedPlayer(player, x = x, yInHalf = y)
            }
        }

        // Any leftover players (unexpected formation count) go near midfield
        if (cursor < outfield.size) {
            val extras = outfield.subList(cursor, outfield.size)
            extras.forEachIndexed { idx, player ->
                result += PositionedPlayer(player, x = evenlySpacedX(idx, extras.size), yInHalf = 0.62f)
            }
        }

        return result
    }

    private fun layoutFromGrid(players: List<LineupPlayer>): List<PositionedPlayer> {
        val grouped = players.groupBy { it.gridRow ?: 1 }.toSortedMap()
        val maxRowIndex = (grouped.size - 1).coerceAtLeast(1)
        val result = mutableListOf<PositionedPlayer>()

        grouped.values.forEachIndexed { rowIdx, rowPlayers ->
            val sorted = rowPlayers.sortedBy { it.gridCol ?: 1 }
            val y = if (grouped.size == 1) {
                0.5f
            } else {
                0.14f + (rowIdx.toFloat() / maxRowIndex.toFloat()) * 0.74f
            }
            sorted.forEachIndexed { colIdx, player ->
                result += PositionedPlayer(player, x = evenlySpacedX(colIdx, sorted.size), yInHalf = y)
            }
        }
        return result
    }

    private fun evenlySpacedX(index: Int, count: Int): Float {
        if (count <= 1) return 0.5f
        val margin = when (count) {
            2 -> 0.28f
            3 -> 0.20f
            4 -> 0.13f
            5 -> 0.10f
            else -> 0.08f
        }
        val usable = 1f - 2f * margin
        return margin + (index.toFloat() / (count - 1).toFloat()) * usable
    }
}
