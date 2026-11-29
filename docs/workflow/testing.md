# Testing: pragmatic TDD

Which code gets strict test-first, which gets fakes or device tests, and the rules that keep agents from weakening tests. Part of the [AI workflow](../AI-WORKFLOW.md).

TDD matters **more** with AI agents, not less: a failing test written before the code is a spec
the implementer can't misread or argue with, and it stops "code that looks right" from merging.
But apply it where it pays:

| Code | Approach |
|---|---|
| Pure logic: packet framing/parsing, jitter buffer, mixer, session state machine, sequence/timestamp math, protocol versioning | **Strict test-first.** Lead lists the test cases in the issue; implementer writes them failing, then the code. Shared test vectors (`docs/test-vectors/`, created in Phase 1) run on **both** platforms. |
| Wrappers around platform APIs (audio session, hotspot, sockets) | Thin wrapper behind an interface; test the logic using it with fakes. Don't unit-test the OS. |
| Integration (codec round-trip, loopback over localhost UDP) | Automated integration tests in CI where the platform allows. |
| UI | A few behaviour tests on key flows (start/join table); no pixel tests unless Phase 1 says otherwise. |
| Latency, Bluetooth, echo, background, battery | **Device-only, manual** — checklist in `docs/TESTING.md` (created in Phase 1), results recorded in the issue or the release issue. |

Rules that keep agents honest:
- Implementers may **add** tests but not delete, skip or loosen existing ones; the reviewer and a
  CI check (e.g. test count must not drop; changed assertions flagged) enforce this.
- Bug fix = a failing test that reproduces the bug first.
- Coverage gate on pure-logic modules only (Phase 1 sets the number). Coverage alone is gameable,
  so core modules also get **mutation testing** (Pitest on the shared Kotlin logic) — it catches
  tests that execute code but assert nothing.
- Snapshot tests for each UI: Roborazzi for the Compose screens, SwiftUI snapshot tests on macOS
  CI ([ADR 0017](../adr/0017-shared-logic-native-ui.md)).
