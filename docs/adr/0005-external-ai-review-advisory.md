---
status: superseded by ADR-0021
---

# External AI reviewers are advisory

CodeRabbit (Advanced plan, free for a public repo) reviews non-draft PRs into `main`,
and cubic reviews every PR, as a second opinion from vendors other than the one that writes the
code. They are not required checks: the lead answers or fixes every comment before merging,
but a bot outage or a noisy finding never blocks a merge. Details: `docs/workflow/ai-review.md`.
