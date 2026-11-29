# TableTalk — offline, low-latency voice between nearby headphones

> Working name. Rename freely.

A native mobile app that lets a small group of people sitting near each other (2–6, e.g. at a
card table, bar, workshop, concert) **talk to each other through their own noise-cancelling
headphones / earbuds** (AirPods Pro etc.) — with **no internet** and **as low latency as the
hardware allows**.

Each phone captures its owner's voice from the earbud mic, sends it directly to the other phones
over a local peer-to-peer link, and plays everyone else's voice into its owner's earbuds. ANC
blocks the room noise; the app delivers only the voices.

---

## Hard requirements

1. **No internet.** No servers, no accounts, no cellular data. Works in airplane mode with Wi-Fi /
   Bluetooth on. Discovery and audio are fully local (peer-to-peer).
2. **Low latency.** Target mouth-to-ear **≤ 150 ms with AirPods**, ≤ 60 ms with wired headphones.
   Every buffer is a deliberate, measured choice.
3. **Works with the screen locked / app in background** for the whole session.
4. **No echo, no self-hearing.** A listener never hears their own voice back, and crosstalk (my mic
   picking up my neighbour's real voice and re-sending it) is suppressed.
5. **Zero-friction joining.** One person starts a "table", others tap to join (nearby list or QR).

## Non-goals (for now)

- Long range / internet relay, music sharing, recording, accounts, chat.

---

## What we already know (research summary)

### Why native, not a web app

Browsers can't do offline phone-to-phone audio without a signalling server, and iOS Safari stops
mic capture when the screen locks. This must be native (Swift on iOS, Kotlin on Android).

### Latency budget (AirPods, estimates — measure them)

| Stage                                                             | Approx.         | Controllable?     |
| ----------------------------------------------------------------- | --------------- | ----------------- |
| Earbud mic → phone (Bluetooth, bidirectional/HFP-style mode)      | 30–60 ms        | No                |
| Voice processing (AEC, noise suppression)                         | 10–20 ms        | Partly            |
| Encode (Opus, 10 ms frames) + local link + jitter buffer + decode | 20–40 ms        | **Yes — our job** |
| Phone → listener's earbuds (Bluetooth)                            | 40–100 ms       | No                |
| **Total**                                                         | **~100–200 ms** |                   |

The Bluetooth hops are the floor. Our job is to keep the middle as small as possible.
Note: when the earbud mic is active, Bluetooth switches to a lower-quality two-way mode — fine for
speech.

### Transport options (no internet)

| Platforms         | Option                                                                                                                                                                                   |
| ----------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| iOS ↔ iOS         | `Network.framework` peer-to-peer (`includePeerToPeer`, AWDL) or `MultipeerConnectivity`. No router needed.                                                                               |
| Android ↔ Android | Wi-Fi Aware (NAN), Wi-Fi Direct, or Google Nearby Connections.                                                                                                                           |
| iOS ↔ Android     | **Hardest part.** Possibly Wi-Fi Aware if iOS 26+ exposes it (**verify**), otherwise one phone runs a local hotspot and others join it (LAN UDP). BLE L2CAP as a low-bandwidth fallback. |

Bandwidth is trivial: Opus speech at ~24 kbps × up to 5 peers.

### Audio stack

- **iOS:** `AVAudioSession` (`.playAndRecord`, `.voiceChat` mode, Bluetooth allowed, background
  audio mode), `AVAudioEngine` with voice processing enabled (built-in AEC + noise suppression),
  small IO buffer duration. Opus codec.
- **Android:** Oboe / AAudio (low-latency path), platform `AcousticEchoCanceler` /
  `NoiseSuppressor` or WebRTC APM, Opus codec.
- **Topology:** full mesh for ≤ 6 peers. Each device mixes all incoming streams except its own.
- **Transport:** UDP-style unreliable datagrams (no retransmits — late audio is useless), sequence
  numbers + small adaptive jitter buffer, packet-loss concealment from Opus.

---

## Plan

### Phase 1 — iOS-only prototype (prove latency)

- Two+ iPhones discover each other offline and connect peer-to-peer.
- Capture earbud mic → Opus → send; receive → decode → mix → play.
- On-screen debug overlay: measured round-trip, jitter buffer size, packet loss.
- A **latency test mode** (e.g. a click/beep loopback between two devices) to measure
  mouth-to-ear honestly.
- Exit criteria: ≤ 150 ms with AirPods Pro, no echo, survives screen lock for 30 min.

### Phase 2 — Make it usable

- Start/join table UI, nearby list + QR join, mute, per-person volume, who's-talking indicator.
- Battery and thermal check over a 2-hour session.

### Phase 3 — Android + cross-platform

- Kotlin app with the same wire protocol (document it in `docs/PROTOCOL.md`).
- Solve iOS ↔ Android transport (Wi-Fi Aware vs hotspot fallback).

---

## Development requirements

- macOS with Xcode (latest stable) and **at least two physical iPhones** — the simulator can't test
  peer-to-peer Wi-Fi, Bluetooth audio routing or real latency.
- Apple Developer account for on-device install (free account works for short-term testing).
- Later: Android Studio + two physical Android phones.

---

## 🚀 Starting prompt for the coding agent

Copy this into a new Claude Code session opened on this repo:

```text
Read README.md fully — it's the spec and research summary for this project.

Goal for this session: Phase 1, the iOS-only latency prototype.

1. First, verify the research assumptions that may be stale, and write findings to
   docs/DECISIONS.md:
   - Best current offline iOS peer-to-peer transport for low-latency audio datagrams:
     Network.framework peer-to-peer (AWDL) vs MultipeerConnectivity. Prefer unreliable
     datagrams.
   - Whether current iOS exposes Wi-Fi Aware to third-party apps (matters for Phase 3
     iOS<->Android).
   - Best maintained Opus option for Swift (SPM package or vendored libopus).
   - AVAudioEngine voice-processing behaviour with AirPods Pro (AEC, input/output routing,
     lowest achievable IO buffer duration).
2. Propose the project structure and architecture (keep it small and layered: Audio, Codec,
   Transport, Session/Mixer, UI) and a CLAUDE.md with conventions. Ask me before big decisions.
3. Create a SwiftUI Xcode project (latest stable Swift / iOS SDK) with:
   - Offline peer discovery + connect (start table / join table).
   - Mic capture -> Opus encode -> send datagrams; receive -> jitter buffer -> decode -> mix
     (excluding own voice) -> play.
   - Background audio mode so it keeps working with the screen locked.
   - Debug overlay: peers, packet loss, jitter buffer ms, estimated latency.
   - A latency test mode to measure mouth-to-ear between two devices.
4. Unit-test the pure parts (jitter buffer, mixer, packet framing). Audio/transport will be
   verified by me on real devices — tell me exactly what to test and what numbers to report back.

Constraints: no internet at runtime, no servers, no third-party analytics. Latency is the top
priority; justify every buffer size. I build and run on my Mac with physical iPhones, so give
clear Xcode run instructions.
```

---

## Open questions

- Final name.
- iOS ↔ Android: is a hotspot-based fallback acceptable UX, or wait for Wi-Fi Aware on both?
- Push-to-talk option in addition to always-on (saves battery, reduces crosstalk)?
- Max group size — is 6 enough?
