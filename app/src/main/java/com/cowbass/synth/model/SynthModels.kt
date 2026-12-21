package com.cowbass.synth.model

import com.cowbass.synth.audio.NativeSynth
import com.cowbass.synth.audio.ParamId

data class SynthParams(
    val oscWave: Int = 0,         // 0=Saw, 1=Square, 2=Tri, 3=Sine
    val subLevel: Float = 0.55f,
    val subOctave: Int = 1,       // 1=-1 oct, 2=-2 oct
    val subWave: Int = 0,         // 0=Sine, 1=Square
    val cutoff: Float = 650f,     // 40..16000 Hz
    val resonance: Float = 0.25f, // 0..0.95
    val filterEnvAmt: Float = 0.65f,
    val drive: Float = 0.2f,
    val glide: Float = 0.02f,     // 0..0.4s
    val ampAttack: Float = 0.005f,
    val ampDecay: Float = 0.28f,
    val ampSustain: Float = 0.55f,
    val ampRelease: Float = 0.14f,
    val filtAttack: Float = 0.004f,
    val filtDecay: Float = 0.22f,
    val filtSustain: Float = 0.15f,
    val filtRelease: Float = 0.12f,
    val lfoRate: Float = 3.2f,    // 0.1..20 Hz
    val lfoDepth: Float = 0.0f,
    val lfoTarget: Int = 0,       // 0=Filter, 1=Pitch, 2=Amp
    val masterVolume: Float = 0.78f
) {
    fun applyToEngine() {
        NativeSynth.setParam(ParamId.OSC_WAVE, oscWave.toFloat())
        NativeSynth.setParam(ParamId.SUB_LEVEL, subLevel)
        NativeSynth.setParam(ParamId.SUB_OCTAVE, subOctave.toFloat())
        NativeSynth.setParam(ParamId.SUB_WAVE, subWave.toFloat())
        NativeSynth.setParam(ParamId.CUTOFF, cutoff)
        NativeSynth.setParam(ParamId.RESONANCE, resonance)
        NativeSynth.setParam(ParamId.FILTER_ENV_AMT, filterEnvAmt)
        NativeSynth.setParam(ParamId.DRIVE, drive)
        NativeSynth.setParam(ParamId.GLIDE, glide)
        NativeSynth.setParam(ParamId.AMP_ATTACK, ampAttack)
        NativeSynth.setParam(ParamId.AMP_DECAY, ampDecay)
        NativeSynth.setParam(ParamId.AMP_SUSTAIN, ampSustain)
        NativeSynth.setParam(ParamId.AMP_RELEASE, ampRelease)
        NativeSynth.setParam(ParamId.FILT_ATTACK, filtAttack)
        NativeSynth.setParam(ParamId.FILT_DECAY, filtDecay)
        NativeSynth.setParam(ParamId.FILT_SUSTAIN, filtSustain)
        NativeSynth.setParam(ParamId.FILT_RELEASE, filtRelease)
        NativeSynth.setParam(ParamId.LFO_RATE, lfoRate)
        NativeSynth.setParam(ParamId.LFO_DEPTH, lfoDepth)
        NativeSynth.setParam(ParamId.LFO_TARGET, lfoTarget.toFloat())
        NativeSynth.setParam(ParamId.MASTER_VOLUME, masterVolume)
    }
}

data class SynthPreset(
    val name: String,
    val params: SynthParams
)

object FactoryPresets {
    val all = listOf(
        SynthPreset(
            name = "Analog Punch",
            params = SynthParams(
                oscWave = 0, subLevel = 0.55f, subOctave = 1, subWave = 0,
                cutoff = 620f, resonance = 0.25f, filterEnvAmt = 0.68f,
                drive = 0.22f, glide = 0.015f,
                ampDecay = 0.28f, ampSustain = 0.5f, filtDecay = 0.20f, filtSustain = 0.12f
            )
        ),
        SynthPreset(
            name = "Deep Sub",
            params = SynthParams(
                oscWave = 3, subLevel = 0.90f, subOctave = 1, subWave = 0,
                cutoff = 240f, resonance = 0.08f, filterEnvAmt = 0.22f,
                drive = 0.12f, glide = 0.06f,
                ampAttack = 0.008f, ampDecay = 0.4f, ampSustain = 0.85f, ampRelease = 0.25f
            )
        ),
        SynthPreset(
            name = "Acid Growl",
            params = SynthParams(
                oscWave = 0, subLevel = 0.25f, subOctave = 1, subWave = 1,
                cutoff = 380f, resonance = 0.82f, filterEnvAmt = 0.92f,
                drive = 0.65f, glide = 0.045f,
                ampDecay = 0.20f, ampSustain = 0.20f, filtDecay = 0.18f, filtSustain = 0.05f
            )
        ),
        SynthPreset(
            name = "Hollow Square",
            params = SynthParams(
                oscWave = 1, subLevel = 0.45f, subOctave = 2, subWave = 0,
                cutoff = 900f, resonance = 0.35f, filterEnvAmt = 0.45f,
                drive = 0.30f, glide = 0.025f,
                ampDecay = 0.35f, ampSustain = 0.65f, filtDecay = 0.28f, filtSustain = 0.25f
            )
        ),
        SynthPreset(
            name = "Wobble Bass",
            params = SynthParams(
                oscWave = 0, subLevel = 0.65f, subOctave = 1, subWave = 1,
                cutoff = 420f, resonance = 0.58f, filterEnvAmt = 0.20f,
                drive = 0.55f, glide = 0.03f,
                lfoRate = 4.5f, lfoDepth = 0.78f, lfoTarget = 0,
                ampSustain = 0.9f
            )
        )
    )
}

data class SequencerStep(
    val active: Boolean = false,
    val noteOffset: Int = 0, // semitones relative to baseNote
    val accent: Boolean = false
)
