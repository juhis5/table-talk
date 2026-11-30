---
name: retro
description: "Conduct a retrospective on a coding session."
disable-model-invocation: true
---

The user has asked for a **retrospective**. You are suggesting improvements to the coding agent's **environment** to improve future runs.

## Steps

1. Call the Skill tool with `writing-for-agents` for the writing style guide.

2. Read the primary sources for the session the user specifies. This may mean searching through session logs on this machine. If the user doesn't specify a session, default to the current one.

3. Look for candidates for improvement in these categories.

- **Navigation**: how easy was it for the agent to find the right files? Are there hidden dependencies between files? Would a **navigation pointer** make it easier? _Use when_ the session took a long time to find a piece of information.
- **Automated checks**: are there automated checks that could catch errors the agent made? Linting, typing, tests, filesystem linters? Read the repo's own check command first (its `package.json`/build-tool `lint`/`check` scripts, its CI workflow), so a check that already exists but sits unwired or silently broken is the finding, not a reinvention. A repo with no **guardrail** (no pre-commit hook and no CI job running its lint/typecheck/test command) is itself a finding: an un-linted repo is a standing missed opportunity, not a neutral default. _Use when_ the agent made a mistake an automated check could have caught, or the repo has no guardrail at all.
- **Coding standards**: should the **reviewer agent** be given a new rule to enforce? Should an existing rule be removed or clarified? Classify the violation first: a **mechanical** one (a fixed syntactic pattern, a banned API, an import shape, a file-location rule) gets a deterministic check, full stop: a custom rule in the repo's own linter, a new pre-commit hook, or a new CI job, whichever the repo's language and existing guardrail make cheapest. Default to building the check over writing the rule. Reserve `docs/REVIEW-CHECKLIST.md` for genuine **judgement calls** (cross-file consistency, "matches the surrounding style," anything no guardrail could ever substitute for). _Use when_ the reviewer agent failed to catch a mistake.
- **Global AGENTS.md**: are there any steering instructions that should be moved to coding standards (or automated checks) instead? _Use when_ the AGENTS.md file is particularly large - in the repo OR the user's global scope.
- **Tool economy**: did the agent make expensive tool calls that could be streamlined? Is there any custom tooling (CLI's, MCP's) that is particularly token-inefficient? _Use when_ the agent made an expensive tool call.
- **No-ops**: look for instructions in steering files that don't modify the agent's behavior. _Use when_ the steering files are large and unwieldy.
- **Test loop**: list every test and check run with its command, duration (from the log's timestamps, or the timing line `just check` prints) and result. Flag full-suite runs when an affected-only check (`just check`, once Phase 1 adds it) was available and would do, re-runs with no file change in between, runs over a few minutes, and checks the change needed that never ran. _Use when_ the session ran tests or checks, or changed files without running the checks they need (that gap is itself the finding).
- **Information access**: look for opportunities to increase the agent's access to information. Teeing dev server logs, readonly access to third-party services. _Use when_ a crucial piece of information was not available to the agent.

4. Present the candidates on a published Artifact page, so the owner can read the reasoning before choosing; a title alone isn't enough to judge. Order them by severity and number them. Each finding has a checkbox and four parts, in plain words the owner can follow without looking anything up:
   - **What happened**, with one line of evidence from the session (a command, a duration, a count, a PR number).
   - **Why it matters**: what goes wrong next time if nothing changes.
   - **Proposed fix**: the check, rule or doc change, and any owner step it needs.
   - **Effort**: tiny, small or medium, and whether the owner has to do anything.

   Pre-tick the checkboxes for the ones you recommend.

   Give the page the `db` capability and a send button that saves the ticked numbers as `{"picks": [1, 3]}` to collection `retro`, doc `picks`. If saving fails, the page shows the numbers so the owner can reply with them. Send the link, ask the owner to send their picks, and end your turn.

5. If the owner replied with numbers, or with "none", use that. Otherwise, once they say they've sent, read collection `retro`, doc `picks` with `ArtifactData` `get`. File only those, one Backlog issue each in Linear team `TAB`, labelled `type:harness` and `needs-owner`, naming the session and the evidence (how: [docs/agents/issue-tracker.md](../../../docs/agents/issue-tracker.md); wording: [docs/LINEAR-ISSUES.md](../../../docs/LINEAR-ISSUES.md)), with a comment stating the owner question, as `needs-owner` requires ([docs/workflow/issues.md](../../../docs/workflow/issues.md)). Leave the fixes to those issues; this session changes no files.

## Reference

### Implementation vs Review

Remember that all work goes through two stages: implementation and review. The implementation agent has the most **context pressure**. They are responsible for exploration, writing code, and debugging failures.

The review agent has the least context pressure - it receives a diff, so no exploration needed. It often does not need to write code or debug.

This means that the review agent should be responsible for imposing coding standards, not the implementation agent.

### Files

You have access to several files in the repo:

- `CLAUDE.md`/`AGENTS.md`: these files are pushed to the context window of any agent working in this repo. They should be used incredibly sparingly, usually only for **navigation pointers** to other files.
- `docs/REVIEW-CHECKLIST.md`: this file is read during review, not implementation. Add **navigation pointers** to docs folders if the standards file gets more than 1,000 lines long.
- Docs: use docs as references files, pointed to by other files. Look for existing docs before writing new ones.
- Skills: use skills for docs (since their description goes into the agent's context window), or for user-invoked commands. Follow the advice in the `writing-for-agents` skill.
