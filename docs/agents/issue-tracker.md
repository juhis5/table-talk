# Issue tracker: Linear

Issues and specs live in Linear, team **Table Talk** (key `TAB`), not GitHub
Issues. Use the Linear MCP tools. How to word titles and descriptions is in
[docs/LINEAR-ISSUES.md](../LINEAR-ISSUES.md).

## Conventions

- **Create an issue:** `save_issue` with `team: "TAB"`, `title`, `description`.
- **Read an issue:** `get_issue` with the identifier (`TAB-12`). Add
  `includeRelations: true` for blocking edges. Comments come from
  `list_comments`.
- **List issues:** `list_issues` with `team: "TAB"` and filters (`label`,
  `state`, `assignee`, `parentId`). While `hasNextPage` is true, call again
  with the returned `cursor`.
- **Sub-issue:** `save_issue` with `parentId: "TAB-<parent>"`.
- **Blocking:** Linear's native relations. `save_issue` with
  `blockedBy: ["TAB-<n>"]` on the blocked issue. A ticket is unblocked when
  every blocker is in a completed or canceled state.
- **Comment:** `save_comment` with `issueId`.
- **Labels:** `save_issue` with `addLabels` / `removeLabels`. Never pass
  `labels`, which replaces the whole set. If a label doesn't exist yet, create
  it in the TAB team with `save_issue_label` first. Its `teamId` takes the
  team's UUID (from `get_team` with `TAB`); without it the label is created
  workspace-wide.
- **Close:** post the explanation with `save_comment`, then `save_issue` with
  `state: "Done"` (or `"Canceled"` for out-of-scope work).

## When a skill says "publish to the issue tracker"

Create a Linear issue in TAB.

## When a skill says "fetch the relevant ticket"

Read it as in **Read an issue** above. Commits and PRs reference issues as
`Refs: TAB-12` or `Fixes TAB-12`.

## Wayfinding operations

Used by `/wayfinder`. The map is one Linear issue; its tickets are sub-issues.

- **Map:** an issue labelled `wayfinder:map`, holding the Destination / Notes /
  Decisions so far / Not yet specified / Out of scope body.
- **Child ticket:** a sub-issue of the map (`parentId`), labelled
  `wayfinder:<type>` (`research`, `prototype`, `grilling` or `task`).
- **Blocking:** native `blockedBy` relations, wired in a second pass once
  every ticket has an identifier.
- **Frontier query:** `list_issues` with `parentId: "<map>"`,
  `assignee: "null"` and `orderBy: "createdAt"`, following the cursor through
  every page. Keep the ones that are not completed or canceled, then drop any
  whose `get_issue` (`includeRelations: true`) shows an open blocker. The
  oldest wins.
- **Claim:** `save_issue` with `assignee: "me"`, the session's first write.
- **Resolve:** `save_comment` with the answer, set the state to Done, then
  append a pointer (gist + link) to the map's Decisions so far with a `patch`
  on the map's description.
