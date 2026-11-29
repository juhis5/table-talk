# Codacy

How agents use Codacy before and after opening a PR. Part of the [AI workflow](../AI-WORKFLOW.md).
Why we use it: [ADR 0020](../adr/0020-codacy-for-code-quality.md).

Codacy analyzes every PR to `main` in the cloud and posts a status check. The same analysis runs
locally with the `codacy-analysis` CLI, which `scripts/cloud-setup.sh` installs in cloud sessions.
Both read `.codacy.yaml` for excluded paths. The patterns come from the repo's settings on
codacy.com; `just codacy` fetches them on each run (needs `CODACY_API_TOKEN`) and keeps them in
the ignored `.codacy/` folder.

## Before opening a PR

1. Commit your work. `just codacy` checks committed files that differ from `origin/main`, not
   uncommitted changes.
2. Run `just check`. It ends with `just codacy`, which is advisory for now: findings print but
   don't fail the check.
3. Fix each new finding, or explain in the PR description why it is a false positive. Don't edit
   `.codacy.yaml` or Codacy's patterns to hide a finding; that is a rule change and needs the
   owner.

## After the PR is open

Codacy's cloud analysis posts a status check with new issues, duplication and complexity. Read
the results through the Codacy MCP server in `.mcp.json`, with `codacy_list_pull_request_issues`
for the PR's new issues. Handle them like CodeRabbit and cubic comments
([External AI review](ai-review.md)): check each against the code, then fix it or say why not.

Don't use the MCP server's `codacy_cli_analyze` tool. It installs an older CLI with different
patterns; use `just codacy` instead.
