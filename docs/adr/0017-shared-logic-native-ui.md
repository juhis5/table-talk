---
status: accepted
---

# Shared Kotlin logic, native UI built from shared design tokens

Supersedes the shared-UI part of ADR 0014; the rest of 0014 stands. Kotlin Multiplatform still
holds the protocol, jitter buffer, mixer, session and view models once for both phones, and audio
and networking stay native behind interfaces in shared code. The UI is native on each phone:
SwiftUI on iOS and Jetpack Compose on Android, instead of Compose Multiplatform on both. Owner
decision, 2026-11-29, after weighing native look and platform behaviour against building each
screen twice.

The two UIs look the same because both use one set of design tokens (colours, type scale, spacing,
corner radii) and follow one component spec. The tokens live in `design/tokens.json` in the W3C
design tokens (DTCG) format, and Style Dictionary generates a Swift file and a Kotlin file from it,
which SwiftUI and Compose read as their themes. Screens are thin views over the shared view models
and are built to the component spec doc. Mockups are made in Claude Design, with no Figma; the
tokens and the spec in the repo stay the source of truth, and the owner approves screens from the
snapshot images of both apps in each PR.

## Consequences

- Each screen is built twice, but only the layout. State, strings and actions come from the
  shared view models, so both apps work from the same data and logic. Whether the two screens
  present it the same way is checked by the component spec and the snapshot images.
- A token changes in one place, the JSON file. The generated Swift and Kotlin files are checked
  in, so builds and Xcode don't need Node; CI regenerates them and fails if they differ from
  what is committed.
- Style Dictionary is a Node tool. It is pinned in a lockfile and runs through a `just` recipe;
  cloud sessions already have Node.
- SwiftUI code can't build or run on Linux, so cloud sessions format and lint the iOS code but
  build and test it only on hosted macOS CI (ADR 0006) or the owner's Mac. Swift tooling stays as
  the owner chose: SwiftLint and swift-format for `ios/`, no Periphery.
- Testing keeps what the owner chose: mutation testing (Pitest) on the shared logic, and snapshot
  tests on each UI, Roborazzi for the Compose screens and SwiftUI snapshot tests on macOS CI.
- The view-model API is the contract between shared code and both UIs, so it gets the same care
  as a public interface: small, documented, tested in shared code.
- Changes the Phase 1 skeleton issues TAB-10 and TAB-11: each app gets one native screen driven
  by a shared view model and themed from the shared tokens.
