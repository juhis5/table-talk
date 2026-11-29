# Branches and merging

How branches flow into `develop` and `main`, who merges, and the branch protection settings. Part of the [AI workflow](../AI-WORKFLOW.md).

```
feature/<issue>-<slug>  ──auto-merge──▶  develop  ──release PR, owner merges──▶  main
```

| Branch | Who merges | How |
|---|---|---|
| `feature/*`, `fix/*`, `chore/*` → **`develop`** | **Automatic** | Lead enables GitHub auto-merge once the fresh-context review is clean; GitHub merges when **all required CI checks pass**. Squash merge, Conventional Commit title. |
| **`develop` → `main`** | **Owner only** | Lead opens a release PR (changelog, what changed, device-test checklist + results). The owner merges it. `main` = tested, releasable. |

- `develop` is the default branch (PRs target it by default).
- Branch protection (owner sets in GitHub Settings → Branches / Rulesets; exact settings in
  `docs/research/HARNESS.md` §6.6, decisions in ADRs 0003 and 0009):
  - **`develop`:** PR required, required status checks = the full CI gate, no force-push, no
    deletion, auto-merge allowed. No human approval required. "Branch up to date" is not
    required: without a merge queue it re-runs CI on every open PR (HARNESS.md §6.3).
  - **`main`:** PR required, same required checks, no force-push, no deletion. Rulesets can't
    limit the source branch, so a CI `hygiene` step fails PRs to `main` from anything but
    `develop`. 0 approvals, because agents use the owner's credentials and the owner can't
    approve their own PR. The owner's merge is the gate, and a Claude Code hook (TAB-14) will
    stop agents from merging into `main` ([ADR 0009](../adr/0009-owner-merge-on-main.md)).
    Merge commits only: a squashed release would give `main` a commit `develop` lacks, and the
    next release PR would show old changes again. `develop` takes squash merges.
- A broken `develop` is a stop-the-line event: the loop fixes or reverts before anything else.
- Agents never push directly to `develop` or `main`.
