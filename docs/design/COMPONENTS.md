# Component spec

What each screen must look like and do, so the SwiftUI and Compose versions match
([ADR 0017](../adr/0017-shared-logic-native-ui.md)). For agents building a screen on either
platform; tokens come from `design/tokens.json`. One entry per component, added with its screen.

## Table screen

Shows who is at the table and lets this device join or leave. `TableScreen` on both: Compose in
`android/app`, SwiftUI in `ios/TableTalk`.

- **Data:** `TableUiState` from the shared `TableViewModel`: `title`, `participantNames`,
  `isJoined`, `actionLabel`; and `settingsButtonLabel` from the shared `CrashReportsViewModel`.
  State, strings and actions all come from the view models; a screen defines no UI strings of its
  own.
- **Layout:** title on top in the primary colour, one line per participant in join order, then the
  join button and below it the settings button. A long list scrolls and never pushes the buttons
  off screen. Content stays inside the safe drawing area, while the background runs edge to edge.
  Everything is separated by `space.md` and padded by `space.md` from the edges.
- **Join button:** its text is `actionLabel` ("Join" when `isJoined` is false, "Leave" when it is
  true) and it calls the view model's `join()` or `leave()` to match. Corner radius `radius.md`,
  primary colour, text in `type.body`.
- **Settings button:** a text button labelled `settingsButtonLabel` from `CrashReportsUiState`; it
  opens the settings screen.
- **Background:** `color.surface`.
- **Snapshot:** the approved image of the joined state, in `android/app/src/test/snapshots/` and
  `ios/TableTalkTests/__Snapshots__/`.

## Crash report question

A one-time question on first launch, shown over the table screen while the user has not answered.
`FirstLaunchQuestion` on Android (a Material 3 `AlertDialog`); `firstLaunchQuestion` (a SwiftUI
alert) on iOS.

- **Data:** `CrashReportsUiState` from the shared `CrashReportsViewModel`: `showFirstLaunchQuestion`,
  `questionTitle`, `questionBody`, `allowLabel`, `declineLabel`. Strings and actions come from the
  view model.
- **Layout:** title, one plain sentence (reports never contain audio or personal data and are sent
  later when the phone is online), then two text buttons: decline and allow.
- **Behaviour:** only the buttons answer it; tapping outside or pressing back does not dismiss it.
  Allow calls `allow()`, decline calls `decline()`. Nothing is collected or sent before an answer.
- **Snapshot:** the question over the table screen, in `android/app/src/test/snapshots/`.

## Settings screen

Holds the switch that turns crash reports on or off. `SettingsScreen` on both, a sheet on iOS,
reached from the settings button on the table screen (`settingsButtonLabel`); back returns to the
table.

- **Data:** `CrashReportsUiState`: `settingsTitle`, `switchLabel`, `isEnabled`.
- **Layout:** title on top in the primary colour, then one row: the switch label on the left and
  the switch on the right. The whole row toggles. Padding and spacing are `space.md`; background
  `color.surface`.
- **Behaviour:** the switch calls `allow()` when switched on and `decline()` when switched
  off. Switching off also deletes reports queued on the phone.
- **Snapshot:** the screen with the switch on, in `android/app/src/test/snapshots/`.
  iOS: `ios/TableTalkTests/__Snapshots__/` (the alert is system-drawn, so it has none).
