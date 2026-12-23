package com.cowbass.synth.audio

object ParamId {
    const val OSC_WAVE = 0
    const val SUB_LEVEL = 1
    const val SUB_OCTAVE = 2
    const val SUB_WAVE = 3
    const val CUTOFF = 4
    const val RESONANCE = 5
    const val FILTER_ENV_AMT = 6
    const val DRIVE = 7
    const val GLIDE = 8
    const val AMP_ATTACK = 9
    const val AMP_DECAY = 10
    const val AMP_SUSTAIN = 11
    const val AMP_RELEASE = 12
    const val FILT_ATTACK = 13
    const val FILT_DECAY = 14
    const val FILT_SUSTAIN = 15
    const val FILT_RELEASE = 16
    const val LFO_RATE = 17
    const val LFO_DEPTH = 18
    const val LFO_TARGET = 19
    const val MASTER_VOLUME = 20
    const val DRUM_VOLUME = 21
    const val DRUM_KIT = 22
}

object DrumId {
    const val KICK = 0
    const val SNARE = 1
    const val CLOSED_HAT = 2
    const val OPEN_HAT = 3
}

object NativeSynth {
    init {
        System.loadLibrary("cowbass")
    }

    external fun nativeStart(): Boolean
    external fun nativeStop()
    external fun nativeNoteOn(midiNote: Int, velocity: Float)
    external fun nativeGlideToNote(midiNote: Int)
    external fun nativeNoteOff(midiNote: Int)
    external fun nativeAllNotesOff()
    external fun nativeSetParam(paramId: Int, value: Float)
    external fun nativeTriggerDrum(drumId: Int, velocity: Float)

    fun start(): Boolean = nativeStart()
    fun stop() = nativeStop()
    fun noteOn(midiNote: Int, velocity: Float = 0.9f) = nativeNoteOn(midiNote, velocity)
    fun glideToNote(midiNote: Int) = nativeGlideToNote(midiNote)
    fun noteOff(midiNote: Int) = nativeNoteOff(midiNote)
    fun allNotesOff() = nativeAllNotesOff()
    fun setParam(paramId: Int, value: Float) = nativeSetParam(paramId, value)
    fun triggerDrum(drumId: Int, velocity: Float = 0.9f) = nativeTriggerDrum(drumId, velocity)
}
