// The ring between an audio callback and Kotlin. No Oboe or JNI here, so the JVM tests can run it.
#pragma once

#include <algorithm>
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <vector>

namespace tabletalk {

// A lock-free ring of PCM samples for one producer thread and one consumer thread. Storage is
// allocated up front, so read and write are safe on the real-time thread.
class RingBuffer {
public:
    // capacity must be a power of two: the indices only grow, and masking them wraps them.
    explicit RingBuffer(size_t capacity) : samples_(capacity) {}

    size_t buffered() const {
        return written_.load(std::memory_order_acquire) - read_.load(std::memory_order_acquire);
    }

    // Producer. Keeps what fits, drops the rest and returns the number kept.
    size_t write(const int16_t* source, size_t count) {
        const size_t written = written_.load(std::memory_order_relaxed);
        const size_t free = samples_.size() - (written - read_.load(std::memory_order_acquire));
        const size_t kept = std::min(count, free);
        const size_t start = written & (samples_.size() - 1);
        const size_t beforeWrap = std::min(kept, samples_.size() - start);
        std::copy_n(source, beforeWrap, samples_.data() + start);
        std::copy_n(source + beforeWrap, kept - beforeWrap, samples_.data());
        written_.store(written + kept, std::memory_order_release);
        return kept;
    }

    // Consumer. Takes up to count samples and returns the number taken.
    size_t read(int16_t* target, size_t count) {
        const size_t read = read_.load(std::memory_order_relaxed);
        const size_t taken = std::min(count, written_.load(std::memory_order_acquire) - read);
        const size_t start = read & (samples_.size() - 1);
        const size_t beforeWrap = std::min(taken, samples_.size() - start);
        std::copy_n(samples_.data() + start, beforeWrap, target);
        std::copy_n(samples_.data(), taken - beforeWrap, target + beforeWrap);
        read_.store(read + taken, std::memory_order_release);
        return taken;
    }

    // Producer. All or nothing; only the consumer frees room, so a check that passes stays true.
    bool writeBlock(const int16_t* source, size_t count) {
        if (samples_.size() - buffered() < count) return false;
        write(source, count);
        return true;
    }

    // Consumer. All or nothing, leaving target untouched on false.
    bool readBlock(int16_t* target, size_t count) {
        if (buffered() < count) return false;
        read(target, count);
        return true;
    }

    // Consumer. Fills all of target, with silence for what the ring can't supply.
    void readOrSilence(int16_t* target, size_t count) {
        const size_t taken = read(target, count);
        std::fill(target + taken, target + count, int16_t{0});
    }

    // Consumer.
    void clear() { read_.store(written_.load(std::memory_order_acquire), std::memory_order_release); }

private:
    std::vector<int16_t> samples_;
    std::atomic<size_t> written_{0};
    std::atomic<size_t> read_{0};
};

}  // namespace tabletalk
