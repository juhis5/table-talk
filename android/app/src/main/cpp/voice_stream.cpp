#include "voice_stream.h"

#include <aaudio/AAudio.h>

namespace tabletalk {
namespace {

constexpr int32_t kSampleRateHz = 48000;

// Asks AAudio itself: a stream that Oboe resamples reports the ID requested, not the one it got.
int32_t sessionOf(const oboe::AudioStream& stream) {
    if (!stream.usesAAudio()) return oboe::SessionId::None;
    return AAudioStream_getSessionId(static_cast<AAudioStream*>(stream.getUnderlyingStream()));
}

}  // namespace

oboe::Result VoiceStream::start() {
    Retired retired;
    const std::lock_guard<std::mutex> guard(lock_);
    if (running_) return oboe::Result::OK;
    const oboe::Result result = openLocked(retired);
    running_ = result == oboe::Result::OK;
    return result;
}

void VoiceStream::stop() {
    Retired retired;
    const std::lock_guard<std::mutex> guard(lock_);
    running_ = false;
    lost_ = false;
    closeLocked(retired);
    // The next start allocates its own, for the effects created then.
    sessionId_ = oboe::SessionId::None;
}

void VoiceStream::reopenIfLost() {
    Retired retired;
    const std::lock_guard<std::mutex> guard(lock_);
    if (running_ && lost_) lost_ = openLocked(retired) != oboe::Result::OK;
}

int32_t VoiceStream::sessionId() {
    const std::lock_guard<std::mutex> guard(lock_);
    return sessionId_;
}

oboe::DataCallbackResult VoiceStream::onAudioReady(oboe::AudioStream*, void* data, int32_t frames) {
    // Mono, so a frame is one sample.
    auto* samples = static_cast<int16_t*>(data);
    const auto count = static_cast<size_t>(frames);
    if (direction_ == oboe::Direction::Input) {
        ring_->write(samples, count);
    } else {
        ring_->readOrSilence(samples, count);
    }
    return oboe::DataCallbackResult::Continue;
}

// Oboe calls this on a thread of its own, after a route change disconnected the stream.
void VoiceStream::onErrorAfterClose(oboe::AudioStream* stream, oboe::Result) {
    Retired retired;
    const std::lock_guard<std::mutex> guard(lock_);
    // Stopped meanwhile, or a late report about a stream already replaced.
    if (!running_ || stream != stream_.get()) return;
    lost_ = openLocked(retired) != oboe::Result::OK;
}

oboe::Result VoiceStream::openLocked(Retired& retired) {
    closeLocked(retired);
    oboe::AudioStreamBuilder builder;
    builder.setDirection(direction_)
        ->setSampleRate(kSampleRateHz)
        ->setChannelCount(oboe::ChannelCount::Mono)
        ->setFormat(oboe::AudioFormat::I16)
        // Where the device differs (a 16 kHz SCO headset), Oboe converts and the ring doesn't.
        ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
        ->setChannelConversionAllowed(true)
        ->setFormatConversionAllowed(true)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        // Oboe falls back to Shared when the device has no exclusive stream to give.
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setDataCallback(shared_from_this())
        ->setErrorCallback(shared_from_this());

    if (direction_ == oboe::Direction::Input) {
        builder.setInputPreset(oboe::InputPreset::VoiceCommunication);
        // A session ID is what the Java echo canceller and noise suppressor attach to. It can cost
        // latency: "the use of this flag may result in higher latency" (Oboe 1.11.2,
        // oboe/Definitions.h, SessionId::Allocate). A reopened stream keeps the ID, and with it
        // the effects.
        if (withSession_) {
            builder.setSessionId(sessionId_ == oboe::SessionId::None
                                     ? oboe::SessionId::Allocate
                                     : static_cast<oboe::SessionId>(sessionId_));
        }
    } else {
        builder.setUsage(oboe::Usage::VoiceCommunication)->setContentType(oboe::ContentType::Speech);
    }

    oboe::Result result = builder.openStream(stream_);
    if (result != oboe::Result::OK) return result;
    if (withSession_) sessionId_ = sessionOf(*stream_);
    // What queued up while no stream played would stay queued, as lasting delay. No callback runs
    // yet, so this may act as the ring's consumer.
    if (direction_ == oboe::Direction::Output) ring_->clear();
    result = stream_->requestStart();
    if (result != oboe::Result::OK) closeLocked(retired);
    return result;
}

// close() returns once the data callback can no longer run.
void VoiceStream::closeLocked(Retired& retired) {
    if (!stream_) return;
    stream_->stop();
    stream_->close();
    retired.push_back(std::move(stream_));
}

}  // namespace tabletalk
