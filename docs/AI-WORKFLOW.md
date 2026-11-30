# AI workflow

This repo is built by AI agents. This file is the short core every agent needs: who does what,
how work flows, when a PR is done, and when to stop and ask the owner. Details live in the parts
below; read one only when the task needs it. The researcher, implementer and reviewer roles are
agents in `.claude/agents/`, and hooks in `.claude/settings.json` enforce some of the rules
([running the loop](workflow/running-the-loop.md)).

| Read this part | When you are |
|---|---|
| [Branches and merging](workflow/branching.md) | creating branches, merging, or setting branch protection |
| [Testing](workflow/testing.md) | writing or changing tests |
| [CI](workflow/ci.md) | touching CI, `check`, or affected-detection |
| [External AI review](workflow/ai-review.md) | handling CodeRabbit or cubic comments |
| [Codacy](workflow/codacy.md) | running Codacy before a PR or handling its PR results |
| [Where knowledge lives](workflow/knowledge.md) | deciding where a fact, decision or status belongs |
| [Issues](workflow/issues.md) | writing or triaging Linear issues |
| [Running the loop](workflow/running-the-loop.md) | starting a loop run |

## Roles

| Role | Model | Does | Never does |
|---|---|---|---|
| **Owner** (human) | — | Sets direction, answers questions, approves gates and releases, tests on real devices | — |
| **Lead** | Opus | Researches, plans, writes issues (incl. the test list), assigns implementers, reviews every change, runs gates, keeps docs current, merges feature PRs into `main` through auto-merge, reports to owner | Writes feature code itself (small glue/config is fine); creates release tags |
| **Researcher** | Sonnet | Answers one focused research question with cited sources, returns a summary | Makes decisions; edits code |
| **Implementer** | Sonnet | Implements exactly one issue on its own branch, **tests first**, runs all gates, opens a PR to `main` | Changes scope; edits lint configs/baselines/architecture rules/CI; adds suppressions; deletes or weakens existing tests; touches other issues' files |
| **Reviewer** | Opus, **fresh context** | Reviews a PR given only the diff + issue + intent, against `review-checklist` ([`REVIEW-CHECKLIST.md`](REVIEW-CHECKLIST.md)); checks the tests first | Sees the lead's plan or conversation (keeps it unbiased) |

The lead is the Claude session that works on a change, such as the agent in a project thread.
It runs the loop below for that change and starts researchers, implementers and the reviewer as
subagents. A project coordinator session, if there is one, isn't a lead: it passes the owner's
requests to threads, relays messages, and edits Linear for a thread that can't. It doesn't
plan, implement or review.

## The loop

```
          ┌──────────────────────────────────────────────────────────┐
          ▼                                                          │
 1. TRIAGE   lead reads open issues, owner comments, CI state;       │
             a red main is fixed first                               │
 2. RESEARCH lead spawns researchers for unknowns → docs/research/,  │
             decisions → docs/adr/                                   │
 3. PLAN     lead writes/updates issues (small, independent, with    │
             test list), status Todo; big/irreversible → label       │
             needs-owner                                             │
 4. IMPLEMENT implementers take ready issues, in parallel when they  │
             touch different modules (git worktrees); tests first    │
 5. VERIFY   lead pulls each PR, runs `check` (affected) itself,     │
             reviews diff,                                           │
             sends fixes back to the SAME implementer                │
 6. REVIEW   mandatory: a fresh-context reviewer subagent            │
             checks the diff against the issue before the            │
             PR leaves draft; findings fixed or answered             │
 7. MERGE    lead enables auto-merge → GitHub merges into main       │
             when CI is green; issue closes                          │
 8. DISCOVER bugs found along the way become NEW issues,             │
             never silently fixed in-scope; new tools,               │
             processes or requirements are needs-owner               │
 9. RELEASE  when a milestone is done: lead writes release notes +   │
             device-test steps in a needs-owner issue; owner tests   │
             a green `main` commit and creates the tag               │
          └──────────────────────────────────────────────────────────┘
```

### Definition of done (every PR)
- The PR that finishes an issue (`Fixes TAB-12`) meets all its acceptance criteria. A PR that only
  contributes (`Refs TAB-12`) doesn't have to.
- Tests written first for logic, and passing.
- **A fresh-context reviewer subagent reviewed the diff against the issue** (the `code-review`
  skill and [`REVIEW-CHECKLIST.md`](REVIEW-CHECKLIST.md)) before the PR left draft, and every
  finding is fixed or answered with a reason.
- **`check` (affected-only) is green locally and the required CI gate is green.**
- Codacy findings on the change are fixed or explained in the PR ([Codacy](workflow/codacy.md)).
- No weakened tests; no deleted tests, except redundant ones the lead prunes
  ([Testing](workflow/testing.md#keeping-the-suite-lean)); no new suppressions without `approved-suppression`.
- Docs/ADRs/skills updated if behaviour, a decision or a rule changed.
- Conventional Commit title; PR links the issue; commit, PR and issue text follows
  [`WRITING.md`](WRITING.md).

### Human gates (the loop STOPS and asks)
- Phase transitions (README "Status and order of work").
- **Every release:** only the owner creates a release tag ([ADR 0016](adr/0016-main-only-tagged-releases.md)).
- Any issue labelled `needs-owner`: architecture changes, new dependencies, changing a
  lint/architecture/CI rule, protocol changes, anything costing money (CI minutes, accounts).
- **Device testing:** latency, audio quality, Bluetooth, background behaviour can't be verified
  by agents. The lead writes exact test steps + numbers to report in the issue; the owner runs
  them and comments results.

### Scope stays where the owner put it
Build what the issue or the owner asked for, nothing more. No new tool, service, dependency,
process, check, issue or requirement unless the owner asked for it. If you think one is worth
adding, don't plan it or open a work issue for it. Ask the owner in a `needs-owner` issue or a
direct question, with its setup and upkeep cost, its benefit, and what happens if we skip it.
The same applies when a task turns out bigger than its issue says: stop and ask before growing it.
The one exception is a bug: a bug found along the way always becomes a new issue (loop step 8).

### Stop conditions (prevent runaway loops)
- Max N issues per run (default 5) and max 3 fix rounds per PR — then the `blocked` label with a
  summary and move on.
- Same gate failing twice for the same reason → stop, write up, ask owner.
- Never weaken a gate, skip/disable a test, or add a suppression to get green.
- Never push directly to `main`, push tags, force-push shared branches, or touch other repos.
