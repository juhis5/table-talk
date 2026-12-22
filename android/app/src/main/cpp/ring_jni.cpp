// JNI bindings behind NativeRing.kt. A handle is a RingBuffer pointer; Kotlin owns its lifetime.
#include <jni.h>

#include "ring_buffer.h"

using tabletalk::RingBuffer;

namespace {

RingBuffer* asRing(jlong handle) { return reinterpret_cast<RingBuffer*>(handle); }

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL Java_app_tabletalk_android_RingNative_create(JNIEnv*, jobject, jint capacity) {
    return reinterpret_cast<jlong>(new RingBuffer(static_cast<size_t>(capacity)));
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_RingNative_destroy(JNIEnv*, jobject, jlong handle) {
    delete asRing(handle);
}

JNIEXPORT jboolean JNICALL Java_app_tabletalk_android_RingNative_write(
    JNIEnv* env, jobject, jlong handle, jshortArray pcm) {
    const jsize count = env->GetArrayLength(pcm);
    auto* samples = static_cast<jshort*>(env->GetPrimitiveArrayCritical(pcm, nullptr));
    if (samples == nullptr) return JNI_FALSE;
    const bool written = asRing(handle)->writeBlock(samples, static_cast<size_t>(count));
    env->ReleasePrimitiveArrayCritical(pcm, samples, JNI_ABORT);
    return written;
}

JNIEXPORT jboolean JNICALL Java_app_tabletalk_android_RingNative_read(
    JNIEnv* env, jobject, jlong handle, jshortArray pcm) {
    const jsize count = env->GetArrayLength(pcm);
    auto* samples = static_cast<jshort*>(env->GetPrimitiveArrayCritical(pcm, nullptr));
    if (samples == nullptr) return JNI_FALSE;
    const bool read = asRing(handle)->readBlock(samples, static_cast<size_t>(count));
    env->ReleasePrimitiveArrayCritical(pcm, samples, 0);
    return read;
}

JNIEXPORT jint JNICALL Java_app_tabletalk_android_RingNative_buffered(JNIEnv*, jobject, jlong handle) {
    return static_cast<jint>(asRing(handle)->buffered());
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_RingNative_clear(JNIEnv*, jobject, jlong handle) {
    asRing(handle)->clear();
}

}  // extern "C"
