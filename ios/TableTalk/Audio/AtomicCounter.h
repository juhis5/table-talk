// The two atomic operations SampleRing needs. Swift's `Synchronization.Atomic` needs iOS 18 and the
// app supports iOS 17, so they come from the compiler's C builtins.
#ifndef TABLETALK_ATOMIC_COUNTER_H
#define TABLETALK_ATOMIC_COUNTER_H

#include <stdint.h>

/// Loads with acquire order: what the other side wrote before storing this value is visible after it.
static inline uint32_t atomicCounterLoad(const uint32_t *_Nonnull counter) {
    return __atomic_load_n(counter, __ATOMIC_ACQUIRE);
}

/// Stores with release order: everything written before this is visible to whoever loads the value.
static inline void atomicCounterStore(uint32_t *_Nonnull counter, uint32_t value) {
    __atomic_store_n(counter, value, __ATOMIC_RELEASE);
}

#endif
