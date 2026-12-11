package com.beatlab.app.learn

import com.beatlab.app.R
import com.beatlab.app.model.Project

/** Hands-on guides that teach the studio tools inside the real studio screens. */
enum class GuideKind(val id: String, val tab: Int) {
    SEQUENCER("seq", 0),
    PADS("pads", 1);

    companion object {
        fun fromId(id: String?): GuideKind? = entries.firstOrNull { it.id == id }
    }
}

/** Screen areas a guide step can point at. */
enum class GuideTarget { NONE, TRANSPORT, PLAY, BEAT_HEADER, PAGES, GRID, LABELS, SETTINGS, TABS, BANKS, PADS, TOGGLES, SAMPLE }

/** What a guide step can see to decide whether its task is done. */
data class GuideContext(
    val project: Project,
    val editPattern: Int,
    val playing: Boolean,
    val recording: Boolean,
    val metronome: Boolean,
    val bank: Int,
    val noteRepeat: Boolean,
    val sixteenLevels: Boolean,
    /** actions done since the guide started, e.g. "velocity", "pad_record" */
    val session: Set<String>,
    /** distinct pads hit since the guide started */
    val padsHit: Set<Int>,
)

data class GuideStep(
    val title: Int,
    val body: Int,
    val target: GuideTarget,
    /** label of the practice task, or null for an explanation-only step */
    val task: Int? = null,
    val done: (GuideContext) -> Boolean = { true },
)

object Guides {
    private const val KICK = 0
    private const val SNARE = 1
    private const val HAT = 2

    /** Steps (0-based) that are on for the track playing [sound] in the pattern being edited. */
    private fun GuideContext.hasSteps(sound: Int, steps: List<Int>): Boolean {
        val track = project.tracks.indexOfFirst { it.sound == sound }
        if (track < 0) return false
        val pattern = project.patterns[editPattern]
        return steps.all { pattern.velocity(track, it) > 0 }
    }

    val sequencer: List<GuideStep> = listOf(
        GuideStep(R.string.g_seq1_title, R.string.g_seq1_body, GuideTarget.GRID),
        GuideStep(R.string.g_seq2_title, R.string.g_seq2_body, GuideTarget.BEAT_HEADER),
        GuideStep(R.string.g_seq3_title, R.string.g_seq3_body, GuideTarget.GRID, R.string.g_seq3_task) {
            it.hasSteps(KICK, listOf(0, 4, 8, 12))
        },
        GuideStep(R.string.g_seq4_title, R.string.g_seq4_body, GuideTarget.PLAY, R.string.g_seq4_task) { it.playing },
        GuideStep(R.string.g_seq5_title, R.string.g_seq5_body, GuideTarget.GRID, R.string.g_seq5_task) {
            it.hasSteps(SNARE, listOf(4, 12))
        },
        GuideStep(R.string.g_seq6_title, R.string.g_seq6_body, GuideTarget.PAGES, R.string.g_seq6_task) {
            it.hasSteps(HAT, (0 until 16 step 2).toList())
        },
        GuideStep(R.string.g_seq7_title, R.string.g_seq7_body, GuideTarget.GRID, R.string.g_seq7_task) { "velocity" in it.session },
        GuideStep(R.string.g_seq8_title, R.string.g_seq8_body, GuideTarget.SETTINGS, R.string.g_seq8_task) { it.project.swing >= 0.54f },
        GuideStep(R.string.g_seq9_title, R.string.g_seq9_body, GuideTarget.TRANSPORT, R.string.g_seq9_task) {
            it.project.bpm.toInt() != 90 || "bpm" in it.session
        },
        GuideStep(R.string.g_seq10_title, R.string.g_seq10_body, GuideTarget.TABS),
    )

    val pads: List<GuideStep> = listOf(
        GuideStep(R.string.g_pad1_title, R.string.g_pad1_body, GuideTarget.PADS, R.string.g_pad1_task) { it.padsHit.size >= 3 },
        GuideStep(R.string.g_pad2_title, R.string.g_pad2_body, GuideTarget.BANKS, R.string.g_pad2_task) { it.bank != 0 },
        GuideStep(R.string.g_pad3_title, R.string.g_pad3_body, GuideTarget.TOGGLES, R.string.g_pad3_task) { "note_repeat_hit" in it.session },
        GuideStep(R.string.g_pad4_title, R.string.g_pad4_body, GuideTarget.TRANSPORT, R.string.g_pad4_task) { !it.noteRepeat && it.metronome },
        GuideStep(R.string.g_pad5_title, R.string.g_pad5_body, GuideTarget.TRANSPORT, R.string.g_pad5_task) { "pad_record" in it.session },
        GuideStep(R.string.g_pad6_title, R.string.g_pad6_body, GuideTarget.TOGGLES, R.string.g_pad6_task) { !it.recording },
        GuideStep(R.string.g_pad7_title, R.string.g_pad7_body, GuideTarget.TOGGLES, R.string.g_pad7_task) { "level_hit" in it.session },
        GuideStep(R.string.g_pad8_title, R.string.g_pad8_body, GuideTarget.SAMPLE, R.string.g_pad8_task) {
            "trim" in it.session || "reverse" in it.session
        },
        GuideStep(R.string.g_pad9_title, R.string.g_pad9_body, GuideTarget.TABS),
    )

    fun steps(kind: GuideKind): List<GuideStep> = when (kind) {
        GuideKind.SEQUENCER -> sequencer
        GuideKind.PADS -> pads
    }
}
