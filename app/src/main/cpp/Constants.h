#pragma once

#include <atomic>
#include <cstdint>

namespace beatlab {

constexpr int kTracks = 6;        // sequencer tracks
constexpr int kBuses = kTracks + 1; // + one bus for pads that have no track
constexpr int kPadBus = kTracks;
constexpr int kSteps = 16;
constexpr int kPatterns = 4;
constexpr int kSongBars = 16;
constexpr int kPadSounds = 16;
constexpr int kPreviewSlot = 16; // extra slot used to audition sounds
constexpr int kSounds = 17;
constexpr int kVoices = 32;
constexpr int kBlock = 256;       // internal processing block (frames)

// Track parameter ids (shared with Kotlin: NativeEngine.TrackParam)
enum TrackParam : int {
    kTpVolume = 0,     // 0..1
    kTpPan = 1,        // -1..1
    kTpPitch = 2,      // semitones -12..12
    kTpDecay = 3,      // 0.05..1 (fraction of the sound's length)
    kTpLowCut = 4,     // Hz, 0 = off
    kTpDrive = 5,      // 0..1
    kTpReverb = 6,     // send 0..1
};

// Sound parameter ids (NativeEngine.SoundParam)
enum SoundParam : int {
    kSpTrimStart = 0,  // 0..1
    kSpTrimEnd = 1,    // 0..1
    kSpGainDb = 2,     // -24..12
    kSpReverse = 3,    // 0 / 1
};

// Master parameter ids (NativeEngine.MasterParam)
enum MasterParam : int {
    kMpVolume = 0,      // 0..1
    kMpCompressor = 1,  // 0 / 1
    kMpBankPitch = 2,   // semitones applied to pad hits
};

struct TrackState {
    std::atomic<int> sound{0};
    std::atomic<float> volume{0.8f};
    std::atomic<float> pan{0.f};
    std::atomic<float> pitch{0.f};
    std::atomic<float> decay{1.f};
    std::atomic<float> lowCut{0.f};
    std::atomic<float> drive{0.f};
    std::atomic<float> reverb{0.f};
    std::atomic<bool> mute{false};
    std::atomic<bool> solo{false};
};

struct SoundState {
    std::atomic<float> trimStart{0.f};
    std::atomic<float> trimEnd{1.f};
    std::atomic<float> gainDb{0.f};
    std::atomic<bool> reversed{false};
};

// Everything the UI can change. Written by the JNI thread, read by the audio thread.
// Only atomics: no locks anywhere on the audio path.
struct SharedState {
    std::atomic<uint8_t> steps[kPatterns][kTracks][kSteps]{};
    std::atomic<int> song[kSongBars];
    std::atomic<float> bpm{90.f};
    std::atomic<float> swing{0.5f};          // 0.5 straight .. 0.75
    std::atomic<bool> playing{false};
    std::atomic<bool> metronome{false};
    std::atomic<bool> songMode{false};
    std::atomic<int> editPattern{0};
    std::atomic<int> noteRepeatSound{-1};
    std::atomic<int> noteRepeatStepsPer{1};  // 1 = every 16th, 2 = every 8th
    std::atomic<float> masterVolume{0.9f};
    std::atomic<bool> compressor{true};
    std::atomic<float> bankPitch{0.f};
    TrackState tracks[kTracks];
    SoundState sounds[kSounds];

    // Written by the audio thread, read by the UI.
    std::atomic<int> currentStep{-1};
    std::atomic<int> currentBar{0};
    std::atomic<float> playPosition{0.f};    // fractional 16th position inside the bar
    std::atomic<float> meters[kBuses + 1]{}; // buses + master

    SharedState() {
        for (auto &s : song) s.store(-1);
        const int defaults[kTracks] = {0, 1, 2, 3, 4, 6};
        for (int t = 0; t < kTracks; ++t) tracks[t].sound.store(defaults[t]);
    }
};

} // namespace beatlab
