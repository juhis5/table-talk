# Branches and merging

How branches flow into `develop` and `main`, who merges, and the branch protection settings. Part of the [AI workflow](../AI-WORKFLOW.md).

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
