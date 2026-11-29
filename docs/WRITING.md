# Writing rules for commits, PRs and issues

Most text in this project is written by AI agents and read by people: the owner, future
contributors, and anyone browsing the public repo. These rules keep that text short, specific and
human. They apply to commit messages, PR titles and descriptions, Linear issues and comments, and
review replies.

Sources: [Conventional Commits 1.0](https://www.conventionalcommits.org/en/v1.0.0/),
[How to Write a Git Commit Message](https://cbea.ms/git-commit/),
[Linear: Write issues, not user stories](https://linear.app/method/write-issues-not-user-stories),
[Wikipedia: Signs of AI writing](https://en.wikipedia.org/wiki/Wikipedia:Signs_of_AI_writing)
(all read 2026-11-29).

## The rules

1. **Lead with the point.** The first line says what changed or what is needed.
2. **Be specific.** Name the module, the number, the error, the device. "Cut the jitter buffer
   from 60 to 40 ms" beats "improve latency".
3. **Say it once.** Don't repeat the title in the body, and don't end with a summary.
4. **Write for someone who has the diff open.** Explain why and anything the diff can't show. Don't
   list changed files or narrate the code.
5. **Use plain words and short sentences.** Prefer prose. Use a list only for items that really
   are a list, and keep it under about seven items with no nesting.
6. **Only claim what you checked.** Write "tests pass" only if you ran them, and say which ones.
   If something is unverified, say so once, plainly.
7. **Stop when you're done.** No sign-offs, no offers of further help.

## Words and patterns to avoid

These are the usual tells of machine-written text. Cut them.

- **Hype and filler:** robust, seamless, comprehensive, powerful, elegant, crucial, vital, key,
  leverage, utilize, delve, streamline, enhance, ensure, "plays a key role", "it's worth noting".
- **Empty frames:** "This PR...", "In this commit, we...", "Overall,", "In summary,",
  "I hope this helps", "Let me know if...".
- **Rhetorical padding:** "not just X but Y", triples ("fast, reliable and scalable"),
  sentences that restate the previous one.
- **Decoration:** emoji, bold scattered through sentences, headings over two lines of text,
  horizontal rules, tables for two facts.
- **Theatre:** test-plan checklists of steps nobody ran, "Breaking changes: none" style empty
  sections, praise for the change.

Required attribution lines added by tooling (for example a `Co-Authored-By:` trailer or a one-line
"Generated with" footer) are fine. Keep them to the lines the tool requires.

## Commit messages

Format: [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/). Feature PRs are
squash-merged, so the PR title becomes the commit on `develop` and must follow this too.

```text
<type>(<scope>): <what this commit does>

<optional body: why, in one to three short paragraphs, wrapped at 72>

<optional footers: Refs: TAB-12, BREAKING CHANGE: ...>
```

- **Types:** `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `build`, `ci`, `chore`,
  `revert`.
- **Scope** (optional): the area, such as `ios`, `android`, `protocol`, `audio`, `ci`,
  `harness`, `research`.
- **Subject:** imperative ("add", not "added" or "adds"), lowercase after the colon, no period,
  whole line 72 characters or less (aim for about 50).
- **Body:** only when the why isn't obvious. Skip it for small, self-explanatory changes.
- **Linear:** reference the issue in a footer, `Refs: TAB-12`. Closing words go in the PR
  description, not in commits.

Good:

```text
fix(android): keep the hotspot alive when the screen locks

The local-only hotspot was released in onStop(), which runs on screen
lock. It now lives in the foreground service with the audio session.

Refs: TAB-14
```

Bad:

```text
fix: Comprehensive improvements to hotspot handling 🚀

This commit enhances the robustness of the hotspot functionality by
ensuring that it seamlessly persists across various lifecycle events.
- Updated HotspotManager.kt
- Updated AudioService.kt
```

## Pull requests

- **Title:** a Conventional Commit subject, as above.
- **Description:** use the template in
  [`.github/pull_request_template.md`](../.github/pull_request_template.md). Fill in what applies
  and delete the rest.
- **Length:** a normal PR description fits on one screen, about 200 words or less. A long
  description usually means the PR should be split.
- **Linear:** put `Fixes TAB-12` (or `Refs TAB-12` if it doesn't finish the issue) in the
  description so Linear links the PR and moves the issue.
- **Review replies:** say what you changed, or why you won't, in one or two sentences. No thanks,
  no apologies.

## Linear issues

Issues live in the Linear team **Table Talk** (key `TAB`). Type goes in the label (Bug, Feature,
Improvement), not the title.

- **Title:** the task, as an imperative phrase a person can scan in a list. 60 characters or
  less. "Measure Bluetooth latency on Pixel 8", not "Latency investigation".
- **Description:** only what the person or agent doing the work needs. Copy the template below and
  delete sections that don't apply.
- **One issue, one outcome.** If it needs a plan or a discussion, that's a document. If it has
  many parts, split it.
- **Agent detail** (implementation plans, file lists, logs) goes in a collapsed section at the end,
  so the top stays readable:

  ```text
  +++ Agent notes

  Details for agents go here.

  +++
  ```

- **Comments and status updates:** what changed, what's next, what's blocked. Two or three lines.

Issue template (paste into Linear: Settings, Teams, Table Talk, Templates):

```markdown
<One or two sentences: what needs to happen and why.>

**Done when**
- <checkable outcome>
- <checkable outcome>

**Tests to write first**
- <test case> (pure logic only; delete for other work)

**Scope**
- May change: <files or modules>
- Out of scope: <what not to touch>

**Read first**
- <skills, docs, ADRs>

**Blocked by**
- <TAB-issue, or delete>

Definition of done: docs/AI-WORKFLOW.md, "Definition of done".
```

Bug template:

```markdown
**What happens**
<Actual behaviour, with the exact error or numbers.>

**Expected**
<What should happen.>

**Steps**
1. <step>
2. <step>

**Device**
<Phone model, OS version, earbuds, app build.>
```

## Before you post

Read it back once and check:

- Does the first line tell the reader what this is?
- Could any sentence be deleted without losing information? Delete it.
- Is every claim something you checked?
- Are any words from the avoid list still there?
