package com.beatlab.app.data

import android.content.Context
import com.beatlab.app.model.LearnerProgress
import com.beatlab.app.model.Mission
import com.beatlab.app.model.MissionCatalog
import com.beatlab.app.model.Project
import com.beatlab.app.model.ProjectSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** Projects are stored one JSON file each under files/projects. */
class ProjectRepository(context: Context) {
    private val dir = File(context.filesDir, "projects").apply { mkdirs() }
    private val _projects = MutableStateFlow<List<ProjectSummary>>(emptyList())
    val projects: StateFlow<List<ProjectSummary>> = _projects.asStateFlow()
    private val lock = Mutex()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _projects.value = dir.listFiles { f -> f.extension == "json" }.orEmpty()
            .mapNotNull { runCatching { AppJson.decodeFromString<Project>(it.readText()) }.getOrNull() }
            .sortedByDescending { it.updatedAt }
            .map { ProjectSummary(it.id, it.name, it.bpm, it.key, it.durationSeconds(), it.updatedAt) }
    }

    suspend fun load(id: String): Project? = withContext(Dispatchers.IO) {
        val f = File(dir, "$id.json")
        if (!f.exists()) null else runCatching { AppJson.decodeFromString<Project>(f.readText()) }.getOrNull()
    }

    suspend fun save(project: Project) = withContext(Dispatchers.IO) {
        lock.withLock {
            val tmp = File(dir, "${project.id}.json.tmp")
            tmp.writeText(AppJson.encodeToString(Project.serializer(), project))
            tmp.renameTo(File(dir, "${project.id}.json"))
        }
        refresh()
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        File(dir, "$id.json").delete()
        refresh()
    }
}

/** Mission definitions shipped in assets/missions/missions.json. */
class MissionRepository(private val context: Context) {
    val missions: List<Mission> by lazy {
        val text = context.assets.open("missions/missions.json").bufferedReader().use { it.readText() }
        AppJson.decodeFromString<MissionCatalog>(text).missions.sortedWith(compareBy({ it.course }, { it.order }))
    }

    fun byId(id: String): Mission? = missions.firstOrNull { it.id == id }
    fun course(course: Int): List<Mission> = missions.filter { it.course == course }
}

/** XP, stars, streak, tutorial flag and studio actions, in one small JSON file. */
class ProgressRepository(context: Context) {
    private val file = File(context.filesDir, "progress.json")
    private val _progress = MutableStateFlow(
        runCatching { AppJson.decodeFromString<LearnerProgress>(file.readText()) }.getOrDefault(LearnerProgress()),
    )
    val progress: StateFlow<LearnerProgress> = _progress.asStateFlow()

    private fun persist(p: LearnerProgress) {
        _progress.value = p
        runCatching { file.writeText(AppJson.encodeToString(LearnerProgress.serializer(), p)) }
    }

    fun setTutorialDone() = persist(_progress.value.copy(tutorialDone = true))

    fun setGuideDone(id: String) {
        val p = _progress.value
        if (id !in p.guides) persist(p.copy(guides = p.guides + id))
    }

    fun recordAction(action: String) {
        val p = _progress.value
        if (action !in p.actions) persist(p.copy(actions = p.actions + action))
    }

    /** Saves a result and returns the XP actually gained (replays only pay for extra stars). */
    fun complete(mission: Mission, stars: Int, seconds: Int, accuracy: Int): Int {
        val p = _progress.value
        val old = p.results[mission.id]
        val gained = if (old == null) mission.xp else ((stars - old.stars).coerceAtLeast(0) * mission.xp / 3)
        val best = if (old == null || stars > old.stars) {
            com.beatlab.app.model.MissionResult(stars, seconds, accuracy)
        } else {
            old.copy(bestSeconds = minOf(old.bestSeconds, seconds))
        }
        val today = LocalDate.now().toEpochDay()
        val streak = when (p.lastActiveDay) {
            today -> p.streakDays
            today - 1 -> p.streakDays + 1
            else -> 1
        }
        val badges = if (mission.badge != null && mission.badge !in p.badges) p.badges + mission.badge else p.badges
        persist(p.copy(results = p.results + (mission.id to best), xp = p.xp + gained, streakDays = streak, lastActiveDay = today, badges = badges))
        return gained
    }

    /** Streak shown today: it breaks if yesterday was missed. */
    fun visibleStreak(): Int {
        val p = _progress.value
        val today = LocalDate.now().toEpochDay()
        return if (p.lastActiveDay >= today - 1) p.streakDays else 0
    }
}
