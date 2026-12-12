package com.beatlab.app.audio

import com.beatlab.app.model.PATTERN_COUNT
import com.beatlab.app.model.Pattern
import com.beatlab.app.model.Project
import com.beatlab.app.model.SONG_BARS
import com.beatlab.app.model.SOUND_COUNT
import com.beatlab.app.model.STEP_COUNT
import com.beatlab.app.model.TRACK_COUNT
import com.beatlab.app.model.Track

/** Pushes project state into the native engine. */
class EngineController {
    private var started = false

    fun start() {
        if (!started) started = NativeEngine.nativeStart()
    }

    fun stop() {
        NativeEngine.nativeSetPlaying(false)
        NativeEngine.nativeStop()
        started = false
    }

    fun loadProject(p: Project, editPattern: Int) {
        NativeEngine.nativeSetBpm(p.bpm)
        NativeEngine.nativeSetSwing(p.swing)
        for (i in 0 until PATTERN_COUNT) loadPattern(i, p.patterns[i])
        for (b in 0 until SONG_BARS) NativeEngine.nativeSetSongSlot(b, p.song[b])
        p.tracks.forEachIndexed { t, track -> loadTrack(t, track) }
        for (s in 0 until SOUND_COUNT) {
            val e = p.sounds[s]
            NativeEngine.nativeSetSoundParam(s, NativeEngine.SoundParam.TRIM_START, e.trimStart)
            NativeEngine.nativeSetSoundParam(s, NativeEngine.SoundParam.TRIM_END, e.trimEnd)
            NativeEngine.nativeSetSoundParam(s, NativeEngine.SoundParam.GAIN_DB, e.gainDb)
            NativeEngine.nativeSetSoundParam(s, NativeEngine.SoundParam.REVERSE, if (e.reversed) 1f else 0f)
        }
        NativeEngine.nativeSetMasterParam(NativeEngine.MasterParam.VOLUME, p.masterVolume)
        NativeEngine.nativeSetMasterParam(NativeEngine.MasterParam.COMPRESSOR, if (p.compressor) 1f else 0f)
        NativeEngine.nativeSetEditPattern(editPattern)
    }

    fun loadPattern(slot: Int, pattern: Pattern) {
        for (t in 0 until TRACK_COUNT) for (s in 0 until STEP_COUNT) {
            NativeEngine.nativeSetStep(slot, t, s, pattern.velocity(t, s))
        }
    }

    fun loadTrack(t: Int, track: Track) {
        NativeEngine.nativeSetTrackSound(t, track.sound)
        NativeEngine.nativeSetTrackParam(t, NativeEngine.TrackParam.VOLUME, track.volume)
        NativeEngine.nativeSetTrackParam(t, NativeEngine.TrackParam.PAN, track.pan)
        NativeEngine.nativeSetTrackParam(t, NativeEngine.TrackParam.PITCH, track.pitch)
        NativeEngine.nativeSetTrackParam(t, NativeEngine.TrackParam.DECAY, track.decay)
        NativeEngine.nativeSetTrackParam(t, NativeEngine.TrackParam.LOW_CUT, track.lowCut)
        NativeEngine.nativeSetTrackParam(t, NativeEngine.TrackParam.DRIVE, track.drive)
        NativeEngine.nativeSetTrackParam(t, NativeEngine.TrackParam.REVERB, track.reverb)
        NativeEngine.nativeSetTrackMute(t, track.mute)
        NativeEngine.nativeSetTrackSolo(t, track.solo)
    }

    fun setPlaying(playing: Boolean) = NativeEngine.nativeSetPlaying(playing)
    fun setSongMode(on: Boolean) = NativeEngine.nativeSetSongMode(on)
    fun setEditPattern(p: Int) = NativeEngine.nativeSetEditPattern(p)
    fun setMetronome(on: Boolean) = NativeEngine.nativeSetMetronome(on)
    fun setBpm(bpm: Float) = NativeEngine.nativeSetBpm(bpm)
    fun setSwing(swing: Float) = NativeEngine.nativeSetSwing(swing)
    fun setStep(pattern: Int, track: Int, step: Int, velocity: Int) = NativeEngine.nativeSetStep(pattern, track, step, velocity)
    fun setSongSlot(bar: Int, pattern: Int) = NativeEngine.nativeSetSongSlot(bar, pattern)
    fun pad(sound: Int, velocity: Float = 0.9f, pitch: Float = 0f) = NativeEngine.nativeTriggerPad(sound, velocity, pitch)
    fun setNoteRepeat(sound: Int, stepsPer: Int) = NativeEngine.nativeSetNoteRepeat(sound, stepsPer)
    fun setBankPitch(semis: Float) = NativeEngine.nativeSetMasterParam(NativeEngine.MasterParam.BANK_PITCH, semis)
    fun setSoundParam(sound: Int, param: Int, value: Float) = NativeEngine.nativeSetSoundParam(sound, param, value)
    fun setMasterVolume(v: Float) = NativeEngine.nativeSetMasterParam(NativeEngine.MasterParam.VOLUME, v)
    fun setCompressor(on: Boolean) = NativeEngine.nativeSetMasterParam(NativeEngine.MasterParam.COMPRESSOR, if (on) 1f else 0f)

    fun currentStep(): Int = NativeEngine.nativeGetCurrentStep()
    fun currentBar(): Int = NativeEngine.nativeGetCurrentBar()

    /** Position in 16ths, shifted back by the output latency so recorded hits land where they were heard. */
    fun heardPosition(bpm: Float): Float {
        val pos = NativeEngine.nativeGetPlayPosition()
        val latencySteps = (NativeEngine.nativeGetLatencyMs() / 1000.0 * bpm / 60.0 * 4.0).toFloat()
        return ((pos - latencySteps) % STEP_COUNT + STEP_COUNT) % STEP_COUNT
    }

    fun meters(out: FloatArray) = NativeEngine.nativeGetMeters(out)
    fun peaks(sound: Int, bins: Int): FloatArray = NativeEngine.nativeGetSoundPeaks(sound, bins)
    fun sampleRate(): Int = NativeEngine.nativeGetSampleRate()

    /** Output latency in ms (measured, or estimated from the buffer until measured). 0 = not known yet. */
    fun latencyMs(): Int = if (started) NativeEngine.nativeGetLatencyMs().toInt() else 0
    fun audioInfo(): IntArray = NativeEngine.nativeGetAudioInfo()
    fun loadSample(slot: Int, data: FloatArray, sampleRate: Int) = NativeEngine.nativeLoadSample(slot, data, sampleRate)
    fun useBuiltin(slot: Int, source: Int) = NativeEngine.nativeUseBuiltin(slot, source)
    fun resetSample(slot: Int) = NativeEngine.nativeResetSample(slot)

    /** Plays a library sound through the preview slot. */
    fun preview(data: FloatArray, sampleRate: Int) {
        NativeEngine.nativeLoadSample(NativeEngine.PREVIEW_SLOT, data, sampleRate)
        NativeEngine.nativeTriggerPad(NativeEngine.PREVIEW_SLOT, 0.9f, 0f)
    }

    fun renderOffline(bars: Int, song: Boolean, solo: Int): FloatArray = NativeEngine.nativeRenderOffline(bars, song, solo)
}
