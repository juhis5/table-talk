# Testing: pragmatic TDD

Which code gets strict test-first, which gets fakes or device tests, how to keep the suite small and fast, and the rules that keep agents from weakening tests. Part of the [AI workflow](../AI-WORKFLOW.md).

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

## Keeping the suite lean

A test earns its place when it would fail for a bug nobody else's test catches. More tests are
not better: each one costs run time, upkeep and noise when behaviour changes on purpose. The
quality signal is the **mutation score** on core modules (Pitest on `main`), not the test count
or coverage alone.

**Test at the lowest level that can see the behaviour.** Most tests are pure logic in the shared
`commonTest`, which tests the logic both apps share and runs fastest on the JVM. Platform code
gets tests only for the logic it adds on top of the shared code. UI tests stay as few as the
table above says; don't test a rule again through the UI when a shared test already covers it.

**Don't write tests for:**

- Code with no logic: getters, data classes, constants, plain delegation, generated code.
- The language, the OS or a library (that `List.sorted()` sorts, that `Codable` decodes).
- Something another test already proves. Before adding a test, look for one that covers the case.
- Implementation details: private functions, call order, which mock was called. Test what the
  caller sees, so a refactor doesn't break tests.

**Write them this way:**

- One behaviour per test, named for the behaviour ([CODE-COMMENTS.md](../CODE-COMMENTS.md#tests)).
- Many inputs for one rule go in one test over a list of cases, not a copy per input. In
  `commonTest` that is a loop over a case list (kotlin-test has no parameterised tests); JVM
  tests can use JUnit `@ParameterizedTest`, Swift `@Test(arguments:)`. Protocol cases go in the
  shared test vectors.
- Prefer real objects and small hand-written fakes over mocking libraries.
- Fast and deterministic: no sleeps, outside network or wall clock. Inject time and randomness.
  Localhost loopback integration tests are fine. A slow unit test is a smell; find out why.
- Helpers and builders are fine; a test still reads top to bottom without jumping to five files.

**Pruning.** Implementers never delete tests. When a test turns redundant (two tests fail for
the same bug, or one case-list test could replace several), the implementer says so in the PR.
The lead may then merge or remove it in its own `test:` PR that names the remaining test covering
each removed case. The fresh-context reviewer must confirm that coverage before the PR leaves
draft. The planned test-count check ([CI](ci.md)) must let such a reviewed pruning PR through.

**Speed.** `just check` runs only the affected tests; run that, not `--all`, while working
([CI](ci.md)). The `retro` skill's test-loop check flags slow runs, full runs where an affected
run would do, and re-runs with no change; it files the findings the owner picks as `TAB` issues.
