#!/usr/bin/env python3
"""Decide which check areas a change touches.

Reads changed paths and prints one `area=true|false` line per area, then `kotlin_modules=` with
the Gradle modules to check (space separated), the format GitHub Actions expects in
$GITHUB_OUTPUT. Rules and their reasons: docs/workflow/ci.md, "How affected is decided". When a
path matches no rule, everything runs: testing too much is cheaper than a red main.

Usage:
  scripts/affected.py            changes vs origin/main, plus uncommitted and untracked files
  scripts/affected.py --ci       changes vs origin/main only (committed)
  scripts/affected.py --all      every area
  scripts/affected.py PATH...    the given paths
"""

import argparse
import fnmatch
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

ALL_AREAS = ("docs", "kotlin", "kotlin_full", "ios", "tokens")

# Runs whenever any Kotlin module is selected: it checks rules across modules.
ARCHITECTURE_MODULE = ":architecture"
# The only module that compiles the generated tokens.
TOKEN_CONSUMER_MODULE = ":android:app"

# Layout (ADRs 0014 and 0017): one Gradle build at the root with shared Kotlin Multiplatform
# modules in shared/, the Compose app in android/, the architecture tests in architecture/, the
# SwiftUI app in ios/, and the design tokens that generate both themes in design/.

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


@dataclass(frozen=True)
class ModuleGraph:
    dirs: dict  # Gradle path -> project directory relative to the repo root
    deps: dict  # Gradle path -> Gradle paths it depends on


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
        elif path.startswith("design/"):
            # Tokens generate both themes, so both builds run, and the generated files are checked.
            areas.update(kotlin=True, ios=True, tokens=True)
        elif path.startswith("shared/"):
            # Shared code compiles into the iOS framework, so the iOS build runs too (ADR 0006).
            areas.update(kotlin=True, ios=True)
        elif path.startswith(("android/", "architecture/")):
            areas["kotlin"] = True
        elif path.startswith("ios/"):
            areas["ios"] = True
        else:
            return dict.fromkeys(ALL_AREAS, True)
    return areas


def strip_comments(text):
    """Removes `//` and `/* */` comments but keeps string literals, which can contain `//` (URLs)."""
    return re.sub(r'("(?:[^"\\\n]|\\.)*")|//[^\n]*|/\*.*?\*/', lambda match: match.group(1) or "", text, flags=re.S)


def parse_includes(settings_text):
    """Gradle paths from the `include(...)` calls of a settings.gradle.kts."""
    code = strip_comments(settings_text)
    return [path for call in re.findall(r"include\(([^)]*)\)", code) for path in re.findall(r'"(:[^"]+)"', call)]


def parse_project_deps(build_script_text):
    """Gradle paths named by `project(":...")` in a build script, ignoring comments."""
    code = strip_comments(build_script_text)
    return set(re.findall(r'project\("(:[^"]+)"\)', code))


def load_graph(root):
    root = Path(root)
    modules = parse_includes((root / "settings.gradle.kts").read_text())
    dirs = {module: module[1:].replace(":", "/") for module in modules}
    deps = {}
    for module, directory in dirs.items():
        script = root / directory / "build.gradle.kts"
        deps[module] = parse_project_deps(script.read_text()) if script.is_file() else set()
    return ModuleGraph(dirs, deps)


def owning_module(path, graph):
    """The module whose directory is the longest prefix of `path`, if any."""
    owners = [m for m, d in graph.dirs.items() if path == d or path.startswith(d + "/")]
    return max(owners, key=lambda m: len(graph.dirs[m]), default=None)


def kotlin_modules(paths, graph, run_all=False):
    """Gradle modules to check for `paths`: each changed module plus everything that depends on it.

    A change that selects Kotlin but belongs to no module (build config, test vectors, an unknown
    folder) selects every module.
    """
    everything = sorted(graph.dirs)
    if run_all:
        return everything
    selected = set()
    for path in paths:
        if matches(path, GLOBAL_FALLBACK):
            return everything
        areas = select([path])
        if not areas["kotlin"]:
            continue
        module = TOKEN_CONSUMER_MODULE if path.startswith("design/") else owning_module(path, graph)
        if module is None or areas["kotlin_full"]:
            return everything
        selected.add(module)
    if not selected:
        return []
    grew = True
    while grew:
        dependents = {m for m, deps in graph.deps.items() if deps & selected}
        grew = not dependents <= selected
        selected |= dependents
    return sorted(selected | {ARCHITECTURE_MODULE})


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
    graph = load_graph(Path(__file__).resolve().parent.parent)
    print(f"kotlin_modules={' '.join(kotlin_modules(paths, graph, run_all=args.all))}")


if __name__ == "__main__":
    main(sys.argv[1:])
