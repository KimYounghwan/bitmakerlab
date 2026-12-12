#include "Renderer.h"

#include <algorithm>
#include <cmath>

namespace beatlab {
namespace {

inline float dbToLin(float db) { return std::pow(10.f, db / 20.f); }

inline int songLength(const SharedState &s) {
    int len = 0;
    for (int b = 0; b < kSongBars; ++b)
        if (s.song[b].load(std::memory_order_relaxed) >= 0) len = b + 1;
    return len;
}

} // namespace

Renderer::Renderer(SharedState &state, const SoundBank &bank, bool realtime)
    : state_(state), bank_(bank), realtime_(realtime), sr_(bank.sampleRate) {
    for (auto &b : bus_) b.assign(kBlock, 0.f);
    reverbIn_.assign(kBlock, 0.f);
    const int combTune[4] = {1116, 1188, 1277, 1356};
    for (int i = 0; i < 4; ++i) {
        combs_[i].buf.assign(static_cast<size_t>(combTune[i] * sr_ / 44100), 0.f);
        combs_[i].feedback = 0.82f;
        combs_[i].damp = 0.25f;
    }
    const int apTune[2] = {556, 441};
    for (int i = 0; i < 2; ++i)
        allpasses_[i].buf.assign(static_cast<size_t>(apTune[i] * sr_ / 44100), 0.f);
}

void Renderer::setOffline(bool songMode, int soloTrack, long totalSteps) {
    offline_ = true;
    offlineSteps_ = totalSteps;
    offlineSong_ = songMode;
    offlineSolo_ = soloTrack;
    resetTransport();
}

void Renderer::resetTransport() {
    samplesIntoPair_ = 0;
    pairIndex_ = 0;
    evenFired_ = false;
    oddFired_ = false;
}

void Renderer::render(float *out, int frames) {
    int done = 0;
    while (done < frames) {
        int n = std::min(kBlock, frames - done);
        processBlock(out + done * 2, n);
        done += n;
    }
}

void Renderer::trigger(int sound, int bus, float velocity, float pitchSemis, float decay) {
    if (sound < 0 || sound >= kSounds) return;
    const std::vector<float> *buffer = bank_.get(sound);
    if (buffer == nullptr || buffer->size() < 128) return;
    const std::vector<float> &data = *buffer;

    const float cutStep = 1.f / (0.005f * sr_);
    for (auto &v : voices_) {
        if (!v.active) continue;
        bool sameSlot = (bus != kPadBus) ? (v.bus == bus) : (v.bus == kPadBus && v.sound == sound);
        bool choke = (sound == 2 && v.sound == 3);  // closed hat chokes open hat
        if ((sameSlot || choke) && v.fadeStep == 0) v.fadeStep = cutStep;
    }

    const SoundState &ss = state_.sounds[sound];
    double len = static_cast<double>(data.size() - 1);
    float ts = std::clamp(ss.trimStart.load(std::memory_order_relaxed), 0.f, 1.f);
    float te = std::clamp(ss.trimEnd.load(std::memory_order_relaxed), 0.f, 1.f);
    if (te - ts < 0.01f) return;
    double start = ts * len, end = te * len;
    bool reversed = ss.reversed.load(std::memory_order_relaxed);
    decay = std::clamp(decay, 0.05f, 1.f);
    double span = (end - start) * decay;
    if (reversed) start = end - span; else end = start + span;

    Voice *slot = nullptr;
    for (auto &v : voices_) if (!v.active) { slot = &v; break; }
    if (!slot) {  // steal the oldest
        slot = &voices_[0];
        for (auto &v : voices_) if (v.age < slot->age) slot = &v;
    }
    slot->active = true;
    slot->sound = sound;
    slot->data = buffer;
    slot->bus = bus;
    slot->start = start;
    slot->end = end;
    slot->reversed = reversed;
    slot->pos = reversed ? end - 1 : start;
    slot->rate = std::pow(2.0, pitchSemis / 12.0) * (static_cast<double>(bank_.sampleRate) / sr_);
    slot->gain = std::clamp(velocity, 0.f, 1.f) * dbToLin(ss.gainDb.load(std::memory_order_relaxed));
    slot->fade = 1.f;
    slot->fadeStep = 0.f;
    slot->age = ++ageCounter_;
}

void Renderer::clickMetronome(bool downbeat) {
    clickFreq_ = downbeat ? 2000.f : 1400.f;
    clickPhase_ = 0;
    clickLeft_ = static_cast<int>(0.03f * sr_);
}

void Renderer::onStep(long step) {
    if (offline_ && step >= offlineSteps_) return;  // let the tail ring out
    const bool playing = offline_ || state_.playing.load(std::memory_order_relaxed);

    int repeatSound = offline_ ? -1 : state_.noteRepeatSound.load(std::memory_order_relaxed);
    int per = std::max(1, state_.noteRepeatStepsPer.load(std::memory_order_relaxed));
    if (repeatSound >= 0 && step % per == 0) {
        int bus = kPadBus;
        for (int t = 0; t < kTracks; ++t)
            if (state_.tracks[t].sound.load(std::memory_order_relaxed) == repeatSound) { bus = t; break; }
        trigger(repeatSound, bus, 0.85f, state_.bankPitch.load(std::memory_order_relaxed), 1.f);
    }
    if (!playing) return;

    const int s = static_cast<int>(step % kSteps);
    const long bar = step / kSteps;
    const bool song = offline_ ? offlineSong_ : state_.songMode.load(std::memory_order_relaxed);
    int pattern = state_.editPattern.load(std::memory_order_relaxed);
    int shownBar = 0;
    if (song) {
        int len = songLength(state_);
        if (len > 0) {
            shownBar = static_cast<int>(bar % len);
            pattern = state_.song[shownBar].load(std::memory_order_relaxed);
        }
    }
    if (realtime_) {
        state_.currentStep.store(s, std::memory_order_relaxed);
        state_.currentBar.store(shownBar, std::memory_order_relaxed);
        if (s % 4 == 0 && state_.metronome.load(std::memory_order_relaxed)) clickMetronome(s == 0);
    }
    if (pattern < 0 || pattern >= kPatterns) return;
    for (int t = 0; t < kTracks; ++t) {
        uint8_t vel = state_.steps[pattern][t][s].load(std::memory_order_relaxed);
        if (vel == 0) continue;
        const TrackState &ts = state_.tracks[t];
        trigger(ts.sound.load(std::memory_order_relaxed), t, vel / 127.f,
                ts.pitch.load(std::memory_order_relaxed), ts.decay.load(std::memory_order_relaxed));
    }
}

void Renderer::processBlock(float *out, int frames) {
    // Pad hits from the UI.
    if (!offline_) {
        PadEvent e{};
        while (pads_.pop(e)) {
            int bus = kPadBus;
            for (int t = 0; t < kTracks; ++t)
                if (state_.tracks[t].sound.load(std::memory_order_relaxed) == e.sound) { bus = t; break; }
            trigger(e.sound, bus, e.velocity, state_.bankPitch.load(std::memory_order_relaxed) + e.pitch, 1.f);
        }
    }

    const bool playing = offline_ || state_.playing.load(std::memory_order_relaxed);
    if (playing && !wasPlaying_) resetTransport();
    if (!playing && wasPlaying_ && realtime_) state_.currentStep.store(-1, std::memory_order_relaxed);
    wasPlaying_ = playing;

    const float bpm = std::clamp(state_.bpm.load(std::memory_order_relaxed), 40.f, 200.f);
    const double sps = sr_ * 60.0 / bpm / 4.0;
    const double pairLen = 2.0 * sps;
    const double swing = std::clamp(state_.swing.load(std::memory_order_relaxed), 0.5f, 0.75f);
    const double oddAt = swing * pairLen;

    for (auto &b : bus_) std::fill(b.begin(), b.begin() + frames, 0.f);
    const float endFade = 1.f / (0.004f * sr_);

    for (int i = 0; i < frames; ++i) {
        // Sample-accurate sequencer clock.
        if (!evenFired_) { evenFired_ = true; onStep(pairIndex_ * 2); }
        if (!oddFired_ && samplesIntoPair_ >= oddAt) { oddFired_ = true; onStep(pairIndex_ * 2 + 1); }
        samplesIntoPair_ += 1.0;
        if (samplesIntoPair_ >= pairLen) {
            samplesIntoPair_ -= pairLen;
            ++pairIndex_;
            evenFired_ = oddFired_ = false;
        }

        for (auto &v : voices_) {
            if (!v.active) continue;
            const std::vector<float> &d = *v.data;
            size_t idx = static_cast<size_t>(v.pos);
            if (idx + 1 >= d.size()) { v.active = false; continue; }
            float frac = static_cast<float>(v.pos - idx);
            float smp = d[idx] + (d[idx + 1] - d[idx]) * frac;
            double remaining = v.reversed ? (v.pos - v.start) : (v.end - v.pos);
            float tail = std::min(1.f, static_cast<float>(remaining) * endFade);
            if (v.fadeStep > 0) {
                v.fade -= v.fadeStep;
                if (v.fade <= 0) { v.active = false; continue; }
            }
            bus_[v.bus][i] += smp * v.gain * v.fade * tail;
            v.pos += v.reversed ? -v.rate : v.rate;
            if (v.reversed ? (v.pos <= v.start) : (v.pos >= v.end)) v.active = false;
        }
    }

    // Mixer.
    bool anySolo = false;
    for (auto &t : state_.tracks) anySolo |= t.solo.load(std::memory_order_relaxed);
    std::fill(reverbIn_.begin(), reverbIn_.begin() + frames, 0.f);
    for (int i = 0; i < frames; ++i) out[2 * i] = out[2 * i + 1] = 0.f;

    for (int b = 0; b < kBuses; ++b) {
        float vol = 0.8f, pan = 0.f, lowCut = 0.f, drive = 0.f, send = 0.f;
        bool audible = true;
        if (b < kTracks) {
            const TrackState &t = state_.tracks[b];
            vol = t.volume.load(std::memory_order_relaxed);
            pan = t.pan.load(std::memory_order_relaxed);
            lowCut = t.lowCut.load(std::memory_order_relaxed);
            drive = t.drive.load(std::memory_order_relaxed);
            send = t.reverb.load(std::memory_order_relaxed);
            audible = !t.mute.load(std::memory_order_relaxed) &&
                      (!anySolo || t.solo.load(std::memory_order_relaxed));
        }
        if (offline_ && offlineSolo_ >= 0) audible = (b == offlineSolo_);

        const float angle = (std::clamp(pan, -1.f, 1.f) + 1.f) * 0.78539816f;
        const float gl = std::cos(angle) * 1.41421356f * vol;
        const float gr = std::sin(angle) * 1.41421356f * vol;
        const float hpA = lowCut > 0 ? 1.f / (1.f + 6.2831853f * lowCut / sr_) : 1.f;
        const float driveK = 1.f + drive * 6.f;
        const float driveNorm = 1.f / std::tanh(driveK);
        float peak = 0;
        float *x = bus_[b].data();
        for (int i = 0; i < frames; ++i) {
            float s = x[i];
            if (lowCut > 0) {
                float y = hpA * (hpState_[b] + s - hpPrev_[b]);
                hpPrev_[b] = s;
                hpState_[b] = y;
                s = y;
            }
            if (drive > 0.001f) s = std::tanh(s * driveK) * driveNorm;
            peak = std::max(peak, std::fabs(s * vol));
            if (!audible) continue;
            out[2 * i] += s * gl;
            out[2 * i + 1] += s * gr;
            reverbIn_[i] += s * vol * send;
        }
        meterPeak_[b] = std::max(peak * (audible ? 1.f : 0.f), meterPeak_[b] * 0.85f);
    }

    // Shared reverb (Schroeder).
    for (int i = 0; i < frames; ++i) {
        float in = reverbIn_[i] * 0.4f;
        float wet = 0;
        for (auto &c : combs_) wet += c.process(in);
        for (auto &a : allpasses_) wet = a.process(wet);
        out[2 * i] += wet * 0.5f;
        out[2 * i + 1] += wet * 0.5f;
    }

    // Master: compressor, volume, soft clip, metronome.
    const bool comp = state_.compressor.load(std::memory_order_relaxed);
    const float master = state_.masterVolume.load(std::memory_order_relaxed);
    float masterPeak = 0;
    for (int i = 0; i < frames; ++i) {
        float l = out[2 * i], r = out[2 * i + 1];
        if (comp) {
            float lvl = std::max(std::fabs(l), std::fabs(r));
            compEnv_ += (lvl > compEnv_ ? 0.02f : 0.0004f) * (lvl - compEnv_);
            const float th = 0.35f;
            float g = compEnv_ > th ? (th + (compEnv_ - th) * 0.25f) / compEnv_ : 1.f;
            l *= g * 1.3f;
            r *= g * 1.3f;
        }
        l = std::tanh(l * master);
        r = std::tanh(r * master);
        if (clickLeft_ > 0) {
            clickPhase_ += 6.2831853f * clickFreq_ / sr_;
            float c = std::sin(clickPhase_) * 0.35f * (clickLeft_ / (0.03f * sr_));
            l += c;
            r += c;
            --clickLeft_;
        }
        out[2 * i] = l;
        out[2 * i + 1] = r;
        masterPeak = std::max(masterPeak, std::max(std::fabs(l), std::fabs(r)));
    }
    meterPeak_[kBuses] = std::max(masterPeak, meterPeak_[kBuses] * 0.85f);

    if (realtime_) {
        for (int b = 0; b <= kBuses; ++b) state_.meters[b].store(meterPeak_[b], std::memory_order_relaxed);
        if (playing) {
            float pos = static_cast<float>((pairIndex_ * 2) % kSteps + samplesIntoPair_ / sps);
            state_.playPosition.store(pos, std::memory_order_relaxed);
        }
    }
}

} // namespace beatlab
