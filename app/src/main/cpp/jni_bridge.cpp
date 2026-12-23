#include <jni.h>
#include <memory>
#include "SynthEngine.h"

namespace {
std::unique_ptr<cowbass::SynthEngine> gEngine;
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeStart(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (!gEngine) {
        gEngine = std::make_unique<cowbass::SynthEngine>();
    }
    return gEngine->start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeStop(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (gEngine) {
        gEngine->stop();
    }
}

JNIEXPORT void JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeNoteOn(
    JNIEnv* /*env*/, jobject /*thiz*/, jint midiNote, jfloat velocity) {
    if (gEngine) {
        gEngine->noteOn(midiNote, velocity);
    }
}

JNIEXPORT void JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeGlideToNote(
    JNIEnv* /*env*/, jobject /*thiz*/, jint midiNote) {
    if (gEngine) {
        gEngine->glideToNote(midiNote);
    }
}

JNIEXPORT void JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeNoteOff(
    JNIEnv* /*env*/, jobject /*thiz*/, jint midiNote) {
    if (gEngine) {
        gEngine->noteOff(midiNote);
    }
}

JNIEXPORT void JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeAllNotesOff(
    JNIEnv* /*env*/, jobject /*thiz*/) {
    if (gEngine) {
        gEngine->allNotesOff();
    }
}

JNIEXPORT void JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeSetParam(
    JNIEnv* /*env*/, jobject /*thiz*/, jint paramId, jfloat value) {
    if (gEngine) {
        gEngine->setParam(paramId, value);
    }
}

JNIEXPORT void JNICALL
Java_com_cowbass_synth_audio_NativeSynth_nativeTriggerDrum(
    JNIEnv* /*env*/, jobject /*thiz*/, jint drumId, jfloat velocity) {
    if (gEngine) {
        gEngine->triggerDrum(drumId, velocity);
    }
}

} // extern "C"
