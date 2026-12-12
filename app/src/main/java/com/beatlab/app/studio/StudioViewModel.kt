package com.beatlab.app.studio

import android.app.Application
import android.content.Intent
import android.net.Uri
import com.beatlab.app.audio.AudioDecoder
import com.beatlab.app.model.BUILTIN_PREFIX
import com.beatlab.app.model.SOUND_COUNT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.beatlab.app.BeatlabApplication
import com.beatlab.app.R
import com.beatlab.app.audio.ExportFormat
import com.beatlab.app.audio.Exporter
import com.beatlab.app.learn.GuideContext
import com.beatlab.app.learn.GuideKind
import com.beatlab.app.learn.Guides
import com.beatlab.app.model.Genre
import com.beatlab.app.model.PATTERN_COUNT
import com.beatlab.app.model.Pattern
import com.beatlab.app.model.Project
import com.beatlab.app.model.STEP_COUNT
import com.beatlab.app.model.SoundEdit
import com.beatlab.app.model.Templates
import com.beatlab.app.model.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

data class StudioState(
    val project: Project? = null,
    val editPattern: Int = 0,
    val selectedTrack: Int = 0,
    val page: Int = 0,
    val playing: Boolean = false,
    val metronome: Boolean = false,
    val recording: Boolean = false,
    val songMode: Boolean = false,
    val selectedPad: Int = 0,
    val bank: Int = 0,
    val noteRepeat: Boolean = false,
    val quantize: Boolean = true,
    val sixteenLevels: Boolean = false,
    val exportFormat: ExportFormat = ExportFormat.WAV,
    val stems: Boolean = false,
    val exporting: Boolean = false,
    val lastExport: Exporter.Result? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** Selected pattern in the arrange palette (-1 = eraser). */
    val arrangeBrush: Int = 0,
    /** A sound file is being decoded. */
    val importing: Boolean = false,
    /** Hands-on guide currently open, if any. */
    val guide: GuideKind? = null,
    val guideStep: Int = 0,
    /** Actions and pad hits since the guide started (guide tasks check these). */
    val session: Set<String> = emptySet(),
    val padsHit: Set<Int> = emptySet(),
)

class StudioViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as BeatlabApplication).container
    private val engine = container.engine
    private val repo = container.projects
    private val progress = container.progress
    private val library = container.library
    val librarySounds = library.sounds
    private val exporter = Exporter(app, engine)

    private val _state = MutableStateFlow(StudioState())
    val state: StateFlow<StudioState> = _state.asStateFlow()

    /** One-off messages for a snackbar. */
    private val _messages = MutableStateFlow<String?>(null)
    val messages: StateFlow<String?> = _messages.asStateFlow()

    private val undo = ArrayDeque<Project>()
    private val redo = ArrayDeque<Project>()
    private var lastUndoKey: String? = null
    private var lastUndoAt = 0L
    private var saveJob: Job? = null

    val trackNames: List<String> get() = getApplication<Application>().resources.getStringArray(R.array.sound_names).toList()

    init {
        engine.start()
        viewModelScope.launch { repo.refresh() }
    }

    // ---- project lifecycle -------------------------------------------------------------

    fun newProject(genre: Genre?) {
        val app = getApplication<Application>()
        val count = repo.projects.value.size + 1
        val name = if (genre == null) app.getString(R.string.new_project_name, count)
        else app.getString(R.string.template_project_name, app.resources.getStringArray(R.array.genre_names)[genre.ordinal], count)
        var p = Project(id = UUID.randomUUID().toString(), name = name)
        if (genre != null) {
            p = p.copy(bpm = genre.bpm, key = genre.key, patterns = listOf(Templates.pattern(genre), Pattern(), Pattern()),
                swing = if (genre == Genre.LOFI || genre == Genre.HIPHOP) 0.56f else 0.5f)
        }
        setProject(p)
        save()
    }

    fun openProject(id: String) {
        viewModelScope.launch {
            val p = repo.load(id) ?: return@launch
            setProject(p)
        }
    }

    fun projectsFlow() = repo.projects

    fun audition(sound: Int) = engine.pad(sound)

    fun currentStep(): Int = engine.currentStep()
    fun currentBar(): Int = engine.currentBar()
    fun meters(out: FloatArray) = engine.meters(out)

    fun adoptProject(p: Project) {
        setProject(p)
        save()
    }

    fun ensureProject() {
        if (_state.value.project == null) newProject(null)
    }

    fun deleteProject(id: String) {
        viewModelScope.launch { repo.delete(id) }
    }

    private fun setProject(p: Project) {
        undo.clear(); redo.clear()
        stop()
        _state.update { it.copy(project = p, editPattern = 0, page = 0, songMode = false, lastExport = null, canUndo = false, canRedo = false) }
        container.currentProject.value = p
        engine.setSongMode(false)
        engine.loadProject(p, 0)
        applySlots(p)
    }

    /** Studio screens call this when shown: a mission preview may have changed the engine. */
    fun syncEngine() {
        val s = _state.value
        val p = s.project ?: return
        engine.loadProject(p, s.editPattern)
        engine.setSongMode(s.songMode)
        engine.setMetronome(s.metronome)
        applySlots(p)
    }

    private fun edit(undoKey: String? = null, change: (Project) -> Project) {
        val old = _state.value.project ?: return
        val now = System.currentTimeMillis()
        val coalesce = undoKey != null && undoKey == lastUndoKey && now - lastUndoAt < 1200
        if (!coalesce) {
            undo.addLast(old)
            if (undo.size > 50) undo.removeFirst()
            redo.clear()
        }
        lastUndoKey = undoKey
        lastUndoAt = now
        val new = change(old).copy(updatedAt = now)
        _state.update { it.copy(project = new, canUndo = undo.isNotEmpty(), canRedo = false) }
        container.currentProject.value = new
        scheduleSave()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            save()
        }
    }

    private fun save() {
        val p = _state.value.project ?: return
        viewModelScope.launch { repo.save(p) }
    }

    fun undo() {
        val cur = _state.value.project ?: return
        val prev = undo.removeLastOrNull() ?: return
        redo.addLast(cur)
        applySnapshot(prev)
    }

    fun redo() {
        val cur = _state.value.project ?: return
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(cur)
        applySnapshot(next)
    }

    private fun applySnapshot(p: Project) {
        lastUndoKey = null
        _state.update { it.copy(project = p, canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }
        container.currentProject.value = p
        engine.loadProject(p, _state.value.editPattern)
        applySlots(p)
        scheduleSave()
    }

    // ---- hands-on guides ---------------------------------------------------------------

    fun startGuide(kind: GuideKind) {
        val s = _state.value
        val p = s.project
        // The sequencer guide needs an empty pattern so its tasks start from scratch.
        if (kind == GuideKind.SEQUENCER && (p == null || !p.patterns[s.editPattern].isEmpty())) {
            setProject(Project(id = UUID.randomUUID().toString(), name = getApplication<Application>().getString(R.string.guide_project_name)))
            save()
        } else if (p == null) {
            newProject(null)
        }
        _state.update { it.copy(guide = kind, guideStep = 0, session = emptySet(), padsHit = emptySet()) }
    }

    fun guideNext() {
        val s = _state.value
        val kind = s.guide ?: return
        if (s.guideStep >= Guides.steps(kind).lastIndex) finishGuide() else _state.update { it.copy(guideStep = it.guideStep + 1) }
    }

    fun guidePrev() = _state.update { it.copy(guideStep = (it.guideStep - 1).coerceAtLeast(0)) }

    fun closeGuide() = _state.update { it.copy(guide = null) }

    fun finishGuide() {
        val kind = _state.value.guide ?: return
        progress.setGuideDone(kind.id)
        _state.update { it.copy(guide = null) }
    }

    fun guideContext(): GuideContext? {
        val s = _state.value
        val p = s.project ?: return null
        return GuideContext(p, s.editPattern, s.playing, s.recording, s.metronome, s.bank, s.noteRepeat, s.sixteenLevels, s.session, s.padsHit)
    }

    /** Records an action for missions (persistent) and for the open guide (this session). */
    private fun mark(action: String) {
        progress.recordAction(action)
        _state.update { if (action in it.session) it else it.copy(session = it.session + action) }
    }

    // ---- transport -------------------------------------------------------------------

    fun togglePlay() {
        val playing = !_state.value.playing
        _state.update { it.copy(playing = playing) }
        engine.setPlaying(playing)
        if (playing) progress.recordAction("play")
    }

    fun stop() {
        _state.update { it.copy(playing = false, recording = false) }
        engine.setPlaying(false)
    }

    fun toggleRecord() {
        val rec = !_state.value.recording
        _state.update { it.copy(recording = rec) }
        if (rec && !_state.value.playing) togglePlay()
    }

    fun toggleMetronome() {
        val on = !_state.value.metronome
        _state.update { it.copy(metronome = on) }
        engine.setMetronome(on)
    }

    fun setBpm(bpm: Float) {
        val v = bpm.coerceIn(40f, 200f).roundToInt().toFloat()
        edit("bpm") { it.copy(bpm = v) }
        engine.setBpm(v)
        mark("bpm")
    }

    fun setSwing(swing: Float) {
        val v = swing.coerceIn(0.5f, 0.75f)
        edit("swing") { it.copy(swing = v) }
        engine.setSwing(v)
    }

    fun setSongMode(on: Boolean) {
        _state.update { it.copy(songMode = on) }
        engine.setSongMode(on)
    }

    // ---- sequencer --------------------------------------------------------------------

    fun selectPattern(i: Int) {
        if (i !in 0 until PATTERN_COUNT) return
        _state.update { it.copy(editPattern = i) }
        engine.setEditPattern(i)
    }

    fun setPage(page: Int) = _state.update { it.copy(page = page.coerceIn(0, 1)) }
    fun selectTrack(t: Int) = _state.update { it.copy(selectedTrack = t) }

    fun toggleStep(track: Int, step: Int) {
        val pi = _state.value.editPattern
        val cur = _state.value.project?.patterns?.get(pi)?.velocity(track, step) ?: return
        val v = if (cur > 0) 0 else 110
        setStep(pi, track, step, v)
    }

    /** Long press cycles the velocity: strong -> medium -> soft. */
    fun cycleVelocity(track: Int, step: Int) {
        val pi = _state.value.editPattern
        val cur = _state.value.project?.patterns?.get(pi)?.velocity(track, step) ?: return
        val v = when {
            cur == 0 -> 110
            cur > 100 -> 80
            cur > 70 -> 50
            else -> 110
        }
        setStep(pi, track, step, v)
        mark("velocity")
    }

    private fun setStep(pattern: Int, track: Int, step: Int, velocity: Int) {
        edit("step:$pattern:$track:$step") { p ->
            p.copy(patterns = p.patterns.mapIndexed { i, pat -> if (i == pattern) pat.with(track, step, velocity) else pat })
        }
        engine.setStep(pattern, track, step, velocity)
    }

    fun clearPattern() {
        val pi = _state.value.editPattern
        edit { p -> p.copy(patterns = p.patterns.mapIndexed { i, pat -> if (i == pi) Pattern() else pat }) }
        engine.loadPattern(pi, Pattern())
    }

    fun copyPatternTo(target: Int) {
        val pi = _state.value.editPattern
        val src = _state.value.project?.patterns?.get(pi) ?: return
        edit { p -> p.copy(patterns = p.patterns.mapIndexed { i, pat -> if (i == target) src else pat }) }
        engine.loadPattern(target, src)
    }

    fun updateTrack(t: Int, key: String, change: (Track) -> Track) {
        edit("track:$t:$key") { p -> p.copy(tracks = p.tracks.mapIndexed { i, tr -> if (i == t) change(tr) else tr }) }
        _state.value.project?.tracks?.get(t)?.let { engine.loadTrack(t, it) }
    }

    fun setTrackVolume(t: Int, v: Float) { updateTrack(t, "vol") { it.copy(volume = v) }; progress.recordAction("volume") }
    fun setTrackPan(t: Int, v: Float) = updateTrack(t, "pan") { it.copy(pan = v) }
    fun setTrackPitch(t: Int, v: Float) = updateTrack(t, "pitch") { it.copy(pitch = v.roundToInt().toFloat()) }
    fun setTrackDecay(t: Int, v: Float) = updateTrack(t, "decay") { it.copy(decay = v) }
    fun setTrackLowCut(t: Int, hz: Float) = updateTrack(t, "lowcut") { it.copy(lowCut = hz) }
    fun setTrackDrive(t: Int, v: Float) = updateTrack(t, "drive") { it.copy(drive = v) }
    fun setTrackReverb(t: Int, v: Float) = updateTrack(t, "reverb") { it.copy(reverb = v) }
    fun toggleMute(t: Int) { updateTrack(t, "mute") { it.copy(mute = !it.mute) }; progress.recordAction("mute_or_solo") }
    fun toggleSolo(t: Int) { updateTrack(t, "solo") { it.copy(solo = !it.solo) }; progress.recordAction("mute_or_solo") }

    fun setTrackSound(t: Int, sound: Int) {
        updateTrack(t, "sound") { it.copy(sound = sound) }
        engine.pad(sound)
        progress.recordAction("sound_change")
    }

    fun setMasterVolume(v: Float) { edit("master") { it.copy(masterVolume = v) }; engine.setMasterVolume(v); progress.recordAction("master_volume") }
    fun toggleCompressor() {
        val on = !(_state.value.project?.compressor ?: true)
        edit { it.copy(compressor = on) }
        engine.setCompressor(on)
        progress.recordAction("compressor")
    }

    // ---- pads -------------------------------------------------------------------------

    private val bankPitch = floatArrayOf(0f, -3f, 3f, -7f)

    fun selectBank(b: Int) {
        _state.update { it.copy(bank = b) }
        engine.setBankPitch(bankPitch[b])
    }

    fun padDown(sound: Int, velocity: Float) {
        val s = _state.value
        // Sound first: nothing else may run between the touch and the trigger.
        if (s.noteRepeat) engine.setNoteRepeat(sound, 1) else engine.pad(sound, velocity, 0f)
        if (s.recording && s.playing) recordHit(sound, velocity)
        _state.update { it.copy(selectedPad = sound, padsHit = it.padsHit + sound) }
        if (s.noteRepeat) mark("note_repeat_hit")
    }

    fun padUp(sound: Int) {
        if (_state.value.noteRepeat) engine.setNoteRepeat(-1, 1)
    }

    private fun recordHit(sound: Int, velocity: Float) {
        val s = _state.value
        val p = s.project ?: return
        val track = p.tracks.indexOfFirst { it.sound == sound }
        if (track < 0) {
            _messages.value = getApplication<Application>().getString(R.string.record_no_track)
            return
        }
        val pos = engine.heardPosition(p.bpm)
        val step = if (s.quantize) pos.roundToInt() % STEP_COUNT else pos.toInt() % STEP_COUNT
        setStep(s.editPattern, track, step, (velocity * 127).roundToInt().coerceIn(1, 127))
        mark("pad_record")
    }

    fun toggleNoteRepeat() {
        val on = !_state.value.noteRepeat
        _state.update { it.copy(noteRepeat = on) }
        if (!on) engine.setNoteRepeat(-1, 1)
    }

    fun toggleQuantize() = _state.update { it.copy(quantize = !it.quantize) }
    fun toggleSixteenLevels() = _state.update { it.copy(sixteenLevels = !it.sixteenLevels) }

    /** 16 levels mode: every pad plays the selected sound, pitched -8..+7 semitones. */
    fun levelDown(level: Int) {
        val s = _state.value
        engine.pad(s.selectedPad, 0.9f, (level - 8).toFloat())
        mark("level_hit")
    }

    fun updateSound(sound: Int, action: String, change: (SoundEdit) -> SoundEdit) {
        edit("sound:$sound:$action") { p -> p.copy(sounds = p.sounds.mapIndexed { i, e -> if (i == sound) change(e) else e }) }
        val e = _state.value.project?.sounds?.get(sound) ?: return
        engine.setSoundParam(sound, com.beatlab.app.audio.NativeEngine.SoundParam.TRIM_START, e.trimStart)
        engine.setSoundParam(sound, com.beatlab.app.audio.NativeEngine.SoundParam.TRIM_END, e.trimEnd)
        engine.setSoundParam(sound, com.beatlab.app.audio.NativeEngine.SoundParam.GAIN_DB, e.gainDb)
        engine.setSoundParam(sound, com.beatlab.app.audio.NativeEngine.SoundParam.REVERSE, if (e.reversed) 1f else 0f)
        mark(action)
    }

    fun peaks(sound: Int, bins: Int): FloatArray = engine.peaks(sound, bins)

    // ---- pad sounds and the user sound library ------------------------------------------

    /** Loads what each pad slot should play into the engine (built-in, another built-in, or a user sample). */
    private fun applySlots(p: Project) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                for (slot in 0 until SOUND_COUNT) applySlot(slot, p.sounds[slot].source)
            }
        }
    }

    private suspend fun applySlot(slot: Int, source: String?) {
        when {
            source == null -> engine.resetSample(slot)
            source.startsWith(BUILTIN_PREFIX) -> engine.useBuiltin(slot, source.removePrefix(BUILTIN_PREFIX).toIntOrNull() ?: slot)
            else -> {
                val sound = library.get(source)
                val data = library.load(source)
                if (sound != null && data != null) engine.loadSample(slot, data, sound.sampleRate) else engine.resetSample(slot)
            }
        }
    }

    /** Name of what a pad slot plays, for labels. */
    fun slotName(p: Project, slot: Int, builtinNames: List<String>): String {
        val src = p.sounds.getOrNull(slot)?.source ?: return builtinNames[slot]
        if (src.startsWith(BUILTIN_PREFIX)) return builtinNames.getOrElse(src.removePrefix(BUILTIN_PREFIX).toIntOrNull() ?: slot) { builtinNames[slot] }
        return library.get(src)?.name?.substringBeforeLast('.') ?: builtinNames[slot]
    }

    /** Sets what pad [slot] plays. [source] as in [SoundEdit.source]; trims and reverse are reset. */
    fun assignSlot(slot: Int, source: String?) {
        val normalized = if (source == "$BUILTIN_PREFIX$slot") null else source
        edit { p -> p.copy(sounds = p.sounds.mapIndexed { i, e -> if (i == slot) SoundEdit(source = normalized) else e }) }
        val e = _state.value.project?.sounds?.get(slot) ?: return
        engine.setSoundParam(slot, com.beatlab.app.audio.NativeEngine.SoundParam.TRIM_START, e.trimStart)
        engine.setSoundParam(slot, com.beatlab.app.audio.NativeEngine.SoundParam.TRIM_END, e.trimEnd)
        engine.setSoundParam(slot, com.beatlab.app.audio.NativeEngine.SoundParam.GAIN_DB, e.gainDb)
        engine.setSoundParam(slot, com.beatlab.app.audio.NativeEngine.SoundParam.REVERSE, 0f)
        _state.update { it.copy(selectedPad = slot) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { applySlot(slot, normalized) }
            engine.pad(slot)
        }
        progress.recordAction("sound_change")
    }

    /** Imports an audio file into the library and, if [targetSlot] is set, puts it on that pad. */
    fun importSound(uri: Uri, targetSlot: Int?) {
        val app = getApplication<Application>()
        _state.update { it.copy(importing = true) }
        viewModelScope.launch {
            runCatching { library.import(uri) }
                .onSuccess { r ->
                    _state.update { it.copy(importing = false) }
                    if (targetSlot != null) {
                        ensureProject()
                        assignSlot(targetSlot, r.sound.id)
                    } else {
                        previewSound(r.sound.id)
                    }
                    _messages.value = if (r.truncated) app.getString(R.string.import_truncated, AudioDecoder.MAX_SECONDS)
                    else app.getString(R.string.import_done, r.sound.name)
                }
                .onFailure {
                    _state.update { it.copy(importing = false) }
                    _messages.value = app.getString(R.string.import_failed)
                }
        }
    }

    fun previewSound(id: String) {
        viewModelScope.launch {
            val sound = library.get(id) ?: return@launch
            val data = library.load(id) ?: return@launch
            engine.preview(data, sound.sampleRate)
        }
    }

    /** Deletes a library sound; pads that used it go back to their built-in sound. */
    fun deleteSound(id: String) {
        val p = _state.value.project
        if (p != null) {
            p.sounds.forEachIndexed { slot, e -> if (e.source == id) assignSlot(slot, null) }
        }
        viewModelScope.launch {
            library.delete(id)
            // Other saved beats that still point at it fall back to built-in when opened.
        }
    }

    /** Pads (1-based numbers) in the open project that play [id]. */
    fun padsUsing(id: String): List<Int> =
        _state.value.project?.sounds?.mapIndexedNotNull { i, e -> if (e.source == id) i + 1 else null }.orEmpty()

    fun latencyMs(): Int = engine.latencyMs()

    // ---- arrange ----------------------------------------------------------------------

    fun setArrangeBrush(p: Int) = _state.update { it.copy(arrangeBrush = p) }

    fun paintBar(bar: Int) {
        val brush = _state.value.arrangeBrush
        val cur = _state.value.project?.song?.get(bar) ?: return
        val v = if (cur == brush) -1 else brush
        edit { p -> p.copy(song = p.song.mapIndexed { i, x -> if (i == bar) v else x }) }
        engine.setSongSlot(bar, v)
    }

    fun clearSong() {
        edit { p -> p.copy(song = p.song.map { -1 }) }
        for (b in 0 until 16) engine.setSongSlot(b, -1)
    }

    // ---- export -----------------------------------------------------------------------

    fun setExportFormat(f: ExportFormat) = _state.update { it.copy(exportFormat = f) }
    fun toggleStems() = _state.update { it.copy(stems = !it.stems) }

    fun export(thenShare: Boolean, onShare: (Intent) -> Unit) {
        val s = _state.value
        val p = s.project ?: return
        if (s.exporting) return
        _state.update { it.copy(exporting = true) }
        val names = p.tracks.map { trackNames[it.sound] }
        viewModelScope.launch {
            val app = getApplication<Application>()
            runCatching { exporter.export(p, s.exportFormat, s.stems && s.exportFormat == ExportFormat.WAV, names) }
                .onSuccess { r ->
                    _state.update { it.copy(exporting = false, lastExport = r) }
                    progress.recordAction("export")
                    if (thenShare) {
                        progress.recordAction("share")
                        onShare(Intent.createChooser(exporter.shareIntent(r), app.getString(R.string.share_title)))
                    } else {
                        _messages.value = r.savedTo?.let { app.getString(R.string.export_saved, it) } ?: app.getString(R.string.export_saved_app)
                    }
                }
                .onFailure {
                    _state.update { it.copy(exporting = false) }
                    _messages.value = app.getString(R.string.export_failed)
                }
        }
    }

    fun consumeMessage() { _messages.value = null }

    override fun onCleared() {
        save()
        super.onCleared()
    }
}
