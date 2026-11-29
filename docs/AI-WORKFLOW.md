# AI workflow — autonomous lead/implementer loop

This repo is built mostly by AI agents. This document defines **who does what, how work flows,
where knowledge lives, and where humans must approve**. Phase 1 turns it into real `.claude/`
agents, skills, commands and hooks (see `HARNESS-BRIEF.md` §7) — research current Claude Code
features first and adapt the mechanics, but keep the roles, gates and rules.

---

## Roles

| Role | Model | Does | Never does |
|---|---|---|---|
| **Owner** (human) | — | Sets direction, answers questions, approves gates and releases, tests on real devices | — |
| **Lead** | Opus | Researches, plans, writes issues (incl. the test list), assigns implementers, reviews every change, runs gates, keeps docs current, merges into `develop`, reports to owner | Writes feature code itself (small glue/config is fine); merges into `main` |
| **Researcher** | Sonnet | Answers one focused research question with cited sources, returns a summary | Makes decisions; edits code |
| **Implementer** | Sonnet | Implements exactly one issue on its own branch, **tests first**, runs all gates, opens a PR to `develop` | Changes scope; edits lint configs/baselines/architecture rules/CI; adds suppressions; deletes or weakens existing tests; touches other issues' files |
| **Reviewer** | Opus, **fresh context** | Reviews a PR given only the diff + issue + intent, against `review-checklist` ([`REVIEW-CHECKLIST.md`](REVIEW-CHECKLIST.md)); checks the tests first | Sees the lead's plan or conversation (keeps it unbiased) |

---

## Branches and merging

```
feature/<issue>-<slug>  ──auto-merge──▶  develop  ──release PR, owner approves──▶  main
```

| Branch | Who merges | How |
|---|---|---|
| `feature/*`, `fix/*`, `chore/*` → **`develop`** | **Automatic** | Lead enables GitHub auto-merge once the fresh-context review is clean; GitHub merges when **all required CI checks pass**. Squash merge, Conventional Commit title. |
| **`develop` → `main`** | **Owner only** | Lead opens a release PR (changelog, what changed, device-test checklist + results). Requires owner approval. `main` = tested, releasable. |

- `develop` is the default branch (PRs target it by default).
- Branch protection (owner sets in GitHub Settings → Branches / Rulesets; Phase 1 documents exact
  settings in `docs/adr/` (ADRs)):
  - **`develop`:** PR required, required status checks = the full CI gate, branch up to date
    before merge, no force-push, no deletion, auto-merge allowed. No human approval required.
  - **`main`:** PR required, **1 approving review from the owner**, same required checks, only
    from `develop` (or `hotfix/*`), no force-push, no deletion.
- A broken `develop` is a stop-the-line event: the loop fixes or reverts before anything else.
- Agents never push directly to `develop` or `main`.

---

## Testing: pragmatic TDD (yes, use it)

TDD matters **more** with AI agents, not less: a failing test written before the code is a spec
the implementer can't misread or argue with, and it stops "code that looks right" from merging.
But apply it where it pays:

| Code | Approach |
|---|---|
| Pure logic: packet framing/parsing, jitter buffer, mixer, session state machine, sequence/timestamp math, protocol versioning | **Strict test-first.** Lead lists the test cases in the issue; implementer writes them failing, then the code. Shared test vectors (`docs/test-vectors/`) run on **both** platforms. |
| Wrappers around platform APIs (audio session, hotspot, sockets) | Thin wrapper behind an interface; test the logic using it with fakes. Don't unit-test the OS. |
| Integration (codec round-trip, loopback over localhost UDP) | Automated integration tests in CI where the platform allows. |
| UI | A few behaviour tests on key flows (start/join table); no pixel tests unless Phase 1 says otherwise. |
| Latency, Bluetooth, echo, background, battery | **Device-only, manual** — checklist in `docs/TESTING.md`, results recorded in the issue/release PR. |

Rules that keep agents honest:
- Implementers may **add** tests but not delete, skip or loosen existing ones; the reviewer and a
  CI check (e.g. test count must not drop; changed assertions flagged) enforce this.
- Bug fix = a failing test that reproduces the bug first.
- Coverage gate on pure-logic modules only (Phase 1 sets the number). Coverage alone is gameable,
  so Phase 1 also evaluates **mutation testing** for core modules (e.g. Pitest for Kotlin, Muter
  for Swift) — it catches tests that execute code but assert nothing.

---

## CI: two tiers — affected-only by default, full only on release

Speed and cost both matter, so checks are scoped to the change everywhere **except the release
PR**. One entry point, two modes:

- `check` — **affected-only**: works out what changed (vs. `develop`) and runs only the checks
  and tests that change can affect.
- `check --all` — **everything**, both platforms.

| Where | What runs |
|---|---|
| **Local** (git hooks + agents before pushing) | `check` (affected-only). Format + lint on changed files in pre-commit (seconds); affected tests before push. |
| **Feature PR → `develop`** (auto-merge gate) | `check` (affected-only) in CI. |
| **Release PR `develop` → `main`** (owner approves) | `check --all`: full build of both platforms (debug + release), all tests, all integration tests, mutation testing, full coverage, dependency/license audit. The owner's device-test results are also required here. |

### How "affected" is decided

- **By file path → platform/area:** `ios/` → iOS checks, `android/` → Android checks,
  `docs/**/*.md` only → markdown checks, `docs/test-vectors/` or `docs/PROTOCOL.md` → protocol
  test-vector suites on **both** platforms.
- **By module graph → tests:** changed module + every module that depends on it (Gradle
  affected-module detection + build cache; Swift: changed packages + dependents).
- **Changed files only** for format/lint; architecture tests run whenever any module of that
  platform changes (they're cheap and catch cross-module violations).
- **Conservative fallback — run the full suite for that platform** when detection can't be
  trusted: build/tooling config changed (Gradle files, version catalog, `Package.swift`, Xcode
  project/Tuist manifests, lint configs), CI workflows changed, or the toolchain version changed.
  When in doubt, test more.
- The detection logic itself has tests (given changed paths → expected jobs/modules).

### What each affected check includes (when triggered)

1. **Format check** (Swift + Kotlin + markdown/YAML).
2. **Lint + static analysis**, warnings as errors (SwiftLint, detekt, Android Lint, …).
3. **Architecture tests** (module/layer dependency rules).
4. **Build** of the affected platform (debug; release build only in the release tier).
5. **Unit tests** of affected modules + **shared test-vector suite** when the protocol is touched.
6. **Integration tests** related to the affected modules (codec round-trip, loopback transport).
7. **Coverage gate** on affected core modules; **test-count / test-weakening check**.
8. **Secret scanning** always (cheap); dependency/license check when dependencies change.
9. **PR hygiene** always: Conventional Commit title, linked issue, no new suppressions without
   the `approved-suppression` label (only the owner/lead adds it).

Trade-off accepted: if affected-detection ever misses something, `develop` can break and it's
caught by the release PR's full run at the latest. Any such miss becomes a bug issue against the
detection rules. Flaky test policy: a flaky test is quarantined only via an issue with owner
approval, never silently retried until green.

### CI must be cheap (hard requirement)

The repo is private, so every minute counts against the free quota, and **macOS minutes cost a
multiple of Linux minutes**. Design goal: **stay inside the free tier**, with a spending limit of
$0 so CI can never cost money by accident. Principles (Phase 1 designs and measures them):

1. **Affected-only everywhere except the release PR** (above). One always-running **aggregate
   "gate" job** is the single required check, so skipped jobs don't block auto-merge.
2. **Linux for everything possible, macOS only when unavoidable.** Kotlin/Android, all format +
   lint tools (SwiftLint/SwiftFormat run on Linux too), and **pure-logic Swift packages (no Apple
   frameworks) build and test on Linux**. macOS runs only the Xcode app build + Apple-framework
   tests, and only when iOS app code is affected.
3. **Aggressive, correct caching.** Gradle (build cache, configuration cache, dependencies,
   wrapper), SPM / build products, tool binaries (SwiftLint etc.), prebuilt libopus per platform
   (built once, cached/stored as an artifact, rebuilt only when its version changes). Cache keys
   from lockfiles/versions; measure hit rates. Caches are also what make affected-only builds
   fast.
4. **Fail fast and cheap first.** Format + lint (seconds) gate the expensive build/test jobs.
5. **Never waste a run:** cancel in-progress runs on a new push (`concurrency`), skip drafts,
   `timeout-minutes` on every job, no Android emulator tests in CI (JVM/Robolectric instead), no
   scheduled full runs (the release PR is the full run).
6. **Branch "up to date" re-runs:** requiring PRs to be up to date with `develop` re-runs CI
   every time `develop` moves — Phase 1 weighs that cost vs. risk (or uses a merge queue).
7. **Count bot costs too:** AI reviewers or actions that consume Actions minutes count against
   the budget.
8. **Measure:** a monthly CI-minutes report (Linux vs macOS, per workflow) in a GitHub issue;
   budget per typical PR set in Phase 1 (e.g. docs PR ≈ 0–1 min, Android-only PR a few Linux
   minutes, macOS only when iOS app code changed).

Evaluate a **self-hosted runner on the owner's Mac** for iOS jobs (free minutes but the Mac must
be on, and check GitHub's current self-hosted runner pricing/terms) vs. hosted macOS runners.

---

## External AI PR review (second opinion)

On top of the in-loop fresh-context reviewer, a **different AI reviewer from a different vendor**
comments on every PR to `develop` — different models catch different blind spots. Phase 1
researches current options and costs (private repo!) and picks one, e.g. CodeRabbit (free tier
limits?), Gemini Code Assist on GitHub, Copilot code review, a self-hosted PR-Agent / Claude Code
GitHub Action with our own key/subscription.

- **Advisory, not a required check** at first (avoid flaky/noisy blocks, vendor outages).
- Before enabling auto-merge, the lead must **address or reply to every bot comment** (fix via the
  implementer, or explain why not). Unresolved bot threads block auto-merge (GitHub "require
  conversation resolution").
- Configure it with our rules (point it at `CLAUDE.md`, skills, `docs/ARCHITECTURE.md`) so it
  reviews against project conventions, not generic taste.
- Track usefulness: if after ~20 PRs it mostly produces noise, tune or drop it.

## Where knowledge lives (docs vs issues)

Rule: **durable knowledge lives in the repo, transient work lives in GitHub.** Agents load repo
docs automatically; issues are only read when fetched, and closed issues are effectively
forgotten. So nothing that must still be true next month may live only in an issue.

| Kind of information | Where | Loaded |
|---|---|---|
| Project rules + map of the repo (short!) | `CLAUDE.md` (root) | Always |
| Platform-specific rules | `ios/CLAUDE.md`, `android/CLAUDE.md` | When working in that folder |
| How-to conventions (architecture, style, testing, audio, git, issue writing, review) | `.claude/skills/*/SKILL.md` | On demand |
| What the system is: architecture, module map | `docs/ARCHITECTURE.md` | On demand |
| Wire protocol | `docs/PROTOCOL.md` + `docs/test-vectors/` | On demand |
| **Why** we chose something | `docs/adr/NNNN-title.md` (one ADR per decision, never edited after accepted — superseded by a new one) | On demand |
| Device test procedures | `docs/TESTING.md` | On demand |
| Research findings | `docs/research/*.md` | On demand |
| Tasks, acceptance criteria, progress, discussion, device-test results | **GitHub issues / PRs** | When fetched |
| Roadmap / phases | GitHub milestones (+ README status table) | When fetched |
| Releases | GitHub releases + CHANGELOG generated from commits | — |

Rules:
- **No status or progress in markdown files** — it goes stale. Status lives in issues/labels.
- **One fact, one place.** Link instead of copying. `CLAUDE.md` stays short (it costs context on
  every turn): rules + pointers to skills/docs.
- **Promote, don't bury:** when an issue/PR discussion produces a lasting decision or rule, the
  same PR adds the ADR / updates the doc or skill. The reviewer checks this.
- A doc that contradicts the code is a bug — fix it in the PR that changed the behaviour.
- Issues should be self-contained (goal, scope, acceptance criteria, test list, links to the
  relevant docs/skills) so an implementer needs nothing else.

---

## Source of truth for work: GitHub Issues

**Labels** (Phase 1 finalises): `type:research`, `type:feature`, `type:bug`, `type:chore`,
`type:harness` · `platform:ios`, `platform:android`, `platform:both` · `status:ready`,
`status:in-progress`, `status:in-review`, `status:blocked`, `status:needs-owner` ·
`size:s|m|l` (anything `l` gets split) · `approved-suppression`.

**Every issue the lead writes contains** (wording and template: [`LINEAR-ISSUES.md`](LINEAR-ISSUES.md)):
- Goal (one sentence) and why.
- Scope: exact files/modules allowed to change. Out of scope.
- Acceptance criteria (checkable) + **the test cases to write first**.
- Relevant skills to load, docs/ADRs to read.
- Dependencies (blocked by #…).
- Definition of done (below).

## The loop

```
          ┌──────────────────────────────────────────────────────────┐
          ▼                                                          │
 1. TRIAGE   lead reads open issues, owner comments, CI state;       │
             a red develop is fixed first                            │
 2. RESEARCH lead spawns researchers for unknowns → docs/research/,  │
             decisions → docs/adr/                                   │
 3. PLAN     lead writes/updates issues (small, independent, with    │
             test list), status:ready; big/irreversible →            │
             status:needs-owner                                      │
 4. IMPLEMENT implementers take ready issues, in parallel when they  │
             touch different modules (git worktrees); tests first    │
 5. VERIFY   lead pulls each PR, runs `check` (affected) itself,     │
             reviews diff,                                           │
             sends fixes back to the SAME implementer                │
 6. REVIEW   fresh-context reviewer → findings → fixes               │
 7. MERGE    lead enables auto-merge → GitHub merges into develop    │
             when CI is green; issue closes                          │
 8. DISCOVER anything found along the way becomes a NEW issue —      │
             never silently fixed in-scope                           │
 9. RELEASE  when a milestone is done: release PR develop → main     │
             runs `check --all` + device-test checklist; owner       │
             approves                                                │
          └──────────────────────────────────────────────────────────┘
```

### Definition of done (every PR)
- Issue acceptance criteria met; tests written first for logic and passing.
- **`check` (affected-only) is green locally and the required CI gate is green.**
- No deleted/weakened tests; no new suppressions without `approved-suppression`.
- Docs/ADRs/skills updated if behaviour, a decision or a rule changed.
- Conventional Commit title; PR links the issue; commit, PR and issue text follows
  [`WRITING.md`](WRITING.md).

### Human gates (the loop STOPS and asks)
- Phase transitions (README "Status and order of work").
- **Every `develop` → `main` release.**
- Any issue labelled `status:needs-owner`: architecture changes, new dependencies, changing a
  lint/architecture/CI rule, protocol changes, anything costing money (CI minutes, accounts).
- **Device testing:** latency, audio quality, Bluetooth, background behaviour can't be verified
  by agents. The lead writes exact test steps + numbers to report in the issue; the owner runs
  them and comments results.

### Stop conditions (prevent runaway loops)
- Max N issues per run (default 5) and max 3 fix rounds per PR — then `status:blocked` with a
  summary and move on.
- Same gate failing twice for the same reason → stop, write up, ask owner.
- Never weaken a gate, skip/disable a test, or add a suppression to get green.
- Never push directly to `develop`/`main`, force-push shared branches, or touch other repos.

## Running the loop

Mechanics depend on current Claude Code features — Phase 1 researches and sets these up, e.g.:
- **Interactive (default):** owner opens Claude Code on the Mac and runs the loop command
  (e.g. `/loop-run`). The lead works through ready issues and stops at gates.
- **Semi-autonomous:** scheduled/headless runs (CLI print mode, scheduled tasks or a GitHub
  Action) that do triage, research and Android/pure-logic work. **iOS builds require macOS**, so
  iOS work runs on the owner's Mac or macOS CI.
- Implementers run as subagents with `model: sonnet` in `.claude/agents/*.md`; parallel
  implementers each get their own git worktree.

**Loop prompt for sessions after Phase 1** (replace with the `/loop-run` command once it exists):

```text
You are the LEAD (Opus). Read CLAUDE.md and docs/AI-WORKFLOW.md. Run one iteration of the loop:
fix develop first if CI is red; triage open issues; research unknowns with researcher subagents;
write/refine issues with test lists; implement up to 5 status:ready issues with Sonnet
implementer subagents (parallel worktrees when they don't overlap, tests first); verify each with
the `check` command yourself; run a fresh-context review; then enable auto-merge into develop.
Turn anything discovered into new issues. If a milestone is complete, open a release PR
develop -> main with the device-test checklist and stop for my approval. Stop at every human gate
and finish with a short report: merged, blocked, needs-owner, and what I should test on my
devices.
```
