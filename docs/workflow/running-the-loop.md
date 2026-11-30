# Running the loop

Where the loop runs, how the lead runs one change through it, and what the harness enforces. Part
of the [AI workflow](../AI-WORKFLOW.md).

## Where it runs

- **Cloud sessions (default).** The owner starts work in a Claude Code project; each piece of
  work gets a thread, and that thread's Claude is the lead. The container is set up by the
  `SessionStart` hook ([where agents run](../agents/where-agents-run.md)), so `just check` works
  there for everything except the iOS build and tests.
- **The owner's Mac (only when needed).** For steps that need macOS or a real device: hand off
  with the `needs-owner` label, or run them through Remote Control when the owner has
  linked the Mac. CI's ios job builds and tests the iPhone app on every PR that touches it, so
  most iOS work doesn't need the Mac.
- **Scheduled check-ins.** A thread can schedule itself to resume later, for example to pick up
  work paused by usage limits overnight. They run in the cloud like any other session.

## One change, step by step

The lead follows the loop in [AI-WORKFLOW.md](../AI-WORKFLOW.md#the-loop). The subagents in
`.claude/agents/` do the parts it hands off:

| Agent | Model | Used for |
|---|---|---|
| `researcher` | Sonnet | One research question, answered from primary sources with links. Read-only. |
| `implementer-android` | Sonnet | One issue in `shared/` or `android/`, tests first, in its own worktree. |
| `implementer-ios` | Sonnet | One issue in `ios/`, tests first, in its own worktree. |
| `reviewer` | Opus | The fresh review. Read-only. |

1. Read the issue, `CLAUDE.md` and the files its table points to for the work.
2. Research unknowns with `researcher`. Decisions go to the owner or an ADR.
3. Implement: small glue and config yourself, feature code through an implementer. Implementers
   that touch different modules can run in parallel.
4. Run `just check` yourself and read the output. Open the PR as a draft.
5. **Fresh review.** Start two `reviewer` agents in parallel, one for the Standards axis and one
   for Spec, so their findings don't mix. Give each only the axis, the fixed point to diff against
   (usually `origin/main`), the Linear issue's text, and one line on the intent. Never pass your
   plan or the conversation. Fix every finding or answer it with a reason, then mark the PR ready
   and tick "Fresh review: findings addressed" in its description.
6. Fix or explain the Codacy findings ([Codacy](codacy.md)). Wait until both AI reviewers have
   reviewed the latest commit (cubic only while its monthly limit lasts), then answer every comment,
   fix or reply, and resolve the thread ([external AI review](ai-review.md)). A new push starts new
   reviews, so wait again after each one, and turn auto-merge off before pushing if it is on.
7. Enable auto-merge into `main` once the reviews are clean. GitHub merges when CI and the
   `CodeRabbit` check are green.

**A required check never started.** When a PR waits on a required check that never ran (for
example, the PR was opened before the check was added to the ruleset), turn auto-merge off if it
is on, merge `main` into the PR branch and push:
`git fetch origin main && git merge --no-edit origin/main`. No rebase, no force-push. The push
starts CI and new reviews, so go back to step 6. The lead may do this on its own PRs without
asking. If the branch already holds everything on `main`, the merge makes no commit: tell the
owner instead of pushing an empty commit.

## What the harness enforces

The hooks in `.claude/settings.json` run in every session and subagent. They are client-side
guards for agents, not server-side rules: a script, a raw API call or a file edited through Bash
gets around them.

| Hook | Does |
|---|---|
| Format on edit | Formats an edited Kotlin file (Spotless) or `ios/` Swift file (swift-format), as the pre-commit hook does. |
| Block config edits | Blocks edits to lint configs (detekt, `.editorconfig`, SwiftLint, swift-format, Codacy), lint baselines and `design/generated/`. Changing a lint rule is an owner gate; generated files come from their command. |
| Tag and release guard | Blocks pushing a tag and `gh release create`. Only the owner releases ([ADR 0016](../adr/0016-main-only-tagged-releases.md)). Merging a feature PR, auto-merge included, isn't blocked. |
| `just check` on stop | When the lead or an implementer stops with uncommitted or unpushed work, runs `just check`; if it fails, the agent keeps going and fixes it. It runs once per stop, so a red check can't loop. |
| Read-only reviewer | The `reviewer` agent's own hook lets through only commands that read: git's read commands, cat, grep and the like. |

The settings also allow the build, test and local git commands the loop uses, deny force-pushes, and
deny reading build output. The `main` ruleset on GitHub blocks direct pushes to `main`. `.ignore` keeps the same paths out of searches.

## Prompt for a loop run

To work through several ready issues in one session:

```text
You are the lead. Read CLAUDE.md and docs/AI-WORKFLOW.md, then run one iteration of the loop:
fix main first if CI is red; take up to 5 Todo issues in Linear team TAB (skip needs-owner and
blocked ones); research unknowns with the researcher agent; implement each with the matching
implementer agent, tests first; run `just check` yourself; run the reviewer agent on each PR
before it leaves draft, once per axis, and address every finding; fix or explain Codacy findings;
answer every CodeRabbit and cubic comment.
Turn anything you discover into a new issue, never extra scope. Stop at every human gate, and
finish with a short report: what's ready to merge, what's blocked, what needs the owner, and what
the owner should test on a device.
```
