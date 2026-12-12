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
    /** Measured output latency, or an estimate from the buffer size until a measurement exists. */
    double latencyMs() const;
    /** [audio api (1 OpenSL ES, 2 AAudio), low-latency granted, exclusive granted, sample rate, burst, buffer frames] */
    void audioInfo(int out[6]) const;
    int sampleRate() const { return bank_.sampleRate; }
    const SoundBank &bank() const { return bank_; }
    SoundBank &bank() { return bank_; }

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
    std::atomic<int> info_[6]{};
    std::atomic<int> latencyCheck_{0};
};

} // namespace beatlab
