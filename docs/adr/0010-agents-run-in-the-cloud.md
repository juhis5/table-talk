# Agents run in Claude Code cloud sessions by default

Most work runs in Claude Code cloud sessions (Linux containers). Only steps that need macOS,
signing or real devices go to the owner's machine, through a `needs-owner` Linear issue or a
Remote Control session. So every `just` recipe that can run on Linux must, and the iOS core logic
lives in Swift packages that build on Linux. Details: `docs/agents/where-agents-run.md`.
