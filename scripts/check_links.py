#!/usr/bin/env python3
"""Fail when a markdown file links to a repo file that doesn't exist.

Checks relative links only; web links and same-page anchors are skipped. Usage:
  scripts/check_links.py FILE...    check these files
  scripts/check_links.py            check every tracked .md file
"""

import re
import subprocess
import sys
from pathlib import Path

LINK = re.compile(r"\]\(([^)\s]+)\)")
FENCE = re.compile(r"^[ \t]*```.*?^[ \t]*```", re.MULTILINE | re.DOTALL)


def broken_links(page):
    text = FENCE.sub("", page.read_text(encoding="utf-8"))
    broken = []
    for target in LINK.findall(text):
        if target.startswith(("#", "http://", "https://", "mailto:")):
            continue
        path = target.split("#", 1)[0]
        if not (page.parent / path).exists():
            broken.append(target)
    return broken


def main(argv):
    files = argv or subprocess.run(
        ["git", "ls-files", "*.md"], check=True, capture_output=True, text=True
    ).stdout.split()
    failures = 0
    for name in files:
        for target in broken_links(Path(name)):
            print(f"{name}: broken link {target}")
            failures += 1
    if failures:
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
