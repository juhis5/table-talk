# Public repository, no licence yet

The repo is public (owner decision, 2026-11-29). On GitHub Free a private repo gets no branch
protection, rulesets or auto-merge, which the `develop` auto-merge flow depends on, and public
repos get standard hosted runners, macOS included, at no cost. There is no `LICENSE` file, so the
code is "all rights reserved"; choosing an open-source licence later stays possible.

## Consequences

- CI runs on `pull_request`, which gives fork PRs no secrets and a read-only `GITHUB_TOKEN`.
  CI never uses `pull_request_target`: it runs with the repo's secrets and without the approval
  gate below.
- The owner turns on "Require approval for all external contributors" with branch protection
  (TAB-16), so `pull_request` workflows from external contributors' forks wait for the owner.
- No self-hosted runners (see ADR 0006).
