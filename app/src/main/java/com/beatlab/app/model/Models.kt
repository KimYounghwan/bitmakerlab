package com.beatlab.app.model

import kotlinx.serialization.Serializable

const val TRACK_COUNT = 6
const val STEP_COUNT = 16
const val PATTERN_COUNT = 3   // A, B, C (engine slot 3 is reserved for mission previews)
const val SONG_BARS = 16
const val SOUND_COUNT = 16
const val MISSION_PATTERN_SLOT = 3

@Serializable
data class Track(
    val sound: Int,
    val volume: Float = 0.8f,
    val pan: Float = 0f,
    val pitch: Float = 0f,
    val decay: Float = 1f,
    val lowCut: Float = 0f,
    val drive: Float = 0f,
    val reverb: Float = 0f,
    val mute: Boolean = false,
    val solo: Boolean = false,
)

@Serializable
data class Pattern(
    /** steps[track][step] = velocity 0..127 (0 = off) */
    val steps: List<List<Int>> = List(TRACK_COUNT) { List(STEP_COUNT) { 0 } },
) {
    fun velocity(track: Int, step: Int): Int = steps[track][step]
    fun with(track: Int, step: Int, velocity: Int): Pattern =
        copy(steps = steps.mapIndexed { t, row -> if (t != track) row else row.mapIndexed { s, v -> if (s == step) velocity else v } })
    fun isEmpty(): Boolean = steps.all { row -> row.all { it == 0 } }
}

@Serializable
data class SoundEdit(
    /** What the pad slot plays: null = its own built-in sound, "builtin:<n>" = built-in sound n, else a user sound id. */
    val source: String? = null,
    val trimStart: Float = 0f,
    val trimEnd: Float = 1f,
    val gainDb: Float = 0f,
    val reversed: Boolean = false,
)

@Serializable
data class Project(
    val id: String,
    val name: String,
    val bpm: Float = 90f,
    val swing: Float = 0.5f,
    val key: String = "Am",
    val tracks: List<Track> = DEFAULT_TRACK_SOUNDS.map { Track(sound = it) },
    val patterns: List<Pattern> = List(PATTERN_COUNT) { Pattern() },
    /** pattern index per bar, -1 = empty */
    val song: List<Int> = List(SONG_BARS) { -1 },
    val sounds: List<SoundEdit> = List(SOUND_COUNT) { SoundEdit() },
    val masterVolume: Float = 0.9f,
    val compressor: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val songLength: Int get() = song.indexOfLast { it >= 0 } + 1

    /** Length in bars that an export renders: the song if there is one, else 4 bars of pattern A. */
    val exportBars: Int get() = if (songLength > 0) songLength else 4

    fun durationSeconds(): Int = (exportBars * 4 * 60f / bpm).toInt()

    companion object {
        val DEFAULT_TRACK_SOUNDS = listOf(0, 1, 2, 3, 4, 6) // kick, snare, closed hat, open hat, clap, 808
    }
}

/** A sound the user imported from a file (stored decoded, mono). */
@Serializable
data class UserSound(
    val id: String,
    val name: String,
    val sampleRate: Int,
    val frames: Int,
    val addedAt: Long = System.currentTimeMillis(),
) {
    val seconds: Float get() = frames.toFloat() / sampleRate
}

const val BUILTIN_PREFIX = "builtin:"

@Serializable
data class ProjectSummary(val id: String, val name: String, val bpm: Float, val key: String, val seconds: Int, val updatedAt: Long)

enum class Genre(val bpm: Float, val key: String) { HIPHOP(90f, "Am"), TRAP(140f, "Cm"), LOFI(80f, "F"), HOUSE(124f, "Gm") }

/** Example patterns for the genre templates on the home screen. */
object Templates {
    private fun parse(rows: List<String>): Pattern = Pattern(
        rows.map { row -> row.map { c -> when (c) { 'X' -> 120; 'x' -> 90; 'o' -> 60; else -> 0 } } },
    )

    fun pattern(genre: Genre): Pattern = when (genre) {
        Genre.HIPHOP -> parse(listOf(
            "X.....x...X.....", "....X.......X...", "x.x.x.x.x.x.x.x.",
            ".......o........", "............x...", "X.........x.....",
        ))
        Genre.TRAP -> parse(listOf(
            "X.......X..x....", "........X.......", "xxxxxxxxxoxoxxxx",
            "................", "........X.......", "X......x..X.....",
        ))
        Genre.LOFI -> parse(listOf(
            "X......x..X.....", "....X.......X...", "x.o.x.o.x.o.x.o.",
            "..............o.", "................", "X.........o.....",
        ))
        Genre.HOUSE -> parse(listOf(
            "X...X...X...X...", "....X.......X...", "..x...x...x...x.",
            "..o...o...o...o.", "....x.......x...", "X..o..X..o..X...",
        ))
    }
}
