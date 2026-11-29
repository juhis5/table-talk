---
status: accepted
---

# iPhone-only tables run over Wi-Fi Aware, and every table is a host-relayed star

iOS apps can't start a hotspot, so the plan of an Android phone hosting a LocalOnlyHotspot left
tables of only iPhones with no way to connect, and the owner requires those to work. An iPhone
now hosts iPhone-only tables over Apple's `WiFiAware` framework (iOS 26, iPhone 12 and later) in
its `realtime` performance mode, the only iPhone-to-iPhone link with a documented low-latency
mode. Where Wi-Fi Aware is unavailable or pairing fails, the host falls back to Apple
peer-to-peer Wi-Fi through Network framework (`includePeerToPeer`), which needs no pairing but is
reported to stutter until iOS raises it to realtime mode, which apps can't request. Tables with an
Android phone keep the LocalOnlyHotspot.

Every table is a star: guests connect only to the host, which forwards their packets to the others
without decoding them. Wi-Fi Aware pairs once per device pair with a PIN, so six phones need five
pairings instead of fifteen for a full mesh, and the same topology works on the hotspot. This
replaces the README's full mesh and costs guest-to-guest audio one extra Wi-Fi hop, to be measured.

## Considered options

- **MultipeerConnectivity.** Same radio as Apple peer-to-peer Wi-Fi, capped at 8 peers, and
  deprecated in the Xcode 27 beta in favour of Network framework.
- **iPhone Personal Hotspot.** Needs a SIM, cellular data and carrier support, and has no API, so
  it only works by hand. Phones already on one network (a Personal Hotspot or venue Wi-Fi) still
  connect through the same unicast UDP code as the Android hotspot.
- **BLE.** Shares the 2.4 GHz radio with the earbud audio link.
- **Wi-Fi Aware for mixed tables too.** It is a cross-vendor standard and would give one transport
  everywhere, but no working iPhone ↔ Android data path has been reported as of 2026. It stays a
  Phase 4 experiment.

## Consequences

- Either platform can host. The shared transport interface splits hosting from joining, the
  invite (QR) names its transport, and a join can wait on the user while the system shows the
  Wi-Fi Aware pairing sheet.
- The transport is chosen when the table starts and doesn't change during it. An Android phone
  can't join an iPhone-hosted table, so that table has to restart with the Android
  phone hosting, and the guests rejoin from its new QR. If Wi-Fi Aware fails mid-session, guests
  reconnect over the same transport; falling back to peer-to-peer Wi-Fi also means a new invite.
- On iOS, Wi-Fi Aware and peer-to-peer Wi-Fi are one Swift adapter with two Network framework
  parameter sets. The app needs the `com.apple.developer.wifi-aware` entitlement, a
  `WiFiAwareServices` entry and the Local Network permission. Apple's docs don't say whether
  the entitlement needs Apple's approval (one library says it does); check before Phase 2.
- No source publishes latency or jitter for either link, nor how it coexists with Bluetooth
  earbuds. The first Phase 2 device test measures a 10 ms Opus stream over Wi-Fi Aware (realtime
  and bulk) and peer-to-peer Wi-Fi, with AirPods on HFP. It also reads
  `WACapabilities.maximumConnectableDevices` on each host model, since a six-phone table needs
  five guests and Apple publishes no limit. If peer-to-peer Wi-Fi is smooth enough,
  its lack of pairing could make it the default; that would be a new ADR.

## Sources (read 2026-11-29)

- Wi-Fi Aware framework: <https://developer.apple.com/documentation/wifiaware>
- Realtime performance mode:
  <https://developer.apple.com/documentation/wifiaware/waperformancemode/realtime>
- TN3111, iOS Wi-Fi API overview (no hotspot API; Apple peer-to-peer Wi-Fi is Apple-only):
  <https://developer.apple.com/documentation/technotes/tn3111-ios-wifi-api-overview>
- Peer-to-peer Wi-Fi choppy until realtime mode, no API to trigger it (Mar 2026):
  <https://developer.apple.com/forums/thread/819926>
- Peer-to-peer Wi-Fi limits, about 8 peers observed (May 2025):
  <https://developer.apple.com/forums/thread/785308>
- Multipeer to Network framework, deprecation (updated Jul 2026):
  <https://developer.apple.com/forums/thread/776069>
- iPhone ↔ Android Wi-Fi Aware not confirmed working:
  <https://github.com/mahdidavoodi7/react-native-wifi-aware>
- Personal Hotspot needs cellular data and carrier support: <https://support.apple.com/111785>
- Full comparison: <https://claude.ai/artifact/VVF2YXw2z3psLr3SUzQ74g>
