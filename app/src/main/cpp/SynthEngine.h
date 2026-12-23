#pragma once

#include <atomic>
#include <cmath>
#include <cstdint>
#include <memory>
#include <oboe/Oboe.h>

namespace cowbass {

enum class Waveform : int {
    Saw = 0,
    Square = 1,
    Triangle = 2,
    Sine = 3
};

enum class LfoTarget : int {
    Filter = 0,
    Pitch = 1,
    Amp = 2
};

enum class ParamId : int {
    OscWave = 0,
    SubLevel = 1,
    SubOctave = 2,      // 1 = -1 oct, 2 = -2 oct
    SubWave = 3,        // 0 = Sine, 1 = Square
    Cutoff = 4,         // 40.0 .. 16000.0 Hz
    Resonance = 5,      // 0.0 .. 0.95
    FilterEnvAmt = 6,   // 0.0 .. 1.0
    Drive = 7,          // 0.0 .. 1.0
    Glide = 8,          // 0.0 .. 0.4 seconds
    AmpAttack = 9,      // 0.001 .. 1.0 s
    AmpDecay = 10,      // 0.005 .. 2.0 s
    AmpSustain = 11,    // 0.0 .. 1.0
    AmpRelease = 12,    // 0.005 .. 2.5 s
    FiltAttack = 13,    // 0.001 .. 1.0 s
    FiltDecay = 14,     // 0.005 .. 2.0 s
    FiltSustain = 15,   // 0.0 .. 1.0
    FiltRelease = 16,   // 0.005 .. 2.5 s
    LfoRate = 17,       // 0.1 .. 20.0 Hz
    LfoDepth = 18,      // 0.0 .. 1.0
    LfoTarget = 19,     // 0 = Filter, 1 = Pitch, 2 = Amp
    MasterVolume = 20,  // 0.0 .. 1.0
    DrumVolume = 21,    // 0.0 .. 1.0
    DrumKit = 22,       // 0 = P-Funk, 1 = Ghost, 2 = Disco, 3 = Break
    COUNT = 23
};

enum class DrumId : int {
    Kick = 0,
    Snare = 1,
    ClosedHat = 2,
    OpenHat = 3
};

class Adsr {
public:
    void setSampleRate(float sr) { sampleRate_ = sr > 1.0f ? sr : 48000.0f; }

    void gate(bool on) {
        if (on) {
            state_ = State::Attack;
        } else if (state_ != State::Idle) {
            state_ = State::Release;
        }
    }

    float next(float attack, float decay, float sustain, float release) {
        const float sr = sampleRate_;
        switch (state_) {
            case State::Idle:
                value_ = 0.0f;
                break;
            case State::Attack: {
                const float step = 1.0f / std::max(1.0f, attack * sr);
                value_ += step;
                if (value_ >= 1.0f) {
                    value_ = 1.0f;
                    state_ = State::Decay;
                }
                break;
            }
            case State::Decay: {
                const float coeff = std::exp(-1.0f / std::max(1.0f, decay * sr * 0.35f));
                value_ = sustain + (value_ - sustain) * coeff;
                if (std::fabs(value_ - sustain) < 0.0005f) {
                    value_ = sustain;
                    state_ = State::Sustain;
                }
                break;
            }
            case State::Sustain:
                value_ = sustain;
                break;
            case State::Release: {
                const float coeff = std::exp(-1.0f / std::max(1.0f, release * sr * 0.35f));
                value_ *= coeff;
                if (value_ < 0.0005f) {
                    value_ = 0.0f;
                    state_ = State::Idle;
                }
                break;
            }
        }
        return value_;
    }

    void reset() {
        state_ = State::Idle;
        value_ = 0.0f;
    }

private:
    enum class State { Idle, Attack, Decay, Sustain, Release };
    State state_ = State::Idle;
    float value_ = 0.0f;
    float sampleRate_ = 48000.0f;
};

class SynthEngine : public oboe::AudioStreamDataCallback,
                    public oboe::AudioStreamErrorCallback {
public:
    SynthEngine();
    ~SynthEngine() override;

    bool start();
    void stop();

    void noteOn(int midiNote, float velocity);
    void glideToNote(int midiNote);
    void noteOff(int midiNote);
    void allNotesOff();
    void triggerDrum(int drumId, float velocity);

    void setParam(int paramId, float value);
    float getParam(int paramId) const;

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* stream,
        void* audioData,
        int32_t numFrames) override;

    void onErrorAfterClose(
        oboe::AudioStream* stream,
        oboe::Result error) override;

private:
    static float polyBlep(float t, float dt);
    static float midiToFreq(float midi);
    float renderOsc(float phase, float dt, Waveform wave) const;
    float renderSample();
    float renderDrums();
    float nextNoise();

    std::shared_ptr<oboe::AudioStream> stream_;
    float sampleRate_ = 48000.0f;

    std::atomic<float> params_[static_cast<int>(ParamId::COUNT)];

    // Note state (atomics for lock-free UI -> audio thread updates)
    std::atomic<int> activeNote_{-1};
    std::atomic<float> targetMidi_{36.0f};
    std::atomic<float> velocity_{0.0f};
    std::atomic<uint32_t> gateOnCounter_{0};
    std::atomic<uint32_t> gateOffCounter_{0};
    uint32_t lastGateOn_ = 0;
    uint32_t lastGateOff_ = 0;

    // Lock-free drum trigger queues (4 voices)
    std::atomic<uint32_t> drumTrigCounter_[4] = {{0}, {0}, {0}, {0}};
    std::atomic<float> drumVel_[4] = {{0.0f}, {0.0f}, {0.0f}, {0.0f}};
    uint32_t lastDrumTrig_[4] = {0, 0, 0, 0};

    // Drum DSP state
    float kickPhase_ = 0.0f, kickEnv_ = 0.0f, kickPitchEnv_ = 0.0f, kickGain_ = 0.0f;
    float snarePhase_ = 0.0f, snareBodyEnv_ = 0.0f, snareNoiseEnv_ = 0.0f, snareGain_ = 0.0f;
    float snareHp_ = 0.0f, snarePrevNoise_ = 0.0f;
    float chEnv_ = 0.0f, chGain_ = 0.0f, chHp_ = 0.0f, chPrevNoise_ = 0.0f;
    float ohEnv_ = 0.0f, ohGain_ = 0.0f, ohHp_ = 0.0f, ohPrevNoise_ = 0.0f;
    uint32_t noiseSeed_ = 0x12345678u;

    // Audio-thread DSP state
    float currentMidi_ = 36.0f;
    float oscPhase_ = 0.0f;
    float subPhase_ = 0.0f;
    float lfoPhase_ = 0.0f;
    float lp1_ = 0.0f, lp2_ = 0.0f, lp3_ = 0.0f, lp4_ = 0.0f;
    Adsr ampEnv_;
    Adsr filterEnv_;
};

} // namespace cowbass
