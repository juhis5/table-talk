# Public repository, no licence yet

The repo is public (owner decision, 2026-11-29). On GitHub Free a private repo gets no branch
protection, rulesets or auto-merge, which the `develop` auto-merge flow depends on, and public
repos get standard hosted runners, macOS included, at no cost. There is no `LICENSE` file, so the
code is "all rights reserved"; choosing an open-source licence later stays possible.

## Consequences

- Fork PRs never see secrets, and workflow runs from outside collaborators need approval.
- No self-hosted runners (see ADR 0006).
