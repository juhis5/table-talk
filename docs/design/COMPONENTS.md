# Component spec

What each screen must look like and do, so the SwiftUI and Compose versions match
([ADR 0017](../adr/0017-shared-logic-native-ui.md)). For agents building a screen on either
platform; tokens come from `design/tokens.json`. One entry per component, added with its screen.

## Table screen

Shows who is at the table and lets this device join or leave. `TableScreen` on both: Compose in
`android/app`, SwiftUI in `ios/TableTalk`.

- **Data:** `TableUiState` from the shared `TableViewModel`: `title`, `participantNames`,
  `isJoined`, `actionLabel`. State, strings and actions all come from the view model; a screen
  defines no UI strings of its own.
- **Layout:** title on top in the primary colour, one line per participant in join order, then one
  button. A long list scrolls and never pushes the button off screen. Content stays inside the
  safe drawing area, while the background runs edge to edge. Everything is separated by
  `space.md` and padded by `space.md` from the edges.
- **Button:** one button. Its text is `actionLabel` ("Join" when `isJoined` is false, "Leave" when it
  is true) and it calls the view model's `join()` or `leave()` to match. Corner radius
  `radius.md`, primary colour, text in `type.body`.
- **Background:** `color.surface`.
- **Snapshot:** the approved image of the joined state, in `android/app/src/test/snapshots/` and
  `ios/TableTalkTests/__Snapshots__/`.
