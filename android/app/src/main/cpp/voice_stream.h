// One direction of the phone's voice on Oboe: the input or output stream over a ring.
#pragma once

#include <oboe/Oboe.h>

#include <memory>
#include <mutex>
#include <vector>

#include "ring_buffer.h"

namespace tabletalk {

// The data callback only touches the ring: no locks, allocation, logging or JNI (ADR 0014).
// The lock guards opening and closing, between Kotlin's threads and Oboe's error thread.
class VoiceStream : public oboe::AudioStreamDataCallback,
                    public oboe::AudioStreamErrorCallback,
                    public std::enable_shared_from_this<VoiceStream> {
public:
    // ring must outlive this stream's last stop(). withSession is for input streams that will have
    // audio effects attached.
    VoiceStream(RingBuffer* ring, oboe::Direction direction, bool withSession)
        : ring_(ring), direction_(direction), withSession_(withSession) {}

    oboe::Result start();
    void stop();
    // Retries a stream that was lost and could not be reopened at the time.
    void reopenIfLost();
    // The input stream's audio session, or SessionId::None.
    int32_t sessionId();

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* data, int32_t frames) override;
    void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override;

private:
    // Closed streams, destroyed once lock_ is free: a destructor waits for Oboe's error thread,
    // which may be waiting for lock_. Declare one before taking the lock.
    using Retired = std::vector<std::shared_ptr<oboe::AudioStream>>;

    oboe::Result openLocked(Retired& retired);
    void closeLocked(Retired& retired);

    RingBuffer* const ring_;
    const oboe::Direction direction_;
    const bool withSession_;

    std::mutex lock_;
    std::shared_ptr<oboe::AudioStream> stream_;
    int32_t sessionId_ = oboe::SessionId::None;
    bool running_ = false;
    bool lost_ = false;
};

}  // namespace tabletalk
