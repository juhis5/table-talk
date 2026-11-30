# Agent skills

Claude Code loads each folder here as a skill. They are copied from two
MIT-licensed repos, pinned to the commits below, and were read in full
before they were added. Update them by copying a newer reviewed version
and noting the commit here. Edits of our own are allowed when they are
listed under "Local changes" below, so a later refresh can carry them over.

| Source | Commit | Skills |
| --- | --- | --- |
| [mattpocock/skills](https://github.com/mattpocock/skills) | `bbadaa6` (2026-11-27) | grill-me, grilling, grill-with-docs, domain-modeling, tdd, codebase-design, diagnosing-bugs, code-review, retro, writing-for-agents, prototype, wayfinder, research, improve-codebase-architecture |
| [obra/superpowers](https://github.com/obra/superpowers) | `22f0b46` (2026-11-03) | verification-before-completion, receiving-code-review |

Licenses are in [LICENSES/](LICENSES/).

## When to use them

- `/grill-me` or `/grill-with-docs` before planning a change. The second
  also keeps `GLOSSARY.md` and ADRs in `docs/adr/` up to date.
- `tdd` when building a feature or fixing a bug test-first.
- `diagnosing-bugs` for hard or flaky bugs.
- `code-review` to check a branch against our coding docs and its Linear
  issue.
- `receiving-code-review` when answering CodeRabbit or human review.
- `verification-before-completion` before saying work is done.
- `retro` after a session, to improve CLAUDE.md, docs and checks.
- `prototype` for a throwaway demo of a state machine or UI idea.
- `/wayfinder` to plan work too big for one session as a map of decision
  tickets in Linear. It uses `research`, `prototype` and `grilling`.
- `/improve-codebase-architecture` once there is code, to find shallow
  modules worth deepening. Its HTML report goes to the temp folder, so in a
  cloud session ask for it to be attached or published.

## Local changes

The always-loaded cost is each skill's `description`, so those are kept
short. Bodies load only when a skill runs.


- `verification-before-completion` and `receiving-code-review`: rewritten
  to about a third of their length, keeping the rules but dropping the
  all-caps warnings and "red flag" tables, which `writing-for-agents`
  advises against. Adapted from obra/superpowers under its MIT license.
- Shorter descriptions for `code-review`, `codebase-design` and `research`.
- `code-review` step 1 also covers uncommitted work, and `codebase-design`
  deletes old tests only once the new ones cover the same behaviour
  (both from CodeRabbit review on PR #4).
- `wayfinder`: research starts only on unblocked tickets, a named ticket is
  checked for blockers and assignee, and missing map pointers are restored on
  load (CodeRabbit review on PR #4).
- Removed the `agents/` folders (Codex metadata, not used by Claude Code).
- `code-review` and `wayfinder`: point at
  [docs/agents/issue-tracker.md](../../docs/agents/issue-tracker.md)
  (Linear, team `TAB`) instead of Matt's `setup-matt-pocock-skills`
  config, which we don't use.
- `retro`: a Test loop category (test durations, affected vs full runs,
  pointless re-runs), files the findings the user picks as `TAB` issues
  (`type:harness`, `needs-owner`) instead of only reporting, and points at
  `docs/REVIEW-CHECKLIST.md` instead of `CODING_STANDARDS.md`. It publishes
  the findings as an Artifact page with an explanation and a checkbox for
  each, saves the owner's picks to the page's db, and files only those
  (TAB-23).
- From cubic review on PR #4: fixed examples and commands (`tdd` mocks and
  `fetch` body, `git log --name-only`, the Mermaid leak edge, untracked files
  in `code-review`), Mermaid `securityLevel: "strict"`, conditional glossary
  reads, a redaction note in the HITL script, ADR paths and this repo's ADR
  policy in `ADR-FORMAT.md`, `TAB-<n>` in `wayfinder`, a project-routed
  prototype path, and clearer wording in `writing-for-agents` and
  `verification-before-completion`.
