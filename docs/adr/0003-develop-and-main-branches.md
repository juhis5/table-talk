---
status: superseded by ADR-0016
---

# Feature branches into develop, releases into main

Feature PRs target `develop` and auto-merge once the CI `gate` is green, the lead's fresh-context
review is clean and every AI review comment is answered. `develop` → `main` happens only through a
release PR that runs the full suite and that the owner merges.

Agents write almost all the code, so waiting for a person on every PR would stall the loop; the
gates and the reviewer catch most problems, and a miss lands on `develop`, not on users. Releases
are where device testing and the owner's judgement matter, so that one step stays human. Details:
`docs/workflow/branching.md`.
