---
status: superseded by ADR-0014
---

# iOS logic lives in Swift packages, the Xcode project stays thin

Reusable iOS code lives in local Swift packages under `ios/Packages/`. `Core` imports no Apple
frameworks, so it builds and tests on Linux (ADR 0010); platform code sits behind core
interfaces in `Platform`. The app shell (SwiftUI views, entitlements, `Info.plist`) lives in
`ios/App/`, and the Xcode project holds only that app target, which keeps `.pbxproj` merge
conflicts rare. Design: `docs/research/HARNESS.md` §1.
