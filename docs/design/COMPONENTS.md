# Component spec

What each screen must look like and do, so the SwiftUI and Compose versions match
([ADR 0017](../adr/0017-shared-logic-native-ui.md)). For agents building a screen on either
platform; tokens come from `design/tokens.json`. One entry per component, added with its screen.

## Table screen

Shows who is at the table and lets this device join or leave. Android: `TableScreen`; the iOS
version arrives with TAB-11.

- **Data:** `TableUiState` from the shared `TableViewModel`: `title`, `participantNames`, `isJoined`.
  Strings and actions come from the view model; the screen adds only the button labels.
- **Layout:** title on top in the primary colour, one line per participant in join order, then one
  button. Everything is separated by `space.md` and padded by `space.md` from the edges.
- **Button:** says "Join" when `isJoined` is false and "Leave" when it is true. Corner radius
  `radius.md`, primary colour, text in `type.body`.
- **Background:** `color.surface`.
- **Snapshot:** `android/app/src/test/snapshots/` holds the approved image of the joined state.
