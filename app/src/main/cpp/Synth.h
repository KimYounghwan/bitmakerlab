#pragma once

#include <atomic>
#include <chrono>
#include <memory>
#include <mutex>
#include <vector>
#include "Constants.h"

namespace beatlab {

// Sound slots. Slots 0..15 are the pads; slot 16 is a preview slot for auditioning sounds.
//
// Each slot plays either its built-in synthesized sound or a sample loaded by the user.
// The audio thread only ever reads `active[slot]` (an atomic pointer). Control threads
// build a new buffer, swap the pointer, and keep the old buffer alive for a while because
// voices that started on it may still be reading it.
struct SoundBank {
    int sampleRate = 48000;

    /** Buffer the slot plays now. Never null once built. Audio thread: read only. */
    const std::vector<float> *get(int slot) const { return active[slot].load(std::memory_order_acquire); }
    bool built() const { return built_; }

    /** Synthesizes the built-in sounds and re-resamples user samples for `sr`. Only while audio is stopped. */
    void build(int sr);

    /** Puts a user sample (mono, at `srcRate`) into `slot`. Control threads only. */
    void setCustom(int slot, const float *data, size_t frames, int srcRate);
    /** Copies built-in sound `source` into `slot`. */
    void useBuiltin(int slot, int source);
    /** Back to the slot's own built-in sound. */
    void reset(int slot);

private:
    struct Source {
        std::vector<float> mono;  // as given, before resampling
        int rate = 0;
        int builtin = -1;         // >= 0: copy of that built-in sound
    };
    struct Retired {
        std::unique_ptr<std::vector<float>> buffer;
        std::chrono::steady_clock::time_point at;
    };

    void install(int slot, std::unique_ptr<std::vector<float>> buffer);  // with lock_ held
    std::unique_ptr<std::vector<float>> render(const Source &src) const;  // resample to sampleRate

    std::vector<float> builtin_[kSounds];
    std::atomic<const std::vector<float> *> active[kSounds]{};
    std::unique_ptr<std::vector<float>> owned_[kSounds];
    std::unique_ptr<Source> sources_[kSounds];
    std::vector<Retired> retired_;
    std::mutex lock_;  // control threads only; the audio thread never takes it
    bool built_ = false;
};

} // namespace beatlab
