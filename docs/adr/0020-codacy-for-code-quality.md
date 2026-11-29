---
status: accepted
---

# Codacy for code quality, advisory at first

Codacy adds a dashboard, a PR status check and checks our own tools don't cover: security
patterns (Opengrep, Bandit), dependency vulnerabilities (Trivy), duplication and complexity
(Lizard). Owner decision, 2026-11-29. SonarQube was ruled out, and Qlty CLI was the other
finalist. The owner picked Codacy because their employer uses it. Our own linters, tests and
coverage in `just check` and CI stay the source of truth. For Kotlin and Swift, Codacy is to
read the same `detekt.yml` and `.swiftlint.yml` instead of keeping its own rule set; that is
switched on once the first Kotlin and Swift code exists.

## Consequences

- The Codacy check is advisory for about two weeks: it isn't in the `main` ruleset, and
  `just check` reports its findings without failing. The owner then decides whether to make it
  required.
- Codacy's PR gate fails on any new issue, new security issue or new duplicated block. It has no
  complexity or coverage gate yet.
- Codacy's AI Reviewer is off (owner decision, 2026-11-29). CodeRabbit and cubic stay the AI
  reviewers ([ADR 0005](0005-external-ai-review-advisory.md)).
- Agents run the local `codacy-analysis` CLI on their changes before opening a PR, and read
  Codacy's PR results through the Codacy MCP server ([docs/workflow/codacy.md](../workflow/codacy.md)).
- Coverage is to be uploaded to Codacy only from the full run on each push to `main`, once
  there is Kotlin code to measure. Feature PRs
  check Kotlin only when it is affected, so their coverage would look like drops.
- Codacy is free for public open-source repositories, but the terms aren't published. A Codacy
  feature that turns out to cost money is dropped, not paid for, unless the owner says otherwise.
