# One entry point: just check

`just check` runs the format, lint, static-analysis and test steps for the areas a change touches;
`just check --all` runs everything and is what the release PR uses. Agents, git hooks and CI call
the same recipes, so "green locally" means the same thing everywhere. Affected detection lives
in `scripts/affected` and falls back to the full platform suite on build, tooling or CI changes.
Design: `docs/research/HARNESS.md` §5.
