#pragma once

#include <vector>
#include "Constants.h"
#include "Synth.h"

namespace beatlab {

// One pad hit or note pushed from the UI thread.
struct PadEvent {
    int sound;
    float velocity;
    float pitch;  // semitones, added to the bank pitch
};

// Single-producer / single-consumer lock-free queue (UI thread -> audio thread).
template <typename T, int N>
class SpscQueue {
public:
    bool push(const T &v) {
        int head = head_.load(std::memory_order_relaxed);
        int next = (head + 1) % N;
        if (next == tail_.load(std::memory_order_acquire)) return false;  // full: drop
        items_[head] = v;
        head_.store(next, std::memory_order_release);
        return true;
    }
    bool pop(T &out) {
        int tail = tail_.load(std::memory_order_relaxed);
        if (tail == head_.load(std::memory_order_acquire)) return false;
        out = items_[tail];
        tail_.store((tail + 1) % N, std::memory_order_release);
        return true;
    }
private:
    T items_[N];
    std::atomic<int> head_{0};
    std::atomic<int> tail_{0};
};

struct Voice {
    bool active = false;
    int sound = 0;
    const std::vector<float> *data = nullptr;  // buffer the voice started on (kept alive by SoundBank)
    int bus = 0;
    double pos = 0;      // read position in samples (inside [start, end))
    double rate = 1;
    double start = 0;
    double end = 0;      // exclusive
    bool reversed = false;
    float gain = 1;
    float fade = 1;      // 1 = playing, decreasing = being cut
    float fadeStep = 0;
    uint32_t age = 0;
};

struct Comb {
    std::vector<float> buf;
    size_t idx = 0;
    float feedback = 0.8f, damp = 0.2f, store = 0;
    float process(float in) {
        float out = buf[idx];
        store = out * (1 - damp) + store * damp;
        buf[idx] = in + store * feedback;
        if (++idx >= buf.size()) idx = 0;
        return out;
    }
};

struct AllPass {
    std::vector<float> buf;
    size_t idx = 0;
    float process(float in) {
        float b = buf[idx];
        float out = -in + b;
        buf[idx] = in + b * 0.5f;
        if (++idx >= buf.size()) idx = 0;
        return out;
    }
};

// Sequencer + voices + mixer. The real-time engine owns one; offline export
// creates its own. All buffers are allocated in the constructor, so render()
// never allocates.
class Renderer {
public:
    Renderer(SharedState &state, const SoundBank &bank, bool realtime);

    // Interleaved stereo float output.
    void render(float *out, int frames);

    // Offline export: always playing, starts at step 0.
    void setOffline(bool songMode, int soloTrack, long totalSteps);

    void pushPad(const PadEvent &e) { pads_.push(e); }
    void resetTransport();

private:
    void processBlock(float *out, int frames);
    void onStep(long step);
    void trigger(int sound, int bus, float velocity, float pitchSemis, float decay);
    void clickMetronome(bool downbeat);

    SharedState &state_;
    const SoundBank &bank_;
    const bool realtime_;
    const int sr_;

    Voice voices_[kVoices];
    uint32_t ageCounter_ = 0;
    SpscQueue<PadEvent, 256> pads_;

    // Transport
    bool wasPlaying_ = false;
    double samplesIntoPair_ = 0;  // position inside the current pair of 16ths
    long pairIndex_ = 0;
    bool oddFired_ = false;
    bool evenFired_ = false;

    // Offline overrides
    bool offline_ = false;
    bool offlineSong_ = false;
    int offlineSolo_ = -1;
    long offlineSteps_ = 0;

    // Metronome click
    float clickPhase_ = 0, clickFreq_ = 0;
    int clickLeft_ = 0;

    // Mixing
    std::vector<float> bus_[kBuses];
    std::vector<float> reverbIn_;
    float hpState_[kBuses] = {0};
    float hpPrev_[kBuses] = {0};
    float meterPeak_[kBuses + 1] = {0};
    Comb combs_[4];
    AllPass allpasses_[2];
    float compEnv_ = 0;
};

} // namespace beatlab
