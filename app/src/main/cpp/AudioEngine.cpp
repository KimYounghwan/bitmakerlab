#include "AudioEngine.h"

#include <android/log.h>

#define LOG_TAG "BeatlabEngine"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace beatlab {

bool AudioEngine::openStream() {
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Stereo)
        ->setUsage(oboe::Usage::Media)
        ->setContentType(oboe::ContentType::Music)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(stream_);
    if (result != oboe::Result::OK) {
        LOGE("openStream failed: %s", oboe::convertToText(result));
        return false;
    }
    // Low latency: two bursts of buffering.
    stream_->setBufferSizeInFrames(stream_->getFramesPerBurst() * 2);
    latencyMs_.store(0);
    info_[0].store(stream_->getAudioApi() == oboe::AudioApi::AAudio ? 2 : 1);
    info_[1].store(stream_->getPerformanceMode() == oboe::PerformanceMode::LowLatency ? 1 : 0);
    info_[2].store(stream_->getSharingMode() == oboe::SharingMode::Exclusive ? 1 : 0);
    info_[3].store(stream_->getSampleRate());
    info_[4].store(stream_->getFramesPerBurst());
    info_[5].store(stream_->getBufferSizeInFrames());
    LOGI("audio path: api=%d lowLatency=%d exclusive=%d", info_[0].load(), info_[1].load(), info_[2].load());

    const int sr = stream_->getSampleRate();
    if (sr != bank_.sampleRate || bank_.sounds[0].empty() || !renderer_) {
        bank_.build(sr);  // the stream is not started yet, so the audio thread is idle
        renderer_ = std::make_unique<Renderer>(state_, bank_, true);
    }
    LOGI("stream open: %d Hz, burst %d", sr, stream_->getFramesPerBurst());
    return stream_->requestStart() == oboe::Result::OK;
}

bool AudioEngine::start() {
    std::lock_guard<std::mutex> lock(controlLock_);
    if (stream_) return true;
    return openStream();
}

void AudioEngine::stop() {
    std::lock_guard<std::mutex> lock(controlLock_);
    if (stream_) {
        stream_->stop();
        stream_->close();
        stream_.reset();
    }
}

double AudioEngine::latencyMs() const {
    double measured = latencyMs_.load();
    if (measured > 0) return measured;
    int sr = info_[3].load();
    return sr > 0 ? info_[5].load() * 1000.0 / sr : 0.0;
}

void AudioEngine::audioInfo(int out[6]) const {
    for (int i = 0; i < 6; ++i) out[i] = info_[i].load();
}

void AudioEngine::triggerPad(int sound, float velocity, float pitch) {
    if (renderer_) renderer_->pushPad(PadEvent{sound, velocity, pitch});
}

oboe::DataCallbackResult AudioEngine::onAudioReady(oboe::AudioStream *stream, void *audioData, int32_t numFrames) {
    renderer_->render(static_cast<float *>(audioData), numFrames);
    // Latency is cheap to query but not free: refresh about twice a second.
    if (++latencyCheck_ >= 25) {
        latencyCheck_ = 0;
        auto l = stream->calculateLatencyMillis();
        if (l) latencyMs_.store(l.value());
    }
    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::onErrorAfterClose(oboe::AudioStream *stream, oboe::Result error) {
    // Oboe calls this on its own thread, so reopening here is safe (e.g. headphones unplugged).
    if (error == oboe::Result::ErrorDisconnected) {
        std::lock_guard<std::mutex> lock(controlLock_);
        stream_.reset();
        openStream();
    }
}

std::vector<float> AudioEngine::renderOffline(int bars, bool songMode, int soloTrack) {
    if (bank_.sounds[0].empty()) bank_.build(48000);
    Renderer offline(state_, bank_, false);
    offline.setOffline(songMode, soloTrack, bars * 16L);
    const float bpm = state_.bpm.load();
    const double frames = bars * 16.0 * bank_.sampleRate * 60.0 / bpm / 4.0 + bank_.sampleRate * 1.5;  // + tail
    std::vector<float> out(static_cast<size_t>(frames) * 2, 0.f);
    offline.render(out.data(), static_cast<int>(frames));
    return out;
}

} // namespace beatlab
