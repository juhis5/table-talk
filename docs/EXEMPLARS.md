# Exemplars

Small, working modules that show how this repo does each kind of thing. Copy the one that matches
your task instead of inventing a layout; for agents and contributors starting a new module or file.

- New pure-logic module: copy `shared/roster`. Immutable types, errors as typed results
  (`JoinResult`), tests named by behaviour, no platform code.
- New shared view model or platform port: copy `shared/table`. `DeviceName` is the port, defined in
  shared code and implemented per platform; the view model is tested with a fake.
- New Compose screen: copy `android/app` `TableScreen`. A stateless composable over `TableUiState`,
  themed from the generated tokens, with a Compose UI test and a Roborazzi snapshot.
- New Android adapter for a port: copy `AndroidDeviceName` and its Robolectric test.
- New architecture rule: add a test to `architecture` (Konsist). Module edges go in the root
  `build.gradle.kts` (`moduleGraphAssert`).
- New design token: edit `design/tokens.json`, run `just tokens`, commit `design/generated`.
- New module scripts: a module's `build.gradle.kts` applies one convention plugin from
  `build-logic` and lists dependencies with `project(":...")` paths, which `scripts/affected.py`
  reads to decide what to check.

`just check --all` checks every exemplar (`just check` only the areas a change touches); if a pattern here stops working, fix the exemplar first.
