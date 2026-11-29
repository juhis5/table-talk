#!/usr/bin/env python3
"""Decide which check areas a change touches.

Reads changed paths and prints one `area=true|false` line per area, the format GitHub Actions
expects in $GITHUB_OUTPUT. Rules and their reasons: docs/workflow/ci.md, "How affected is
decided". When a path matches no rule, everything runs: testing too much is cheaper than a red
main.

Usage:
  scripts/affected.py            changes vs origin/main, plus uncommitted and untracked files
  scripts/affected.py --ci       changes vs origin/main only (committed)
  scripts/affected.py --all      every area
  scripts/affected.py PATH...    the given paths
"""

import argparse
import fnmatch
import subprocess
import sys

ALL_AREAS = ("docs", "kotlin", "kotlin_full", "ios")

# Layout (ADRs 0014 and 0017): one Gradle build at the root with shared Kotlin Multiplatform
# modules in shared/, the Compose app in android/, the SwiftUI app in ios/, and the design tokens
# that generate both themes in design/.

# Changes that can affect any check: run everything.
GLOBAL_FALLBACK = (
    ".github/workflows/*",
    ".github/actions/*",
    "justfile",
    "scripts/*",
    ".editorconfig",
    "lefthook.yml",
    ".java-version",
    ".xcode-version",
)

# Gradle build and tooling config: run every Kotlin module's checks and the iOS build, because
# module-level detection can't see what a build change affects, and it also builds the iOS framework.
# Build scripts under android/ are the exception: the app isn't part of the iOS framework.
KOTLIN_FALLBACK = (
    "build-logic/*",
    "*.gradle.kts",
    "gradle/*",
    "gradle.properties",
    "gradlew",
    "gradlew.bat",
    "config/*",
)

PROTOCOL = ("docs/test-vectors/*", "docs/PROTOCOL.md")
DOCS = ("*.md", "docs/*", ".claude/*", ".coderabbit.yaml", ".github/dependabot.yml",
        ".github/CODEOWNERS", ".github/pull_request_template.md", "LICENSE", ".gitignore")


def matches(path, patterns):
    # fnmatch's `*` also matches `/`, so "*.gradle.kts" covers nested build scripts.
    return any(fnmatch.fnmatchcase(path, pattern) for pattern in patterns)


def select(paths, run_all=False):
    areas = dict.fromkeys(ALL_AREAS, run_all)
    for path in paths:
        if matches(path, GLOBAL_FALLBACK):
            return dict.fromkeys(ALL_AREAS, True)
        if matches(path, PROTOCOL):
            # The protocol suites run on the JVM and in the iOS framework build.
            areas.update(docs=True, kotlin=True, ios=True)
        elif matches(path, KOTLIN_FALLBACK):
            # The Android app isn't part of the iOS framework, so its build scripts skip iOS.
            areas.update(kotlin=True, kotlin_full=True)
            if not path.startswith("android/"):
                areas["ios"] = True
        elif matches(path, DOCS):
            # Before the platform folders, so markdown anywhere gets the docs checks.
            areas["docs"] = True
        elif path.startswith(("shared/", "design/")):
            # Shared code compiles into the iOS framework, and tokens generate both themes, so the
            # iOS build runs too (ADR 0006).
            areas.update(kotlin=True, ios=True)
        elif path.startswith("android/"):
            areas["kotlin"] = True
        elif path.startswith("ios/"):
            areas["ios"] = True
        else:
            return dict.fromkeys(ALL_AREAS, True)
    return areas


def git_lines(*args):
    out = subprocess.run(["git", *args], check=True, capture_output=True, text=True).stdout
    return [line for line in out.splitlines() if line]


def changed_paths(include_working_tree):
    # --no-renames lists both sides of a move, so the module a file left is checked too.
    paths = git_lines("diff", "--no-renames", "--name-only", "origin/main...HEAD")
    if include_working_tree:
        paths += git_lines("diff", "--no-renames", "--name-only", "HEAD")
        paths += git_lines("ls-files", "--others", "--exclude-standard")
    return sorted(set(paths))


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--ci", action="store_true", help="committed changes only")
    parser.add_argument("--all", action="store_true", help="select every area")
    parser.add_argument("paths", nargs="*")
    args = parser.parse_args(argv)

    if args.all:
        paths = []
    elif args.paths:
        paths = args.paths
    else:
        paths = changed_paths(include_working_tree=not args.ci)
    for area, selected in select(paths, run_all=args.all).items():
        print(f"{area}={'true' if selected else 'false'}")


if __name__ == "__main__":
    main(sys.argv[1:])
