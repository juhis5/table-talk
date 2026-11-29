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

# A link destination, optionally followed by a title: [text](path "title").
LINK = re.compile(r"\]\(\s*(<[^>\n]*>|[^)\s]+)(?:\s+(?:\"[^\"]*\"|'[^']*'|\([^)]*\)))?\s*\)")
FENCE = re.compile(r"^[ \t]*(`{3,}|~{3,})")


def without_code_blocks(text):
    """Drop fenced code blocks. A block closes only on the same fence character, at least as
    long as the opener, as CommonMark says."""
    kept, opener = [], None
    for line in text.splitlines():
        fence = FENCE.match(line)
        if opener is None:
            # A backtick in a backtick fence's info string makes the line inline code instead.
            if fence and not (fence[1][0] == "`" and "`" in line[fence.end():]):
                opener = fence[1]
            else:
                kept.append(line)
        elif fence and fence[1][0] == opener[0] and len(fence[1]) >= len(opener) \
                and not line.strip().lstrip(opener[0]):
            opener = None
    return "\n".join(kept)


def broken_links(page):
    text = without_code_blocks(page.read_text(encoding="utf-8"))
    broken = []
    for target in LINK.findall(text):
        target = target.removeprefix("<").removesuffix(">")
        if target.startswith(("#", "http://", "https://", "mailto:")):
            continue
        path = re.split(r"[#?]", target, maxsplit=1)[0]
        if not (page.parent / path).exists():
            broken.append(target)
    return broken


def tracked_markdown():
    out = subprocess.run(["git", "ls-files", "-z", "*.md"], check=True, capture_output=True).stdout
    # A tracked file deleted in the working tree is still listed; there's nothing to check in it.
    return [name for name in out.decode().split("\0") if name and Path(name).exists()]


def main(argv):
    failures = 0
    for name in argv or tracked_markdown():
        for target in broken_links(Path(name)):
            print(f"{name}: broken link {target}")
            failures += 1
    if failures:
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
