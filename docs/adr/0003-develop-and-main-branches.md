# Feature branches into develop, releases into main

Feature PRs target `develop` and auto-merge once the CI `gate` is green, the lead's fresh-context
review is clean and every AI review comment is answered. `develop` → `main` happens only through a
release PR that runs the full suite and that the owner merges. Details:
`docs/workflow/branching.md`.
