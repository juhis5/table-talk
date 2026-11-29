# A separate agent identity before the first release

Agents act with the owner's GitHub credentials today, and GitHub never lets a PR's author approve
it, so "1 owner approval on `main`" can't work yet. Until the first release PR (end of Phase 2),
`main` requires 0 approvals, only the owner merges into it, and a Claude Code `PreToolUse` hook
blocks agent merges into `main`. That hook is a client-side guard, not server-side enforcement.
Before the first release, agents move to their own GitHub App identity; then the `main` ruleset
requires a code-owner approval, dismisses stale approvals and requires approval of the most
recent push. Owner decision F6, 2026-11-29. Options: `docs/research/HARNESS.md` §6.6.
