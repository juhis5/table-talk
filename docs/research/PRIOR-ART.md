# Prior art: offline, low-latency group voice between nearby earbuds

> History. The decision this research led to is [ADR 0001](../adr/0001-build-our-own-app.md).

Phase 0 research for TableTalk. Researched **2026-11-29** by the lead (Opus) with four parallel
researcher subagents (Sonnet): store apps, adjacent products, open source, and technical
feasibility. The lead re-checked every decision-critical claim with independent searches.

## How to read the evidence

This space moves fast. Several of the most relevant apps launched in 2026, so read every entry
with its evidence level.

| Tag     | Meaning                                                                                                                                                       |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **[D]** | Official documentation or a primary page that was fetched and read (developer.apple.com, developer.android.com, GitHub).                                      |
| **[V]** | Seen in search-result summaries of the primary page and **re-checked by the lead** with an independent search.                                               |
| **[S]** | Search-result summary only, not re-checked. Treat it as a lead, not a fact.                                                                                   |
| **[?]** | Claimed by one researcher but **could not be reproduced** by the lead.                                                                                       |

**Limitation:** the research sandbox could not open apps.apple.com, play.google.com or most
vendor sites directly (the network policy blocked them). Store data such as ratings, prices,
update dates and review text therefore comes from search summaries. The most important listings
are in [Open facts about other apps](#open-facts-about-other-apps) for a 10-minute manual look.

No product anywhere publishes a **measured** mouth-to-ear latency. All latency figures below are
vendor claims or general Bluetooth measurements.

---

## 1. Direct competitors (phone apps)

| App                                                                                                                         | Platforms                                                 | Offline                                                    | iOS ↔ Android                                                          | Mode                                                         | Group                 | Transport                                   | Notes                                                                                               | Evidence |
| --------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------- | ---------------------------------------------------------- | ---------------------------------------------------------------------- | ------------------------------------------------------------ | --------------------- | ------------------------------------------- | --------------------------------------------------------------------------------------------------- | -------- |
| **[Undertone: Talk Through Noise](https://apps.apple.com/us/app/undertone-talk-through-noise/id6779034581)** (Likely Labs) | iOS 17+; Android 8+ from v2.0                             | Yes, no internet or accounts                               | **Yes in v2.0**, only "on the same Wi‑Fi network or a phone hotspot"   | Always-on in v1; v2.0 adds PTT rooms                          | 2–8; PTT rooms 16     | Local Wi‑Fi / P2P, relay "extend range"     | **Exactly our use case** (bars, concerts, cabins). Audio presets incl. "Low Latency", "Loud Venue". E2E encrypted, QR join, 4-digit code. Android Play listing not found by search. | [V]      |
| [Murmur: Bluetooth Group Calls](https://apps.apple.com/us/app/id1468540385)                                                 | iOS (Android unconfirmed)                                 | Yes                                                        | Unconfirmed                                                            | Group calls                                                  | 16                    | BLE mesh relay                              | Marketed to skiers and cyclists; 3.8★ from ~17 ratings; [site](https://getmurmur-static-www.pages.dev/)                                  | [V]      |
| [Walkie Talker](https://apps.apple.com/app/id6760281070)                                                                    | iOS 26.2+                                                 | Yes, airplane mode                                         | No                                                                     | PTT                                                          | 2 (iPhones)           | Direct P2P, Opus                            | Recommends ANC earbuds. Subscription $2.99/mo, $19.99/yr                                             | [V]      |
| [Crew Comms](https://apps.apple.com/us/app/crew-comms/id6755058643)                                                         | iOS 26+                                                   | Local Wi‑Fi                                                | No                                                                     | PTT, background audio                                        | ?                     | Local Wi‑Fi                                 | AirPods-oriented, for film and event crews                                                          | [V]      |
| [AudioEasyChat](https://apps.apple.com/de/app/audioeasychat/id6743958474)                                                   | iOS                                                       | Yes                                                        | **No** (MultipeerConnectivity)                                         | Group voice                                                  | ?                     | MultipeerConnectivity                       | Nearby voice chat                                                                                   | [V]      |
| [bitTalk (Mesh Voice & Chat)](https://apps.apple.com/us/app/-/id6749445251)                                                 | iOS                                                       | Yes                                                        | No (MultipeerConnectivity)                                             | PTT                                                          | ?                     | MPC                                         | Free; 4.7★ from 9 ratings; mesh only "planned"                                                       | [S]      |
| [DirectTalk (Walkie Talkie P2P)](https://apps.apple.com/app/id6717587923)                                                   | iOS                                                       | Yes                                                        | No evidence                                                            | PTT, VOX, raise-to-speak                                     | up to 8 (older claim) | Wi‑Fi P2P                                   | v2.0.6 dated 2025-09-05                                                                              | [S]      |
| [Mini Walkie Talkie](https://apps.apple.com/us/app/-/id6767206870)                                                          | iOS                                                       | Yes, plus internet relay in Pro                            | No                                                                     | PTT                                                          | ?                     | Bluetooth PAN, Wi‑Fi, P2P Wi‑Fi             | Released May 2026                                                                                    | [V]      |
| [WhisperLink Voice](https://apps.apple.com/th/app/whisperlink-voice/id6760856896)                                           | iOS                                                       | "Online or offline (Bluetooth/Wi‑Fi)"                      | No Android found                                                       | Face-to-face earphone mode ("Airtalk")                      | 3+                    | BT / Wi‑Fi                                  | Launched about 2026-05                                                                               | [S]      |
| [iHearNow](https://apps.apple.com/au/app/ihearnow/id6483368373)                                                             | iOS                                                       | "Without going through a server"                           | ?                                                                      | ?                                                            | ?                     | ?                                           | Pitched for bars and noisy gatherings                                                               | [S]      |
| [BikeCom](https://apps.apple.com/de/app/bikecom/id1580318730)                                                               | iOS                                                       | Yes                                                        | No                                                                     | Simultaneous talk                                            | 8                     | Bluetooth                                   | €0.99                                                                                                | [S]      |
| Whispr: Your Walkie Talkie                                                                                                  | iOS + Android (claimed)                                   | Claimed                                                    | Claimed                                                                | Always-on, headphone-first                                   | Likely 1:1            | ?                                           | One researcher cited whisprtalk.com and a Play listing; the lead's searches found neither           | [?]      |
| Talkie (ex Wi‑Fi Talkie), RealTalkie, Wireless Walkie Talkie                                                                | Android only                                              | Shared Wi‑Fi or hotspot                                    | No                                                                     | Calls / PTT                                                  | ?                     | LAN                                         | Android-only LAN intercoms                                                                          | [S]      |
| [Two Way: Walkie Talkie](https://digitaltrends.com/mobile/best-walkie-talkie-apps-for-android-and-ios/)                     | iOS + Android                                             | **No** (online channels)                                   | Yes (online)                                                           | PTT                                                          | Channels              | Internet                                    | ~3.7★ over 8,000+ reviews                                                                            | [S]      |
| Zello, Voxer                                                                                                                | iOS + Android                                             | **No.** Zello says it needs internet ([Snopes](https://www.snopes.com/zello-work-without-internet/)) | Yes (online)                                  | PTT                                                          | Large                 | Internet                                    | Not offline                                                                                          | [S]      |
| Bridgefy, Briar, BitChat                                                                                                    | Various                                                   | Yes                                                        | Bridgefy yes                                                           | **Text-first**, no live voice                                | —                     | BLE mesh                                    | Not voice products                                                                                   | [S]      |
| HeardThat, Chatable                                                                                                         | iOS + Android                                             | Yes                                                        | n/a                                                                    | **Single phone** AI noise removal into earbuds               | 1                     | Phone mic                                   | Reviews cite latency and echo ([HearingTracker](https://www.hearingtracker.com/news/heardthat-app-and-remote-mic-review)) | [S]      |

### Undertone in detail (follow-up research, 2026-11-29)

All from search summaries of its [App Store listing](https://apps.apple.com/us/app/undertone-talk-through-noise/id6779034581)
**[V]**. Developer: Likely Labs LTD.

- **Two room types:**
  - **Live rooms:** 2–8 people, continuous conversation (always-on), everyone within ~30 ft.
  - **Push-to-talk rooms:** up to 16, one speaker at a time, longer range.
- **Features:** noise suppression, per-person volume, audio presets (Balanced, Max Quality,
  Loud Venue, Low Latency, Custom), "friend radar" (iPhone 11+), E2E encryption with per-person
  keys, QR / 4-digit code join.
- **Hardware:** AirPods recommended; any Bluetooth earbuds, wired headsets and MFi hearing aids
  are listed.
- **Platforms:**
  - v1.x was iPhone-only (iOS 17+), with phones connected directly over local wireless.
  - **v2.0 (dated "Oct 24")** added Android 8+ and PTT rooms. Mixed iPhone + Android rooms need
    a shared Wi‑Fi network or a phone hotspot.
  - The listing doesn't say whether mixed rooms can be Live (always-on) or only PTT.
- **Privacy label:** "Data Not Collected". Price not shown in search summaries.
- **User evidence: essentially none.** One rating (5.0). No independent reviews, Reddit/HN
  threads or Product Hunt discussion found. Earlier mentions of a Product Hunt page could not be
  re-found. The app is very new and unproven in the market.
- **Still unknown:** measured latency, lock-screen behaviour, crosstalk handling, Android
  availability on Google Play, whether mixed rooms are always-on, price. Only a hands-on test
  (or direct store access) answers these.

**Takeaways**

- The App Store has a **wave of new offline-voice apps in 2025–2026**. Almost all are
  iPhone-only, built on MultipeerConnectivity or Apple P2P Wi‑Fi, and push-to-talk.
- **Undertone is a direct competitor.** Its positioning, use cases and group size match
  TableTalk's. v2.0 adds Android, using the same transport we planned for Phase 2: a shared
  Wi‑Fi network or one phone's hotspot. (Superseded: in the owner's test the iPhone and Android
  phones never connected; see
  [Owner teardown result](#owner-teardown-result-and-decision-2026-11-29).) Not verifiable from
  search alone:
  - whether mixed iPhone + Android rooms are always-on or PTT-only,
  - its latency,
  - its lock-screen behaviour,
  - its Android availability (no Play listing found).
- No app is verified to meet **all** of: offline, iPhone ↔ Android, always-on full-duplex
  group, measured low latency, works locked.

## 2. Adjacent products and platform features

| Product                                                                                                                                   | What it does                                                                                    | Offline | Two-way group?                          | Group      | Latency                                   | Price                    | Evidence |
| ----------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------- | ------- | --------------------------------------- | ---------- | ----------------------------------------- | ------------------------ | -------- |
| [Apple Live Listen](https://support.apple.com/en-qa/102479)                                                                              | iPhone mic → your AirPods                                                                       | Yes     | No, one-way, single user                | —          | n/a                                       | Free                     | [S]      |
| [Conversation Boost / AirPods Pro 3 hearing aid](https://www.apple.com/newsroom/2025/09/introducing-airpods-pro-3-the-ultimate-audio-experience/) | Beamforms on the person in front of you                                                         | Yes     | No, single wearer                       | —          | n/a                                       | AirPods Pro              | [S]      |
| [AirPods Live Translation](https://9to5mac.com/2025/09/09/apple-brings-live-translation-feature-to-airpods/)                              | Two-person translated conversation                                                              | ?       | 2 people, translation                   | 2          | Reviewers: "staggered"                    | —                        | [S]      |
| [Apple Watch Walkie-Talkie](https://support.apple.com/en-ie/108416)                                                                       | PTT via FaceTime audio                                                                          | No      | PTT pairs                               | 2          | —                                         | —                        | [S]      |
| Apple patent: proximity group audio chat ([AppleInsider, 2024-07-11](https://appleinsider.com/articles/24/07/11/apple-is-trying-to-reinvent-group-audio-chat-with-no-cell-or-wifi-needed)) | P2P group voice between iPhones + AirPods with no cell or Wi‑Fi, a "conversational AirDrop" | Yes     | Yes (patent only)                       | Any        | —                                         | —                        | [V]      |
| [Auracast / LE Audio broadcast](https://blog.google/products-and-platforms/platforms/android/le-audio-auracast-support/)                  | One source → unlimited earbuds; Android 16 on Pixel 8+, Galaxy S23+                             | Yes     | **No, one-way broadcast**               | Unlimited  | Vendors target <20 ms (Bluetooth SIG)     | —                        | [S]      |
| Apple and Auracast ([HearingTracker](https://news.hearingtracker.com/news/fd96391d-5f5b-4cf6-bd99-cc09281c5e51))                          | AirPods / iPhone have **no** Auracast or LE Audio as of 2026                                   | —       | —                                       | —          | —                                         | —                        | [S]      |
| Pixel Buds [Conversation Detection / Live Translate](https://www.droid-life.com/2026/10/07/pixel-buds-pro-2-5-new-features-rolling-out/)  | Single wearer / 2-person translate                                                              | Partly  | No                                      | 1–2        | —                                         | —                        | [S]      |
| Android Sound Amplifier ([Android Authority](https://androidauthority.com/android-accessibility-946820))                                  | Phone mic → earbuds; launched **wired-only to limit latency**                                   | Yes     | No                                      | 1          | —                                         | Free                     | [S]      |
| [Cardo Packtalk Edge (DMC mesh)](https://www.cardosystems.com/support/packtalk-edge/)                                                     | Helmet mesh intercom                                                                            | Yes     | **Yes, full duplex**                    | 15–31      | Not published                             | ~$440 per rider          | [S]      |
| [Sena Mesh](https://acfc.org/?p=57548) / [Sena Wave app](https://sena.com/wave-intercom)                                                  | Helmet mesh / phone app intercom                                                                | Mesh yes; **Wave needs cellular** | Yes                       | Mesh ~24   | Not published                             | Hardware                 | [S]      |
| [Hollyland Solidcom C1 Pro](https://www.thomann.co.uk/hollyland_solidcom_c1_pro_8s.htm)                                                   | Pro wireless full-duplex headsets (1.9 GHz DECT-style)                                          | Yes     | **Yes, full duplex**                    | 8–9        | <35 ms (retailer)                         | ~$2,549 for 8            | [S]      |
| [Timekettle X1](https://www.androidauthority.com/timekettle-x1-meeting-translator-hands-on-3681162/) / W4                                  | Translation earbuds/hub, multi-person meetings                                                  | Limited offline | Translation, not plain voice    | 20–50      | Reviewers: lags in fast conversation      | ~$700 (sources conflict) | [S]      |
| [Phonak Roger Table Mic II](https://phonak.com/en-us/hearing-devices/microphones/roger-table-mic)                                         | Table mic(s) → hearing aids, multi-talker network                                               | Yes     | One-way into the wearer                 | Many mics  | —                                         | Hearing-aid accessory    | [S]      |
| [ListenWIFI](https://listentech.com/listenwifi/) / Williams AV WaveCAST                                                                   | Venue audio → phones over Wi‑Fi                                                                 | Local   | One-way                                 | Many       | Vendor advises wired headphones because BT adds delay | B2B          | [S]      |

**Takeaways**

- The platform features (Live Listen, Conversation Boost, Pixel Buds) are **single-wearer**
  aids. Auracast is **one-way** and absent on Apple devices.
- Full-duplex offline group voice exists today only as **dedicated hardware**: helmet mesh
  intercoms at ~$440 per rider, pro headsets at ~$2.5k for 8. Hollyland shows that <35 ms is
  possible on a dedicated radio.
- **Platform risk:** Apple has filed a patent for exactly this, between iPhones and AirPods. If
  Apple ships it, it would be iPhone-only, so the cross-platform angle would survive, but the
  iPhone-only market would not.
- Two vendors (Google with Sound Amplifier, Listen Technologies) chose to avoid Bluetooth
  because of its latency. This supports the latency risk in §4.

## 3. Open source and reusable building blocks

| Project                                                                              | Platforms                                  | LAN/offline                                         | iOS ↔ Android                                                                         | Group duplex   | AEC      | License    | Verdict                                                     | Evidence |
| ------------------------------------------------------------------------------------ | ------------------------------------------ | --------------------------------------------------- | ------------------------------------------------------------------------------------- | -------------- | -------- | ---------- | ----------------------------------------------------------- | -------- |
| [SonoBus](https://github.com/sonosaurus/sonobus)                                     | iOS, desktop; Android beta (2021)          | LAN possible; uses a connection server (self-hostable) | Unconfirmed                                                                          | Yes            | **None** (README says so) | GPLv3      | Music-oriented; no AEC; copyleft                            | [D]      |
| [Google Nearby Connections](https://github.com/google/nearby)                        | Android; iOS Swift package                 | Android ↔ Android only                              | **Only on a shared Wi‑Fi LAN** ([maintainer](https://github.com/google/nearby/discussions/2447)) | STREAM payloads | None     | Apache-2.0 | Doesn't remove the shared-network step                     | [D]      |
| [Jami](https://git.jami.net/savoirfairelinux/jami-client-android/-/issues/1295)      | iOS, Android, desktop                      | Local peer discovery                                | iOS local mode foreground-only; reports of failure on internet-less hotspots          | Conferences    | ?        | GPL        | Not suitable                                                | [D]/[S]  |
| [Meshenger](https://github.com/meshenger-app/meshenger-android)                      | Android                                    | Yes                                                 | No                                                                                    | 1:1            | ?        | GPL-3.0+   | Architecture reference only                                 | [D]      |
| [Nojre](https://github.com/hurui200320/Nojre)                                        | Android                                    | UDP multicast                                       | No                                                                                    | Channel group  | No       | AGPL-3.0   | Notes **multicast breaks when the host's Soft AP is on**, so use unicast | [D]      |
| [Mumla](https://github.com/quite/mumla) / Mumble iOS                                 | Both                                       | Needs a Murmur server (desktop/router, not phone)   | Yes, protocol-level                                                                   | Yes            | ?        | GPLv3      | Protocol reference                                          | [D]      |
| [Ditto SDK](https://docs.ditto.live/sdk/latest/deployment/wifi-aware-chipset-considerations) | iOS, Android                       | BLE / LAN / AWDL / Wi‑Fi Aware                      | Transports differ per OS                                                              | Data sync only | —        | Commercial | Not a voice transport                                       | [D]      |

**Reusable building blocks** (licence to confirm at adoption time):

| Block                                                                                                       | Use                                         | License                       |
| ----------------------------------------------------------------------------------------------------------- | ------------------------------------------- | ----------------------------- |
| libopus ([opus-codec.org](https://opus-codec.org/))                                                         | Codec on both platforms                     | BSD-3-Clause                  |
| Opus XCFramework/SwiftPM packages (e.g. [Opus-iOS](https://github.com/RainwayApp/Opus-iOS), sbooth/opus-binary-xcframework) | iOS packaging; or build our own | MIT / to verify               |
| [Oboe](https://github.com/google/oboe)                                                                      | Android low-latency audio IO                | Apache-2.0                    |
| WebRTC APM (AEC3, NS) / NetEQ ([webrtc.googlesource.com](https://webrtc.googlesource.com/src), [freedesktop port](https://www.freedesktop.org/software/pulseaudio/webrtc-audio-processing/)) | Fallback AEC/NS, jitter buffer reference | BSD-3 (heavy to embed; no ready mobile build) |
| Platform voice processing: iOS `setVoiceProcessingEnabled`, Android `AcousticEchoCanceler` / `VOICE_COMMUNICATION` | Primary AEC/NS                     | Platform                      |

**Takeaway:** no open-source project delivers the use case cross-platform and offline. Reuse is
at component level (Opus, Oboe, optionally WebRTC APM). Copyleft projects are reference only.

## 4. Technical feasibility findings that affect the decision

Mostly **[D]**, from Apple and Android developer documentation and Apple developer forums.

1. **There is no proven iPhone ↔ Android link without a shared network.**
   - iOS 26 ships a public [`WiFiAware` framework](https://developer.apple.com/documentation/wifiaware)
     (iPhone 12+, worldwide, driven by the EU DMA). It supports `_udp` services and a
     `.realtime` performance mode, but needs a **one-time PIN pairing per device pair**.
   - Interop with Android was **failing in public developer reports through Aug 2025**:
     discovery fails, pairing doesn't persist, and the iPhone doesn't answer Android data-path
     requests ([thread 790195](https://developer.apple.com/forums/thread/790195),
     [797170](https://developer.apple.com/forums/thread/797170),
     [801280](https://developer.apple.com/forums/thread/801280)). No confirmed working
     configuration was found **[V]**.
   - iOS cannot host a hotspot by API. Nearby Connections on iOS is Wi‑Fi LAN only.
   - So Phase 2's plan (Android `LocalOnlyHotspot` + QR + iOS joins) stays the only realistic
     path. It is also what Undertone claims to do (its mixed-room link failed in the owner's
     test; see [Owner teardown result](#owner-teardown-result-and-decision-2026-11-29)).
2. **The iOS join to an internet-less network is fragile.** An Apple engineer says iOS may
   leave a no-internet network, and recommends `NEHotspotConfiguration.joinOnce = true`
   ([thread 848895](https://developer.apple.com/forums/thread/848895)). A developer reports
   that iOS then often stays on the existing internet Wi‑Fi instead. The app uses `false`,
   because `true` drops the network when the phone sleeps or the app stays in the background for 15 s
   ([Apple docs](https://developer.apple.com/documentation/networkextension/nehotspotconfiguration/joinonce)),
   and checks that the phone reached the host's subnet and, unless iOS says it was already on that
   Wi-Fi ([`alreadyAssociated`](https://developer.apple.com/documentation/networkextension/nehotspotconfigurationerror/alreadyassociated)),
   the Wi-Fi's name; whether iOS keeps the no-internet network needs a device test. 5 GHz/DFS channel
   visibility must be tested. Use **unicast UDP**: multicast needs an Apple-approved
   entitlement and breaks on Android Soft AP.
3. **≤150 ms mouth-to-ear with Bluetooth earbuds is unproven and probably optimistic.**
   - No measured earbud-**mic**-path latency exists publicly.
   - Playback-only latency is ~126–144 ms for AirPods Pro / Pro 2 on A2DP
     ([9to5mac](https://9to5mac.com/2019/12/22/airpods-latency-test/), [S]). The HFP voice path
     is shorter but narrowband (16 kHz).
   - The researcher's own estimate is **~150–300 ms** for two Bluetooth voice hops plus codec,
     jitter buffer and network.
   - iOS 26's new `bluetoothHighQualityRecording` option "may increase input latency … isn't
     recommended for real-time communication" ([Apple doc](https://developer.apple.com/documentation/avfaudio/avaudiosession/categoryoptions-swift.struct/bluetoothhighqualityrecording),
     **[V]**), so we stay on HFP.
4. **The locked-screen session works but has edges on iOS.**
   - An `audio` background mode + `.playAndRecord` session started in the foreground keeps the
     app running locked ([Apple DTS](https://developer.apple.com/forums/thread/786804)).
   - But recording **cannot start from the background**, a phone call or another app's
     non-mixable audio ends the session, and App Review may question it under Guideline 2.5.4
     ([thread 774784](https://developer.apple.com/forums/thread/774784)).
   - CallKit / LiveCommunicationKit are the robust alternative but force a call-style UX.
   - Android needs a `microphone` foreground service started while the app is visible
     ([docs](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)).
5. **The real audio problem is crosstalk, not echo.** In-ear buds largely remove
   speaker-to-mic echo. The hard part is my mic picking up my neighbour's real voice, which then
   arrives again ~150+ ms later over the network. Research systems exist
   ([CTRnet](https://arxiv.org/abs/2405.20402),
   [Illinois IWAENC 2022](https://publish.illinois.edu/augmentedlistening/iwaenc2022-conversation/));
   no shipping consumer implementation was found. Apple voice processing with Bluetooth routes
   has device-specific quirks.

## 5. Gap analysis

| Requirement                                     | Undertone v2.0           | Other phone apps       | Hardware intercoms | Platform features |
| ----------------------------------------------- | ------------------------ | ---------------------- | ------------------ | ----------------- |
| Offline                                         | ✅                       | ✅ (most)              | ✅                 | ✅                |
| iPhone ↔ Android                                | ❌ claimed, failed in owner test | ❌ (iOS-only or Android-only) | ❌ (own hardware) | ❌            |
| Always-on full-duplex **group**                 | ✅ iOS; mixed rooms unclear | Mostly PTT          | ✅                 | ❌                |
| Ordinary earbuds (AirPods etc.)                 | ✅                       | ✅                     | ❌                 | ✅ (1 user)       |
| Measured low latency                            | ❓ ("Low Latency" preset) | ❓                    | ✅ (<35 ms pro)    | —                 |
| Works locked                                    | ❓                       | ❓                     | ✅                 | —                 |
| Crosstalk suppression                           | ❓ ("Loud Venue" preset)  | ❓                    | n/a                | —                 |
| No hotspot step                                 | ❌                       | iOS-only P2P           | ✅                 | —                 |

The gap identified at project start ("nobody does cross-platform offline group voice through
earbuds") is **mostly closed by Undertone**, at least on paper. (Written before the owner's test,
in which Undertone's iPhone ↔ Android link failed, so the gap is open in practice.) What remains:

- **Measured, honest low latency.** No product publishes numbers. A latency test mode is
  already in our Phase 2 plan.
- **Always-on full duplex in mixed iPhone/Android rooms**, if Undertone's Android rooms really
  are PTT-only.
- **Crosstalk suppression** for people physically sitting together. Nobody claims to solve it.
- **No hotspot step** via Wi‑Fi Aware, once iPhone ↔ Android interop actually works. Nobody can
  do this today, including us.
- Openness or no-subscription, if those matter to the owner.

## 6. Recommendation: **pivot-lite. Build only after a short validation step, with an adjusted target**

> Written before the owner's teardown. The teardown settled the conditional below: the decision
> is **build** (see [Owner teardown result](#owner-teardown-result-and-decision-2026-11-29)).
> Items 2–5 still apply as inputs to later phases.

Not "don't build": the technical path looks real (Undertone claims the hotspot approach works
across iOS and Android, though it failed in the owner's test), demand signals exist, and no one has nailed latency, crosstalk or mixed-room
full duplex. Not an unconditional "build" either: the original premise that nothing like this
exists is no longer true. Two hard requirements are also unproven: ≤150 ms over Bluetooth, and an
iPhone ↔ Android link with no hotspot.

Recommended next steps before Phase 1:

1. **Competitor teardown (owner, ~1 hour, iPhone + Android).** Install Undertone on both phones
   and test a mixed room in a noisy place. Check:
   - Is it always-on or PTT?
   - Latency feel, ideally a clap test filmed at 240 fps.
   - Crosstalk/echo.
   - Screen-locked behaviour.
   - Price.

   Also try Murmur and one iOS P2P app for reference.
   - **If Undertone already does all of that well → don't build**, unless this is mainly a
     learning project. In that case build anyway, knowingly.
   - **If it falls short** (PTT-only cross-platform, laggy, crosstalk, drops when locked) → build,
     positioned on exactly those gaps.
2. **Restate the latency requirement honestly.** Keep "as low as the hardware allows" and
   **measure**, but treat ≤150 ms with Bluetooth earbuds as a goal to verify on devices. Plan
   ≤200 ms as the realistic Bluetooth target and ≤60 ms wired. The owner decides the number.
3. **Keep the Phase 2 transport plan.** Use an Android LocalOnlyHotspot + QR + unicast UDP.
   Treat Wi‑Fi Aware as Phase 4 research, gated on someone demonstrating a working iPhone ↔
   Android data path.
4. **Add crosstalk suppression as an explicit product differentiator and research item** (VAD
   gating / ducking against the received mix), with a device test in `docs/TESTING.md`.
5. **Optional, owner's call:** before investing in the full Phase 1 harness, run a tiny
   **throwaway** feasibility spike on the riskiest two items: the iOS join to an Android
   LocalOnlyHotspot staying connected, and real mouth-to-ear latency with AirPods ↔ Android
   buds. This bends the "no app code before Phase 1" rule, so it is only an option; the
   default is to follow the README order.

## Owner teardown result and decision (2026-11-29)

The owner installed Undertone on an iPhone and an Android phone and tried a mixed room.
**The phones never connected, and the Android app crashed.** Undertone's iPhone ↔ Android
support therefore does not work in practice, at least on the owner's devices. The other checks
(always-on vs PTT, latency, crosstalk, screen-locked behaviour) could not be run.
The phones were the latest iPhone Air and a recent Samsung (exact model not recorded). OS
versions, the Undertone version and the network setup were not recorded, so this is a single
unreproduced result, not a diagnosis of why Undertone fails.

This means the hotspot path is **unproven**, not disproven: Undertone's failure says nothing
about whether our own implementation can work. Proving the iOS join to an Android
LocalOnlyHotspot stays the first thing to verify on devices in Phase 2.

Per the recommendation in §6 ("if it falls short → build"), the owner decided to **build**,
positioned on the gap this test exposed: a cross-platform offline link that actually works,
with measured latency. The iPhone ↔ Android link is now treated as the project's main
differentiator **and** its biggest technical risk.

## Open facts about other apps

Written before the decision and no longer blocking it. The research sandbox couldn't open store
pages; a quick manual look would settle these if they become relevant:

- [Undertone on the App Store](https://apps.apple.com/us/app/undertone-talk-through-noise/id6779034581):
  - price and subscription,
  - rating,
  - last update,
  - whether mixed iPhone + Android rooms are always-on,
  - whether "Undertone for Android" is on Google Play in your country.
- Whether "Whispr: Your Walkie Talkie" (claimed iPhone ↔ Android, always-on) exists on Google
  Play. Unverified.
- Whether Murmur has an Android version.

## Sources

All accessed 2026-11-29. Links are inline above. Key primary sources:

- Apple: [WiFiAware framework](https://developer.apple.com/documentation/wifiaware),
  [TN3111 iOS Wi‑Fi API overview](https://developer.apple.com/documentation/technotes/tn3111-ios-wifi-api-overview),
  [TN3179 Local Network privacy](https://developer.apple.com/documentation/technotes/tn3179-understanding-local-network-privacy),
  [WWDC25 session 228](https://developer.apple.com/videos/play/wwdc2025/228/),
  [bluetoothHighQualityRecording](https://developer.apple.com/documentation/avfaudio/avaudiosession/categoryoptions-swift.struct/bluetoothhighqualityrecording),
  developer forum threads [790195](https://developer.apple.com/forums/thread/790195),
  [797170](https://developer.apple.com/forums/thread/797170),
  [801280](https://developer.apple.com/forums/thread/801280),
  [791628](https://developer.apple.com/forums/thread/791628),
  [848895](https://developer.apple.com/forums/thread/848895),
  [786804](https://developer.apple.com/forums/thread/786804),
  [774784](https://developer.apple.com/forums/thread/774784).
- Android: [Wi‑Fi Aware](https://developer.android.com/develop/connectivity/wifi/wifi-aware),
  [LocalOnlyHotspot](https://developer.android.com/develop/connectivity/wifi/localonlyhotspot),
  [LocalOnlyHotspotReservation](https://developer.android.com/reference/android/net/wifi/WifiManager.LocalOnlyHotspotReservation),
  [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types),
  [AcousticEchoCanceler](https://developer.android.com/reference/android/media/audiofx/AcousticEchoCanceler).
- Competitors and adjacent products: see the tables in §1–§3.
