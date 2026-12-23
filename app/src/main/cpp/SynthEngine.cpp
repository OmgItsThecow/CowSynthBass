#include "SynthEngine.h"

#include <algorithm>
#include <android/log.h>
#include <cmath>

namespace cowbass {

namespace {
constexpr float kTwoPi = 6.28318530717958647692f;
constexpr const char* kTag = "CowBassEngine";
}

SynthEngine::SynthEngine() {
    // Default punchy analog bass patch
    setParam(static_cast<int>(ParamId::OscWave), 0.0f);       // Saw
    setParam(static_cast<int>(ParamId::SubLevel), 0.55f);
    setParam(static_cast<int>(ParamId::SubOctave), 1.0f);     // -1 oct
    setParam(static_cast<int>(ParamId::SubWave), 0.0f);       // Sine
    setParam(static_cast<int>(ParamId::Cutoff), 650.0f);
    setParam(static_cast<int>(ParamId::Resonance), 0.25f);
    setParam(static_cast<int>(ParamId::FilterEnvAmt), 0.65f);
    setParam(static_cast<int>(ParamId::Drive), 0.2f);
    setParam(static_cast<int>(ParamId::Glide), 0.02f);
    setParam(static_cast<int>(ParamId::AmpAttack), 0.005f);
    setParam(static_cast<int>(ParamId::AmpDecay), 0.28f);
    setParam(static_cast<int>(ParamId::AmpSustain), 0.55f);
    setParam(static_cast<int>(ParamId::AmpRelease), 0.14f);
    setParam(static_cast<int>(ParamId::FiltAttack), 0.004f);
    setParam(static_cast<int>(ParamId::FiltDecay), 0.22f);
    setParam(static_cast<int>(ParamId::FiltSustain), 0.15f);
    setParam(static_cast<int>(ParamId::FiltRelease), 0.12f);
    setParam(static_cast<int>(ParamId::LfoRate), 3.2f);
    setParam(static_cast<int>(ParamId::LfoDepth), 0.0f);
    setParam(static_cast<int>(ParamId::LfoTarget), 0.0f);
    setParam(static_cast<int>(ParamId::MasterVolume), 0.78f);
    setParam(static_cast<int>(ParamId::DrumVolume), 0.72f);
    setParam(static_cast<int>(ParamId::DrumKit), 0.0f);       // P-Funk kit
}

SynthEngine::~SynthEngine() {
    stop();
}

bool SynthEngine::start() {
    stop();

    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Mono)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(stream_);
    if (result != oboe::Result::OK || !stream_) {
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Failed to open stream: %s",
                            oboe::convertToText(result));
        return false;
    }

    sampleRate_ = static_cast<float>(stream_->getSampleRate());
    ampEnv_.setSampleRate(sampleRate_);
    filterEnv_.setSampleRate(sampleRate_);
    stream_->setBufferSizeInFrames(stream_->getFramesPerBurst() * 2);

    result = stream_->requestStart();
    if (result != oboe::Result::OK) {
        __android_log_print(ANDROID_LOG_ERROR, kTag, "Failed to start stream: %s",
                            oboe::convertToText(result));
        stream_->close();
        stream_.reset();
        return false;
    }
    return true;
}

void SynthEngine::stop() {
    if (stream_) {
        stream_->stop();
        stream_->close();
        stream_.reset();
    }
}

void SynthEngine::noteOn(int midiNote, float velocity) {
    targetMidi_.store(static_cast<float>(std::clamp(midiNote, 12, 96)), std::memory_order_relaxed);
    velocity_.store(std::clamp(velocity, 0.05f, 1.0f), std::memory_order_relaxed);
    activeNote_.store(midiNote, std::memory_order_relaxed);
    gateOnCounter_.fetch_add(1, std::memory_order_release);
}

void SynthEngine::glideToNote(int midiNote) {
    targetMidi_.store(static_cast<float>(std::clamp(midiNote, 12, 96)), std::memory_order_relaxed);
    activeNote_.store(midiNote, std::memory_order_relaxed);
}

void SynthEngine::noteOff(int midiNote) {
    if (activeNote_.load(std::memory_order_relaxed) == midiNote) {
        activeNote_.store(-1, std::memory_order_relaxed);
        gateOffCounter_.fetch_add(1, std::memory_order_release);
    }
}

void SynthEngine::allNotesOff() {
    activeNote_.store(-1, std::memory_order_relaxed);
    gateOffCounter_.fetch_add(1, std::memory_order_release);
}

void SynthEngine::triggerDrum(int drumId, float velocity) {
    if (drumId < 0 || drumId >= 4) return;
    drumVel_[drumId].store(std::clamp(velocity, 0.05f, 1.0f), std::memory_order_relaxed);
    drumTrigCounter_[drumId].fetch_add(1, std::memory_order_release);
}

void SynthEngine::setParam(int paramId, float value) {
    if (paramId >= 0 && paramId < static_cast<int>(ParamId::COUNT)) {
        params_[paramId].store(value, std::memory_order_relaxed);
    }
}

float SynthEngine::getParam(int paramId) const {
    if (paramId >= 0 && paramId < static_cast<int>(ParamId::COUNT)) {
        return params_[paramId].load(std::memory_order_relaxed);
    }
    return 0.0f;
}

float SynthEngine::polyBlep(float t, float dt) {
    if (t < dt) {
        t /= dt;
        return t + t - t * t - 1.0f;
    } else if (t > 1.0f - dt) {
        t = (t - 1.0f) / dt;
        return t * t + t + t + 1.0f;
    }
    return 0.0f;
}

float SynthEngine::midiToFreq(float midi) {
    return 440.0f * std::pow(2.0f, (midi - 69.0f) / 12.0f);
}

float SynthEngine::renderOsc(float phase, float dt, Waveform wave) const {
    switch (wave) {
        case Waveform::Saw: {
            float v = 2.0f * phase - 1.0f;
            v -= polyBlep(phase, dt);
            return v;
        }
        case Waveform::Square: {
            float v = phase < 0.5f ? 1.0f : -1.0f;
            v += polyBlep(phase, dt);
            v -= polyBlep(std::fmod(phase + 0.5f, 1.0f), dt);
            return v;
        }
        case Waveform::Triangle: {
            return 2.0f * std::fabs(2.0f * phase - 1.0f) - 1.0f;
        }
        case Waveform::Sine:
        default:
            return std::sin(phase * kTwoPi);
    }
}

float SynthEngine::renderSample() {
    // Handle gate transitions queued from UI/sequencer thread
    const uint32_t onCount = gateOnCounter_.load(std::memory_order_acquire);
    if (onCount != lastGateOn_) {
        lastGateOn_ = onCount;
        ampEnv_.gate(true);
        filterEnv_.gate(true);
    }
    const uint32_t offCount = gateOffCounter_.load(std::memory_order_acquire);
    if (offCount != lastGateOff_ && activeNote_.load(std::memory_order_relaxed) == -1) {
        lastGateOff_ = offCount;
        ampEnv_.gate(false);
        filterEnv_.gate(false);
    }

    const float sr = sampleRate_;
    const auto p = [&](ParamId id) { return params_[static_cast<int>(id)].load(std::memory_order_relaxed); };

    // Portamento / Glide
    const float targetMidi = targetMidi_.load(std::memory_order_relaxed);
    const float glideSec = std::clamp(p(ParamId::Glide), 0.0f, 0.5f);
    if (glideSec <= 0.001f) {
        currentMidi_ = targetMidi;
    } else {
        const float coeff = std::exp(-1.0f / (glideSec * sr));
        currentMidi_ = targetMidi + (currentMidi_ - targetMidi) * coeff;
    }

    // LFO
    const float lfoRate = std::clamp(p(ParamId::LfoRate), 0.1f, 20.0f);
    const float lfoDepth = std::clamp(p(ParamId::LfoDepth), 0.0f, 1.0f);
    const auto lfoTarget = static_cast<LfoTarget>(static_cast<int>(p(ParamId::LfoTarget)));
    lfoPhase_ += lfoRate / sr;
    if (lfoPhase_ >= 1.0f) lfoPhase_ -= 1.0f;
    const float lfoVal = std::sin(lfoPhase_ * kTwoPi);

    // Pitch modulation
    float pitchMidi = currentMidi_;
    if (lfoTarget == LfoTarget::Pitch) {
        pitchMidi += lfoVal * lfoDepth * 2.0f; // +/- 2 semitones
    }
    const float freq = midiToFreq(pitchMidi);
    const float dt = freq / sr;

    // Main Oscillator
    oscPhase_ += dt;
    if (oscPhase_ >= 1.0f) oscPhase_ -= 1.0f;
    const auto mainWave = static_cast<Waveform>(static_cast<int>(p(ParamId::OscWave)));
    const float mainOsc = renderOsc(oscPhase_, dt, mainWave);

    // Sub Oscillator (-1 or -2 octaves)
    const float subOct = p(ParamId::SubOctave) >= 1.5f ? 0.25f : 0.5f;
    const float subDt = dt * subOct;
    subPhase_ += subDt;
    if (subPhase_ >= 1.0f) subPhase_ -= 1.0f;
    const Waveform subWave = p(ParamId::SubWave) >= 0.5f ? Waveform::Square : Waveform::Sine;
    const float subOsc = renderOsc(subPhase_, subDt, subWave);
    const float subLevel = std::clamp(p(ParamId::SubLevel), 0.0f, 1.0f);

    float signal = (mainOsc * 0.7f + subOsc * subLevel * 0.7f);

    // Pre-filter drive / saturation
    const float drive = std::clamp(p(ParamId::Drive), 0.0f, 1.0f);
    const float driveGain = 1.0f + drive * 6.0f;
    signal = std::tanh(signal * driveGain);

    // Envelopes
    const float ampEnvVal = ampEnv_.next(
        p(ParamId::AmpAttack), p(ParamId::AmpDecay),
        p(ParamId::AmpSustain), p(ParamId::AmpRelease));
    const float filtEnvVal = filterEnv_.next(
        p(ParamId::FiltAttack), p(ParamId::FiltDecay),
        p(ParamId::FiltSustain), p(ParamId::FiltRelease));

    // 4-pole ladder-style resonant low-pass filter
    float cutoff = std::clamp(p(ParamId::Cutoff), 40.0f, 16000.0f);
    const float envAmt = std::clamp(p(ParamId::FilterEnvAmt), 0.0f, 1.0f);
    float modOctaves = filtEnvVal * envAmt * 5.0f;
    if (lfoTarget == LfoTarget::Filter) {
        modOctaves += lfoVal * lfoDepth * 2.5f;
    }
    cutoff = std::clamp(cutoff * std::pow(2.0f, modOctaves), 40.0f, std::min(18000.0f, sr * 0.42f));

    const float f = std::clamp(2.0f * std::sin(3.14159265f * cutoff / sr), 0.005f, 0.99f);
    const float res = std::clamp(p(ParamId::Resonance), 0.0f, 0.95f) * 3.8f;

    const float fbInput = signal - res * lp4_;
    lp1_ += f * (std::tanh(fbInput) - lp1_);
    lp2_ += f * (lp1_ - lp2_);
    lp3_ += f * (lp2_ - lp3_);
    lp4_ += f * (lp3_ - lp4_);

    float out = lp4_ * ampEnvVal * velocity_.load(std::memory_order_relaxed);
    if (lfoTarget == LfoTarget::Amp) {
        out *= 1.0f - (0.5f * (lfoVal + 1.0f) * lfoDepth * 0.7f);
    }

    const float master = std::clamp(p(ParamId::MasterVolume), 0.0f, 1.0f);
    return std::tanh(out * master * 1.4f);
}

float SynthEngine::nextNoise() {
    // Fast xorshift32 white noise in [-1, 1]
    uint32_t x = noiseSeed_;
    x ^= x << 13;
    x ^= x >> 17;
    x ^= x << 5;
    noiseSeed_ = x;
    return (static_cast<float>(x & 0x00FFFFFFu) / 8388608.0f) - 1.0f;
}

float SynthEngine::renderDrums() {
    struct DrumKitParams {
        float kickBaseHz;
        float kickSweepHz;
        float kickDrive;
        float kickDecaySec;
        float kickPitchDecaySec;
        float kickLevel;
        float snareFreqHz;
        float snareBodyLevel;
        float snareBodyDecaySec;
        float snareHp;
        float snareNoiseLevel;
        float snareNoiseDecaySec;
        float chHp;
        float chLevel;
        float chDecaySec;
        float ohHp;
        float ohLevel;
        float ohDecaySec;
    };

    static constexpr DrumKitParams kKits[4] = {
        // 0: P-Funk — deep punchy analog funk kit
        {46.0f, 135.0f, 1.8f, 0.19f, 0.036f, 0.88f,
         180.0f, 0.48f, 0.070f, 0.70f, 0.62f, 0.110f,
         0.84f, 0.34f, 0.034f, 0.82f, 0.32f, 0.19f},
        // 1: Ghost — tight crisp jazz-funk studio kit
        {58.0f, 120.0f, 1.3f, 0.11f, 0.026f, 0.80f,
         240.0f, 0.42f, 0.045f, 0.78f, 0.68f, 0.075f,
         0.91f, 0.32f, 0.024f, 0.89f, 0.30f, 0.14f},
        // 2: Disco — big open vintage 70s kit
        {52.0f, 155.0f, 1.5f, 0.16f, 0.030f, 0.86f,
         195.0f, 0.45f, 0.080f, 0.66f, 0.72f, 0.170f,
         0.88f, 0.36f, 0.032f, 0.85f, 0.38f, 0.26f},
        // 3: Break — gritty heavy breakbeat kit
        {44.0f, 190.0f, 2.6f, 0.13f, 0.024f, 0.90f,
         215.0f, 0.50f, 0.060f, 0.62f, 0.76f, 0.140f,
         0.90f, 0.35f, 0.022f, 0.88f, 0.33f, 0.13f}
    };

    const float sr = sampleRate_;
    const int kitIdx = std::clamp(
        static_cast<int>(params_[static_cast<int>(ParamId::DrumKit)].load(std::memory_order_relaxed)),
        0, 3);
    const DrumKitParams& kit = kKits[kitIdx];

    // Check lock-free triggers
    for (int d = 0; d < 4; ++d) {
        const uint32_t c = drumTrigCounter_[d].load(std::memory_order_acquire);
        if (c != lastDrumTrig_[d]) {
            lastDrumTrig_[d] = c;
            const float vel = drumVel_[d].load(std::memory_order_relaxed);
            switch (static_cast<DrumId>(d)) {
                case DrumId::Kick:
                    kickPhase_ = 0.0f;
                    kickEnv_ = 1.0f;
                    kickPitchEnv_ = 1.0f;
                    kickGain_ = vel;
                    break;
                case DrumId::Snare:
                    snarePhase_ = 0.0f;
                    snareBodyEnv_ = 1.0f;
                    snareNoiseEnv_ = 1.0f;
                    snareGain_ = vel;
                    break;
                case DrumId::ClosedHat:
                    chEnv_ = 1.0f;
                    chGain_ = vel;
                    ohEnv_ *= 0.25f; // choke open hat
                    break;
                case DrumId::OpenHat:
                    ohEnv_ = 1.0f;
                    ohGain_ = vel;
                    break;
            }
        }
    }

    float drumSum = 0.0f;

    // Kick
    if (kickEnv_ > 0.0005f) {
        const float freq = kit.kickBaseHz + kit.kickSweepHz * kickPitchEnv_;
        kickPhase_ += freq / sr;
        if (kickPhase_ >= 1.0f) kickPhase_ -= 1.0f;
        drumSum += std::tanh(std::sin(kickPhase_ * kTwoPi) * kit.kickDrive) * kickEnv_ * kickGain_ * kit.kickLevel;
        kickEnv_ *= std::exp(-1.0f / (sr * kit.kickDecaySec));
        kickPitchEnv_ *= std::exp(-1.0f / (sr * kit.kickPitchDecaySec));
    }

    // Snare
    if (snareNoiseEnv_ > 0.0005f || snareBodyEnv_ > 0.0005f) {
        snarePhase_ += kit.snareFreqHz / sr;
        if (snarePhase_ >= 1.0f) snarePhase_ -= 1.0f;
        const float body = std::sin(snarePhase_ * kTwoPi) * snareBodyEnv_ * kit.snareBodyLevel;
        const float n = nextNoise();
        snareHp_ = kit.snareHp * (snareHp_ + n - snarePrevNoise_);
        snarePrevNoise_ = n;
        const float snap = snareHp_ * snareNoiseEnv_ * kit.snareNoiseLevel;
        drumSum += (body + snap) * snareGain_;
        snareBodyEnv_ *= std::exp(-1.0f / (sr * kit.snareBodyDecaySec));
        snareNoiseEnv_ *= std::exp(-1.0f / (sr * kit.snareNoiseDecaySec));
    }

    // Closed Hi-Hat
    if (chEnv_ > 0.0005f) {
        const float n = nextNoise();
        chHp_ = kit.chHp * (chHp_ + n - chPrevNoise_);
        chPrevNoise_ = n;
        drumSum += chHp_ * chEnv_ * chGain_ * kit.chLevel;
        chEnv_ *= std::exp(-1.0f / (sr * kit.chDecaySec));
    }

    // Open Hi-Hat
    if (ohEnv_ > 0.0005f) {
        const float n = nextNoise();
        ohHp_ = kit.ohHp * (ohHp_ + n - ohPrevNoise_);
        ohPrevNoise_ = n;
        drumSum += ohHp_ * ohEnv_ * ohGain_ * kit.ohLevel;
        ohEnv_ *= std::exp(-1.0f / (sr * kit.ohDecaySec));
    }

    return drumSum;
}

oboe::DataCallbackResult SynthEngine::onAudioReady(
    oboe::AudioStream* /*stream*/,
    void* audioData,
    int32_t numFrames) {
    auto* out = static_cast<float*>(audioData);
    const float drumVol = std::clamp(
        params_[static_cast<int>(ParamId::DrumVolume)].load(std::memory_order_relaxed), 0.0f, 1.0f);
    for (int32_t i = 0; i < numFrames; ++i) {
        const float bass = renderSample();
        const float drums = renderDrums() * drumVol;
        out[i] = std::tanh(bass + drums * 0.9f);
    }
    return oboe::DataCallbackResult::Continue;
}

void SynthEngine::onErrorAfterClose(oboe::AudioStream* /*stream*/, oboe::Result error) {
    if (error == oboe::Result::ErrorDisconnected) {
        __android_log_print(ANDROID_LOG_WARN, kTag, "Audio stream disconnected, restarting...");
        stream_.reset();
        start();
    }
}

} // namespace cowbass
