package com.beatlab.app.audio

/**
 * Thin JNI wrapper around the C++ Oboe engine. Every setter only writes an atomic
 * or pushes into a lock-free queue on the native side, so they are cheap to call
 * from the UI thread.
 */
object NativeEngine {
    init {
        System.loadLibrary("beatlab_engine")
    }

    const val TRACKS = 6
    const val STEPS = 16
    const val PATTERNS = 4
    const val SONG_BARS = 16
    const val SOUNDS = 16
    /** Extra engine slot used to audition library sounds without touching a pad. */
    const val PREVIEW_SLOT = 16
    const val METERS = TRACKS + 2 // tracks, pad bus, master

    object TrackParam {
        const val VOLUME = 0
        const val PAN = 1
        const val PITCH = 2
        const val DECAY = 3
        const val LOW_CUT = 4
        const val DRIVE = 5
        const val REVERB = 6
    }

    object SoundParam {
        const val TRIM_START = 0
        const val TRIM_END = 1
        const val GAIN_DB = 2
        const val REVERSE = 3
    }

    object MasterParam {
        const val VOLUME = 0
        const val COMPRESSOR = 1
        const val BANK_PITCH = 2
    }

    external fun nativeStart(): Boolean
    external fun nativeStop()
    external fun nativeSetPlaying(playing: Boolean)
    external fun nativeSetBpm(bpm: Float)
    external fun nativeSetSwing(swing: Float)
    external fun nativeSetMetronome(on: Boolean)
    external fun nativeSetSongMode(on: Boolean)
    external fun nativeSetEditPattern(pattern: Int)
    external fun nativeSetSongSlot(bar: Int, pattern: Int)
    external fun nativeSetStep(pattern: Int, track: Int, step: Int, velocity: Int)
    external fun nativeSetTrackSound(track: Int, sound: Int)
    external fun nativeSetTrackParam(track: Int, param: Int, value: Float)
    external fun nativeSetTrackMute(track: Int, mute: Boolean)
    external fun nativeSetTrackSolo(track: Int, solo: Boolean)
    external fun nativeSetSoundParam(sound: Int, param: Int, value: Float)
    external fun nativeSetMasterParam(param: Int, value: Float)
    external fun nativeTriggerPad(sound: Int, velocity: Float, pitch: Float)
    external fun nativeSetNoteRepeat(sound: Int, stepsPer: Int)
    external fun nativeGetCurrentStep(): Int
    external fun nativeGetCurrentBar(): Int
    external fun nativeGetPlayPosition(): Float
    external fun nativeGetLatencyMs(): Double
    external fun nativeGetSampleRate(): Int
    external fun nativeGetAudioInfo(): IntArray
    external fun nativeGetMeters(out: FloatArray)
    external fun nativeGetSoundPeaks(sound: Int, bins: Int): FloatArray
    external fun nativeLoadSample(slot: Int, data: FloatArray, sampleRate: Int)
    external fun nativeUseBuiltin(slot: Int, source: Int)
    external fun nativeResetSample(slot: Int)
    external fun nativeRenderOffline(bars: Int, songMode: Boolean, soloTrack: Int): FloatArray
}
