package com.beatlab.app.learn

import com.beatlab.app.model.Mission
import com.beatlab.app.model.Project

const val MISSION_STEPS = 8

/** Pure mission logic, kept free of Android so it can be unit tested. */
object MissionEvaluator {

    data class PatternResult(val correct: Int, val total: Int, val wrong: Int, val rowsOk: List<Boolean>) {
        val cleared: Boolean get() = correct == total && wrong == 0
        val remaining: Int get() = total - correct
    }

    fun evaluate(mission: Mission, grid: List<List<Boolean>>): PatternResult {
        var correct = 0
        var total = 0
        var wrong = 0
        val rowsOk = mission.tracks.mapIndexed { r, mt ->
            var ok = true
            for (s in 0 until MISSION_STEPS) {
                val want = s in mt.target
                val on = grid.getOrNull(r)?.getOrNull(s) ?: false
                if (want) total++
                if (want && on) correct++
                if (!want && on) wrong++
                if (want != on) ok = false
            }
            ok
        }
        return PatternResult(correct, total, wrong, rowsOk)
    }

    /** 3 stars: no mistakes and no hint. 2: up to three penalties. 1: anything else that passes. */
    fun stars(mistakes: Int, hintUsed: Boolean): Int {
        val penalty = mistakes + if (hintUsed) 1 else 0
        return when {
            penalty == 0 -> 3
            penalty <= 3 -> 2
            else -> 1
        }
    }

    fun accuracy(mistakes: Int, total: Int): Int =
        if (total <= 0) 100 else (100 * total / (total + mistakes)).coerceIn(0, 100)

    /** Studio conditions, e.g. "song_bars:8", checked against the current project and the recorded actions. */
    fun conditionMet(id: String, project: Project?, actions: Set<String>): Boolean {
        val parts = id.split(':')
        val name = parts[0]
        val arg1 = parts.getOrNull(1)
        val arg2 = parts.getOrNull(2)
        if (project == null) return name in actions
        return when (name) {
            "song_bars" -> project.songLength >= (arg1?.toIntOrNull() ?: 1) &&
                (0 until project.songLength).count { project.song[it] >= 0 } >= (arg1?.toIntOrNull() ?: 1)
            "song_patterns" -> project.song.filter { it >= 0 }.distinct().size >= (arg1?.toIntOrNull() ?: 1)
            "pattern_count" -> project.patterns.count { !it.isEmpty() } >= (arg1?.toIntOrNull() ?: 1)
            "steps_min" -> project.patterns.maxOf { p -> p.steps.sumOf { row -> row.count { it > 0 } } } >= (arg1?.toIntOrNull() ?: 1)
            "steps_track" -> {
                val t = arg1?.toIntOrNull() ?: 0
                val n = arg2?.toIntOrNull() ?: 1
                project.patterns.any { p -> p.steps.getOrNull(t)?.count { it > 0 } ?: 0 >= n }
            }
            "swing" -> {
                val lo = arg1?.toFloatOrNull() ?: 0.55f
                val hi = arg2?.toFloatOrNull() ?: 0.75f
                project.swing in (lo - 0.001f)..(hi + 0.001f)
            }
            "bpm_min" -> project.bpm >= (arg1?.toFloatOrNull() ?: 0f)
            "pitch_808" -> project.tracks.any { (it.sound == 6 || it.sound == 7) && it.pitch != 0f }
            "reverb" -> project.tracks.any { it.reverb > 0.05f }
            "lowcut" -> project.tracks.any { it.lowCut > 0f }
            "lowcut_high" -> project.tracks.any { it.lowCut >= (arg1?.toFloatOrNull() ?: 400f) }
            "drive" -> project.tracks.any { it.drive > 0.05f }
            else -> name in actions  // export, share, play, velocity, trim, reverse, gain, volume, ...
        }
    }
}
