---
status: accepted
---

# Main only; a release is a tag the owner creates

Supersedes ADRs 0003 and 0009. There is one long-lived branch, `main`. Feature PRs target it and
auto-merge with a squash merge once the CI `gate` is green, the lead's fresh-context review is
clean and every AI review comment is answered. There is no `develop` branch and no release PR. A
release is a version tag (`v1.2.0`) on a `main` commit, and only the owner creates it, after the
full suite and the device tests have passed on that commit. Owner decision, 2026-11-29: for a solo
project a second branch adds upkeep (merge-commit-only release PRs, two rulesets, keeping them in
sync) without catching anything the gate and the tag don't.

## Consequences

- The human gate moves from merging a release PR to creating the tag. Agents never create or push
  tags or GitHub releases. A Claude Code `PreToolUse` hook will block it (TAB-14): `git push` of a
  tag, `gh release create`, and the GitHub MCP tag and release tools. It is a client-side guard;
  agents use the owner's credentials, so the server can't tell them apart.
- The `main` ruleset requires a PR, the `gate` check and resolved conversations, blocks
  force-push and deletion, and has an empty bypass list, so no merge skips CI (TAB-16). It needs
  0 approvals, because the owner can't approve a PR made with their own account.
- Feature PRs run `just check` (affected only). Every push to `main` runs `just check --all`,
  iOS included, so a miss in affected detection shows up on the next merge instead of at release.
  A red `main` is fixed or reverted before anything else.
- When a milestone is done, the lead writes the release notes and the device-test steps in a
  `needs-owner` Linear issue that names the commit. The owner runs the device tests, records the
  results in that issue and creates the tag.
- A bad change on `main` is undone with a revert PR, like any other change.
- If more people join, a later ADR adds required code-owner reviews.
