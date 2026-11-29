# Table-talk

Offline, low-latency voice between nearby headphones. Overview: [README.md](README.md). This file stays
a list of pointers; Phase 1 adds harness and platform rules in their own files.

**Don't grow scope on your own.** Build only what the issue or Juho asked for. Any new tool,
service, process, check, issue or requirement is a question for Juho first, with cost and benefit
([AI-WORKFLOW.md](docs/AI-WORKFLOW.md#scope-stays-where-the-owner-put-it)).

Read the matching file before you write:

| Writing | Read |
|---|---|
| A commit message, PR title or PR description | [docs/WRITING.md](docs/WRITING.md) |
| A Linear issue or comment | [docs/LINEAR-ISSUES.md](docs/LINEAR-ISSUES.md) |
| Code comments or doc comments | [docs/CODE-COMMENTS.md](docs/CODE-COMMENTS.md) |
| A review, or a self-review before opening a PR | [docs/REVIEW-CHECKLIST.md](docs/REVIEW-CHECKLIST.md) |
| A skill under `.claude/skills/`, or a change to one | [.claude/skills/README.md](.claude/skills/README.md) (sources and local changes) |
| Anything that needs macOS, Xcode, signing or a real device (agents run in the cloud) | [docs/agents/where-agents-run.md](docs/agents/where-agents-run.md) |
| Any work in the agent loop (roles, definition of done, gates) | [docs/AI-WORKFLOW.md](docs/AI-WORKFLOW.md), which links to the details |
