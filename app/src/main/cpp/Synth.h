#pragma once

#include <vector>
#include "Constants.h"

namespace beatlab {

// Drum sounds synthesized at start-up (never on the audio thread), so the app
// ships no third-party samples.
struct SoundBank {
    int sampleRate = 48000;
    std::vector<float> sounds[kSounds];

    void build(int sr);
};

} // namespace beatlab
