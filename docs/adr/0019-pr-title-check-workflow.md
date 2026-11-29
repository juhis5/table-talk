---
status: accepted
---

# One CI workflow plus a PR title check

Supersedes ADR 0013. CI stays a single workflow whose always-running `gate` job sums up the area
jobs, as ADR 0013 decided. The PR title check moves to its own workflow, `pr-title.yml`, with a
second required check, `title`. The title must be rechecked when only the title changes, which
needs the `edited` event, and on the CI workflow `edited` lets every bot rewrite of a PR
description cancel the real run. Owner decision, 2026-11-29. `title` has no path filter, so it
reports on every PR to `main` and never blocks one forever.
