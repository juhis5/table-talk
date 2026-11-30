# Android

The Compose app in `app/`. It depends on `:shared:table` and `:shared:diagnostics` only through
`project(":...")` paths and is never depended on. Overview: [README.md](../README.md); the root
[CLAUDE.md](../CLAUDE.md) rules apply.

- Copy a pattern from [docs/EXEMPLARS.md](../docs/EXEMPLARS.md) instead of inventing one.
- Screens are thin: state and actions come from a shared view model, the look from
  `app.tabletalk.design.Tokens` (generated; never edit it, change `design/tokens.json` and run
  `just tokens`). Screen spec: [docs/design/COMPONENTS.md](../docs/design/COMPONENTS.md).
- Android code implements ports defined in shared code (`AndroidDeviceName`); logic goes in
  `shared/`, not here.
- A UI change needs a re-recorded snapshot: `./gradlew :android:app:recordRoborazziDebug`, then
  look at the PNG in `app/src/test/snapshots/` before committing it. Record on Linux (a cloud
  session or CI), never on macOS: verification compares with a threshold of 0 and fonts render
  differently.
- Screens define no UI strings: labels live in the shared UI states (`TableUiState` and `CrashReportsUiState`).
- Composables take `modifier: Modifier = Modifier` as their first optional parameter and never read a
  view model; the activity does.
- Tests run on the JVM with Robolectric: `just check-kotlin :android:app`.
- No suppressions, baselines or lowered thresholds: fix the code. Lint warnings fail the build.
- Write commits and comments per [docs/WRITING.md](../docs/WRITING.md) and
  [docs/CODE-COMMENTS.md](../docs/CODE-COMMENTS.md).
