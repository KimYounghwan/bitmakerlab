package com.beatlab.app.learn

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.beatlab.app.BeatlabApplication
import com.beatlab.app.model.LearnerProgress
import com.beatlab.app.model.MISSION_PATTERN_SLOT
import com.beatlab.app.model.Mission
import com.beatlab.app.model.Pattern
import com.beatlab.app.model.Project
import com.beatlab.app.model.STEP_COUNT
import com.beatlab.app.model.TRACK_COUNT
import com.beatlab.app.model.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MissionStatus { DONE, CURRENT, LOCKED }

data class MissionSession(
    val mission: Mission,
    val grid: List<List<Boolean>>,
    val mistakes: Int = 0,
    val hintUsed: Boolean = false,
    val hintVisible: Boolean = false,
    val startedAt: Long = System.currentTimeMillis(),
    val playing: Boolean = false,
    val tempo: Int = 0,
    val heardTempos: Set<Int> = emptySet(),
)

data class ClearResult(val mission: Mission, val stars: Int, val xpGained: Int, val accuracy: Int, val seconds: Int)

class LearnViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as BeatlabApplication).container
    private val missions = container.missions
    private val progressRepo = container.progress
    private val engine = container.engine

    val progress: StateFlow<LearnerProgress> = progressRepo.progress
    val allMissions: List<Mission> get() = missions.missions

    private val _course = MutableStateFlow(0)
    val course: StateFlow<Int> = _course.asStateFlow()

    private val _session = MutableStateFlow<MissionSession?>(null)
    val session: StateFlow<MissionSession?> = _session.asStateFlow()

    private val _lastClear = MutableStateFlow<ClearResult?>(null)
    val lastClear: StateFlow<ClearResult?> = _lastClear.asStateFlow()

    /** Live status of studio conditions for the open mission. */
    val conditions: StateFlow<List<Boolean>> = combine(_session, container.currentProject, progressRepo.progress) { s, p, pr ->
        s?.mission?.conditions?.map { MissionEvaluator.conditionMet(it.id, p, pr.actions) } ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var tempoJob: Job? = null

    fun selectCourse(c: Int) { _course.value = c }

    fun streak(): Int = progressRepo.visibleStreak()

    fun courseUnlocked(course: Int): Boolean {
        if (course == 0) return true
        val boss = missions.course(course - 1).lastOrNull() ?: return true
        return progress.value.results.containsKey(boss.id)
    }

    fun status(m: Mission): MissionStatus {
        val p = progress.value
        if (p.results.containsKey(m.id)) return MissionStatus.DONE
        if (!courseUnlocked(m.course)) return MissionStatus.LOCKED
        val list = missions.course(m.course)
        val idx = list.indexOfFirst { it.id == m.id }
        val prevDone = idx <= 0 || p.results.containsKey(list[idx - 1].id)
        return if (prevDone) MissionStatus.CURRENT else MissionStatus.LOCKED
    }

    /** The mission to suggest next (first one not yet cleared and unlocked). */
    fun nextMission(): Mission? = missions.missions.firstOrNull { status(it) == MissionStatus.CURRENT }

    fun mission(id: String): Mission? = missions.byId(id)

    // ---- session ---------------------------------------------------------------------

    fun start(id: String) {
        val m = missions.byId(id) ?: return
        stopPreview()
        val prefilled = m.type == "bpm"
        val grid = m.tracks.map { t -> List(MISSION_STEPS) { s -> prefilled && s in t.target } }
        _session.value = MissionSession(mission = m, grid = grid, tempo = m.tempos.firstOrNull() ?: m.bpm.toInt())
        loadPreview()
    }

    fun toggle(row: Int, step: Int) {
        val s = _session.value ?: return
        if (s.mission.type != "pattern") return
        val on = !s.grid[row][step]
        val wrongHit = on && step !in s.mission.tracks[row].target
        val grid = s.grid.mapIndexed { r, line -> if (r != row) line else line.mapIndexed { i, v -> if (i == step) on else v } }
        _session.value = s.copy(grid = grid, mistakes = s.mistakes + if (wrongHit) 1 else 0)
        if (on) engine.pad(s.mission.tracks[row].sound)
        loadPreview()
    }

    fun showHint() {
        _session.update { it?.copy(hintUsed = true, hintVisible = !it.hintVisible) }
    }

    fun result(): MissionEvaluator.PatternResult? {
        val s = _session.value ?: return null
        return MissionEvaluator.evaluate(s.mission, s.grid)
    }

    fun canComplete(): Boolean {
        val s = _session.value ?: return false
        return when (s.mission.type) {
            "pattern" -> result()?.cleared == true
            "bpm" -> s.mission.tempos.all { it in s.heardTempos }
            else -> conditions.value.isNotEmpty() && conditions.value.all { it }
        }
    }

    // ---- preview playback (engine pattern slot 3) ------------------------------------

    private fun loadPreview() {
        val s = _session.value ?: return
        val steps = List(TRACK_COUNT) { t ->
            List(STEP_COUNT) { i -> if (t < s.grid.size && s.grid[t][i % MISSION_STEPS]) 110 else 0 }
        }
        engine.loadPattern(MISSION_PATTERN_SLOT, Pattern(steps))
    }

    fun togglePreview() {
        val s = _session.value ?: return
        if (s.playing) { stopPreview(); return }
        s.mission.tracks.forEachIndexed { i, t -> engine.loadTrack(i, Track(sound = t.sound)) }
        for (i in s.mission.tracks.size until TRACK_COUNT) engine.loadTrack(i, Track(sound = 0, mute = true))
        loadPreview()
        engine.setSongMode(false)
        engine.setEditPattern(MISSION_PATTERN_SLOT)
        engine.setSwing(0.5f)
        engine.setBpm(if (s.mission.type == "bpm") s.tempo.toFloat() else s.mission.bpm)
        engine.setPlaying(true)
        _session.value = s.copy(playing = true)
        if (s.mission.type == "bpm") markTempoAfterDelay(s.tempo)
    }

    fun setTempo(t: Int) {
        val s = _session.value ?: return
        _session.value = s.copy(tempo = t)
        engine.setBpm(t.toFloat())
        if (s.playing) markTempoAfterDelay(t)
    }

    /** A tempo counts as heard after three seconds of playback. */
    private fun markTempoAfterDelay(t: Int) {
        tempoJob?.cancel()
        tempoJob = viewModelScope.launch {
            delay(3000)
            _session.update { s -> if (s != null && s.playing && s.tempo == t) s.copy(heardTempos = s.heardTempos + t) else s }
        }
    }

    fun stopPreview() {
        tempoJob?.cancel()
        engine.setPlaying(false)
        _session.update { it?.copy(playing = false) }
    }

    fun complete(): ClearResult? {
        val s = _session.value ?: return null
        if (!canComplete()) return null
        stopPreview()
        val seconds = ((System.currentTimeMillis() - s.startedAt) / 1000).toInt()
        val total = s.mission.tracks.sumOf { it.target.size }.coerceAtLeast(1)
        val accuracy = if (s.mission.type == "pattern") MissionEvaluator.accuracy(s.mistakes, total) else 100
        val stars = MissionEvaluator.stars(s.mistakes, s.hintUsed)
        val xp = progressRepo.complete(s.mission, stars, seconds, accuracy)
        val r = ClearResult(s.mission, stars, xp, accuracy, seconds)
        _lastClear.value = r
        return r
    }

    /** Turns the cleared pattern into a new studio project. */
    fun missionAsProject(name: String): Project? {
        val s = _session.value ?: return null
        val tracks = Project.DEFAULT_TRACK_SOUNDS.toMutableList()
        val steps = MutableList(TRACK_COUNT) { MutableList(STEP_COUNT) { 0 } }
        s.mission.tracks.forEachIndexed { i, mt ->
            tracks[i] = mt.sound
            for (step in 0 until STEP_COUNT) if (s.grid[i][step % MISSION_STEPS]) steps[i][step] = 110
        }
        return Project(
            id = java.util.UUID.randomUUID().toString(), name = name, bpm = s.mission.bpm,
            tracks = tracks.map { Track(sound = it) },
            patterns = listOf(Pattern(steps), Pattern(), Pattern()),
        )
    }

    fun setTutorialDone() = progressRepo.setTutorialDone()

    override fun onCleared() {
        stopPreview()
        super.onCleared()
    }
}
