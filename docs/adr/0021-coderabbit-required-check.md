---
status: accepted
---

# CodeRabbit's review is a required check

Supersedes ADR 0005. CodeRabbit and cubic still review PRs into `main` as a second opinion from
other vendors, and their findings stay advisory: the lead checks each one and fixes it or answers
it. What changes is that the owner adds the `CodeRabbit` check to the `main` ruleset as a required
check, so GitHub can't merge a PR before CodeRabbit has reviewed its latest commit. On 2026-11-29 PR
#13 merged 28 seconds after it opened, before either reviewer had looked at it, and the rule to wait
lived only in agent memory. Owner decision, 2026-11-30, over a `just merge` recipe that waits:
GitHub enforces the check even when an agent skips the recipe.

## Consequences

- A CodeRabbit outage or a paused review blocks merges. The lead asks for a review with
  `@coderabbitai review`; if CodeRabbit stays down, the owner can take the check out of the
  ruleset, and puts it back once CodeRabbit reviews again.
- The check blocks only while it is pending, failed or missing. If CodeRabbit skips a review or
  hits its rate limit and still reports success, nothing blocks the merge; the lead watches for
  that and asks for a review ([docs/workflow/ai-review.md](../workflow/ai-review.md)).
- cubic isn't required, because its free tier has a monthly review limit. The lead waits for its
  check to finish before enabling auto-merge, unless the limit is used up.
- CodeRabbit doesn't review drafts, so the check appears only once the PR is ready for review.
