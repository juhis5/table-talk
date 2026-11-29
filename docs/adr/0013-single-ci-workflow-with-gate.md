---
status: superseded by ADR-0019
---

# One CI workflow, one required check

CI is a single workflow. A `changes` job decides which jobs run, and an always-running `gate` job
is the only required status check. Path filters on the workflow itself would leave a required
check that never reports and blocks the PR forever. Design: `docs/research/HARNESS.md` §6.3.
