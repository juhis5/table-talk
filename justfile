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
    modules="$(sed -n 's/^kotlin_modules=//p' <<< "$areas")"
    while IFS='=' read -r area selected; do
        case "$area" in kotlin_full | kotlin_modules) continue ;; esac
        if [ "$selected" != true ]; then echo "$area: not affected"; continue; fi
        case "$area" in
            docs) just check-docs ;;
            tokens) just check-tokens ;;
            kotlin)
                if [ "$kotlin_full" = true ]; then just check-kotlin --all
                else just check-kotlin $modules; fi ;;
            ios)
                if [ "$(uname)" = Darwin ]; then just check-ios
                else just check-swift; echo "ios: build and tests need macOS (CI runs them)"; fi ;;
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

# Shared Kotlin modules and the Android app on the JVM: format, lint, tests, coverage, snapshots and
# architecture rules. Pass Gradle module paths (":shared:roster") to check just those; --all checks
# every module and adds mutation testing (Pitest), as the release tier does.
check-kotlin *modules:
    #!/usr/bin/env bash
    set -euo pipefail
    modules=({{ modules }})
    if [ ${#modules[@]} -eq 0 ]; then echo "kotlin: no modules given; pass module paths or --all"; exit 1; fi
    if [ "${modules[0]}" = --all ]; then
        ./gradlew check pitest
    else
        # The root project holds the module-graph rules.
        ./gradlew :check "${modules[@]/%/:check}"
    fi
    echo "kotlin: ok"

# Formats the Kotlin sources, Gradle scripts and Swift sources.
fix:
    ./gradlew spotlessApply
    swift format format --in-place --recursive --configuration ios/.swift-format ios

# Regenerates design/generated (Kotlin and Swift themes) from design/tokens.json.
tokens:
    #!/usr/bin/env bash
    set -euo pipefail
    # npm ci wipes node_modules, so only run it when they are missing or older than the lockfile.
    if [ ! -d design/node_modules ] || [ design/package-lock.json -nt design/node_modules/.package-lock.json ]; then
        npm ci --prefix design --no-audit --no-fund
    fi
    # Cleared first, so a stray or hand-added file fails the check instead of lingering.
    rm -rf design/generated
    npm run --prefix design --silent build

# The checked-in design/generated files match what tokens.json generates.
check-tokens:
    #!/usr/bin/env bash
    set -euo pipefail
    before="$(mktemp -d)"
    trap 'rm -rf "$before"' EXIT
    cp -R design/generated/. "$before"
    just tokens
    if ! diff -r "$before" design/generated > /dev/null; then
        echo "tokens: design/generated is out of date with design/tokens.json."
        echo "        Never edit design/generated by hand. It has been regenerated: review and commit it."
        diff -r "$before" design/generated || true
        exit 1
    fi
    echo "tokens: ok"

# SwiftLint and swift-format on the iOS app. Runs on Linux too (cloud sessions) and on macOS.
check-swift:
    swiftlint lint --strict --quiet --config ios/.swiftlint.yml ios
    swift format lint --strict --recursive --configuration ios/.swift-format ios
    @echo "swift: ok"

# Generates ios/TableTalk.xcodeproj from ios/project.yml with XcodeGen. Needs macOS.
ios-project:
    xcodegen generate --quiet --spec ios/project.yml

# The iOS version the committed snapshots were recorded on. Snapshots compare pixels, so a new
# version means re-recording them; CI also pins the Xcode that ships this runtime.
ios_snapshot_runtime := "26.5"

# Lints the SwiftUI app, runs the shared code's iOS tests, then builds the app and runs its tests
# (snapshots included) on an iPhone simulator. Needs macOS and Xcode, so it fails on Linux.
check-ios:
    #!/usr/bin/env bash
    set -euo pipefail
    if [ "$(uname)" != Darwin ]; then echo "ios: needs macOS and Xcode"; exit 1; fi
    just check-swift
    ./gradlew :shared:diagnostics:iosSimulatorArm64Test :shared:roster:iosSimulatorArm64Test :shared:table:iosSimulatorArm64Test :shared:protocol:iosSimulatorArm64Test :shared:jitter:iosSimulatorArm64Test :shared:audio:iosSimulatorArm64Test :shared:transport:iosSimulatorArm64Test :shared:session:iosSimulatorArm64Test
    xcodebuild -version
    just ios-project
    # The Swift package versions are pinned like a lockfile: CI resolves them only when the file
    # is missing, then fails so the new file gets reviewed and committed.
    resolved=ios/TableTalk.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved
    if [ ! -f "$resolved" ]; then
        xcodebuild -resolvePackageDependencies -quiet -project ios/TableTalk.xcodeproj -scheme TableTalk
        echo "ios: resolved Swift packages into $resolved; review and commit it"; exit 1
    fi
    udid="$(xcrun simctl list devices available --json | python3 scripts/ios_simulator.py {{ios_snapshot_runtime}})"
    xcodebuild test -quiet -project ios/TableTalk.xcodeproj -scheme TableTalk \
        -disableAutomaticPackageResolution -destination "platform=iOS Simulator,id=$udid"
    echo "ios: ok"
