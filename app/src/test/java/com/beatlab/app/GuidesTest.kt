package com.beatlab.app

import com.beatlab.app.learn.GuideContext
import com.beatlab.app.learn.Guides
import com.beatlab.app.model.Pattern
import com.beatlab.app.model.Project
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidesTest {
    private fun ctx(project: Project = Project(id = "p", name = "n"), session: Set<String> = emptySet(), pads: Set<Int> = emptySet(), playing: Boolean = false) =
        GuideContext(project, 0, playing, false, false, 0, false, false, session, pads)

    private fun withSteps(track: Int, steps: List<Int>, base: Project = Project(id = "p", name = "n")): Project {
        val pat = steps.fold(base.patterns[0]) { acc, s -> acc.with(track, s, 110) }
        return base.copy(patterns = listOf(pat, Pattern(), Pattern()))
    }

    @Test fun stepCounts() {
        assertEquals(10, Guides.sequencer.size)
        assertEquals(9, Guides.pads.size)
    }

    @Test fun kickTaskNeedsAllFourBeats() {
        val kick = Guides.sequencer[2]
        assertFalse(kick.done(ctx()))
        assertFalse(kick.done(ctx(withSteps(0, listOf(0, 4, 8)))))
        assertTrue(kick.done(ctx(withSteps(0, listOf(0, 4, 8, 12)))))
    }

    @Test fun hatTaskNeedsBothPages() {
        val hat = Guides.sequencer[5]
        assertFalse(hat.done(ctx(withSteps(2, listOf(0, 2, 4, 6)))))
        assertTrue(hat.done(ctx(withSteps(2, (0 until 16 step 2).toList()))))
    }

    @Test fun playAndSessionTasks() {
        assertTrue(Guides.sequencer[3].done(ctx(playing = true)))
        assertFalse(Guides.sequencer[6].done(ctx()))
        assertTrue(Guides.sequencer[6].done(ctx(session = setOf("velocity"))))
        assertFalse(Guides.pads[0].done(ctx(pads = setOf(0, 1))))
        assertTrue(Guides.pads[0].done(ctx(pads = setOf(0, 1, 2))))
        assertTrue(Guides.pads[4].done(ctx(session = setOf("pad_record"))))
    }
}
