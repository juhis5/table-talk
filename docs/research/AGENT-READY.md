# Making the repo agent-ready: gap analysis

Researched 2026-11-29. This compares current practice for agent-written repos with what is
already planned in PR #2 (`docs/research/HARNESS.md`), PR #3 (`CLAUDE.md`, writing, comment and
review rules) and PR #4 (`.claude/skills/`). It lists only what those don't cover, or where the
evidence suggests a change. Nothing here is set up yet: each item becomes a Phase 1 issue once
the owner agrees.

## What the evidence says

Agents copy the code around them. Simon Willison: "Coding agents pick the existing patterns up
without needing any extra prompting at all" (quoted in
[this Oct 2026 post](https://dev.to/gabrielanhaia/your-worst-test-file-is-your-real-prompt-coding-agents-copy-it-faithfully-4j93)).
This is widely reported but not benchmarked, so
treat it as a strong observation, not a measured effect. It is why the first code matters most.

Context files help less than people assume, and only certain content helps:

- ETH Zurich ([arXiv 2602.11988](https://arxiv.org/abs/2602.11988), ICLR 2026, v3 Sep 2026)
  tested Claude Code, Codex and Qwen Code. Agent-generated `AGENTS.md` files changed success by
  -0.5% to -2% (not significant) and raised cost about 20%. Developer-written files did better
  (+2.4%, and significantly better than generated ones). Repository overviews did not help.
  Agents did follow concrete instructions: a named tool was used about 1.6 times per task when
  mentioned, almost never otherwise. The authors' advice: only write what the code and README
  don't already say.
- [arXiv 2601.20404](https://arxiv.org/abs/2601.20404) (Jan 2026): a root `AGENTS.md` cut median
  run time 29% and output tokens 17% on 124 small PRs. Correctness was only spot-checked.
- [arXiv 2607.27250](https://arxiv.org/html/2607.27250) (Jul 2026): no correctness effect from
  context strategy on Claude Code or Codex (low-power test). Failures came from implementation
  skill, not missing repo knowledge.
- [Augment](https://www.augmentcode.com/blog/how-to-write-good-agents-dot-md-files) (vendor
  data, Apr 2026): a 100–150 line file plus a few reference docs helped; gains reversed as the
  file grew. Numbered workflows, decision tables and short real-code examples helped most. Long
  architecture overviews and 30+ "don'ts" made agents read more and finish less. A large pile of
  surrounding docs undid a good file.
- [Claude Code docs](https://code.claude.com/docs/en/memory): keep each `CLAUDE.md` under 200
  lines; it is advisory, so hard rules belong in hooks or `permissions.deny`. Multi-step
  procedures go in skills, folder-specific rules in nested `CLAUDE.md` or `.claude/rules/` with
  `paths:`. `/doctor` suggests cutting what Claude can derive from the code.

The takeaway for us: few, concrete, human-written rules; examples over prose; checks over rules;
and code worth copying.

## Already covered (no action)

| Practice | Where |
|---|---|
| Short root `CLAUDE.md` as a router, nested `ios/` and `android/` files, `.claude/rules/` | PR #2 §7, PR #3 |
| Module boundaries enforced by the compiler and graph checks | PR #2 §1–2 |
| Format, lint, static analysis, warnings as errors, suppression rules | PR #2 §3 |
| One `just check` entry point, affected-only tests | PR #2 §5 |
| Hooks: format on edit, block config edits, `check` on stop | PR #2 §7 |
| Subagents with least-privilege tools, fresh-context reviewer | PR #2 §7, `AI-WORKFLOW.md` |
| TDD, shared test vectors, no weakening tests | `AI-WORKFLOW.md`, PR #4 `tdd` |
| Glossary and ADR format | PR #4 `domain-modeling` |
| Human-readable commits, PRs, issues, comments | PR #3 |
| Keeping agent docs lean | PR #4 `writing-for-agents` |

## Gaps and recommendations

Ordered by how much they shape the code agents will write.

### 1. Golden exemplars (biggest gap)

Nothing names reference code yet. Since agents copy what exists, the Phase 1 skeleton is the
template for everything after it.

- Make the skeleton one complete **vertical slice per platform**, built to the standard we want
  copied: one core module with its tests, one platform adapter behind a core interface, one
  feature screen with its view model, one test-vector test. Small, but every layer present.
- The owner reads this slice line by line before merge. It is the one place where human review
  of code pays off most.
- List the exemplars in `docs/EXEMPLARS.md` (one line each: "new core module: copy
  `Packages/Core/Sources/Protocol`"), and point to them from `ios/CLAUDE.md` and
  `android/CLAUDE.md`. Implementer issues name the exemplar to follow.
- Mirror names across platforms (`JitterBuffer.swift` and `JitterBuffer.kt`, same method names,
  same test names) so a change on one side can be ported by reading the other.
- Exemplar tests matter as much as exemplar code: one test file per platform that shows naming,
  fixtures, fakes and test-vector loading.

### 2. Stop bad patterns from spreading

One weak file becomes ten. Rules:

- Throwaway code (the `prototype` skill, spikes) never merges to `develop`. It lives on a
  `spike/*` branch or outside the repo.
- When a reviewer finds a pattern we don't want, the fix includes every copy and, where
  possible, a lint rule so it can't come back. Prefer a check over a new line in `CLAUDE.md`.
- When an exemplar changes, update it first, then the copies.
- No `TODO` without a Linear issue key (`TODO(TAB-12)`), enforced by lint.

### 3. Determinism built in from the first module

Real-time audio code is full of time and randomness. Agents write flaky tests when the code
reads the clock directly.

- Clocks, timers and random sources are injected through core interfaces. Unit tests never
  sleep, never touch the network, never use wall-clock time. Enforce with a lint rule banning
  `Date()`, `DispatchTime.now()`, `System.currentTimeMillis()` and friends in core.
- Test output is quiet on success and short on failure, so an agent's context isn't filled
  with logs. Each `just` recipe prints a one-line result.

### 4. Glossary and ADRs now, not later

`domain-modeling` creates these lazily. For a two-platform app, shared names are what keep the
Swift and Kotlin code alike, so start them early:

- Seed `GLOSSARY.md` in a `/grill-with-docs` session with the owner before the skeleton: table,
  host, guest, talker, frame, packet, jitter buffer, playout, session, and the transport terms.
  Type names in both platforms come from the glossary.
- Backfill short ADRs for decisions already made: build our own (after the Undertone test),
  public repo, `develop`/`main` flow, Linear, CodeRabbit advisory, Sentry opt-in, cloud-first
  agents. Then the research docs can be marked as history.

### 5. Retire research docs once decided

`docs/research/` (about 1,000 lines once PR #2 merges) and the README's spec and starting prompt
are useful to people but risky for agents: they mix options we rejected with ones we chose.
Augment's data shows large surrounding docs can cancel out a good `CLAUDE.md`.

- Once an ADR records a decision, add a one-line header to the research doc: "History. Current
  decisions are in `docs/adr/`."
- Root `CLAUDE.md` says: don't read `docs/research/` unless the task asks for it.
- After Phase 1, move the product spec out of `README.md` into `docs/SPEC.md` and delete the
  Session 1 starting prompt. Keep the README for humans.

### 6. The cloud environment is the main dev machine

Most work runs in Claude Code cloud sessions (see
[`docs/agents/where-agents-run.md`](../agents/where-agents-run.md)). So:

- The environment setup script installs and caches what `just check` needs on Linux: JDK,
  Android command-line tools, Swift for Linux, swift-format, SwiftLint, `just`. Its network
  policy must allow the Maven, Google, Gradle and swift.org hosts. This is a Phase 1 issue.
- Every `just` recipe that can run on Linux must, and Mac-only recipes fail fast with a clear
  message instead of a confusing build error.
- No Android emulator in the cloud (no KVM, checked 2026-11-29), which matches PR #2's plan of
  JVM and Robolectric tests.

### 7. Keep searches lean

Add `permissions.deny` read rules for build output (`build/`, `.build/`, `.gradle/`,
`DerivedData/`) and vendored libopus sources. These only cover Claude's file tools, not
`grep -r` in a shell, so also list the same paths in an `.ignore` file (ripgrep, which Claude's
search uses, honours it) and tell agents to search with `rg`. Mark generated
files with a header comment and list them in the `PreToolUse` edit block from PR #2.

### 8. `AGENTS.md`: not now

Claude Code reads `AGENTS.md` only when no `CLAUDE.md` exists (v2.1.277+, per its docs). We use
Claude Code only, so `CLAUDE.md` stays the single file. If another agent is added later, move
the content to `AGENTS.md` and make `CLAUDE.md` a one-line `@AGENTS.md` import.

### 9. Learn from mistakes

When an agent gets the same thing wrong twice, the `retro` skill turns it into a check (best),
a rule in the nearest `CLAUDE.md`, or an exemplar fix. Never a third time.

## Anti-patterns to avoid

- Generating `CLAUDE.md` with `/init` and keeping it as is. Measured to cost more and help
  nothing.
- Architecture overviews and directory listings in `CLAUDE.md`. The code shows them.
- Long lists of "don't". Pair each with a "do", or make it a lint rule.
- Rules in prose that a hook or lint rule could enforce.
- Merging a quick prototype "for now". It becomes the exemplar.
- Two ways to do the same thing in the codebase. Agents pick one at random.

## Depends on

Merge order doesn't matter for this file, but it reads best after PR #2, #3 and #4, which it
refers to. Once PR #3 merges, root `CLAUDE.md` gets one line pointing to
`docs/agents/where-agents-run.md`.
