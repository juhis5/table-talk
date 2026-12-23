# Component spec

What each screen must look like and do, so the SwiftUI and Compose versions match
([ADR 0017](../adr/0017-shared-logic-native-ui.md)). For agents building a screen on either
platform; tokens come from `design/tokens.json`. One entry per component, added with its screen.

## Table screen

Shows who is at the table and lets this device open it and leave: Android hosts, iOS joins.
`TableScreen` on both: Compose in `android/app`, SwiftUI in `ios/TableTalk`.

- **Data:** `TableUiState` from the shared `TableViewModel`: `title`, `participantNames`,
  `isJoined`, `actionLabel`, `endReason`, `invite`; on iOS `problem` from the shared
  `ScanViewModel`; and `settingsButtonLabel` from the shared `CrashReportsViewModel`. State, strings
  and actions all come from the view models; a screen defines no UI strings of its own.
- **Layout:** title on top in the primary colour, then `endReason` when set, the invite QR while
  `invite` is set, one line per participant in join order, the join button and below it the
  settings button. The QR, the roster and, on Android, the debug overlay scroll together and never
  push the buttons off screen. Content stays inside the safe drawing area, while the background runs edge to
  edge. Everything is separated by `space.md` and padded by `space.md` from the edges.
- **Notice line (iOS):** instead of `endReason` below the title, one line above the join button in
  `type.body`: `problem` when joining couldn't start, else `endReason` from the last visit.
- **Join button:** its text is `actionLabel` ("Host a table" or "Join" when `isJoined` is false,
  "Leave" when it is true). Leave calls the view model's `leave()`. Join calls `join()` on Android;
  on iOS it starts joining by QR code (see the scan screen). Corner radius `radius.md`, primary
  colour, text in `type.body`.
- **Settings button:** a text button labelled `settingsButtonLabel` from `CrashReportsUiState`; it
  opens the settings screen.
- **Hosting permissions (Android):** tapping "Host a table" first asks for the missing ones:
  microphone, nearby devices and notifications (before Android 13: microphone and location). The
  table starts whatever the answer, and a refusal it can't run without ends it with `endReason`.
- **Background:** `color.surface`.
- **Snapshot:** joined, the host's start screen, a refused start, opening and hosting with the QR, in
  `android/app/src/test/snapshots/`; joined and not joined with a notice line in
  `ios/TableTalkTests/__Snapshots__/`.
- **Platforms:** iOS doesn't show the invite QR yet.

## Invite QR

`invite` as a QR code, on the table screen. `InviteQr` on Android.

- **Data:** `InviteUiState`: `text`, and `description` for screen readers.
- **Layout:** black modules on a white square with a 4-module quiet zone, whatever the theme. As
  large as the screen's width allows, and smaller where the height would cut it off.

## Scan screen

Reads the QR code on the host's phone to join its table. `ScanScreen` with the camera view
`QRScannerView`, a sheet on iOS. Android has none yet.

- **Data:** `ScanUiState` from the shared `ScanViewModel`: `isScannerOpen`, `title`, `hint`,
  `cancelLabel`, `problem`.
- **Layout:** title in the primary colour, the hint, the camera picture filling the free height
  with corner radius `radius.md`, the problem line if there is one, then a text button labelled
  `cancelLabel`. Padding and spacing are `space.md`; background `color.surface`.
- **Behaviour:** Join asks for the microphone, then the camera, and opens the sheet when both are
  allowed. Each scanned text goes to `scanned()`. An invite this app can use closes the sheet and
  joins; any other code shows `problem` and keeps scanning. A camera that can't be used closes the
  sheet and shows `problem` on the table screen. Cancel or swiping the sheet away
  closes it. The camera runs only while the sheet is open.
- **Snapshot:** the screen with a problem line and a plain placeholder for the camera, in
  `ios/TableTalkTests/__Snapshots__/`.

## Debug overlay

How each voice is arriving, in debug builds only: below the roster while at a table on Android
(`DebugOverlay`), under the table screen on iOS (`LinkStatsOverlay`).

- **Data:** `LinkStatsUiState` from `TableViewModel.linkStats`: `connectionLabel`, then
  `name: summary` for each sender. Text in `type.body`.
- **Layout (iOS):** the connection label in the primary colour. `space.md` padding and spacing on
  `color.surface`, corner radius `radius.md`. It never takes touches.
- **Snapshot:** hosting with the overlay, in `android/app/src/test/snapshots/`; the overlay with two
  senders, in `ios/TableTalkTests/__Snapshots__/`.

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
