# TableTalk — offline, low-latency voice between nearby headphones

> Working name. Rename freely.

A native mobile app that lets a small group of people sitting near each other (2–6, e.g. at a
card table, bar, workshop, concert) **talk to each other through their own noise-cancelling
headphones / earbuds** (AirPods Pro etc.) — with **no internet** and **as low latency as the
hardware allows**.

Each phone captures its owner's voice from the earbud mic, sends it over a local link to the
phone hosting the table, which relays it to the others, and plays everyone else's voice into its
owner's earbuds. ANC blocks the room noise; the app delivers only the voices.

**Cross-platform from day one:** the first test setup is **one iPhone + one Android phone**, so
iOS ↔ Android is the primary case, not a later phase.

---

## Status and order of work

**Nothing is built yet.** Phase 0 is done: the owner decided to **build** (see
[`docs/research/PRIOR-ART.md`](docs/research/PRIOR-ART.md#owner-teardown-result-and-decision-2026-11-29)).
Phase 1 research is in [`docs/research/HARNESS.md`](docs/research/HARNESS.md). Work happens strictly in this order — each phase ends at a human gate:

| Phase                        | What                                                                                                                                                        | Output                                                                                                                      | Gate                           |
| ---------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------- | ------------------------------ |
| **0. Prior art**             | Research every existing app/product that does this                                                                                                          | `docs/research/PRIOR-ART.md` + go / pivot / no-go recommendation                                                            | Owner decides whether to build |
| **1. Engineering harness**   | Research, decide and set up lint, format, static analysis, architecture rules, folder structure, tests, CI, git hooks, and the AI harness + autonomous loop | `docs/research/HARNESS.md`, `docs/adr/` (ADRs), `CLAUDE.md`, `.claude/`, empty skeleton apps where **every gate is green** | Owner approves the harness     |
| **2. Prototype**             | iPhone ↔ Android voice + latency measurement                                                                                                                | Working apps, `docs/TESTING.md` results                                                                                     | Owner measures on real devices |
| **3. Usable**                | UX, 3+ people, battery                                                                                                                                      | —                                                                                                                           | —                              |
| **4. Smoother connectivity** | Wi-Fi Aware, no hotspot step                                                                                                                                | —                                                                                                                           | —                              |

**No app code before Phase 1 is approved.** The point is that the project never turns into
spaghetti: rules, structure and automated gates exist before the first feature does, and AI agents
are held to them mechanically, not by good intentions.

How AI agents work on this repo (Opus lead, Sonnet implementers, issue-driven loop):
**[`docs/AI-WORKFLOW.md`](docs/AI-WORKFLOW.md)**.
What the harness must cover: **[`docs/HARNESS-BRIEF.md`](docs/HARNESS-BRIEF.md)**.

---

## Hard requirements

1. **No internet.** No servers, no accounts, no cellular data. Discovery and audio are fully
   local. Works in airplane mode with Wi-Fi / Bluetooth turned on. The one exception: optional,
   opt-in crash and error reports are sent later, when the phone is back online
   ([ADR 0008](docs/adr/0008-opt-in-deferred-diagnostics.md)).
2. **iPhone ↔ Android works first.** Every design choice must work across both platforms.
3. **Low latency.** As low as the hardware allows. Target mouth-to-ear **≤ 150 ms with Bluetooth
   earbuds**, ≤ 60 ms with wired headphones, as targets to reach rather than limits to stop at.
   Every buffer is a deliberate, measured choice
   ([ADR 0015](docs/adr/0015-latency-as-low-as-possible.md)).
4. **Works with the screen locked / app in background** for the whole session.
5. **No echo, no self-hearing.** A listener never hears their own voice back, and crosstalk (my
   mic picking up my neighbour's real voice and re-sending it) is suppressed.
6. **Low-friction joining.** One person starts a "table", others join (QR code or nearby list).
7. **Maintainable by design.** Enforced architecture, style and test gates (Phase 1) — an AI
   agent must not be able to merge code that breaks them.

## Non-goals (for now)

- Long range / internet relay, music sharing, recording, accounts, chat.

---

## Phase 0 — Prior-art research (do this first)

> Done on 2026-11-29: the owner decided to build. Kept as the record of what Phase 0 covered;
> don't redo it.

Before building anything, find out whether this already exists and what we can learn from it.
Write `docs/research/PRIOR-ART.md` covering:

- **Direct competitors:** apps that link nearby phones/earbuds for live two-way voice offline or
  locally — e.g. local walkie-talkie / intercom apps, mesh voice apps, "conversation in noisy
  places" apps, hearing-assist apps with multi-device mics. Search App Store, Google Play, GitHub,
  Product Hunt, Reddit, Hacker News.
- **Adjacent products:** Apple Live Listen / Conversation Boost, Auracast-based products, ski and
  motorcycle intercom apps (phone-based and hardware like mesh intercoms), Zello/Voxer-style PTT,
  Discord/WhatsApp calls, tour-guide systems, assistive-listening systems.
- **Open-source projects / libraries** doing offline P2P voice on iOS and/or Android (good for
  reuse or learning).
- For each: platforms, **does it work offline**, **iOS ↔ Android?**, two-way or one-way,
  group size, measured or claimed latency, setup friction, price/business model, review
  complaints (latency, echo, battery, disconnects), last update date.
- A comparison table, the gap we would fill (if any), and a clear **recommendation: build /
  pivot / don't build**, with reasons.

Do not rely on memory — this space changes; cite sources with links and dates.

---

## What we already know (technical research summary — verify before relying on it)

### Why native, not a web app

Browsers can't do offline phone-to-phone audio without a signalling server, and iOS Safari stops
mic capture when the screen locks. So the app is native: one Kotlin Multiplatform codebase for
the logic, a native UI on each phone (SwiftUI on iOS, Jetpack Compose on Android) built from shared
design tokens, and platform code (Swift on iOS, Kotlin/C++ on Android) for audio and networking.
See ADRs [0014](docs/adr/0014-compose-multiplatform.md) and
[0017](docs/adr/0017-shared-logic-native-ui.md).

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

| Option                                      | Status                                                          | Notes                                                                                                                                                                                                                                                                                                                                                                                                                  |
| ------------------------------------------- | --------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **A. Local hotspot + UDP**                  | **Recommended for Phase 2** — works today on almost any devices | The Android phone creates a hotspot (`WifiManager.startLocalOnlyHotspot`, Android 8+, needs no SIM/data). It shows an invite QR code with the Wi-Fi credentials plus its IP/port, which the Table-talk app scans and joins (format in [docs/PROTOCOL.md](docs/PROTOCOL.md#invite-payload)). Both phones then exchange UDP datagrams on that LAN. Discovery via mDNS/Bonjour (iOS `NWBrowser` ↔ Android `NsdManager`) or just the IP in the QR. iOS needs the Local Network permission. |
| B. Wi-Fi Aware (NAN)                        | Investigate                                                     | Supported on many recent Android phones. iOS 26 reportedly added Wi-Fi Aware for third-party apps — **verify availability, region limits and device support**. If it works, it removes the hotspot step.                                                                                                                                                                                                               |
| C. BLE L2CAP channels                       | Fallback only                                                   | Both platforms support it and Opus at ~24 kbps fits, but it shares the 2.4 GHz Bluetooth radio with the earbud audio link (risk of glitches/latency) and has background limits on iOS.                                                                                                                                                                                                                                 |
| iOS-only APIs (MultipeerConnectivity, AWDL) | ❌                                                              | Don't work with Android.                                                                                                                                                                                                                                                                                                                                                                                               |

Tables of only iPhones have no Android to host, so an iPhone hosts them over Wi-Fi Aware, with
Apple peer-to-peer Wi-Fi as the fallback ([ADR 0018](docs/adr/0018-iphone-only-tables-over-wifi-aware.md)).

Bandwidth is trivial: Opus speech at ~24 kbps per stream. In the star, the host of a 6-phone
table receives 5 streams and sends each guest the other 5, about 25 × 24 kbps ≈ 0.6 Mbps out
before packet overhead.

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
- **Topology:** a star for ≤ 6 peers. Guests connect only to the host, which forwards their
  packets unchanged; each device mixes all incoming streams except its own (ADR 0018).

### Repo layout (starting proposal — Phase 1 finalises it)

```
shared/     Kotlin Multiplatform: protocol, jitter buffer, mixer, session, view models
design/     design tokens (DTCG JSON) that generate the Swift and Kotlin themes
android/    Android app: Compose UI + Android audio/hotspot adapters
ios/        iOS app: SwiftUI + Swift audio/network adapters
docs/       ARCHITECTURE.md, PROTOCOL.md, TESTING.md, adr/, research/, test-vectors/
.claude/    agents, skills, commands, hooks for the AI loop
.github/    CI workflows, issue templates
```

Shared logic (packet framing, jitter buffer, mixer, session, view models) is written once in
Kotlin and compiled for both platforms, so the two apps can't disagree on the wire protocol
([ADR 0014](docs/adr/0014-compose-multiplatform.md)). Each app draws its own screens from the
shared view models and design tokens ([ADR 0017](docs/adr/0017-shared-logic-native-ui.md)).

---

## Phase 2 — iPhone ↔ Android prototype (after Phases 0 and 1 are approved)

- Android hosts a local-only hotspot and shows a QR (Wi-Fi + IP/port); the iPhone joins and
  connects. (iPhone Personal Hotspot needs a cellular plan, so Android-as-host is the default.)
- Capture earbud mic → Opus → UDP; receive → jitter buffer → decode → play. Both directions.
- Works in airplane mode (Wi-Fi on) and with the screen locked on both phones.
- Debug overlay on both: connection state, packet loss, jitter buffer ms, estimated latency.
- **Latency test mode** that measures mouth-to-ear honestly in both directions; method documented
  in `docs/TESTING.md`.
- Exit criteria: ≤ 150 ms each direction with Bluetooth earbuds (or, if the hardware can't reach
  it, a measured breakdown of where the time goes and continued work on the parts we control, per
  ADR 0015), no echo, survives 30 min with
  screens locked.

Phase 3: start/join UI, mute, per-person volume, talking indicator, reconnect, 3+ people, 2-hour
battery/thermal test. Phase 4: Wi-Fi Aware for mixed iPhone + Android tables
where supported, hotspot fallback (iPhone-only tables use it from Phase 2, ADR 0018).

---

## Development requirements

- **Mac with Xcode** (latest stable) + **one physical iPhone** — the simulator can't test
  Bluetooth audio routing, local network or real latency. Apple Developer account for on-device
  install (a free account works for short-term testing).
- **Android Studio** (latest stable) + **one physical Android phone** (Android 8+; check that it
  supports `LocalOnlyHotspot`).
- Bluetooth earbuds for both phones, and ideally wired headphones to separate network latency from
  Bluetooth latency.
- **Claude Code on the Mac** for the AI loop: iOS builds need macOS. Cloud sessions (Linux) can do
  research, docs, issues and Android/pure-logic work only.

---

## 🚀 Starting prompt — Session 1 (Phases 0 + 1 research)

Session 1 ran on 2026-11-29: Phase 0 is done and the Phase 1 research is in
[`docs/research/HARNESS.md`](docs/research/HARNESS.md), waiting for owner approval. The
prompt below is kept as the record of what Session 1 was asked to do; where it says "private
repo", the repo has since been made public, and where it says "GitHub issues", issues now go to
Linear (team TAB). The next session starts at Step 3, after approval.

Copy this into a new Claude Code session (Opus) opened on this repo, on your Mac:

```text
Read README.md, docs/AI-WORKFLOW.md and docs/HARNESS-BRIEF.md fully. You are the LEAD (Opus).
Follow docs/AI-WORKFLOW.md: you research, plan, write issues and review; delegate parallel
research and implementation to Sonnet subagents and verify everything they bring back.

Already decided — don't re-open these, design within them (see README "Decided" and
docs/AI-WORKFLOW.md):
  - Branching: feature branches -> PR to `main` (auto-merge on green CI gate + clean
    fresh-context review + all AI-review comments addressed); a release is a tag I create.
    Never push directly to `main`.
  - Pragmatic TDD: strict test-first for pure logic, shared test vectors on both platforms,
    tests may not be weakened or deleted (except redundant ones the lead prunes after review),
    mutation testing on core modules.
  - Knowledge: durable knowledge in repo (short CLAUDE.md, skills, ARCHITECTURE.md, PROTOCOL.md,
    TESTING.md, ADRs in docs/adr/); tasks/progress/discussion only in Linear issues (team TAB) and GitHub PRs.
  - CI in two tiers: `check` = affected-only (local hooks, agents, feature PRs), `check --all` =
    full suite on every push to `main`. Conservative fallback to the full platform
    suite on build/tooling/CI config changes.
  - CI must stay inside the free GitHub quota on a private repo ($0 spending limit): Linux for
    everything possible, macOS only when iOS app code is affected, strong caching, fail fast.
  - An external AI PR reviewer (different vendor) as an advisory second opinion.

Do NOT write any app code in this session.

Step 1 — Phase 0, prior art. Research existing apps/products/open-source projects as described in
README "Phase 0". Run several researcher subagents in parallel (e.g. App Store/Play apps,
hardware/adjacent products, open-source/GitHub). Cite sources with links and dates. Write
docs/research/PRIOR-ART.md with a comparison table and a build / pivot / don't-build
recommendation. Open it as a PR to `main`, then STOP and ask me to decide (human gate).

Step 2 — only if I say "build": Phase 1 research. Research everything in docs/HARNESS-BRIEF.md
with current sources and latest stable versions — never from memory. Write
docs/research/HARNESS.md: for each area the options, a comparison and your recommendation. Then
propose:
  - folder structure and enforced module boundaries for ios/ and android/ (designed so pure
    Swift logic builds/tests on Linux, and the Xcode project doesn't cause merge conflicts),
  - the exact format/lint/static-analysis/architecture-test tool set and where each is enforced
    (Claude hook, git hook, CI),
  - the `check` / `check --all` entry point and the affected-detection rules + fallbacks,
  - the CI workflows: required aggregate gate job, path/module detection, caching, full run
    on `main`, estimated minutes per PR type vs the free quota, usage report,
  - the external AI PR reviewer choice (verified current pricing for a private repo),
  - the CLAUDE.md files, .claude/ agents (model per role), skills, commands, hooks and
    permissions for the autonomous loop,
  - GitHub labels, issue + PR templates, exact ruleset settings for `main`, and how auto-merge gets enabled.
Ask me about every real fork (AskUserQuestion). STOP for approval before setting anything up.

Step 3 — after I approve: write the harness setup as Linear issues in team TAB (per docs/LINEAR-ISSUES.md, each
with scope, acceptance criteria and test list), then run the loop with Sonnet implementers to
deliver everything in docs/HARNESS-BRIEF.md §8: empty skeleton apps for ios/ and android/ where
`check` and `check --all` are green locally and in CI, proof that each gate fails on a deliberate
violation, proof that affected-detection runs only what it should, measured CI minutes and cache
hit rates, docs organised per docs/workflow/knowledge.md, and ADRs for every decision. Until CI and
branch protection exist, I merge PRs manually; give me the exact GitHub settings to apply, then
prove auto-merge with one trivial PR. Finish with the fresh-context review and a short report:
what's done, what I must click/verify on GitHub and on my Mac, and open questions.
```

Later sessions (after Phase 1): use the loop prompt in
[`docs/workflow/running-the-loop.md`](docs/workflow/running-the-loop.md).

---

## Open questions

- Final name.
- Is the hotspot + QR step acceptable UX for v1? (Wi-Fi Aware may remove it later.)
- Push-to-talk option in addition to always-on (saves battery, reduces crosstalk)?
- Max group size — is 6 enough?

## Decided

- **Phase 0 outcome: build** (2026-11-29). Undertone, the closest competitor, never connected
  iPhone ↔ Android in the owner's test and its Android app crashed. A working cross-platform
  link with measured latency is the gap we fill.
- **Branching:** feature PRs auto-merge into `main` on green CI + clean review; a release is a
  tag the owner creates. See `docs/workflow/branching.md` and ADR 0016.
- **Testing:** pragmatic TDD — strict test-first for pure logic, device tests for audio.
- **Knowledge:** durable knowledge in repo docs (CLAUDE.md, skills, ADRs); tasks and progress in
  Linear issues (team TAB).
- **CI:** affected-only checks locally and on feature PRs; full suite on every push to `main`;
  must stay inside the free GitHub quota.
- **AI review:** an external AI PR reviewer from a different vendor, advisory.
