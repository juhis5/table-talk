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
            ios) just check-ios ;;
        esac
    done <<< "$areas"
    just check-scripts

# Markdown links resolve.
check-docs:
    @python3 scripts/check_links.py && echo "docs: ok"

# Tests for the helper scripts in scripts/.
check-scripts:
    #!/usr/bin/env bash
    set -euo pipefail
    if out="$(python3 -m unittest discover -s scripts/tests -q 2>&1)"; then
        echo "scripts: ok"
    else
        echo "$out"; echo "scripts: failed"; exit 1
    fi

# Shared Kotlin modules and the Android app on the JVM. --all checks every module.
check-kotlin *flags:
    #!/usr/bin/env bash
    set -euo pipefail
    if [ ! -f settings.gradle.kts ]; then echo "kotlin: skipped, no Gradle build yet"; exit 0; fi
    echo "kotlin: no checks wired yet"

# Builds the shared iOS framework and the SwiftUI app. Needs macOS and Xcode.
check-ios:
    #!/usr/bin/env bash
    set -euo pipefail
    if [ "$(uname)" != Darwin ]; then
        echo "ios: skipped, needs macOS (CI runs it on macos-latest)"; exit 0
    fi
    if [ ! -d ios ]; then echo "ios: skipped, no ios/ yet"; exit 0; fi
    echo "ios: no checks wired yet"
