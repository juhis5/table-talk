#!/usr/bin/env python3
"""Fail when a PR title isn't a Conventional Commit subject as docs/WRITING.md defines it.

Feature PRs are squash-merged, so the title becomes the commit on main. The commit-msg hook uses
it too, with --commit, which also lets through the messages git writes for merges and reverts.
Usage:
  scripts/check_pr_title.py "feat(android): add jitter buffer"
  scripts/check_pr_title.py --commit "Merge branch 'main' into feature/TAB-12-jitter"
"""

import re
import sys

TYPES = ("feat", "fix", "docs", "test", "refactor", "perf", "build", "ci", "chore", "revert")
TITLE = re.compile(rf"^(?:{'|'.join(TYPES)})(?:\([a-z0-9-]+\))?!?: (?P<subject>\S.*)$")
MAX_LENGTH = 72
# The subjects git itself writes for `git merge`, `git pull` and `git revert`.
GIT_GENERATED = re.compile(
    r"^(?:Merge (?:branch|branches|remote-tracking branches|remote-tracking branch|tags|tag|commit|pull request) .+"
    r"|Revert \".+\")$"
)


def problem(title, commit=False):
    """Return what is wrong with the title, or None when it is fine."""
    if commit and GIT_GENERATED.match(title):
        return None
    match = TITLE.match(title)
    if not match:
        return f"start with one of {', '.join(TYPES)}, an optional (scope), then ': '"
    subject = match["subject"]
    if subject[0].isupper():
        return "start the subject lowercase"
    if subject.endswith("."):
        return "end without a period"
    if len(title) > MAX_LENGTH:
        return f"keep the whole title to {MAX_LENGTH} characters (it has {len(title)})"
    return None


def main(argv):
    commit = bool(argv) and argv[0] == "--commit"
    title = " ".join(argv[1:] if commit else argv)
    issue = problem(title, commit=commit)
    if issue:
        print(f"Title {title!r}: {issue}. See docs/WRITING.md.")
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
