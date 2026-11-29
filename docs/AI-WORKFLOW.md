# AI workflow — autonomous lead/implementer loop

This repo is built mostly by AI agents. This document defines **who does what, how work flows,
and where humans must approve**. Phase 1 turns it into real `.claude/` agents, skills, commands
and hooks (see `HARNESS-BRIEF.md` §7) — research current Claude Code features first and adapt the
mechanics, but keep the roles, gates and rules.

---

## Roles

| Role | Model | Does | Never does |
|---|---|---|---|
| **Owner** (human) | — | Sets direction, answers questions, approves gates, tests on real devices | — |
| **Lead** | Opus | Researches, plans, splits work into issues, assigns implementers, reviews every change, runs gates, keeps docs/decisions current, reports to owner | Writes feature code itself (small glue/config is fine); merges without required approvals |
| **Researcher** | Sonnet | Answers one focused research question with cited sources, returns a summary | Makes decisions; edits code |
| **Implementer** | Sonnet | Implements exactly one issue on its own branch, test-first for logic, runs all gates, opens a PR | Changes scope; edits lint configs/baselines/architecture rules; adds suppressions; touches other issues' files |
| **Reviewer** | Opus, **fresh context** | Reviews a PR given only the diff + issue + intent, against `review-checklist` | Sees the lead's plan or conversation (keeps it unbiased) |

## Source of truth: GitHub Issues

All work is an issue. The loop's state lives in GitHub, not in an agent's memory, so any new
session can pick up where the last one stopped.

**Labels** (Phase 1 finalises): `type:research`, `type:feature`, `type:bug`, `type:chore`,
`type:harness` · `platform:ios`, `platform:android`, `platform:both` · `status:ready`,
`status:in-progress`, `status:in-review`, `status:blocked`, `status:needs-owner` ·
`size:s|m|l` (anything `l` gets split).

**Every issue the lead writes contains:**
- Goal (one sentence) and why.
- Scope: exact files/modules allowed to change. Out of scope.
- Acceptance criteria (checkable) + the tests to write first.
- Relevant skills to load, docs to read.
- Dependencies (blocked by #…).
- Definition of done (below).

## The loop

```
          ┌──────────────────────────────────────────────────────────┐
          ▼                                                          │
 1. TRIAGE   lead reads open issues, owner comments, CI state        │
 2. RESEARCH lead spawns researchers for unknowns → findings in      │
             docs/research/, decisions in docs/DECISIONS.md          │
 3. PLAN     lead writes/updates issues (small, independent),        │
             marks status:ready; big/irreversible → status:needs-owner│
 4. IMPLEMENT lead assigns ready issues to implementers, in parallel │
             when they touch different modules (git worktrees)       │
 5. VERIFY   lead pulls each PR, runs `check` itself, reviews diff,  │
             sends fixes back to the SAME implementer                │
 6. REVIEW   fresh-context reviewer → findings → fixes               │
 7. MERGE    per merge policy; close issue; update docs              │
 8. DISCOVER anything found along the way (bugs, tech debt, ideas)   │
             becomes a NEW issue — never silently fixed in-scope     │
          └──────────────────────────────────────────────────────────┘
```

### Definition of done (every PR)
- Issue acceptance criteria met; tests written first for logic and passing.
- **The single `check` command is green locally and in CI**: build (both platforms if touched),
  format, lint, static analysis, architecture tests, unit tests, coverage gate.
- No new suppressions/baseline entries without lead approval recorded in the PR.
- Docs updated (`PROTOCOL.md`, `DECISIONS.md`, skills) if behaviour or a rule changed.
- Conventional Commit messages; PR links the issue.

### Human gates (the loop STOPS and asks)
- Phase transitions (README "Status and order of work").
- Any issue labelled `status:needs-owner`: architecture changes, new dependencies, changing a
  lint/architecture rule, protocol changes, anything costing money (CI minutes, accounts).
- **Device testing:** latency, audio quality, Bluetooth, background behaviour can't be verified
  by agents. The lead writes exact test steps + numbers to report in the issue; the owner runs
  them and comments results.
- Merge policy (owner chooses in Phase 1): **(a)** lead merges on green gates + clean review,
  or **(b)** owner approves every merge. Default until decided: **(b)**.

### Stop conditions (prevent runaway loops)
- Max N issues per run (default 5) and max 3 fix rounds per PR — then mark `status:blocked`
  with a summary and move on.
- Same gate failing twice for the same reason → stop, write up, ask owner.
- Never weaken a gate, skip/disable a test, or add a suppression to get green.
- Never force-push `main`, rewrite shared history, or touch other repos.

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
triage open issues and CI, research unknowns with researcher subagents, write/refine issues,
implement up to 5 status:ready issues with Sonnet implementer subagents (parallel worktrees when
they don't overlap), verify each with the `check` command yourself, run a fresh-context review,
then merge per the merge policy. Turn anything discovered into new issues. Stop at every human
gate and finish with a short report: done, blocked, needs-owner, and what I should test on my
devices.
```
