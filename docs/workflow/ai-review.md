# External AI review

How the AI reviewers from other vendors fit into the loop. Part of the [AI workflow](../AI-WORKFLOW.md).

On top of the in-loop fresh-context reviewer, two AI reviewers from other vendors comment on PRs,
because different models catch different blind spots:

| Reviewer | Runs on | Configured in |
|---|---|---|
| CodeRabbit | Every non-draft PR to `main` | [`.coderabbit.yaml`](../../.coderabbit.yaml), which points it at the rule docs |
| cubic | Every PR (set by the owner) | cubic's own settings. Its free tier has a monthly review limit |

Rules:
- **Their findings are advisory; CodeRabbit's review is required.** The owner adds the `CodeRabbit`
  check to the `main` ruleset as a required check, so GitHub merges only after CodeRabbit has
  reviewed the latest commit ([ADR 0021](../adr/0021-coderabbit-required-check.md)). cubic isn't
  required because of its monthly limit, but the lead waits for its check
  (`cubic · AI code reviewer`) to finish before enabling auto-merge, unless the limit is used up.
- **When CodeRabbit doesn't report.** If the `CodeRabbit` check hasn't appeared about 15 minutes
  after the PR left draft, or CodeRabbit says the review is paused or rate-limited, comment
  `@coderabbitai review`. If it still doesn't come, tell the owner; don't work around the check.
- **Treat cubic and CodeRabbit comments the same way.** Check each finding against the code
  before acting. Fix what is real and in proportion; otherwise reply on the thread with what you
  checked and why you won't change it. Then resolve the thread.
- A finding marked minor, nit or optional doesn't justify a push on its own. Fix it in the next
  push that is needed anyway.
- A finding on lines that come from another PR (for example a stacked branch) goes to that PR's
  author, not into this PR.
- The lead addresses or replies to every bot comment before enabling auto-merge, so both reviewers
  must have finished first (cubic only while its limit lasts). Unresolved threads block auto-merge
  (GitHub "require conversation resolution").
- Review rules for both: [REVIEW-CHECKLIST.md](../REVIEW-CHECKLIST.md),
  [CODE-COMMENTS.md](../CODE-COMMENTS.md) and [WRITING.md](../WRITING.md).
- Track usefulness: if after about 20 PRs a reviewer mostly produces noise, tune or drop it.
