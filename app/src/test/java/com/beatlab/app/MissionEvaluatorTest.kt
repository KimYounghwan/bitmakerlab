package com.beatlab.app

import com.beatlab.app.audio.Exporter
import com.beatlab.app.learn.MISSION_STEPS
import com.beatlab.app.learn.MissionEvaluator
import com.beatlab.app.model.Mission
import com.beatlab.app.model.MissionTrack
import com.beatlab.app.model.Pattern
import com.beatlab.app.model.Project
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionEvaluatorTest {
    private val boomBap = Mission(
        id = "b5", course = 0, order = 5, title = "t", desc = "d", coach = "c", hint = "h", type = "pattern",
        tracks = listOf(MissionTrack(0, listOf(0, 3, 5)), MissionTrack(1, listOf(2, 6)), MissionTrack(2, listOf(0, 2, 4, 6))),
    )

    private fun grid(vararg rows: String) = rows.map { r -> List(MISSION_STEPS) { r[it] == 'x' } }

    @Test fun emptyGridHasAllRemaining() {
        val r = MissionEvaluator.evaluate(boomBap, grid("........", "........", "........"))
        assertEquals(9, r.total)
        assertEquals(9, r.remaining)
        assertFalse(r.cleared)
    }

    @Test fun exactPatternClears() {
        val r = MissionEvaluator.evaluate(boomBap, grid("x..x.x..", "..x...x.", "x.x.x.x."))
        assertTrue(r.cleared)
        assertEquals(listOf(true, true, true), r.rowsOk)
    }

    @Test fun extraCellBlocksClear() {
        val r = MissionEvaluator.evaluate(boomBap, grid("x..x.x.x", "..x...x.", "x.x.x.x."))
        assertEquals(1, r.wrong)
        assertFalse(r.cleared)
    }

    @Test fun starsFollowPenalties() {
        assertEquals(3, MissionEvaluator.stars(0, false))
        assertEquals(2, MissionEvaluator.stars(0, true))
        assertEquals(2, MissionEvaluator.stars(3, false))
        assertEquals(1, MissionEvaluator.stars(4, false))
    }

    @Test fun studioConditions() {
        var p = Project(id = "x", name = "n")
        assertFalse(MissionEvaluator.conditionMet("song_bars:8", p, emptySet()))
        p = p.copy(song = List(16) { if (it < 8) 0 else -1 })
        assertTrue(MissionEvaluator.conditionMet("song_bars:8", p, emptySet()))
        assertTrue(MissionEvaluator.conditionMet("song_patterns:1", p, emptySet()))
        assertFalse(MissionEvaluator.conditionMet("song_patterns:2", p, emptySet()))
        assertFalse(MissionEvaluator.conditionMet("export", p, emptySet()))
        assertTrue(MissionEvaluator.conditionMet("export", p, setOf("export")))
        p = p.copy(swing = 0.6f)
        assertTrue(MissionEvaluator.conditionMet("swing:0.55:0.65", p, emptySet()))
        val pat = (0 until 8).fold(Pattern()) { acc, s -> acc.with(2, s, 100) }
        p = p.copy(patterns = listOf(pat, Pattern(), Pattern()))
        assertTrue(MissionEvaluator.conditionMet("steps_track:2:6", p, emptySet()))
        assertTrue(MissionEvaluator.conditionMet("steps_min:8", p, emptySet()))
    }

    @Test fun wavHeaderIsValid() {
        val bytes = Exporter.wav(FloatArray(200) { 0.5f }, 48000)
        assertEquals("RIFF", String(bytes, 0, 4))
        assertEquals("WAVE", String(bytes, 8, 4))
        assertEquals(44 + 400, bytes.size)
    }

    @Test fun midiHasHeaderAndTrack() {
        val p = Project(id = "x", name = "n", patterns = listOf(Pattern().with(0, 0, 100), Pattern(), Pattern()))
        val bytes = Exporter.midi(p)
        assertEquals("MThd", String(bytes, 0, 4))
        assertEquals("MTrk", String(bytes, 14, 4))
    }
}
