# Running the loop

How to start the loop on the Mac or in the cloud, and the loop prompt. Part of the [AI workflow](../AI-WORKFLOW.md).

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
write/refine issues with test lists; implement up to 5 Todo issues (skip ones labelled
needs-owner or blocked, and iOS issues when not on macOS) with Sonnet implementer subagents (parallel worktrees when they don't overlap, tests first); verify each with
the `check` command yourself; run a fresh-context review; address or reply to every CodeRabbit and cubic
comment; then enable auto-merge into develop.
Turn anything discovered into new issues. If a milestone is complete, open a release PR
develop -> main with the device-test checklist and stop for my approval. Stop at every human gate
and finish with a short report: merged, blocked, needs-owner, and what I should test on my
devices.
```
