package com.beatlab.app.model

import kotlinx.serialization.Serializable

enum class Course { BEGINNER, INTERMEDIATE, ADVANCED }

@Serializable
data class MissionTrack(
    val sound: Int,
    /** 0-based steps (0..7) that must be on */
    val target: List<Int>,
)

@Serializable
data class Condition(
    /** e.g. "export", "song_bars:4", "bpm_min:130", "swing:0.55:0.65" */
    val id: String,
    val label: String,
)

@Serializable
data class Mission(
    val id: String,
    val course: Int,
    val order: Int,
    val title: String,
    val desc: String,
    val coach: String,
    val hint: String,
    /** "pattern" = fill the guide grid, "bpm" = listen at given tempos, "studio" = conditions met in the studio */
    val type: String,
    val boss: Boolean = false,
    val xp: Int = 120,
    val bpm: Float = 90f,
    val tracks: List<MissionTrack> = emptyList(),
    val tempos: List<Int> = emptyList(),
    val conditions: List<Condition> = emptyList(),
    val badge: String? = null,
) {
    val courseEnum: Course get() = Course.entries[course]
}

@Serializable
data class MissionCatalog(val missions: List<Mission>)

@Serializable
data class MissionResult(val stars: Int, val bestSeconds: Int, val accuracy: Int)

@Serializable
data class LearnerProgress(
    val results: Map<String, MissionResult> = emptyMap(),
    val xp: Int = 0,
    val streakDays: Int = 0,
    /** epoch day of the last completed mission */
    val lastActiveDay: Long = -1,
    val tutorialDone: Boolean = false,
    /** studio actions the learner has done at least once, e.g. "export", "trim" */
    val actions: Set<String> = emptySet(),
    val badges: List<String> = emptyList(),
    /** hands-on studio guides finished, e.g. "seq", "pads" */
    val guides: Set<String> = emptySet(),
)
