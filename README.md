# TableTalk — offline, low-latency voice between nearby headphones

> Working name. Rename freely.

A native mobile app that lets a small group of people sitting near each other (2–6, e.g. at a
card table, bar, workshop, concert) **talk to each other through their own noise-cancelling
headphones / earbuds** (AirPods Pro etc.) — with **no internet** and **as low latency as the
hardware allows**.

Each phone captures its owner's voice from the earbud mic, sends it directly to the other phones
over a local link, and plays everyone else's voice into its owner's earbuds. ANC blocks the room
noise; the app delivers only the voices.

**Cross-platform from day one:** the first test setup is **one iPhone + one Android phone**, so
iOS ↔ Android is the primary case, not a later phase.

---

## Hard requirements

1. **No internet.** No servers, no accounts, no cellular data. Discovery and audio are fully
   local. Works in airplane mode with Wi-Fi / Bluetooth turned on.
2. **iPhone ↔ Android works first.** Every design choice must work across both platforms.
3. **Low latency.** Target mouth-to-ear **≤ 150 ms with Bluetooth earbuds**, ≤ 60 ms with wired
   headphones. Every buffer is a deliberate, measured choice.
4. **Works with the screen locked / app in background** for the whole session.
5. **No echo, no self-hearing.** A listener never hears their own voice back, and crosstalk (my
   mic picking up my neighbour's real voice and re-sending it) is suppressed.
6. **Low-friction joining.** One person starts a "table", others join (QR code or nearby list).

## Non-goals (for now)

- Long range / internet relay, music sharing, recording, accounts, chat.

---

## What we already know (research summary — verify before relying on it)

### Why native, not a web app

Browsers can't do offline phone-to-phone audio without a signalling server, and iOS Safari stops
mic capture when the screen locks. This must be native: **Swift (iOS) + Kotlin (Android)**.

### Latency budget (Bluetooth earbuds, estimates — measure them)

| Stage                                                             | Approx.         | Controllable?     |
| ----------------------------------------------------------------- | --------------- | ----------------- |
| Earbud mic → phone (Bluetooth, bidirectional/HFP-style mode)      | 30–60 ms        | No                |
| Voice processing (AEC, noise suppression)                         | 10–20 ms        | Partly            |
| Encode (Opus, 10 ms frames) + local link + jitter buffer + decode | 20–40 ms        | **Yes — our job** |
| Phone → listener's earbuds (Bluetooth)                            | 40–100 ms       | No                |
| **Total**                                                         | **~100–200 ms** |                   |

The Bluetooth hops are the floor; our job is to keep the middle small. When the earbud mic is
active, Bluetooth switches to a lower-quality two-way mode — fine for speech. Android's Bluetooth
path is often slower than iOS's (and AirPods on Android lose Apple-specific optimisations), so
**measure each side separately**.

### iPhone ↔ Android transport (no internet) — the core problem

| Option                                      | Status                                                          | Notes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| ------------------------------------------- | --------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **A. Local hotspot + UDP**                  | **Recommended for Phase 1** — works today on almost any devices | The Android phone creates a hotspot (`WifiManager.startLocalOnlyHotspot`, Android 8+, needs no SIM/data). It shows a QR code with the Wi-Fi credentials (`WIFI:` format — iPhone Camera can join from it) plus its IP/port. Both phones then exchange UDP datagrams on that LAN. Discovery via mDNS/Bonjour (iOS `NWBrowser` ↔ Android `NsdManager`) or just the IP in the QR. iOS needs the Local Network permission. Bonus: a phone-hosted hotspot is a quiet, dedicated link with a few ms of latency. |
| B. Wi-Fi Aware (NAN)                        | Investigate                                                     | Supported on many recent Android phones. iOS 26 reportedly added Wi-Fi Aware for third-party apps — **verify availability, region limits and device support**. If it works, it removes the hotspot step. Good Phase 3 upgrade.                                                                                                                                                                                                                                                                            |
| C. BLE L2CAP channels                       | Fallback only                                                   | Both platforms support it and Opus at ~24 kbps fits, but it shares the 2.4 GHz Bluetooth radio with the earbud audio link (risk of glitches/latency) and has background limits on iOS.                                                                                                                                                                                                                                                                                                                    |
| iOS-only APIs (MultipeerConnectivity, AWDL) | ❌                                                              | Don't work with Android.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |

Bandwidth is trivial: Opus speech at ~24 kbps × up to 5 peers.

### Audio stack

- **iOS:** `AVAudioSession` (`.playAndRecord`, `.voiceChat` mode, Bluetooth allowed, background
  audio mode), `AVAudioEngine` with voice processing enabled (built-in AEC + noise suppression),
  small IO buffer duration.
- **Android:** Oboe / AAudio low-latency path, `MODE_IN_COMMUNICATION`, Bluetooth SCO/LE audio
  routing, platform `AcousticEchoCanceler` / `NoiseSuppressor` (or WebRTC APM if those are poor),
  foreground service so it survives screen lock.
- **Codec:** Opus on both (same settings: 48 kHz or 16 kHz mono, 10 ms frames, ~24 kbps, FEC on).
- **Wire protocol:** one shared, versioned UDP packet format documented in `docs/PROTOCOL.md`
  (header: version, sender id, sequence, timestamp; Opus payload). Unreliable datagrams only —
  late audio is useless, no retransmits. Small adaptive jitter buffer + Opus packet-loss
  concealment.
- **Topology:** full mesh for ≤ 6 peers; each device mixes all incoming streams except its own.
  (Hotspot host can optionally act as a relay later.)

### Repo layout (proposed)

```
ios/        SwiftUI app (Xcode project)
android/    Kotlin app (Android Studio / Gradle, Jetpack Compose)
docs/       PROTOCOL.md, DECISIONS.md, TESTING.md
```

Shared logic (packet framing, jitter buffer, mixer) is small — implement it natively on each side
against the same spec and the same test vectors, rather than adding a cross-platform framework.
(The agent may propose Kotlin Multiplatform for the shared core if it clearly pays off.)

---

## Plan

### Phase 1 — iPhone ↔ Android prototype (prove it works + measure latency)

- Android hosts a local-only hotspot and shows a QR (Wi-Fi + IP/port); the iPhone joins and
  connects. Also support the reverse later (iPhone personal hotspot needs a cellular plan, so
  Android-as-host is the default).
- Capture earbud mic → Opus → UDP; receive → jitter buffer → decode → play. Both directions.
- Works in airplane mode (Wi-Fi on) and with the screen locked on both phones.
- Debug overlay on both: connection state, packet loss, jitter buffer ms, estimated latency.
- **Latency test mode:** measure mouth-to-ear honestly in both directions (e.g. one phone plays a
  click into its mic path, the other detects it; or record both ends with a third mic). Document
  the method in `docs/TESTING.md`.
- Exit criteria: ≤ 150 ms each direction with Bluetooth earbuds, no echo, survives 30 min with
  screens locked.

### Phase 2 — Make it usable

- Start/join UI, mute, per-person volume, who's-talking indicator, reconnect on drop.
- 3+ people (needs more devices or borrowed phones).
- Battery and thermal check over a 2-hour session.

### Phase 3 — Smoother connectivity

- Wi-Fi Aware on both platforms (no hotspot step) where supported, hotspot as fallback.

---

## Development requirements

- **Mac with Xcode** (latest stable) + **one physical iPhone** — the simulator can't test
  Bluetooth audio routing, local network or real latency. Apple Developer account for on-device
  install (a free account works for short-term testing).
- **Android Studio** (latest stable) + **one physical Android phone** (Android 8+; check that it
  supports `LocalOnlyHotspot`).
- Bluetooth earbuds for both phones (AirPods Pro work on Android too, but without Apple-only
  features), and ideally wired headphones to isolate network latency from Bluetooth latency.

---

## 🚀 Starting prompt for the coding agent

Copy this into a new Claude Code session opened on this repo:

```text
Read README.md fully — it's the spec and research summary for this project.

Goal for this session: Phase 1, the iPhone <-> Android latency prototype. I have ONE iPhone and
ONE Android phone, so cross-platform must work from the first test.

1. First, verify the research assumptions that may be stale, and write findings to
   docs/DECISIONS.md:
   - Local-only hotspot + UDP as the Phase 1 iPhone<->Android transport: current Android
     LocalOnlyHotspot behaviour/limits, iOS joining a no-internet Wi-Fi network and staying on
     it, iOS Local Network permission, mDNS discovery vs IP-in-QR.
   - Whether current iOS really exposes Wi-Fi Aware to third-party apps and whether it can talk
     to Android Wi-Fi Aware (Phase 3 option).
   - Best maintained Opus option for Swift (SPM or vendored libopus) and for Android (NDK
     libopus or a maintained wrapper).
   - Lowest-latency audio path on each side with Bluetooth earbuds: AVAudioEngine voice
     processing (iOS); Oboe/AAudio + communication mode + Bluetooth routing + AEC (Android).
2. Write docs/PROTOCOL.md (versioned UDP packet format, Opus settings, session join/handshake)
   and propose the architecture for both apps (keep it small and layered: Audio, Codec,
   Transport, Session/Mixer, UI). Add a CLAUDE.md with conventions for both ios/ and android/.
   Ask me before big decisions.
3. Build both apps:
   - android/: Kotlin + Jetpack Compose. Start a table = start local-only hotspot, show QR with
     Wi-Fi credentials + IP/port. Foreground service for screen-locked operation.
   - ios/: SwiftUI. Join a table = scan QR (or join Wi-Fi via Camera, then connect).
     Background audio mode for screen-locked operation.
   - Both: mic capture -> Opus -> UDP; receive -> jitter buffer -> decode -> play. Debug
     overlay (connection, packet loss, jitter buffer ms, estimated latency) and a latency test
     mode that measures mouth-to-ear in each direction.
4. Unit-test the pure parts on both sides (packet framing, jitter buffer, mixer) against shared
   test vectors in docs/. Audio/transport will be verified by me on real devices — tell me
   exactly what to test, in what order, and what numbers to report back (docs/TESTING.md).

Constraints: no internet at runtime, no servers, no third-party analytics. Latency is the top
priority; justify every buffer size. I build on my Mac (Xcode + Android Studio) with physical
devices, so give clear step-by-step run instructions for both.
```

---

## Open questions

- Final name.
- Is the hotspot + QR step acceptable UX for v1? (Wi-Fi Aware may remove it later.)
- Push-to-talk option in addition to always-on (saves battery, reduces crosstalk)?
- Max group size — is 6 enough?
