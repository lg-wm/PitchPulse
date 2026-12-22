package com.pitchpulse

import com.pitchpulse.domain.analysis.FormationParser
import com.pitchpulse.domain.model.LineupPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormationParserTest {

    private fun sampleXi(): List<LineupPlayer> = (1..11).map { i ->
        LineupPlayer(
            id = "p$i",
            name = "Player $i",
            shortName = "P$i",
            number = i,
            position = when {
                i == 1 -> "GK"
                i in 2..5 -> "DF"
                i in 6..8 -> "MF"
                else -> "FW"
            },
        )
    }

    @Test
    fun parseRows_supportsStandardFormations() {
        assertEquals(listOf(4, 3, 3), FormationParser.parseRows("4-3-3"))
        assertEquals(listOf(4, 2, 3, 1), FormationParser.parseRows("4-2-3-1"))
        assertEquals(listOf(3, 5, 2), FormationParser.parseRows("3-5-2"))
        assertEquals(listOf(3, 4, 2, 1), FormationParser.parseRows("3-4-2-1"))
    }

    @Test
    fun parseRows_fallsBackOnMalformedInput() {
        assertEquals(listOf(4, 3, 3), FormationParser.parseRows("invalid", 10))
        assertEquals(listOf(4, 3, 3), FormationParser.parseRows(null, 10))
    }

    @Test
    fun layoutTeam_keepsAllElevenPlayersInBoundsWithoutOverlap() {
        val nodes = FormationParser.layoutTeam(sampleXi(), "4-2-3-1")
        assertEquals(11, nodes.size)
        nodes.forEach { n ->
            assertTrue("x out of bounds: ${n.x}", n.x in 0.05f..0.95f)
            assertTrue("yInHalf out of bounds: ${n.yInHalf}", n.yInHalf in 0.05f..0.95f)
        }
        // GK should be nearest own goal line
        val gk = nodes.first { it.player.position == "GK" }
        assertTrue(gk.yInHalf < 0.25f)

        // Check no two nodes collide at identical coordinates
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val dx = nodes[i].x - nodes[j].x
                val dy = nodes[i].yInHalf - nodes[j].yInHalf
                assertTrue("Players $i and $j overlapped", (dx * dx + dy * dy) > 0.01f)
            }
        }
    }
}
