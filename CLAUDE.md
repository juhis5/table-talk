# Table-talk

Offline, low-latency voice between nearby headphones. Overview: [README.md](README.md). This file stays
a list of pointers; Phase 1 adds harness and platform rules in their own files.

Run `just check` before you push; `just check --all` runs everything. Git hooks come from
`lefthook.yml`, and cloud sessions install them at start.

**Don't grow scope on your own.** Anything beyond what the issue or the owner asked for goes to
the owner as a question first: [the rule](docs/AI-WORKFLOW.md#scope-stays-where-the-owner-put-it).

Read the matching file before you write:

| Writing | Read |
|---|---|
| A commit message, PR title or PR description | [docs/WRITING.md](docs/WRITING.md) |
| A Linear issue or comment | [docs/LINEAR-ISSUES.md](docs/LINEAR-ISSUES.md) |
| Production code in Kotlin or Swift | [docs/CODE-STANDARD.md](docs/CODE-STANDARD.md) |
| Code comments or doc comments | [docs/CODE-COMMENTS.md](docs/CODE-COMMENTS.md) |
| Tests, or a change to existing tests | [docs/workflow/testing.md](docs/workflow/testing.md) |
| A review, or a self-review before opening a PR | [docs/REVIEW-CHECKLIST.md](docs/REVIEW-CHECKLIST.md) |
| A skill under `.claude/skills/`, or a change to one | [.claude/skills/README.md](.claude/skills/README.md) (sources and local changes) |
| Anything that needs macOS, Xcode, signing or a real device (agents run in the cloud) | [docs/agents/where-agents-run.md](docs/agents/where-agents-run.md) |
| Any work in the agent loop (roles, definition of done, gates) | [docs/AI-WORKFLOW.md](docs/AI-WORKFLOW.md), which links to the details |
