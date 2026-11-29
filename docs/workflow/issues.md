# Issues

Where work is tracked, the label scheme, and what every issue must contain. Part of the [AI workflow](../AI-WORKFLOW.md).

Work is tracked in Linear, team **Table Talk** (key `TAB`), which is linked to GitHub. The label
scheme below was written for GitHub labels; Phase 1 maps it onto Linear labels and statuses.

**Labels** (Phase 1 finalises): `type:research`, `type:feature`, `type:bug`, `type:chore`,
`type:harness` · `platform:ios`, `platform:android`, `platform:both` · `status:ready`,
`status:in-progress`, `status:in-review`, `status:blocked`, `status:needs-owner` ·
`size:s|m|l` (anything `l` gets split) · `approved-suppression`.

**Every issue the lead writes contains** (wording and template: [`LINEAR-ISSUES.md`](../LINEAR-ISSUES.md)):
- Goal (one sentence) and why.
- Scope: exact files/modules allowed to change. Out of scope.
- Acceptance criteria (checkable) + **the test cases to write first**.
- Relevant skills to load, docs/ADRs to read.
- Dependencies (blocked by #…).
- Definition of done: see [the core doc](../AI-WORKFLOW.md#definition-of-done-every-pr).
