// JNI bindings behind StreamNative.kt. A handle points to a shared_ptr, because Oboe's callbacks
// hold the stream too; Kotlin owns the handle's lifetime.
#include <jni.h>

#include "voice_stream.h"

using tabletalk::RingBuffer;
using tabletalk::VoiceStream;

namespace {

VoiceStream& asStream(jlong handle) { return **reinterpret_cast<std::shared_ptr<VoiceStream>*>(handle); }

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL Java_app_tabletalk_android_StreamNative_create(
    JNIEnv*, jobject, jlong ring, jboolean isInput, jboolean withSession) {
    const auto direction = isInput ? oboe::Direction::Input : oboe::Direction::Output;
    auto stream = std::make_shared<VoiceStream>(reinterpret_cast<RingBuffer*>(ring), direction, withSession);
    return reinterpret_cast<jlong>(new std::shared_ptr<VoiceStream>(std::move(stream)));
}

// Returns null when the stream is running, else why it could not start.
JNIEXPORT jstring JNICALL Java_app_tabletalk_android_StreamNative_start(JNIEnv* env, jobject, jlong handle) {
    const oboe::Result result = asStream(handle).start();
    return result == oboe::Result::OK ? nullptr : env->NewStringUTF(oboe::convertToText(result));
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_StreamNative_stop(JNIEnv*, jobject, jlong handle) {
    asStream(handle).stop();
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_StreamNative_reopenIfLost(JNIEnv*, jobject, jlong handle) {
    asStream(handle).reopenIfLost();
}

JNIEXPORT jint JNICALL Java_app_tabletalk_android_StreamNative_sessionId(JNIEnv*, jobject, jlong handle) {
    return asStream(handle).sessionId();
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_StreamNative_destroy(JNIEnv*, jobject, jlong handle) {
    asStream(handle).stop();
    delete reinterpret_cast<std::shared_ptr<VoiceStream>*>(handle);
}

}  // extern "C"
