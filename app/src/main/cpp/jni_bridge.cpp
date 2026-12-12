#include <jni.h>
#include <algorithm>
#include <cmath>
#include <memory>
#include "AudioEngine.h"

using beatlab::AudioEngine;

namespace {
std::unique_ptr<AudioEngine> gEngine;

AudioEngine *engine() {
    if (!gEngine) gEngine = std::make_unique<AudioEngine>();
    return gEngine.get();
}
bool validTrack(int t) { return t >= 0 && t < beatlab::kTracks; }
bool validSound(int s) { return s >= 0 && s < beatlab::kSounds; }
// The bank is built when the stream opens; loading a sample before that just records it.
} // namespace

#define JNI_FN(name) Java_com_beatlab_app_audio_NativeEngine_##name

extern "C" {

JNIEXPORT jboolean JNICALL JNI_FN(nativeStart)(JNIEnv *, jobject) { return engine()->start(); }
JNIEXPORT void JNICALL JNI_FN(nativeStop)(JNIEnv *, jobject) { engine()->stop(); }

JNIEXPORT void JNICALL JNI_FN(nativeSetPlaying)(JNIEnv *, jobject, jboolean v) { engine()->state().playing.store(v); }
JNIEXPORT void JNICALL JNI_FN(nativeSetBpm)(JNIEnv *, jobject, jfloat v) { engine()->state().bpm.store(v); }
JNIEXPORT void JNICALL JNI_FN(nativeSetSwing)(JNIEnv *, jobject, jfloat v) { engine()->state().swing.store(v); }
JNIEXPORT void JNICALL JNI_FN(nativeSetMetronome)(JNIEnv *, jobject, jboolean v) { engine()->state().metronome.store(v); }
JNIEXPORT void JNICALL JNI_FN(nativeSetSongMode)(JNIEnv *, jobject, jboolean v) { engine()->state().songMode.store(v); }
JNIEXPORT void JNICALL JNI_FN(nativeSetEditPattern)(JNIEnv *, jobject, jint p) {
    if (p >= 0 && p < beatlab::kPatterns) engine()->state().editPattern.store(p);
}
JNIEXPORT void JNICALL JNI_FN(nativeSetSongSlot)(JNIEnv *, jobject, jint bar, jint pattern) {
    if (bar >= 0 && bar < beatlab::kSongBars) engine()->state().song[bar].store(pattern);
}
JNIEXPORT void JNICALL JNI_FN(nativeSetStep)(JNIEnv *, jobject, jint p, jint t, jint s, jint vel) {
    if (p < 0 || p >= beatlab::kPatterns || !validTrack(t) || s < 0 || s >= beatlab::kSteps) return;
    engine()->state().steps[p][t][s].store(static_cast<uint8_t>(std::clamp(vel, 0, 127)));
}
JNIEXPORT void JNICALL JNI_FN(nativeSetTrackSound)(JNIEnv *, jobject, jint t, jint sound) {
    if (validTrack(t) && validSound(sound)) engine()->state().tracks[t].sound.store(sound);
}
JNIEXPORT void JNICALL JNI_FN(nativeSetTrackParam)(JNIEnv *, jobject, jint t, jint id, jfloat v) {
    if (!validTrack(t)) return;
    auto &tr = engine()->state().tracks[t];
    switch (id) {
        case beatlab::kTpVolume: tr.volume.store(v); break;
        case beatlab::kTpPan: tr.pan.store(v); break;
        case beatlab::kTpPitch: tr.pitch.store(v); break;
        case beatlab::kTpDecay: tr.decay.store(v); break;
        case beatlab::kTpLowCut: tr.lowCut.store(v); break;
        case beatlab::kTpDrive: tr.drive.store(v); break;
        case beatlab::kTpReverb: tr.reverb.store(v); break;
        default: break;
    }
}
JNIEXPORT void JNICALL JNI_FN(nativeSetTrackMute)(JNIEnv *, jobject, jint t, jboolean v) {
    if (validTrack(t)) engine()->state().tracks[t].mute.store(v);
}
JNIEXPORT void JNICALL JNI_FN(nativeSetTrackSolo)(JNIEnv *, jobject, jint t, jboolean v) {
    if (validTrack(t)) engine()->state().tracks[t].solo.store(v);
}
JNIEXPORT void JNICALL JNI_FN(nativeSetSoundParam)(JNIEnv *, jobject, jint sound, jint id, jfloat v) {
    if (!validSound(sound)) return;
    auto &s = engine()->state().sounds[sound];
    switch (id) {
        case beatlab::kSpTrimStart: s.trimStart.store(v); break;
        case beatlab::kSpTrimEnd: s.trimEnd.store(v); break;
        case beatlab::kSpGainDb: s.gainDb.store(v); break;
        case beatlab::kSpReverse: s.reversed.store(v > 0.5f); break;
        default: break;
    }
}
JNIEXPORT void JNICALL JNI_FN(nativeSetMasterParam)(JNIEnv *, jobject, jint id, jfloat v) {
    auto &st = engine()->state();
    switch (id) {
        case beatlab::kMpVolume: st.masterVolume.store(v); break;
        case beatlab::kMpCompressor: st.compressor.store(v > 0.5f); break;
        case beatlab::kMpBankPitch: st.bankPitch.store(v); break;
        default: break;
    }
}
JNIEXPORT void JNICALL JNI_FN(nativeTriggerPad)(JNIEnv *, jobject, jint sound, jfloat velocity, jfloat pitch) {
    if (validSound(sound)) engine()->triggerPad(sound, velocity, pitch);
}
JNIEXPORT void JNICALL JNI_FN(nativeSetNoteRepeat)(JNIEnv *, jobject, jint sound, jint stepsPer) {
    engine()->state().noteRepeatStepsPer.store(std::max(1, static_cast<int>(stepsPer)));
    engine()->state().noteRepeatSound.store(validSound(sound) ? sound : -1);
}
JNIEXPORT jint JNICALL JNI_FN(nativeGetCurrentStep)(JNIEnv *, jobject) { return engine()->state().currentStep.load(); }
JNIEXPORT jint JNICALL JNI_FN(nativeGetCurrentBar)(JNIEnv *, jobject) { return engine()->state().currentBar.load(); }
JNIEXPORT jfloat JNICALL JNI_FN(nativeGetPlayPosition)(JNIEnv *, jobject) { return engine()->state().playPosition.load(); }
JNIEXPORT jdouble JNICALL JNI_FN(nativeGetLatencyMs)(JNIEnv *, jobject) { return engine()->latencyMs(); }
JNIEXPORT jintArray JNICALL JNI_FN(nativeGetAudioInfo)(JNIEnv *env, jobject) {
    int info[6];
    engine()->audioInfo(info);
    jintArray arr = env->NewIntArray(6);
    jint tmp[6];
    for (int i = 0; i < 6; ++i) tmp[i] = info[i];
    env->SetIntArrayRegion(arr, 0, 6, tmp);
    return arr;
}
JNIEXPORT jint JNICALL JNI_FN(nativeGetSampleRate)(JNIEnv *, jobject) { return engine()->sampleRate(); }

JNIEXPORT void JNICALL JNI_FN(nativeGetMeters)(JNIEnv *env, jobject, jfloatArray out) {
    const int n = std::min(static_cast<int>(env->GetArrayLength(out)), beatlab::kBuses + 1);
    float tmp[beatlab::kBuses + 1];
    for (int i = 0; i < n; ++i) tmp[i] = engine()->state().meters[i].load();
    env->SetFloatArrayRegion(out, 0, n, tmp);
}

JNIEXPORT jfloatArray JNICALL JNI_FN(nativeGetSoundPeaks)(JNIEnv *env, jobject, jint sound, jint bins) {
    jfloatArray arr = env->NewFloatArray(bins);
    if (!validSound(sound) || bins <= 0) return arr;
    const AudioEngine *e = engine();
    if (!e->bank().built()) return arr;
    const auto &data = *e->bank().get(sound);
    if (data.empty()) return arr;
    std::vector<float> peaks(bins, 0.f);
    const size_t per = std::max<size_t>(1, data.size() / bins);
    for (int b = 0; b < bins; ++b) {
        float m = 0;
        for (size_t i = b * per; i < std::min(data.size(), (b + 1) * per); ++i) m = std::max(m, std::fabs(data[i]));
        peaks[b] = m;
    }
    env->SetFloatArrayRegion(arr, 0, bins, peaks.data());
    return arr;
}

JNIEXPORT void JNICALL JNI_FN(nativeLoadSample)(JNIEnv *env, jobject, jint slot, jfloatArray data, jint sampleRate) {
    if (!validSound(slot) || data == nullptr) return;
    const jsize n = env->GetArrayLength(data);
    if (n <= 0) return;
    jfloat *p = env->GetFloatArrayElements(data, nullptr);
    engine()->bank().setCustom(slot, p, static_cast<size_t>(n), sampleRate);
    env->ReleaseFloatArrayElements(data, p, JNI_ABORT);
}
JNIEXPORT void JNICALL JNI_FN(nativeUseBuiltin)(JNIEnv *, jobject, jint slot, jint source) {
    engine()->bank().useBuiltin(slot, source);
}
JNIEXPORT void JNICALL JNI_FN(nativeResetSample)(JNIEnv *, jobject, jint slot) {
    engine()->bank().reset(slot);
}

JNIEXPORT jfloatArray JNICALL JNI_FN(nativeRenderOffline)(JNIEnv *env, jobject, jint bars, jboolean song, jint solo) {
    std::vector<float> pcm = engine()->renderOffline(bars, song, solo);
    jfloatArray arr = env->NewFloatArray(static_cast<jsize>(pcm.size()));
    env->SetFloatArrayRegion(arr, 0, static_cast<jsize>(pcm.size()), pcm.data());
    return arr;
}

} // extern "C"
