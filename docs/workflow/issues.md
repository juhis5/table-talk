# Issues

Where work is tracked, how issues move between statuses, labels, and what every issue must contain. Part of the [AI workflow](../AI-WORKFLOW.md).

Work is tracked in Linear, team **Table Talk** (key `TAB`), which is linked to GitHub.

## Statuses

Status says where the work is. Owner decisions and blockers are labels and relations, because
Linear has no Blocked status.

| Status | Means | Who moves it there, and when |
|---|---|---|
| Backlog | An idea or request, not yet specified | Anyone, on creating it |
| Todo | Ready to start: meets the template in [LINEAR-ISSUES.md](../LINEAR-ISSUES.md) and has no open blocker | Lead, once the issue is fully written; the owner, for issues they write themselves |
| In Progress | Someone is working on it | The implementer, on starting: assign yourself and set In Progress. Linear also sets it when a draft PR opens |
| In Review | A PR is open and waiting for review or CI | Linear, when the PR is opened |
| Done | The PR is merged into `main` | Linear, on merge. Work without a PR (research, decisions): the lead, with a closing comment that links the result |
| Canceled | Won't be done | Lead or owner, with a comment saying why. Agents cancel only issues they created |
| Duplicate | Same as another issue | Lead, marking which issue it duplicates |

Rules:
- One issue, one PR. Name the branch `feature/TAB-12-short-slug` (or `fix/`, `chore/`) and put
  `Fixes TAB-12` in the PR description, so Linear links them and moves the status.
- Don't move statuses by hand when the PR automation covers it. Fix the automation instead.
- **Needs the owner:** add the `needs-owner` label and a comment with the question. The issue
  keeps its status, and the loop skips it until the label is removed. Only the owner removes it.
- **Blocked by another issue:** add a `blockedBy` relation. The issue counts as ready only when
  every blocker is Done or Canceled.
- **Stuck** (stop conditions in the core doc): add the `blocked` label and a comment with what
  was tried, then move on.
- **Device tests:** the lead creates a separate issue assigned to the owner, with the steps and
  numbers to report. The code issue can be Done before the device test.
- Releases are tracked as Linear project milestones. The release itself is one `needs-owner`
  issue with the notes, the commit and the device-test steps ([branching](branching.md)).

## Linear settings

Set once by the owner, in Linear: Settings, Teams, Table Talk, Workflow, Pull request automations.

- On draft PR open: **In Progress**
- On PR open: **In Review**
- On PR merge: **Done**.

## Labels

Proposed, Phase 1 finalises: `type:research`, `type:feature`, `type:bug`, `type:chore`,
`type:harness` · `platform:ios`, `platform:android`, `platform:both` · `size:s|m|l` (anything
`l` gets split) · `approved-suppression`. Already in Linear: `needs-owner`, `blocked`, Bug, Feature
and Improvement.

**Every issue in Todo contains** (wording and template: [`LINEAR-ISSUES.md`](../LINEAR-ISSUES.md)).
A bug report can start in Backlog with only the bug template; the lead adds these fields before
moving it to Todo:
- Goal (one sentence) and why.
- Scope: exact files/modules allowed to change. Out of scope.
- Acceptance criteria (checkable) + **the test cases to write first**.
- Relevant skills to load, docs/ADRs to read.
- Dependencies (blocked by TAB-…).
- Definition of done: see [the core doc](../AI-WORKFLOW.md#definition-of-done-every-pr).
