"""Claude Code hooks for this repo, registered in .claude/settings.json.

    guard-bash   PreToolUse on Bash: blocks pushing tags and creating GitHub releases (ADR 0016).
    review-bash  PreToolUse on Bash in the reviewer agent: lets only read-only commands through.
    guard-edit   PreToolUse on file edits: blocks edits to lint configs, baselines and generated files.
    format       PostToolUse on file edits: formats the edited Kotlin or Swift file.
    stop         Stop, and SubagentStop for implementers: runs `just check` when there is unpushed
                 work, and keeps the agent going if it fails.

Each reads the hook's JSON on stdin. Exit 2 blocks the action (or the stop) and shows stderr to Claude.
These are client-side guards: a script or a raw API call can get around them.
"""

import fnmatch
import json
import os
import re
import shlex
import shutil
import subprocess
import sys

BLOCK = 2

# Changing a lint rule is an owner gate (docs/AI-WORKFLOW.md), and generated files come from a command.
PROTECTED_PATHS = {
    "config/detekt/*": "holds the detekt rules",
    ".editorconfig": "holds the ktlint rules",
    "ios/.swiftlint.yml": "holds the SwiftLint rules",
    "ios/.swift-format": "holds the swift-format rules",
    ".codacy.yaml": "holds the Codacy setup",
    "*baseline*": "is a lint baseline",
    "design/generated/*": "is generated from design/tokens.json by `just tokens`",
}

SHELLS = {"bash", "sh", "zsh"}
WRAPPERS = {"env", "command", "time", "nice", "nohup", "sudo", "exec"}
# Wrapper options that take the next word, such as `env -u NAME` or `nice -n 5`.
WRAPPER_OPTIONS_WITH_VALUE = {"-u", "--unset", "-C", "--chdir", "-n", "-g", "-p"}
# Newline is punctuation too, so each line of a multi-line command is a command of its own.
PUNCTUATION = "();<>|&\n"
SEPARATOR_CHARS = set("&|;()\n")
GIT_OPTIONS_WITH_VALUE = {"-C", "-c", "--git-dir", "--work-tree", "--namespace"}
PUSH_OPTIONS_WITH_VALUE = {"-o", "--push-option", "--repo", "--receive-pack", "--exec"}
GH_OPTIONS_WITH_VALUE = {"-R", "--repo"}
PUSH_TAG_FLAGS = {"--tags", "--follow-tags", "--mirror"}
TAG_NAME = re.compile(r"^v\d")
SUBSTITUTION = re.compile(r"`([^`]*)`|\$\(([^()]*)\)")


def commands_in(command_line):
    """The simple commands in a shell line, as token lists, including those inside `bash -c`."""
    lexer = shlex.shlex(command_line, posix=True, punctuation_chars=PUNCTUATION)
    lexer.whitespace = " \t\r"
    lexer.whitespace_split = True
    try:
        tokens = list(lexer)
    except ValueError:
        # Unbalanced quotes: fall back to plain splitting rather than letting the command through.
        tokens = command_line.split()
    commands, current = [], []
    for token in tokens:
        if set(token) <= SEPARATOR_CHARS:
            if current:
                commands.append(current)
            current = []
        else:
            current.append(token)
    if current:
        commands.append(current)

    # Commands inside `...` and $(...) run too.
    found = [inner for match in SUBSTITUTION.finditer(command_line) for inner in commands_in(match.group(1) or match.group(2) or "")]
    for words in commands:
        # FOO=bar and wrappers such as `env` or `time` before the command
        words, embedded = strip_wrappers(words)
        for line in embedded:
            found.extend(commands_in(line))
        if len(words) >= 3 and os.path.basename(words[0]) in SHELLS and words[1] == "-c":
            found.extend(commands_in(words[2]))
        elif words:
            found.append(words)
    return found


def split_string(words):
    """The command string and the words after it when words[0] is env's -S option, in any of its
    spellings (`-S CMD`, `-SCMD`, `-iS CMD`, `--split-string=CMD`, `--split CMD`), otherwise None."""
    first = words[0]
    if first.startswith("--"):
        name, has_value, value = first.partition("=")
        # getopt_long takes any unambiguous prefix, and only --split-string starts with --s.
        if len(name) < 3 or not "--split-string".startswith(name):
            return None
        return (value, words[1:]) if has_value else ((words[1:2] or [""])[0], words[2:])
    # getopt reads a cluster left to right, and an option that takes a value (-a, -C, -u) uses the
    # rest of the word, so an S after one of those is part of its value.
    for index, letter in enumerate(first[1:], start=1):
        if letter == "S":
            attached = first[index + 1 :]
            return (attached, words[1:]) if attached else ((words[1:2] or [""])[0], words[2:])
        if letter in "aCu":
            return None
    return None


def strip_wrappers(words):
    """The command after FOO=bar assignments and wrappers such as `env -u NAME`, and any command
    lines a wrapper runs from an option (`env -S`)."""
    embedded = []
    while words:
        if "=" in words[0] and not words[0].startswith("-"):
            words = words[1:]
        elif os.path.basename(words[0]) in WRAPPERS:
            words = words[1:]
            while words and words[0].startswith("-"):
                split = split_string(words)
                if split is not None:
                    operand, trailing = split
                    # env runs the split string with the remaining words appended, as one command.
                    embedded.append(f"{operand} {shlex.join(trailing)}".strip())
                    return [], embedded
                words = words[2:] if words[0] in WRAPPER_OPTIONS_WITH_VALUE else words[1:]
        else:
            return words, embedded
    return words, embedded


def git_subcommand(words):
    """The git subcommand and its arguments, skipping git's own options such as -C <path>."""
    i = 1
    while i < len(words) and words[i].startswith("-"):
        i += 2 if words[i] in GIT_OPTIONS_WITH_VALUE else 1
    return (words[i], words[i + 1 :]) if i < len(words) else (None, [])


def is_local_tag(name):
    """True when name is a tag in the current repository, so `git push origin <name>` pushes it."""
    result = subprocess.run(["git", "show-ref", "--verify", "--quiet", f"refs/tags/{name}"], capture_output=True, check=False)
    return result.returncode == 0


def pushes_a_tag(args, is_tag=is_local_tag):
    """True when `git push <args>` would push or delete a tag."""
    positional = []
    remote_from_option = False
    i = 0
    while i < len(args):
        arg = args[i]
        if arg in PUSH_TAG_FLAGS:
            return True
        if arg == "--repo" or arg.startswith("--repo="):
            remote_from_option = True
        if arg in PUSH_OPTIONS_WITH_VALUE:
            i += 2
            continue
        if not arg.startswith("-"):
            positional.append(arg)
        i += 1
    # The first positional is the remote, unless --repo named it.
    refspecs = positional if remote_from_option else positional[1:]
    if "tag" in refspecs:
        return True
    for refspec in refspecs:
        for side in refspec.lstrip("+").split(":"):
            if side.startswith("refs/tags/") or TAG_NAME.match(side):
                return True
            if side and not side.startswith("refs/") and is_tag(side):
                return True
    return False


def creates_a_release(words):
    """True for `gh release create`, also after gh's own -R <repo>."""
    plain, i = [], 1
    while i < len(words):
        if words[i] in GH_OPTIONS_WITH_VALUE:
            i += 2
            continue
        if not words[i].startswith("-"):
            plain.append(words[i])
        i += 1
    return plain[:2] == ["release", "create"]


def bash_block_reason(command_line):
    """Why the command must not run, or None."""
    for words in commands_in(command_line):
        program = os.path.basename(words[0])
        if program == "git":
            subcommand, args = git_subcommand(words)
            if subcommand == "push" and pushes_a_tag(args):
                return "pushing a tag"
        elif program == "gh" and creates_a_release(words):
            return "creating a GitHub release"
    return None


READ_ONLY_GIT = {"diff", "log", "show", "status", "rev-parse", "merge-base", "ls-files", "blame"}
READ_ONLY_PROGRAMS = {"cat", "head", "tail", "wc", "ls", "grep", "rg", "diff", "pwd", "echo"}
# Options that make an otherwise read-only command write a file.
WRITING_OPTIONS = ("--output",)


def is_read_only(command_line):
    """True when every command in the line only reads: git's read commands, cat and the like."""
    # Substitutions and redirections can hide a write, so the reviewer goes without them.
    if "`" in command_line or "$(" in command_line or ">" in command_line:
        return False
    # Git config from the command line or the environment can run a helper, such as diff.external.
    if "GIT_" in command_line or "--config-env" in command_line:
        return False
    commands = commands_in(command_line)
    if not commands:
        return False
    for words in commands:
        program = os.path.basename(words[0])
        if any(word.startswith(WRITING_OPTIONS) for word in words[1:]):
            return False
        if program == "git":
            # -c anywhere, since a global option's value can look like a subcommand.
            if "-c" in words or git_subcommand(words)[0] not in READ_ONLY_GIT:
                return False
        elif program not in READ_ONLY_PROGRAMS:
            return False
    return True


def edit_block_reason(path, root):
    """Why the file at path must not be edited, or None. Paths outside the repo are not ours to guard."""
    relative = os.path.relpath(os.path.realpath(path), os.path.realpath(root))
    if relative.startswith(".."):
        return None
    relative = relative.replace(os.sep, "/")
    for pattern, what in PROTECTED_PATHS.items():
        target = os.path.basename(relative) if "/" not in pattern else relative
        if fnmatch.fnmatch(target, pattern):
            return f"{relative} {what}"
    return None


def formatter_for(relative, root):
    """The command that formats the file in place, matching the pre-commit hook, or None."""
    if relative.endswith(".swift") and relative.startswith("ios/"):
        return ["swift", "format", "format", "--in-place", "--configuration", "ios/.swift-format", relative]
    if relative.endswith((".kt", ".kts")):
        return ["./gradlew", "-q", "spotlessApply", f"-PspotlessIdeHook={os.path.join(root, relative)}"]
    return None


def edited_path(payload):
    tool_input = payload.get("tool_input", {})
    return tool_input.get("file_path") or tool_input.get("notebook_path")


def repo_root(path):
    """The top of the git checkout or worktree holding path, or None outside one."""
    directory = path if os.path.isdir(path) else os.path.dirname(path)
    while directory and not os.path.isdir(directory):
        directory = os.path.dirname(directory)  # a new file in a new folder
    return git(directory or ".", "rev-parse", "--show-toplevel")


def guard_bash(payload):
    reason = bash_block_reason(payload.get("tool_input", {}).get("command", ""))
    if reason is None:
        return 0
    print(
        f"Blocked: {reason}. Only the owner creates release tags and GitHub releases (ADR 0016). "
        "For a finished milestone, write the release notes and device-test steps in a needs-owner "
        "Linear issue instead.",
        file=sys.stderr,
    )
    return BLOCK


def review_bash(payload):
    if is_read_only(payload.get("tool_input", {}).get("command", "")):
        return 0
    print(
        "Blocked: the reviewer is read-only. Use git diff, log, show or status, or cat, grep and "
        "the like, without substitutions, redirections or output options.",
        file=sys.stderr,
    )
    return BLOCK


def guard_edit(payload):
    path = edited_path(payload)
    root = path and repo_root(os.path.abspath(path))
    reason = root and edit_block_reason(path, root)
    if not reason:
        return 0
    print(
        f"Blocked: {reason}. Lint configs and baselines change only with the owner's yes "
        "(docs/AI-WORKFLOW.md, human gates), so ask the owner instead. Generated files change "
        "through the command that generates them. Never edit this file another way to get around "
        "this hook.",
        file=sys.stderr,
    )
    return BLOCK


def format_edited(payload):
    path = edited_path(payload)
    root = path and repo_root(os.path.abspath(path))
    if not root:
        return 0
    relative = os.path.relpath(os.path.realpath(path), os.path.realpath(root))
    command = formatter_for(relative.replace(os.sep, "/"), os.path.realpath(root))
    if command is None or relative.startswith("..") or not os.path.exists(path):
        return 0
    if shutil.which(command[0]) is None and not command[0].startswith("./"):
        return 0  # the toolchain isn't installed here; the pre-commit hook formats it later
    result = subprocess.run(command, cwd=root, capture_output=True, text=True, check=False)
    if result.returncode == 0:
        return 0
    print(f"Formatting {relative} failed; fix the file:\n{(result.stderr or result.stdout)[-2000:]}", file=sys.stderr)
    return BLOCK


def git(root, *args):
    result = subprocess.run(["git", *args], cwd=root, capture_output=True, text=True, check=False)
    return result.stdout.strip() if result.returncode == 0 else None


def has_unpushed_work(root):
    """True when the working tree has changes, or HEAD has commits its upstream (or main) lacks."""
    if git(root, "status", "--porcelain"):
        return True
    upstream = "@{u}" if git(root, "rev-parse", "--verify", "--quiet", "@{u}") else "origin/main"
    ahead = git(root, "rev-list", "--count", f"{upstream}..HEAD")
    return ahead not in (None, "0")


def should_check_on_stop(payload, root):
    """Whether this stop runs `just check`: only with unpushed work, and for subagents only implementers."""
    # Claude is already continuing because of this hook: let it stop, or a red check loops forever.
    if payload.get("stop_hook_active") or root is None:
        return False
    # The reviewer and researcher don't change files, so the lead's unfinished work isn't theirs to fix.
    if payload.get("hook_event_name") == "SubagentStop" and not str(payload.get("agent_type", "")).startswith(
        "implementer"
    ):
        return False
    return has_unpushed_work(root)


def stop(payload):
    root = repo_root(payload.get("cwd") or os.environ.get("CLAUDE_PROJECT_DIR") or os.getcwd())
    if not should_check_on_stop(payload, root):
        return 0
    if shutil.which("just") is None:
        print("stop hook: just is not installed, so `just check` didn't run", file=sys.stderr)
        return 0
    result = subprocess.run(["just", "check"], cwd=root, capture_output=True, text=True, check=False)
    if result.returncode == 0:
        return 0
    tail = "\n".join((result.stdout + result.stderr).splitlines()[-60:])
    print(f"`just check` failed on your unpushed work. Fix it before you stop:\n{tail}", file=sys.stderr)
    return BLOCK


HOOKS = {
    "guard-bash": guard_bash,
    "review-bash": review_bash,
    "guard-edit": guard_edit,
    "format": format_edited,
    "stop": stop,
}


def main():
    if len(sys.argv) != 2 or sys.argv[1] not in HOOKS:
        sys.exit(f"usage: agent_hooks.py {{{','.join(HOOKS)}}} < hook-input.json")
    sys.exit(HOOKS[sys.argv[1]](json.load(sys.stdin)))


if __name__ == "__main__":
    main()
