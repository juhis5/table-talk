# Writing Linear issues

How to write issues and comments in Linear. The general rules in [WRITING.md](WRITING.md) apply
too. Statuses and who moves them: [workflow/issues.md](workflow/issues.md).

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
- <test case> (pure logic, and a reproducing test for every bug fix; delete only when no test applies)

**Scope**
- May change: <files or modules>
- Out of scope: <what not to touch>

**Read first**
- <skills, docs, ADRs>

**Blocked by**
- <TAB-issue, or delete. Also add it as a "blocked by" relation in Linear; the text alone
  doesn't block anything>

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
