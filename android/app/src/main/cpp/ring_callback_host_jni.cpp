// The callback side of a ring, for the JVM tests (RingCallbackSide.kt). Host build only; the app
// reaches these calls from the Oboe callbacks in voice_stream.cpp instead.
#include <jni.h>

#include "ring_buffer.h"

using tabletalk::RingBuffer;

extern "C" {

JNIEXPORT void JNICALL Java_app_tabletalk_android_RingCallbackSide_capture(
    JNIEnv* env, jobject, jlong handle, jshortArray pcm) {
    const jsize count = env->GetArrayLength(pcm);
    jshort* samples = env->GetShortArrayElements(pcm, nullptr);
    if (samples == nullptr) return;
    reinterpret_cast<RingBuffer*>(handle)->write(samples, static_cast<size_t>(count));
    env->ReleaseShortArrayElements(pcm, samples, JNI_ABORT);
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_RingCallbackSide_play(
    JNIEnv* env, jobject, jlong handle, jshortArray pcm) {
    const jsize count = env->GetArrayLength(pcm);
    jshort* samples = env->GetShortArrayElements(pcm, nullptr);
    if (samples == nullptr) return;
    reinterpret_cast<RingBuffer*>(handle)->readOrSilence(samples, static_cast<size_t>(count));
    env->ReleaseShortArrayElements(pcm, samples, 0);
}

}  // extern "C"
