# Review checklist

What every reviewer looks for on a PR: the owner, the fresh-context Opus reviewer, CodeRabbit and cubic.
Items are in order of importance. Report every finding in one review, blockers first. The
exception is a wrong scope or design: say so and stop, because line comments on code that will be
rewritten waste a round. The structure follows
[Google's code review guide](https://google.github.io/eng-practices/review/reviewer/looking-for.html)
(read 2026-11-29). The "Agent-written code" section lists failure modes we expect from agents.

**Standard:** approve when the PR clearly makes the codebase better, even if it isn't perfect.
Never approve one that makes it worse.

## 1. Scope and size

- Does the PR do exactly what its Linear issue asks, and nothing else? Unrelated fixes go in a new
  issue.
- Is it small enough to review properly? About 100 changed lines is normal; well over 400 should
  usually be split. Refactors are separate from behaviour changes.

## 2. Design

- Does the change belong in this module, and does it respect the layer and module rules in
  `docs/ARCHITECTURE.md` (created in Phase 1)? No platform imports in core modules.
- Is it the simplest design that works? No abstractions, options or extension points for needs
  that don't exist yet.
- Does it reuse what already exists instead of adding a second version of it?

## 3. Correctness

- Does it do what the issue says, including edge cases: empty input, packet loss, reordering,
  disconnects, a participant rejoining?
- Concurrency: which thread or actor runs each piece? Shared state protected? Nothing on the
  real-time audio thread that allocates, locks, logs or awaits.
- Errors: handled where something can be done about them, not swallowed. No empty `catch`.
- Protocol changes: `docs/PROTOCOL.md` and `docs/test-vectors/` (both created in Phase 1)
  updated, and both platforms pass the vectors.

## 4. Tests

- Were tests written for the logic, and would they fail if the code broke? A test that only
  checks a mock was called proves little.
- No existing test deleted, skipped or loosened. A changed assertion needs a reason in the PR.
  The exception is a lead's pruning PR: check that each removed case is still covered by the
  test the PR names.
- Bug fixes start with a test that reproduces the bug.
- Is each new test at the lowest level that sees the behaviour, and not a duplicate of an existing
  one? Trivial tests, a copy per input instead of a parameterised test, and slow or flaky tests
  get flagged ([testing](workflow/testing.md#keeping-the-suite-lean)).

## 5. Readability

- Can you understand each function without the PR description? If you had to read it twice, ask
  for clearer code, not a comment.
- Names say what things are, with units where they matter (`delayMs`, `sampleRate`).
- Comments follow [CODE-COMMENTS.md](CODE-COMMENTS.md): why, not what. No narration, no stale
  comments, no commented-out code, no TODO without a `TAB-` issue.
- Follows [CODE-STANDARD.md](CODE-STANDARD.md): one job per function, no flag parameters, no
  `!!` or force unwraps in production code, illegal states unrepresentable.
- Matches the style of the surrounding code where the linters don't decide.

## 6. Docs and decisions

- If behaviour, setup or a rule changed, the doc, skill or ADR changed in the same PR.
- PR title, description and commits follow [WRITING.md](WRITING.md).

## Agent-written code

Agents produce code that looks plausible. Check especially for:

- **Invented APIs or options.** A method, flag or library version that doesn't exist. Check
  anything unfamiliar against the real docs.
- **New dependencies** nobody asked for. These need owner approval.
- **Duplication.** A new helper that already exists under another name.
- **Over-defensive code.** Null checks for values that can't be null, try/catch around code that
  can't throw, fallbacks that hide real failures.
- **Dead code.** Unused parameters, functions, imports or branches left from an earlier attempt.
- **Silent behaviour changes** outside the issue's scope, often in "cleanup" edits.
- **Tests bent to pass.** Expected values copied from the output, assertions removed, timeouts
  raised.
- **Comment slop.** Comments that restate code or narrate what the agent did.
- **Suppressions.** New lint suppressions or baseline entries without the `approved-suppression`
  label.

## Writing review comments

- Say whether it's blocking. Prefix optional points with "Nit:".
- Point at the line, say what's wrong and why, and suggest a fix when you have one.
- One comment per issue. No praise padding, no summaries of the PR back to the author.
- Authors answer each comment with what they changed, or why not, in a sentence or two.
