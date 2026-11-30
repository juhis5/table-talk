#!/usr/bin/env python3
"""Fail when a PR description doesn't link a Linear issue with `Fixes TAB-n` or `Refs TAB-n`.

Linear links a PR to its issue through these words (docs/WRITING.md). Small chores without an
issue of their own use `Refs TAB-29`, the catch-all chores issue. Text inside HTML comments doesn't
count, so the template's own hint isn't a link.
Usage:
  scripts/check_pr_issue.py < body.md
"""

import re
import sys

# GitHub hides everything after an unclosed `<!--`, so the end of the text closes a comment too.
HTML_COMMENT = re.compile(r"<!--.*?(?:-->|\Z)", re.DOTALL)
LINK = re.compile(r"\b(?:Fixes|Refs) TAB-[0-9]+\b", re.IGNORECASE)


def has_issue_link(body):
    """True when the description, outside HTML comments, names an issue with Fixes or Refs."""
    return bool(LINK.search(HTML_COMMENT.sub("", body)))


def main():
    if not has_issue_link(sys.stdin.read()):
        print(
            "PR description: add `Fixes TAB-n` (this PR finishes the issue) or `Refs TAB-n`"
            " with a real issue number. Small chores without an issue of their own use"
            " `Refs TAB-29`. See docs/WRITING.md."
        )
        sys.exit(1)


if __name__ == "__main__":
    main()
