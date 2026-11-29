# iOS logic lives in Swift packages, the Xcode project stays thin

iOS code lives in local Swift packages under `ios/Packages/`. `Core` imports no Apple frameworks,
so it builds and tests on Linux (ADR 0010); platform code sits behind core interfaces in
`Platform`. The Xcode project holds only the app target, which keeps `.pbxproj` merge conflicts
rare. Design: `docs/research/HARNESS.md` §1.
