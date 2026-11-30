# Branches and merging

How branches flow into `main`, who merges, how releases happen, and the ruleset settings. Part of the [AI workflow](../AI-WORKFLOW.md). Decision: [ADR 0016](../adr/0016-main-only-tagged-releases.md).

```
feature/<issue>-<slug>  ──auto-merge──▶  main  ──owner creates tag──▶  v1.2.0
```

| Step | Who | How |
|---|---|---|
| `feature/*`, `fix/*`, `chore/*` → **`main`** | **Automatic** | Lead enables GitHub auto-merge once the fresh-context review is clean; GitHub merges when **all required CI checks pass**. Squash merge, Conventional Commit title. |
| **Release** | **Owner only** | When a milestone is done, the lead writes release notes and device-test steps in a `needs-owner` Linear issue that names a green `main` commit. The owner runs the device tests, records the results there and creates the tag. |

- `main` is the only long-lived branch and the default branch.
- Ruleset on `main` (owner sets in GitHub Settings → Rules, TAB-16): PR required, required
  status checks `gate`, `title` and `CodeRabbit`
  ([ADR 0021](../adr/0021-coderabbit-required-check.md)), conversations resolved, no force-push,
  no deletion, auto-merge allowed, squash merges only, empty bypass list. 0 approvals, because
  agents use the owner's credentials and the owner can't approve their own PR. "Branch up to
  date" is not required: without a merge queue it re-runs CI on every open PR (`docs/research/HARNESS.md` §6.3).
- Agents never create or push tags or GitHub releases. A Claude Code hook blocks `git push` of
  a tag and `gh release create` ([running the loop](running-the-loop.md#what-the-harness-enforces));
  scripts and raw API calls aren't covered.
- Every push to `main` runs the full suite. A red `main` is a stop-the-line event: the loop
  fixes or reverts before anything else.
- Agents never push directly to `main`.

## A second PR from the same thread

Each project thread has one fixed branch name, such as `claude/project-thread-n954m5`, so it has
one open PR at a time. GitHub deletes the branch when that PR merges. To start the thread's next
PR:

1. Note the commits made after the merged PR's last commit (its head, shown on the PR page):
   `git log --oneline --first-parent --no-merges <head>..<branch>`. The two flags leave out a
   merge of `main` and the commits it brought in. Don't compare with `main` here: the squash
   merge gives the PR's commits new ids, so `origin/main..<branch>` lists them all. Restarting
   the branch drops the commits you noted.
2. Restart the branch from the latest `main` with
   `git fetch origin main && git checkout -B <branch> origin/main`, then
   bring those commits over with `git cherry-pick`, never by merging the old branch.
3. Before opening the PR, check its commit list with `git log --oneline origin/main..HEAD`. It
   must hold only this PR's commits, none left over from the merged one.
