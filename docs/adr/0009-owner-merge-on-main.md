---
status: superseded by ADR-0016
---

# The owner's merge is the gate on main

Only the owner merges release PRs from `develop` into `main`, and that merge is the human gate for
every release. Agents act with the owner's GitHub credentials, and GitHub never lets a PR's author
approve their own PR, so the `main` ruleset requires 0 approvals; an approval rule would block the
owner too. We considered giving agents their own GitHub App identity so the owner could approve
release PRs, and decided against it: it adds an account, a key and token handling to maintain, and
the owner reviews and merges every release anyway. Owner decision, 2026-11-29, replacing the
earlier plan (F6) to add that identity before the first release.

## Consequences

- Agents never merge into `main`. A Claude Code `PreToolUse` hook will block it (TAB-14), on every
  path an agent can merge by: `gh` in Bash and the GitHub MCP merge and auto-merge tools. Until it
  lands, the rule alone applies. The hook is a client-side guard, not server-side enforcement.
- Because the server doesn't enforce the gate, a mistaken agent merge into `main` is possible. If
  one happens, the owner reverts it and the hook gets fixed.
- If more people join, this ADR gets superseded by one that requires code-owner approval.
