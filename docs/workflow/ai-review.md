# External AI PR review

How the second-opinion AI reviewer (CodeRabbit) fits into the loop. Part of the [AI workflow](../AI-WORKFLOW.md).

On top of the in-loop fresh-context reviewer, a **different AI reviewer from a different vendor**
comments on every PR to `develop` — different models catch different blind spots. Phase 1
researches current options and costs (private repo!) and picks one, e.g. CodeRabbit (free tier
limits?), Gemini Code Assist on GitHub, Copilot code review, a self-hosted PR-Agent / Claude Code
GitHub Action with our own key/subscription.

- **Advisory, not a required check** at first (avoid flaky/noisy blocks, vendor outages).
- Before enabling auto-merge, the lead must **address or reply to every bot comment** (fix via the
  implementer, or explain why not). Unresolved bot threads block auto-merge (GitHub "require
  conversation resolution").
- Configure it with our rules (point it at `CLAUDE.md`, skills, `docs/ARCHITECTURE.md`) so it
  reviews against project conventions, not generic taste.
- Track usefulness: if after ~20 PRs it mostly produces noise, tune or drop it.
