---
status: accepted, UI part superseded by ADR-0017
---

# One Kotlin codebase with Compose Multiplatform; audio and networking stay native

The first plan built the app twice (Swift/SwiftUI and Kotlin/Compose) against shared test
vectors. That doubles the UI and, worse, gives the wire protocol, jitter buffer and session
logic two implementations that can drift apart: exactly the kind of iPhone ↔ Android mismatch
that sank Undertone in the owner's test. We switch to one Kotlin codebase for the protocol,
jitter buffer, mixer, session, view models and UI, using Kotlin Multiplatform and Compose
Multiplatform (iOS stable since 1.8, May 2025). Code that touches the hardware stays native on
each side behind interfaces defined in shared code: Oboe (C++) and the hotspot on Android;
`AVAudioEngine` voice processing, `NEHotspotConfiguration` and the Local Network permission in
Swift on iOS; libopus in C on both.

## Considered options

- **Native twice (old plan).** Best platform look and no interop layer, but every screen and
  every piece of logic is written and kept in sync twice, and the harness needs two full
  toolchains (SwiftLint, swift-format, Periphery next to detekt, ktlint).
- **Kotlin Multiplatform, native UI.** Shares the logic, keeps SwiftUI. The UI still gets built
  twice, which is what the owner wants to avoid.
- **Flutter.** Shares the UI, but no mature plugin does full-duplex, low-latency audio with
  echo cancellation, so the audio and network code would still be Swift and Kotlin, plus Dart
  and a platform-channel bridge in between: three languages instead of two.
- **React Native / Expo.** Same problem as Flutter with a JavaScript bridge, and iOS builds
  without a Mac push towards Expo's cloud build service, which is extra scope.

## Consequences

- The real-time audio callback never runs Kotlin. It only reads and writes ring buffers in
  C++ (Android) or Swift (iOS); shared Kotlin code encodes, decodes, buffers and mixes on a
  normal thread. Whether Kotlin/Native's garbage collector keeps a steady 10 ms tick on iOS is
  unverified and is the first thing Phase 2 measures.
- The UI does not use the native iOS look. It follows our own small theme (Material 3 with
  TableTalk tokens), which looks the same on both phones.
- Cloud sessions build and test all shared code, the Android app and Compose UI tests on the
  JVM. Linking the iOS framework and app still needs macOS (hosted macOS CI, ADR 0006, or the
  owner's Mac), same as before.
- Supersedes the iOS package layout in ADR 0011 (pending PR 6) and changes the Phase 1
  skeleton issues TAB-10 and TAB-11. Swift tooling shrinks to a formatter and linter for the
  thin iOS app and its audio and network adapters.

## Sources (read 2026-11-29)

- Compose Multiplatform 1.8.0, iOS stable:
  <https://blog.jetbrains.com/kotlin/2025/05/compose-multiplatform-1-8-0-released-compose-multiplatform-for-ios-is-stable-and-production-ready/>
- Compose Multiplatform 1.11.0: <https://blog.jetbrains.com/kotlin/2026/05/compose-multiplatform-1-11-0>
- Flutter voice plugins found on pub.dev were early releases, for example
  <https://pub.dev/packages/flutter_voice_engine> (0.0.1) and
  <https://pub.dev/packages/flutter_auto_echo_cancellation_websocket> (1.0.0, WebSocket-based).
