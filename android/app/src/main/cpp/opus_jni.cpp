// JNI bindings behind OpusNative.kt. Handles are libopus codec pointers; Kotlin owns their lifetime.
#include <jni.h>
#include <opus.h>

namespace {

// The most samples Kotlin passes: one 10 ms frame at 48 kHz mono.
constexpr jsize kMaxSamples = 480;
// The largest Opus frame is 1275 bytes (RFC 6716 section 3.2.1) plus its header bytes.
constexpr jsize kMaxPacketBytes = 1500;

OpusEncoder* asEncoder(jlong handle) { return reinterpret_cast<OpusEncoder*>(handle); }

OpusDecoder* asDecoder(jlong handle) { return reinterpret_cast<OpusDecoder*>(handle); }

bool configure(OpusEncoder* encoder, opus_int32 bitrateBps, opus_int32 expectedLossPercent) {
    return opus_encoder_ctl(encoder, OPUS_SET_BITRATE(bitrateBps)) == OPUS_OK &&
           opus_encoder_ctl(encoder, OPUS_SET_INBAND_FEC(1)) == OPUS_OK &&
           opus_encoder_ctl(encoder, OPUS_SET_PACKET_LOSS_PERC(expectedLossPercent)) == OPUS_OK &&
           opus_encoder_ctl(encoder, OPUS_SET_SIGNAL(OPUS_SIGNAL_VOICE)) == OPUS_OK;
}

// A null packet asks libopus for packet loss concealment.
jboolean decodeInto(
    JNIEnv* env, OpusDecoder* decoder, const unsigned char* packet, jsize size, jshortArray pcm, int fec) {
    const jsize samples = env->GetArrayLength(pcm);
    if (samples > kMaxSamples) return JNI_FALSE;
    opus_int16 output[kMaxSamples];
    if (opus_decode(decoder, packet, size, output, samples, fec) != samples) return JNI_FALSE;
    env->SetShortArrayRegion(pcm, 0, samples, output);
    return JNI_TRUE;
}

jboolean decodePacket(JNIEnv* env, OpusDecoder* decoder, jbyteArray frame, jshortArray pcm, int fec) {
    const jsize size = env->GetArrayLength(frame);
    if (size > kMaxPacketBytes) return JNI_FALSE;
    unsigned char packet[kMaxPacketBytes];
    env->GetByteArrayRegion(frame, 0, size, reinterpret_cast<jbyte*>(packet));
    // A frame of another duration would fill only part of pcm, or not fit.
    if (opus_decoder_get_nb_samples(decoder, packet, size) != env->GetArrayLength(pcm)) return JNI_FALSE;
    return decodeInto(env, decoder, packet, size, pcm, fec);
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL Java_app_tabletalk_android_OpusNative_createEncoder(
    JNIEnv*, jobject, jint sampleRateHz, jint channels, jint bitrateBps, jint expectedLossPercent) {
    int error = OPUS_OK;
    OpusEncoder* encoder = opus_encoder_create(sampleRateHz, channels, OPUS_APPLICATION_VOIP, &error);
    if (error != OPUS_OK) return 0;
    if (!configure(encoder, bitrateBps, expectedLossPercent)) {
        opus_encoder_destroy(encoder);
        return 0;
    }
    return reinterpret_cast<jlong>(encoder);
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_OpusNative_destroyEncoder(JNIEnv*, jobject, jlong handle) {
    opus_encoder_destroy(asEncoder(handle));
}

// Returns null if libopus fails.
JNIEXPORT jbyteArray JNICALL Java_app_tabletalk_android_OpusNative_encode(
    JNIEnv* env, jobject, jlong handle, jshortArray pcm) {
    const jsize samples = env->GetArrayLength(pcm);
    if (samples > kMaxSamples) return nullptr;
    opus_int16 input[kMaxSamples];
    env->GetShortArrayRegion(pcm, 0, samples, input);

    unsigned char packet[kMaxPacketBytes];
    const opus_int32 size = opus_encode(asEncoder(handle), input, samples, packet, kMaxPacketBytes);
    if (size < 0) return nullptr;

    jbyteArray frame = env->NewByteArray(size);
    if (frame == nullptr) return nullptr;
    env->SetByteArrayRegion(frame, 0, size, reinterpret_cast<const jbyte*>(packet));
    return frame;
}

JNIEXPORT jlong JNICALL Java_app_tabletalk_android_OpusNative_createDecoder(
    JNIEnv*, jobject, jint sampleRateHz, jint channels) {
    int error = OPUS_OK;
    OpusDecoder* decoder = opus_decoder_create(sampleRateHz, channels, &error);
    return error == OPUS_OK ? reinterpret_cast<jlong>(decoder) : 0;
}

JNIEXPORT void JNICALL Java_app_tabletalk_android_OpusNative_destroyDecoder(JNIEnv*, jobject, jlong handle) {
    opus_decoder_destroy(asDecoder(handle));
}

// The three below return false, leaving pcm untouched, when libopus can't fill it.
JNIEXPORT jboolean JNICALL Java_app_tabletalk_android_OpusNative_decode(
    JNIEnv* env, jobject, jlong handle, jbyteArray frame, jshortArray pcm) {
    return decodePacket(env, asDecoder(handle), frame, pcm, /*fec=*/0);
}

JNIEXPORT jboolean JNICALL Java_app_tabletalk_android_OpusNative_recover(
    JNIEnv* env, jobject, jlong handle, jbyteArray nextFrame, jshortArray pcm) {
    return decodePacket(env, asDecoder(handle), nextFrame, pcm, /*fec=*/1);
}

JNIEXPORT jboolean JNICALL Java_app_tabletalk_android_OpusNative_conceal(
    JNIEnv* env, jobject, jlong handle, jshortArray pcm) {
    return decodeInto(env, asDecoder(handle), nullptr, 0, pcm, /*fec=*/0);
}

}  // extern "C"
