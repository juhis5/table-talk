# Public repository, no licence yet

The repo is public (owner decision, 2026-11-29). On GitHub Free a private repo gets no branch
protection, rulesets or auto-merge, which the `develop` auto-merge flow depends on, and public
repos get standard hosted runners, macOS included, at no cost. There is no `LICENSE` file, so the
code is "all rights reserved"; choosing an open-source licence later stays possible.

## Consequences

- CI runs on `pull_request`, which gives fork PRs no secrets. `pull_request_target` is never
  used to run code from a fork, because it runs with the repo's secrets.
- The repo setting "Require approval for all outside collaborators" is on, so a fork PR's
  workflows wait for the owner.
- No self-hosted runners (see ADR 0006).
