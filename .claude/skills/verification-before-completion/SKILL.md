---
name: verification-before-completion
description: Use before saying work is done, fixed or passing, and before committing or opening a PR. Run the check and read its output first.
---

Evidence comes before the claim. A claim is backed only by a check run in this session, after the last change, whose full output you read.

1. Name the command that proves the claim.
2. Run it fresh and complete.
3. Read the output: exit code, failure count, warnings.
4. State the claim with its evidence, or state the real status.

| Claim | Evidence |
| --- | --- |
| Tests pass | Test run that ran the intended tests with 0 failures; name any skipped |
| Lint is clean | Linter run with 0 errors; name any warnings |
| It builds | Build command exits 0 |
| Bug is fixed | The original symptom, re-tested |
| Regression test works | Seen red without the fix, green with it |
| Sub-agent's work is done | The agent has returned, and the diff shows the work; its report alone is not evidence |
| Requirements met | Each line of the Linear issue checked off |

"Should", "probably" and "seems to" mark an unverified claim. Run the check, or say once, plainly, what is unverified.
