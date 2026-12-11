#include "Synth.h"

#include <cmath>
#include <cstdint>

namespace beatlab {
namespace {

constexpr float kTwoPi = 6.28318530718f;

struct Noise {
    uint32_t s = 0x12345678u;
    float next() {
        s = s * 1664525u + 1013904223u;
        return static_cast<float>(static_cast<int32_t>(s)) / 2147483648.f;
    }
};

// Simple state-variable band-pass, enough for shaping noise and formants.
struct BandPass {
    float low = 0, band = 0;
    float process(float in, float freq, float q, int sr) {
        float f = 2.f * std::sin(3.14159265f * std::min(freq, sr * 0.45f) / sr);
        float high = in - low - band / q;
        band += f * high;
        low += f * band;
        return band;
    }
};

std::vector<float> alloc(int sr, float seconds) {
    return std::vector<float>(static_cast<size_t>(sr * seconds), 0.f);
}

void normalize(std::vector<float> &v, float peak) {
    float m = 0;
    for (float x : v) m = std::max(m, std::fabs(x));
    if (m <= 0) return;
    float g = peak / m;
    for (float &x : v) x *= g;
    // 2 ms fade-in / 5 ms fade-out against clicks.
    size_t n = v.size();
    for (size_t i = 0; i < std::min<size_t>(n, 96); ++i) v[i] *= static_cast<float>(i) / 96.f;
    for (size_t i = 0; i < std::min<size_t>(n, 240); ++i) v[n - 1 - i] *= static_cast<float>(i) / 240.f;
}

std::vector<float> kick(int sr) {
    auto v = alloc(sr, 0.6f);
    float phase = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        float f = 48.f + 110.f * std::exp(-t * 28.f);
        phase += kTwoPi * f / sr;
        float env = std::exp(-t * 6.5f);
        float click = std::exp(-t * 400.f) * 0.4f;
        v[i] = std::tanh(1.6f * std::sin(phase) * env) + click * std::sin(phase * 7.f);
    }
    normalize(v, 0.95f);
    return v;
}

std::vector<float> snare(int sr) {
    auto v = alloc(sr, 0.35f);
    Noise n; BandPass bp; float phase = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        phase += kTwoPi * (185.f + 40.f * std::exp(-t * 40.f)) / sr;
        float tone = std::sin(phase) * std::exp(-t * 22.f) * 0.6f;
        float noise = bp.process(n.next(), 3800.f, 0.7f, sr) * std::exp(-t * 14.f);
        v[i] = tone + noise * 1.4f;
    }
    normalize(v, 0.85f);
    return v;
}

std::vector<float> hat(int sr, float seconds, float decay) {
    auto v = alloc(sr, seconds);
    Noise n; float prev = 0;
    // A few square partials make it metallic.
    const float freqs[6] = {205.3f, 304.4f, 369.6f, 522.7f, 540.f, 800.f};
    float ph[6] = {0};
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        float metal = 0;
        for (int k = 0; k < 6; ++k) {
            ph[k] += freqs[k] * 8.f / sr;
            metal += (std::fmod(ph[k], 1.f) < 0.5f) ? 1.f : -1.f;
        }
        float x = n.next() * 0.6f + metal * 0.08f;
        float hp = x - prev;  // crude high-pass
        prev = x;
        v[i] = hp * std::exp(-t * decay);
    }
    normalize(v, 0.6f);
    return v;
}

std::vector<float> clap(int sr) {
    auto v = alloc(sr, 0.4f);
    Noise n; BandPass bp;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        float env = 0;
        for (int b = 0; b < 3; ++b) {
            float tb = t - b * 0.011f;
            if (tb >= 0) env = std::max(env, std::exp(-tb * 180.f));
        }
        float tail = t > 0.022f ? std::exp(-(t - 0.022f) * 12.f) * 0.7f : 0.f;
        v[i] = bp.process(n.next(), 1300.f, 1.2f, sr) * std::max(env, tail);
    }
    normalize(v, 0.8f);
    return v;
}

std::vector<float> rim(int sr) {
    auto v = alloc(sr, 0.08f);
    Noise n; float phase = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        phase += kTwoPi * 1700.f / sr;
        v[i] = (std::sin(phase) * 0.7f + n.next() * 0.3f) * std::exp(-t * 90.f);
    }
    normalize(v, 0.7f);
    return v;
}

std::vector<float> bass808(int sr, float freq) {
    auto v = alloc(sr, 1.4f);
    float phase = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        float f = freq * (1.f + 0.6f * std::exp(-t * 35.f));
        phase += kTwoPi * f / sr;
        v[i] = std::tanh(1.8f * std::sin(phase)) * std::exp(-t * 2.2f);
    }
    normalize(v, 0.9f);
    return v;
}

std::vector<float> tom(int sr, float hi, float lo) {
    auto v = alloc(sr, 0.5f);
    float phase = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        phase += kTwoPi * (lo + (hi - lo) * std::exp(-t * 12.f)) / sr;
        v[i] = std::sin(phase) * std::exp(-t * 8.f);
    }
    normalize(v, 0.85f);
    return v;
}

std::vector<float> shaker(int sr) {
    auto v = alloc(sr, 0.18f);
    Noise n; float prev = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        float env = std::min(1.f, t / 0.02f) * std::exp(-t * 22.f);
        float x = n.next();
        v[i] = (x - prev) * env;
        prev = x;
    }
    normalize(v, 0.55f);
    return v;
}

std::vector<float> crash(int sr) {
    auto v = hat(sr, 1.6f, 2.6f);
    normalize(v, 0.6f);
    return v;
}

std::vector<float> vocal(int sr, float pitch, float f1, float f2) {
    auto v = alloc(sr, 0.35f);
    BandPass a, b; float ph = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        ph += pitch * (1.f + 0.01f * std::sin(t * 30.f)) / sr;
        float saw = 2.f * std::fmod(ph, 1.f) - 1.f;
        float env = std::min(1.f, t / 0.015f) * std::exp(-t * 5.f);
        v[i] = (a.process(saw, f1, 6.f, sr) + 0.7f * b.process(saw, f2, 8.f, sr)) * env;
    }
    normalize(v, 0.8f);
    return v;
}

std::vector<float> riser(int sr) {
    auto v = alloc(sr, 1.6f);
    Noise n; BandPass bp;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        float k = t / 1.6f;
        v[i] = bp.process(n.next(), 300.f + 6000.f * k * k, 3.f, sr) * k;
    }
    normalize(v, 0.7f);
    return v;
}

std::vector<float> scratch(int sr) {
    auto v = alloc(sr, 0.3f);
    float ph = 0;
    for (size_t i = 0; i < v.size(); ++i) {
        float t = i / static_cast<float>(sr);
        float f = 260.f + 220.f * std::sin(kTwoPi * 7.f * t);
        ph += f / sr;
        float saw = 2.f * std::fmod(ph, 1.f) - 1.f;
        v[i] = saw * std::exp(-t * 6.f) * (0.6f + 0.4f * std::sin(kTwoPi * 14.f * t));
    }
    normalize(v, 0.6f);
    return v;
}

} // namespace

void SoundBank::build(int sr) {
    sampleRate = sr;
    sounds[0] = kick(sr);
    sounds[1] = snare(sr);
    sounds[2] = hat(sr, 0.12f, 45.f);
    sounds[3] = hat(sr, 0.6f, 6.f);
    sounds[4] = clap(sr);
    sounds[5] = rim(sr);
    sounds[6] = bass808(sr, 65.41f);   // C2
    sounds[7] = bass808(sr, 77.78f);   // D#2
    sounds[8] = tom(sr, 130.f, 90.f);
    sounds[9] = tom(sr, 220.f, 160.f);
    sounds[10] = shaker(sr);
    sounds[11] = crash(sr);
    sounds[12] = vocal(sr, 220.f, 800.f, 1200.f);
    sounds[13] = vocal(sr, 330.f, 500.f, 900.f);
    sounds[14] = riser(sr);
    sounds[15] = scratch(sr);
}

} // namespace beatlab
