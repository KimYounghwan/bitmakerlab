#pragma once

#include <memory>
#include <mutex>
#include <vector>
#include <oboe/Oboe.h>
#include "Constants.h"
#include "Renderer.h"
#include "Synth.h"

namespace beatlab {

class AudioEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start();
    void stop();

    SharedState &state() { return state_; }
    void triggerPad(int sound, float velocity, float pitch);
    double latencyMs() const { return latencyMs_.load(); }
    int sampleRate() const { return bank_.sampleRate; }
    const SoundBank &bank() const { return bank_; }

    // Offline render of `bars` bars (stereo interleaved). Runs on the caller's thread.
    std::vector<float> renderOffline(int bars, bool songMode, int soloTrack);

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream *stream, void *audioData, int32_t numFrames) override;
    void onErrorAfterClose(oboe::AudioStream *stream, oboe::Result error) override;

private:
    bool openStream();

    SharedState state_;
    SoundBank bank_;
    std::unique_ptr<Renderer> renderer_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::mutex controlLock_;  // guards start/stop/reopen only; never taken on the audio thread
    std::atomic<double> latencyMs_{0};
    std::atomic<int> latencyCheck_{0};
};

} // namespace beatlab
