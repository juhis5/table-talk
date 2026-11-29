# One entry point for every check (ADR 0012). Agents, git hooks and CI call these recipes.
#   just check          areas this change touches (vs origin/main, plus uncommitted work)
#   just check --all    every area, as CI does on every push to main

set shell := ["bash", "-euo", "pipefail", "-c"]

default:
    @just --list

# Run the checks for the areas this change touches; pass --all for everything.
check *flags:
    #!/usr/bin/env bash
    set -euo pipefail
    # Captured first: a failure inside a process substitution wouldn't stop the script.
    areas="$(python3 scripts/affected.py {{ flags }})"
    kotlin_full=false
    grep -qx 'kotlin_full=true' <<< "$areas" && kotlin_full=true
    while IFS='=' read -r area selected; do
        [ "$area" = kotlin_full ] && continue
        if [ "$selected" != true ]; then echo "$area: not affected"; continue; fi
        case "$area" in
            docs) just check-docs ;;
            kotlin) if [ "$kotlin_full" = true ]; then just check-kotlin --all; else just check-kotlin; fi ;;
            ios)
                if [ "$(uname)" = Darwin ]; then just check-ios
                else echo "ios: affected, but needs macOS (CI runs it on macos-latest)"; fi ;;
        esac
    done <<< "$areas"
    just check-scripts
    # Advisory until the owner makes Codacy blocking (ADR 0020), so its result doesn't fail check.
    codacy_status=0; just codacy || codacy_status=$?
    case "$codacy_status" in
        0) ;;
        1) echo "codacy: findings above (advisory)" ;;
        *) echo "codacy: tool error, exit $codacy_status (advisory)" ;;
    esac

# Markdown links resolve.
check-docs:
    @python3 scripts/check_links.py && echo "docs: ok"

# Tests for the helper scripts in scripts/.
check-scripts:
    #!/usr/bin/env bash
    set -euo pipefail
    if out="$(python3 -m unittest discover -s scripts/tests -t scripts -q 2>&1)"; then
        echo "scripts: ok"
    else
        echo "$out"; echo "scripts: failed"; exit 1
    fi

# Codacy's local analysis of files changed vs main, with the repo's Codacy cloud patterns (ADR 0020).
codacy:
    #!/usr/bin/env bash
    set -euo pipefail
    if ! command -v codacy-analysis >/dev/null; then echo "codacy: skipped, codacy-analysis not installed"; exit 0; fi
    # Patterns are fetched from codacy.com, not committed; a cached copy is used when that fails.
    if [ -n "${CODACY_API_TOKEN:-}" ] && [ -f .codacy/codacy.config.json ]; then
        codacy-analysis update-config --reset --no-update-notifier >/dev/null ||
            echo "codacy: could not refresh patterns, using the cached copy"
    elif [ -n "${CODACY_API_TOKEN:-}" ]; then
        codacy-analysis init --remote gh juhis5 table-talk >/dev/null
    elif [ -f .codacy/codacy.config.json ]; then
        echo "codacy: CODACY_API_TOKEN unset, using cached patterns"
    else
        echo "codacy: skipped, set CODACY_API_TOKEN to fetch the repo's patterns"; exit 0
    fi
    codacy-analysis analyze --diff origin/main --install-dependencies --no-update-notifier

# Shared Kotlin modules and the Android app on the JVM. --all checks every module.
check-kotlin *flags:
    #!/usr/bin/env bash
    set -euo pipefail
    if [ ! -f settings.gradle.kts ]; then echo "kotlin: skipped, no Gradle build yet"; exit 0; fi
    # Fail closed: a Gradle build that nothing checks must not pass (TAB-10 wires the checks).
    echo "kotlin: a Gradle build exists but no checks are wired"; exit 1

# Builds the shared iOS framework and the SwiftUI app. Needs macOS and Xcode, so it fails on Linux.
check-ios:
    #!/usr/bin/env bash
    set -euo pipefail
    if [ "$(uname)" != Darwin ]; then echo "ios: needs macOS and Xcode"; exit 1; fi
    if [ ! -d ios ]; then echo "ios: skipped, no ios/ yet"; exit 0; fi
    # Fail closed: an app that nothing checks must not pass (TAB-11 wires the checks).
    echo "ios: ios/ exists but no checks are wired"; exit 1
