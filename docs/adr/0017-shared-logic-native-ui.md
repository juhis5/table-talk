---
status: accepted
---

# Shared Kotlin logic, native UI built from shared design tokens

Supersedes the shared-UI part of ADR 0014; the rest of 0014 stands. Kotlin Multiplatform still
holds the protocol, jitter buffer, mixer, session and view models once for both phones, and audio
and networking stay native behind interfaces in shared code. The UI is native on each phone:
SwiftUI on iOS and Jetpack Compose on Android, instead of Compose Multiplatform on both. Owner
decision, 2026-11-29: each app should look and behave like its platform, and the screens are few
and simple, so building them twice costs less than the shared UI's trade-offs.

The two UIs look the same because both read one set of design tokens: colours, type scale,
spacing and corner radii. The tokens live in shared Kotlin code as plain values (numbers and hex
colours, no Compose types). Android maps them into its Compose theme; iOS reads them through the
shared framework and maps them into SwiftUI with a small Swift extension. No token generator or
other new tool is needed.

## Consequences

- Each screen is built twice, but only the layout. State, strings and actions come from the
  shared view models, so the two apps can't disagree on what a screen shows or does.
- A token changes in one place. A new token needs a line in both mapping files.
- SwiftUI code can't build or run on Linux, so cloud sessions format and lint the iOS code but
  build and test it only on hosted macOS CI (ADR 0006) or the owner's Mac. Swift tooling stays as
  the owner chose: SwiftLint and swift-format for `ios/`, no Periphery.
- The view-model API is the contract between shared code and both UIs, so it gets the same care
  as a public interface: small, documented, tested in shared code.
- Changes the Phase 1 skeleton issues TAB-10 and TAB-11: each app gets one native screen driven
  by a shared view model and themed from the shared tokens.
