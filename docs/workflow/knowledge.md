# Where knowledge lives

Which kind of information goes in which file or tool, and the rules that keep docs current. Part of the [AI workflow](../AI-WORKFLOW.md).

Rule: **durable knowledge lives in the repo, transient work lives in Linear and GitHub PRs.** Agents load repo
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
| Tasks, acceptance criteria, progress, discussion, device-test results | **Linear issues (team TAB) / GitHub PRs** | When fetched |
| Roadmap / phases | Linear projects and milestones (+ README status table) | When fetched |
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
