# Where knowledge lives

Which kind of information goes in which file or tool, and the rules that keep docs current. Part of the [AI workflow](../AI-WORKFLOW.md).

Rule: **durable knowledge lives in the repo, transient work lives in Linear and GitHub PRs.** Repo
docs are versioned with the code and reachable from `CLAUDE.md`; issues are only read when
fetched, and closed issues are effectively forgotten. So nothing that must still be true next month may live only in an issue.

| Kind of information | Where | Loaded |
|---|---|---|
| Project rules + map of the repo (short!) | `CLAUDE.md` (root) | Always |
| Platform-specific rules | `ios/CLAUDE.md`, `android/CLAUDE.md` (Phase 1) | When working in that folder |
| How-to conventions (architecture, style, testing, audio, git, issue writing, review) | `.claude/skills/*/SKILL.md` (Phase 1) | On demand |
| What the system is: architecture, module map | `docs/ARCHITECTURE.md` (Phase 1) | On demand |
| Wire protocol | `docs/PROTOCOL.md` + `docs/test-vectors/` (Phase 1) | On demand |
| **Why** we chose something | `docs/adr/NNNN-title.md` (one ADR per decision, never edited after accepted — superseded by a new one; Phase 1) | On demand |
| Device test procedures | `docs/TESTING.md` (Phase 1) | On demand |
| Research findings | `docs/research/*.md` | On demand |
| Tasks, acceptance criteria, progress, discussion, device-test results | **Linear issues (team TAB) / GitHub PRs** | When fetched |
| Roadmap / phases | Linear projects and milestones | When fetched |
| Releases | Version tags on `main` that the owner creates; release notes and device-test results in the release issue in Linear ([ADR 0016](../adr/0016-main-only-tagged-releases.md)) | When fetched |

Locations marked (Phase 1) don't exist yet; Phase 1 creates them.

Rules:
- **No status or progress in markdown files** — it goes stale. Status lives in issues/labels.
  The one exception is the README's phase table, which changes only at a phase gate.
- **One fact, one place.** Link instead of copying. `CLAUDE.md` stays short (it costs context on
  every turn): rules + pointers to skills/docs.
- **Promote, don't bury:** when an issue/PR discussion produces a lasting decision or rule, the
  same PR adds the ADR / updates the doc or skill. The reviewer checks this.
- A doc that contradicts the code is a bug — fix it in the PR that changed the behaviour.
- Issues should be self-contained (goal, scope, acceptance criteria, test list, links to the
  relevant docs/skills) so an implementer needs nothing else.
