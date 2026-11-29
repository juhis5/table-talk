# One entry point: just check

Decided design (the `justfile` and `scripts/affected` land with TAB-7 and TAB-8): `just check` runs
the format, lint, static-analysis and test steps for the areas a change touches; `just check --all`
runs everything and runs on every push to `main` (ADR 0016). Agents, git hooks and CI call the same
recipes, so "green locally" means the same thing everywhere. Affected detection falls back to the
full platform suite on build, tooling or CI changes. Design: `docs/research/HARNESS.md` §5.
