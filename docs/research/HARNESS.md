# Engineering harness research (Phase 1)

> History. The owner approved this research on 2026-11-29, and the plan has changed since. Current
> decisions are in [`docs/adr/`](../adr/README.md) and current work is in Linear (team TAB). Where
> they and this file disagree, they win.

Research for [`docs/HARNESS-BRIEF.md`](../HARNESS-BRIEF.md), done **2026-11-29** by the lead
(Opus) with four parallel researcher subagents (Sonnet): CI and GitHub, Swift/iOS tooling,
Kotlin/Android tooling, and Claude Code mechanics. For each area: options, comparison,
recommendation, and **where the rule is enforced** (Claude hook, git hook, CI).

This document is a proposal. Once the owner approves (or changes) it, the
choices become ADRs in `docs/adr/` and the setup becomes Linear issues in team TAB, written per
`docs/LINEAR-ISSUES.md` (README Phase 1, step 3).

## How to read the evidence

| Tag     | Meaning                                                                                        |
| ------- | ---------------------------------------------------------------------------------------------- |
| **[D]** | A researcher fetched and read the official page or release page on 2026-11-29.                 |
| **[S]** | Search-result summary, or a release page whose year had to be inferred. A lead, not a fact.    |
| **[U]** | Unverified: researcher background knowledge. Must be checked during setup before relying on it. |

Several researchers ran out of web-fetch budget, so some items are [S]/[U]. **Every version
number is re-checked when the setup issue that pins it is implemented** (pin, then record the
exact version in the ADR). Versions below are "latest stable seen on 2026-11-29".

---

## 0. Decisions the owner needs to make (summary)

These are the real forks. Everything else below has a clear recommendation.

| #   | Question                                     | Recommendation                                                                        | Why it matters                                                                                                                                         |
| --- | -------------------------------------------- | ------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| F1  | **GitHub plan for this private repo** (decided: public, see update below) | **Upgrade to GitHub Pro** (~$4/month [U])                                             | On GitHub Free, **private repos get no branch protection, no rulesets and no auto-merge** [D]. The whole `develop` auto-merge design depends on them. |
| F2  | **Where iOS app builds run in CI** (superseded: hosted macOS, see update below) | **Self-hosted runner on your Mac** for the macOS job; hosted macOS as fallback        | macOS minutes cost ~10× Linux. A typical month of iOS app PRs alone would use most of the free credit (§6.3).                                          |
| F3  | **External AI reviewer** (decided: CodeRabbit, enabled) | **CodeRabbit** (Free for a private repo; the public repo gets the Advanced plan at no cost) | $0 and no Actions minutes. On a private repo the free tier is summary-only (§6.7).                                                                     |
| F4  | **detekt 2.0 alpha vs stable**               | **detekt 2.0.0-alpha, pinned**                                                         | Stable detekt 1.23.8 (Feb 2025) can't parse Kotlin 2.4 well [D]; the alpha can, but may break on upgrade.                                              |
| F5  | **Reword hard requirement 1 to allow deferred diagnostics** | "Works with no internet; **optional, opt-in** crash/error reports are sent later, when the phone is back online" | Sentry needs the internet, and today's requirement 1 says no servers at all (§10). |
| F6  | **Owner approval on `main` releases**      | **Separate agent identity (GitHub App) before the first release PR**; until then 0 approvals and the owner merges | `docs/AI-WORKFLOW.md` requires 1 owner approval on `main`, but agents act as the owner, who can't approve their own PR (§6.6). Either set up the App or change that rule. |

Alternatives to F1: make the repo **public** (everything is free, including Actions minutes on
standard runners), or stay on Free and **merge by hand** (no auto-merge, CI is advisory only).

### Update 2026-11-29: owner chose F1 = make the repo public

This changes several recommendations below. Where this block and a later section disagree,
this block wins; the ADRs will record the final state. Superseded by it: the private-repo cost
model and $0 budget setting (§6.2, §6.4), the self-hosted runner (§6.5, the `ios-app` job in
§6.3), and the private-repo pricing column in §6.7.

- **CI cost:** standard GitHub-hosted runners, **including macOS**, are free for public repos
  [U, verify on the billing page]. The cost model in §6.2–6.4 then only matters as a speed
  budget, and the $0 guarantee holds without a spending limit.
- **F2 changes → hosted macOS, no self-hosted runner.** GitHub advises against self-hosted
  runners on public repos, because a fork PR could run code on the owner's Mac [U]. Keep the
  `ios-app` job on hosted `macos-latest`.
- **Fork PRs:** set "Require approval for all outside collaborators" for workflow runs, and never
  expose secrets (e.g. `SENTRY_AUTH_TOKEN`) to `pull_request` workflows from forks. The release
  tier that uploads symbols runs only on `develop` → `main` PRs from the same repo.
- **Branch protection, rulesets and auto-merge** are available for public repos on Free [D], so
  §6.6 applies as written. Merge queue is still unavailable for personal-account repos [D].
- **F3:** CodeRabbit is installed and reports the **Advanced plan** for this public repo at no
  cost, so reviews are line-by-line rather than summary-only.
- **Secret scanning and push protection** are free for public repos [U, verify] → enable both.
- **Licence:** a public repo with no `LICENSE` file is "all rights reserved": people can read it
  but not reuse it. Choosing an open-source licence later is possible; taking one back is not.


---

## 1. Folder structure and module boundaries

### Recommendation

```
ios/
  TableTalk.xcodeproj        thin app target only (UI shell, entitlements, Info.plist)
  App/                       SwiftUI app sources (synchronized folder)
  Packages/
    Core/                    pure Swift, NO Apple frameworks → builds/tests on Linux
      Sources/Protocol/      packet framing, versioning
      Sources/JitterBuffer/
      Sources/Mixer/
      Sources/Session/       session state machine
    Platform/                Apple-framework adapters → macOS only
      Sources/AudioIO/       AVAudioSession / AVAudioEngine wrapper
      Sources/Transport/     Network.framework UDP, Bonjour
      Sources/Codec/         libopus wrapper
    Features/
      Sources/TableFeature/  view models + SwiftUI views
android/
  build-logic/               convention plugins (included build)
  gradle/libs.versions.toml  version catalog
  app/                       thin app module
  core/protocol, core/jitterbuffer, core/mixer, core/session   pure Kotlin/JVM modules
  platform/audio, platform/transport, platform/codec          Android-dependent modules
  feature/table/             Compose UI + ViewModel
docs/test-vectors/           shared JSON/binary vectors, read by tests on both platforms
```

- **Dependency direction (both platforms):** `app → feature → session → {protocol, jitterbuffer,
  mixer}` and `feature → platform/*` via interfaces defined in core. **Core never imports a
  platform framework.** Platform adapters implement core interfaces (ports and adapters), so
  core logic is tested with fakes.
- **iOS: local Swift packages, not one big target.** The compiler enforces boundaries (a target
  can only import what `Package.swift` declares). Core packages build and test on Linux with
  Swift Testing [D], which keeps macOS CI minutes near zero.
- **Android: Gradle modules per layer**, configured through convention plugins in `build-logic/`
  and a version catalog. Pure core modules are `kotlin("jvm")` modules (no Android plugin), so the
  JVM refuses Android imports and tests run fast on Linux.

### The `.pbxproj` merge-conflict problem

| Option                                                    | Notes                                                                                                                                                                                                                                       |
| --------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Package-first + thin app target + synchronized folders** | Almost all code lives in packages (no project file churn). Xcode 16+ synchronized folders mean adding a file to `App/` doesn't edit the project file [U].                                                                                    |
| Xcode 27.2 JSON project format (`.xcproj`)                | Reported as new in Xcode 27.2 (Oct 2026): a merge-friendly JSON project file, default for new projects, open source spec [D per researcher, **very new — verify on the Mac**]. Requires Xcode 27+ for everyone, and third-party tool support is unknown. |
| XcodeGen 2.46                                             | Generates the project from YAML; actively maintained, supports synchronized folders [D]. One more tool.                                                                                                                                     |
| Tuist 4.x                                                 | Generation plus cache and selective testing; CLI now also runs on Linux [S]. Selective testing may need a Tuist account (free "Air" tier) [S]. Most powerful, most moving parts.                                                           |

**Recommendation:** package-first with a thin app target and synchronized folders. Try the JSON
project format when creating the skeleton, if Xcode 27.2 is on the Mac; otherwise plain
`.xcodeproj`. Add XcodeGen only if the project file still conflicts in practice. Tuist is not
worth a service dependency at this size.

### Naming

Types `UpperCamelCase`, one primary type per file named after it, test files `<Type>Tests`,
test functions describe behaviour (`dropsLatePacketsAfterPlayout`). Kotlin packages
`app.tabletalk.<layer>.<module>`. Enforced by SwiftLint / detekt naming rules plus Konsist.

---

## 2. Architecture rules (automated)

| Rule                                         | iOS enforcement                                                                                                                       | Android enforcement                                                                                                              |
| -------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| Layer dependencies                           | **`Package.swift` target dependencies** (compiler). Plus a small script over `swift package describe --type json` that asserts the allowed graph | **modules-graph-assert 2.9.1** [S] (allowed layer edges) + **dependency-analysis-gradle-plugin 3.21** [D] (unused/undeclared deps) |
| Core has no platform imports                 | Core builds on Linux (CI proves it); SwiftLint `custom_rules` regex banning `import AVFoundation\|Network\|UIKit\|SwiftUI` under `Packages/Core` [U] | Core modules are plain JVM modules (no Android SDK on the classpath)                                                             |
| Naming, package placement, no `*Impl` in core | SwiftLint custom rules                                                                                                                | **Konsist 0.17** [S], if it parses Kotlin 2.4 (it pins to recent Kotlin versions; verify first)                                  |
| Real-time audio thread: no allocation, locks, logging, `await` | Code review + `realtime-audio` skill; audio render callbacks live only in `AudioIO`, which has a SwiftLint rule banning `print`/`Logger`/`DispatchQueue`/`Task {` in files marked `// realtime` | Audio callbacks in C++ (Oboe) or a single Kotlin file, with a detekt custom rule / review checklist; same marker convention         |

- **Harmonize** (Swift architecture tests) is pre-1.0, no releases, Swift 6 support unconfirmed
  [D] → **not adopted**. The package graph does the heavy lifting.
- **ArchUnit** works on bytecode and handles Kotlin poorly [U] → not adopted.
- **Lightweight architecture** (becomes the `architecture` skill): ports and adapters, plain
  constructor injection (no DI framework at this size), state in `@Observable` view models
  (iOS) / `ViewModel` + `StateFlow` (Android), errors as typed results in core, platform APIs
  only behind core-defined protocols/interfaces.

---

## 3. Code style, formatting, linting, static analysis

### Swift

| Tool                     | Version seen                 | Linux | Decision                                                                                                                       |
| ------------------------ | ---------------------------- | ----- | ------------------------------------------------------------------------------------------------------------------------------ |
| Apple **swift-format**   | 604.0.0 (Sep 2026) [D]       | Yes [U] | **Formatter.** Tracks the toolchain (`swift format`), nothing extra to install [U].                                            |
| SwiftFormat (nicklockwood) | 0.64.5 [S]                 | [U]   | Alternative: more rules and autocorrect. Not both.                                                                             |
| **SwiftLint**            | 0.65.1 (Aug 2026) [D]        | Linux binary [D] | **Linter**, strict config, custom import rules. Analyzer rules (need compiler logs) only on macOS, release tier.                |
| **Periphery**            | 3.8.0 (Jul 2026) [D]         | SwiftPM projects only [D] | **Dead code**, on packages (Linux) in the affected tier; whole app on macOS in the release tier.                                |
| Compiler                 | Swift 6.4 / Xcode 27.2 [D]   | —     | Swift 6 language mode, **`.treatAllWarnings(as: .error)`** in every `Package.swift` (tools-version ≥ 6.2) [D]; `SWIFT_TREAT_WARNINGS_AS_ERRORS=YES` in the app target [D]. |

> Version conflict to resolve at setup: one researcher found Swift 6.3.3 as latest on Linux, the
> other found Swift 6.4 in the Xcode 27.2 release notes and 6.4.3 on swift.org/install. Use the
> Swift that ships with the Mac's Xcode, and the same version in the Linux CI container.

### Kotlin / Android

| Tool                           | Version seen                         | Decision                                                                                                         |
| ------------------------------ | ------------------------------------ | ---------------------------------------------------------------------------------------------------------------- |
| **Spotless** + **ktlint**      | Spotless 8.12.0 (Nov 2026) [D], ktlint 1.8.0 [S] | **Formatter.** One task formats Kotlin, `.kts`, Markdown, misc. ktfmt 0.65 is the zero-config alternative.        |
| **detekt**                     | 2.0.0-alpha.6 (Aug 2026) [D]         | **Static analysis**, complexity plugin enabled. See F4. Plus **compose-rules 0.6.6** [S].                          |
| Android Lint                   | with AGP 9.5                         | `warningsAsErrors = true`, `checkDependencies = true`; baseline only for inherited issues and must never grow.   |
| Kotlin compiler                | Kotlin 2.4.21 [D]                    | `allWarningsAsErrors = true` in the convention plugin.                                                           |
| PMD/CPD                        | —                                    | **Skip.** detekt covers smells; revisit CPD only if copy-paste shows up in review [U].                           |

### C/C++ (libopus, Oboe glue)

clang-format and clang-tidy on our own C/C++ only (never on vendored libopus sources).

### Docs and config

EditorConfig + **editorconfig-checker 4.0** [D], **yamllint 1.38** [S], markdown via **Spotless**
(flexmark) to avoid a Node dependency; markdownlint-cli2 only if Spotless proves too weak.

### Complexity limits (starting values; tune once with real code)

Function ≤ 60 lines, cyclomatic complexity ≤ 10, file ≤ 400 lines, ≤ 5 parameters, nesting ≤ 4.
SwiftLint (`function_body_length`, `cyclomatic_complexity`, `file_length`, `function_parameter_count`,
`nesting`) and detekt (`LongMethod`, `CyclomaticComplexMethod`, `LargeClass`, `LongParameterList`,
`NestedBlockDepth`) with identical numbers.

### Suppressions and baselines

Allowed only with an inline reason comment and the `approved-suppression` label on the PR. A CI
job diffs the PR for new `swiftlint:disable`, `@Suppress`, `// detekt:`, `tools:ignore` and baseline
file changes, and fails without the label. A Claude `PreToolUse` hook blocks agents from editing
lint configs and baselines at all (§7).

---

## 4. Testing

| Topic                    | iOS                                                                                          | Android                                                                                      |
| ------------------------ | -------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------- |
| Unit framework           | **Swift Testing** (bundled, runs on Linux [D]); XCTest only for UI/perf tests                 | **JUnit 6.1** via **android-junit-framework 2.0.2** [S] for JVM tests; **Kotest** assertions optional |
| Android framework fakes  | —                                                                                            | **Robolectric 4.18** [S] only where a JVM fake isn't enough; no emulator in CI               |
| Coverage                 | `swift test --enable-code-coverage` + llvm-cov on Core packages [U]                          | **Kover 0.9.11** [S] (JaCoCo integration is disabled under AGP 9 in android-junit-framework [S]) |
| Coverage gate            | **Core modules only, 90% line** to start                                                     | Same                                                                                         |
| Mutation testing         | **Muter** is macOS-only and Swift 6 support unconfirmed [D]; **release tier only**, Core packages, advisory until proven | **Pitest** via gradle-pitest-plugin 1.19 [S] on core JVM modules, **release tier only**. Kotlin support needs Arcmutate ($8+/user/month, free for open source) [D] — check whether plain Pitest is good enough first |
| UI tests                 | One XCUITest smoke flow later (Phase 3), not in Phase 1                                     | One Compose UI test on the JVM (Robolectric) for the start screen                            |

**Shared test vectors:** `docs/test-vectors/*.json` (inputs + expected outputs, binary payloads as
hex). Each platform has one parameterised test suite that loads every vector file; adding a
vector automatically tests both platforms. Touching `docs/test-vectors/` or `docs/PROTOCOL.md`
triggers both suites (§5).

**Keeping TDD honest with agents:**

1. Issues carry an explicit test list (`issue-writing` skill; issue template has a "Tests to write
   first" section).
2. **Test-count guard** (CI, every PR): count tests per module on the base and head; fail if any
   module's count drops. Also fail on deleted test files, new `.disabled`/`@Disabled`/`@Ignore`,
   and changed assertion lines in existing tests unless the PR has the `approved-test-change` label.
3. Mutation testing on core modules in the release tier catches assertion-free tests.

---

## 5. Build, dependencies, versions, and the `check` entry point

### One entry point: `just`

**just 1.58** [D] over make (argument handling, `--list`, no tab quirks) and over a bare shell
script (grows messy). Single static binary on macOS and Linux.

```
just check          affected-only (default): lint/format changed files, test affected modules
just check --all    everything, both platforms (release tier)
just fix            run formatters
just check-ios / just check-android / just check-docs    per-area entry points used by CI jobs
```

lefthook, Claude hooks and CI all call the same recipes, so "green locally" means "green in CI".

### Affected detection

`scripts/affected` (small, tested Python or Kotlin script) takes the changed paths and prints
the areas and modules to check. In CI the paths are `git diff --no-renames --name-only origin/develop...HEAD`;
locally they also include uncommitted and untracked files (`git diff --no-renames --name-only HEAD` plus
`git ls-files --others --exclude-standard`), so `just check` covers work that isn't committed yet. `--no-renames` makes a moved file list both
its old and new path, so the module it left is checked too; the script's tests include a
cross-module move:

1. **Path → area:** `ios/` → iOS, `android/` → Android, `docs/**/*.md` only → docs,
   `docs/test-vectors/**` or `docs/PROTOCOL.md` → protocol suites on **both** platforms.
2. **Module graph → tests:** Android via **Dropbox AffectedModuleDetector 0.6.2** (Gradle 9
   support since 0.6.0 [S]; configuration-cache behaviour to verify, script fallback if it
   fails). iOS via `swift package describe --type json` → changed targets + reverse dependencies.
3. **Conservative fallback to the full platform suite** when any of these change:
   `android/build-logic/**`, `*.gradle.kts`, `libs.versions.toml`, `gradle/wrapper/**`,
   `Package.swift`, `Package.resolved`, the Xcode project file, any lint/format config,
   `.github/workflows/**`, `justfile`, `scripts/affected*`, toolchain version files.
4. The script has its own table-driven tests (changed paths → expected jobs).

### Toolchain pinning

| Tool           | Version seen (2026-11-29)        | Pinned in                                                    |
| -------------- | -------------------------------- | ------------------------------------------------------------ |
| Xcode / Swift  | 27.2 / 6.4 [D]                   | `.xcode-version`, `ios/.swift-version`, CI container tag     |
| Kotlin         | 2.4.21 [D]                       | version catalog                                              |
| AGP            | 9.5.0 [D] (built-in Kotlin)      | version catalog                                              |
| Gradle         | 9.9.3 [D] (AGP 9.5 needs ≥ 9.6)  | wrapper                                                      |
| JDK            | 21 to run: Robolectric failed on JDK 17 for SDK 36 in CI (observed 2026-11-29). AGP's minimum JDK to run Gradle is 17 [D]. Bytecode targets 17, a choice of ours | `.java-version`, convention plugins |
| compile/target SDK | 36 (Play requirement since 2026-08-31) [D] | convention plugin                              |
| minSdk         | **29** (proposal)                | convention plugin                                            |
| iOS deployment target | **17.0** (proposal): SwiftUI's `@Observable` needs it | `ios/project.yml`                     |
| SwiftLint      | 0.65.1 [D]                       | `scripts/cloud-setup.sh`, CI ios job (with checksums)        |
| XcodeGen       | 2.47.0 [D] (owner's choice, 2026-11-30: generates the Xcode project, so no Mac step) | CI ios job (with checksum) |
| swift-snapshot-testing | 1.19.7 [D]               | `ios/project.yml`                                            |

minSdk 29 rather than 26: it keeps MediaCodec Opus encoding available as a fallback (API 29+ [D])
and costs very few devices in 2026. LocalOnlyHotspot works from API 26 [U]. Owner may override.

Gradle settings in the convention: configuration cache on (preferred mode in Gradle 9, not yet
default [D]), build cache on, parallel on.

### Dependencies and updates

SwiftPM + Gradle version catalog. **Dependabot** (supports Gradle version catalogs, SwiftPM and
GitHub Actions, built in, no third-party app [D]); weekly, grouped minor/patch updates. New
dependencies are `status:needs-owner`.

### libopus

| Platform | Choice                                                                                                                                                                                                                         |
| -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Both     | **libopus 1.6.1** (Jan 2026) [D], behind the shared `FrameEncoder` and `FrameDecoder` interfaces. Gradle fetches the release tarball and checks its sha256 (`OpusSource.kt` in `build-logic`), which replaced the git submodule planned here: a git checkout has no `configure` script.                                                                                                                  |
| iOS      | Built with `configure` and Xcode's clang, called from Kotlin through cinterop in `shared/audio`. Existing wrappers (sbooth/opus-binary-xcframework, msdrigg/swift-opus) have unclear licence or Opus version [D] — used as reference only. |
| Android  | NDK + CMake from the same source. MediaCodec's Opus encoder (API 29+) lacks frame-size and FEC control [D] → fallback only.                                                                                                     |
| Audio    | **Oboe 1.11** [S] on Android (still Google's recommended path; OpenSL ES deprecated [D]).                                                                                                                                       |

Prebuilt libopus per platform is cached in CI by the Gradle build cache.

---

## 6. Git and CI

### 6.1 Git conventions

- Conventional Commits, checked by **cocogitto 7.0** [S] (single binary, no Node) in a
  `commit-msg` hook and on the PR title in CI.
- Branches: `feature/<issue>-<slug>`, `fix/…`, `chore/…`, `release/…`.
- **lefthook 2.2** [D] (single Go binary; pre-commit needs Python, husky needs Node):
  - `pre-commit`: format check + lint on staged files only (seconds).
  - `commit-msg`: cocogitto.
  - `pre-push`: `just check` (affected tests).

### 6.2 GitHub plan facts that shape everything [D]

> Private-repo facts. For the public repo, see the update after §0: Actions on standard runners
> are free and branch protection is available on Free.

- **Actions billing is now a dollar credit:** Free $12/month, Pro $18/month. Linux 2-core
  $0.006/min, arm64 Linux $0.005/min, **macOS $0.062/min** (≈10× Linux). So Free ≈ 2,000 Linux or
  ≈ 190 macOS minutes; Pro ≈ 3,000 Linux or ≈ 290 macOS minutes.
- **$0 guarantee:** with no payment method on file, Actions stop when the credit runs out. With a
  card on file (needed for Pro), set an Actions budget of $0 with "stop usage" [U — confirm the
  exact setting during setup].
- **Self-hosted runners are free** (a planned $0.002/min platform fee was postponed with no new
  date) [D].
- Cache: 10 GB per repo [D]. Artifacts on Free: 500 MB shared with Packages [D].
- **Branch protection, rulesets and auto-merge are not available for private repos on Free** [D].
  **Merge queue is not available for personal-account repos at all** [D]. → decision F1.
- Events created with the workflow `GITHUB_TOKEN` don't trigger new workflow runs [D]. If an
  automated agent opens PRs from inside Actions, it needs a GitHub App token. **Not needed for
  the default plan**: the lead runs on the owner's Mac (or Claude Code on the web) and pushes as
  the owner, so CI triggers normally.

### 6.3 Workflow design

One workflow, `ci.yml`, on `pull_request` (types: opened, synchronize, reopened, ready_for_review, edited, labeled, unlabeled; `edited`
re-runs the PR-title check, `labeled`/`unlabeled` re-run the gate when an approval label such as
`approved-suppression` changes)
to `develop` and `main`:

```
changes  (Linux, ~10 s)   scripts/affected → outputs: docs, android, ios_core, ios_app, protocol, full
  ├─ hygiene     (Linux)  PR title (cocogitto), linked issue, suppression/test-weakening guard, gitleaks CLI
  ├─ docs        (Linux)  editorconfig-checker, yamllint, Spotless markdown              if docs
  ├─ android     (Linux)  spotlessCheck → detekt → lint → affected unit tests → Kover    if android|protocol
  ├─ ios-core    (Linux, swift container)  swift-format lint, SwiftLint, Periphery,
  │                                         swift test on affected Core packages        if ios_core|protocol
  ├─ ios-app     (macOS: hosted macos-latest)  xcodebuild build + Apple-framework tests  if ios_app
  └─ gate        (Linux, if: always())  re-actors/alls-green over all jobs  ← the ONLY required check
release tier (base = main): same jobs with full=true, plus release builds, mutation tests, full coverage,
                             Dependabot/licence audit
```

- **Gate pattern:** a skipped job counts as passing for a required check, but a workflow skipped
  by `on.paths` never reports and blocks forever [D]. So path filtering happens **inside** the
  workflow (the `changes` job), and only `gate` is required.
- `concurrency` is set **once at workflow level** (`group: ${{ github.workflow }}-${{ github.ref }}`,
  `cancel-in-progress: true`), never per job: a shared job-level group would make sibling jobs
  cancel each other and starve the `gate`. Every job has `timeout-minutes` and is skipped on
  draft PRs. Fail fast: format/lint steps run before builds.
- Caching: Gradle via `gradle/actions/setup-gradle` (dependencies, build cache, configuration
  cache) [U], SwiftPM `.build` keyed on `Package.resolved`, tool binaries keyed on version,
  prebuilt libopus from the Gradle build cache. A step prints cache hit/miss for the usage report.
- **"Branch must be up to date" is NOT required** on `develop`: without a merge queue every
  `develop` move would re-run CI on every open PR. The trade-off (rare semantic conflicts) is
  caught by the next PR's run and at the latest by the release PR's full run.
- **Usage report:** a monthly `workflow_dispatch`/scheduled job (Linux, < 1 min) reads the
  billing usage API and posts Linux vs macOS minutes per workflow to a pinned issue. This is the
  one scheduled job; it costs ~1 Linux minute per month.

### 6.4 Estimated cost per PR type (to be measured in Phase 1)

> Private-repo prices. On the public repo these runners cost $0; the minutes still matter as a
> speed budget.

| PR type                         | Jobs                                | Est. minutes        | Est. cost |
| ------------------------------- | ----------------------------------- | ------------------- | --------- |
| Docs only                       | changes, hygiene, docs, gate        | ~1 Linux            | $0.006    |
| Android only (warm cache)       | + android                           | ~6–10 Linux         | ~$0.05    |
| iOS core logic                  | + ios-core                          | ~4–6 Linux          | ~$0.03    |
| iOS app code, **hosted macOS**  | + ios-app                           | ~2 Linux + 8–12 macOS | ~$0.70  |
| iOS app code, **self-hosted**   | + ios-app                           | ~2 Linux            | ~$0.01    |
| Release PR (full, hosted macOS) | everything                          | ~20 Linux + ~25 macOS | ~$1.70  |

Example month (40 docs, 40 Android, 30 iOS core, 15 iOS app, 2 releases), from the table above:
docs $0.24 + Android $2.00 + iOS core $0.90 + iOS app $10.50 + releases $3.40 = **≈ $17 with
hosted macOS** (over the Free $12, most of Pro's $18). With a self-hosted Mac runner the iOS app
PRs drop to $0.15: **≈ $7 if release PRs still use hosted macOS, ≈ $3.50 if they also run on the
Mac** (~20 Linux minutes each). macOS is the whole budget question → decision F2.

### 6.5 Self-hosted runner on the owner's Mac (F2)

> Superseded: the repo is public, so the `ios-app` job runs on hosted macOS (see the update
> after §0). Kept for the record.

Pros: free, fast (warm DerivedData), same Xcode as local. Cons: the Mac must be on and awake for
iOS PRs to merge; a runner executes repo code with the owner's user rights. Mitigations [U]:
private repo only, never fork PRs; run under a dedicated non-admin macOS user (or an ephemeral
Tart VM); no personal keychain/SSH keys for that user; minimal `GITHUB_TOKEN` permissions; pin
third-party actions by SHA. Fallback: `runs-on` switches to hosted `macos-latest` via a repo
variable, so CI never depends on the Mac being up for anything but iOS app jobs.

### 6.6 Branch protection settings (requires F1 = Pro, or a public repo)

**`develop`** (ruleset): require PR; required status check `gate`; require conversation
resolution (so unanswered AI-review threads block merge); block force-push and deletion; allow
auto-merge (repo setting) with **squash only**; 0 approvals required.

**`main`** (ruleset): require PR; required check `gate`; conversation resolution; block
force-push and deletion. **Owner approval problem:** the lead acts with the owner's own GitHub
credentials, so release PRs are authored by the owner, and GitHub never lets an author approve
their own PR. A "1 approval" rule would make `main` unmergeable. Options:

1. **0 required approvals; the owner's merge is the approval.** Only the owner merges into
   `main`. Agents are kept away from it by a `PreToolUse` hook that inspects Bash commands and
   denies any merge whose base is `main`: `gh pr merge` (it looks up the PR's base), and
   `gh api` calls to the REST merge endpoint (`PUT …/pulls/{n}/merge`) or the GraphQL
   `mergePullRequest` / `enablePullRequestAutoMerge` mutations. There is **no** global
   `deny: Bash(gh pr merge*)` rule, because a deny rule can't be overridden by a hook and would
   also block the lead's `develop` auto-merge. Auto-merge is never enabled on `main`.
   **Residual risk:** this is a client-side guard plus loop rules, not server-side enforcement.
   Any request made with the owner's token by another route (a script, curl, an HTTP library)
   can still merge, and GitHub can't tell the agent from the owner. Acceptable while there is
   nothing to release (Phase 1), **not** a real owner-only gate.
2. **Separate agent identity (recommended before the first release PR, end of Phase 2):** agents
   use a GitHub App (or a machine-user account) to push and open PRs. Then the owner is a real
   second person, "1 approval from a code owner" (CODEOWNERS `* @juhis5`) works server-side,
   and the `main` ruleset can deny the App's merges. The `main` ruleset must also enable
   **"Dismiss stale pull request approvals when new commits are pushed"** (and "require approval
   of the most recent push"), so a commit the agent pushes after the owner's approval is never
   merged unreviewed. This is the only option that actually
   enforces the owner-only release gate in `docs/AI-WORKFLOW.md`. Costs: creating the App,
   handling its token in the loop on the Mac and in cloud sessions.

 "Only from `develop`/`hotfix/*`" can't be expressed as a ruleset condition [U] → a
`hygiene` step fails PRs to `main` from any other head branch.

Auto-merge is enabled per PR by the lead (`gh pr merge --auto --squash`) after its fresh-context
review is clean, using the owner's own credentials; no extra App needed.

### 6.7 External AI PR reviewer (F3)

> Researched for a private repo. Decided: CodeRabbit, now on the Advanced plan at no cost because
> the repo is public (see the update after §0).

| Option                         | Cost for a private repo                                                                          | Actions minutes | Verdict                                                   |
| ------------------------------ | ------------------------------------------------------------------------------------------------ | --------------- | --------------------------------------------------------- |
| **CodeRabbit Free**            | $0; private repos included; 1 PR review/hour/dev, **summary only**, no chat [D]                  | No              | **Start here.** Upgrade (~$24–30/month) only if worth it. |
| Greptile Starter               | $0 for 1 dev, 50 credits/month, 1 credit per review [D]; private-repo terms unclear              | No              | Fallback.                                                 |
| PR-Agent (self-hosted) + Gemini/OpenAI key | Software free; pay the model API; runs as an Action [D]                               | Yes             | Most control, costs minutes + API.                        |
| Copilot code review            | Copilot Pro $10/month; since 2026-06-01 also consumes Actions minutes on private repos [D]       | Yes             | Not $0.                                                   |
| Gemini Code Assist (consumer)  | **Shut down 2026-07-17** [D]                                                                     | —               | Gone.                                                     |
| claude-code-action             | Our own API/subscription [D]                                                                     | Yes             | Same vendor as the loop; defeats the "second opinion".    |

Configure with `.coderabbit.yaml` pointing at `CLAUDE.md`, the skills and `docs/ARCHITECTURE.md`
[U]. **Check CodeRabbit's data/training terms before connecting the repo** (not found by the
researcher). Review usefulness after ~20 PRs.

### 6.8 Secrets

The app needs no secrets. Run the **gitleaks CLI** (MIT) directly in the `hygiene` job, not
gitleaks-action (separate EULA [S]). GitHub secret scanning / push protection for private repos
is a paid add-on [U]; check the repo's Code security settings, enable whatever is free.

---

## 7. AI harness (Claude Code)

Mechanics from the current Claude Code docs (fetched 2026-11-29) [D].

### Files

```
CLAUDE.md                  < 100 lines: what the repo is, the golden rules, `just check`, map of skills/docs
ios/CLAUDE.md              iOS rules (loads lazily when Claude touches ios/)
android/CLAUDE.md          Android rules (same)
.claude/settings.json      permissions + hooks (committed)
.claude/skills/<name>/SKILL.md
.claude/agents/<name>.md
.claude/hooks/*.sh
```

- Nested `CLAUDE.md` files load only when Claude touches that folder; keep each under ~200
  lines [D]. Path-scoped rules can also go in `.claude/rules/*.md` with `paths:` globs [D].
- **Skills** (loaded on demand, only name + description always in context [D]):
  `architecture`, `swift-style`, `kotlin-style`, `realtime-audio`, `testing`, `protocol`,
  `review-checklist`, `git-workflow`, `issue-writing`, `device-testing`.
- **Commands are now skills** (`.claude/commands/` still works but skills are preferred [D]), so
  `/loop-run`, `/triage`, `/research`, `/implement`, `/review` are skills with
  `disable-model-invocation: true` so they run only when invoked.

### Subagents (`.claude/agents/*.md`)

| Agent                 | `model`  | Tools                                         | Notes                                                        |
| --------------------- | -------- | --------------------------------------------- | ------------------------------------------------------------ |
| `researcher`          | `sonnet` | Read, Grep, Glob, WebSearch, WebFetch         | No Edit/Write/Bash.                                          |
| `implementer-ios`     | `sonnet` | Read, Edit, Write, Bash (allowlisted), Grep   | `isolation: worktree` [D]; preloads `swift-style`, `testing` |
| `implementer-android` | `sonnet` | same                                          | `isolation: worktree`; preloads `kotlin-style`, `testing`    |
| `reviewer`            | `opus`   | Read, Grep, Glob, Bash(`git diff*`, `just check*`) | Fresh context by construction; preloads `review-checklist` |

The lead is the main session (Opus). Note: `isolation: worktree` branches from the default
branch [D], so `develop` must be the default branch (it already is).

### Hooks (`.claude/settings.json`)

| Event                         | Matcher       | Does                                                                                                   |
| ----------------------------- | ------------- | ------------------------------------------------------------------------------------------------------ |
| `PostToolUse`                 | `Edit\|Write` | Format the edited file (swift-format / ktlint via Spotless), lint it, show findings to Claude.          |
| `PreToolUse`                  | `Edit\|Write` | **Block (exit 2)** edits to lint/format configs, baselines, `.github/workflows/**`, `scripts/affected*`, generated files. |
| `Stop` / `SubagentStop`       | —             | Run `just check`; on failure `{"decision":"block"}` so the agent keeps working (guard against loops). |
| `SessionStart`                | `startup`     | Print toolchain versions and whether `develop` CI is red.                                              |

`permissions.deny` rules back the `PreToolUse` hook for config files (belt and braces), and deny
`git push --force*`, `git push origin develop`, `git push origin main`, `rm -rf*`.

### Permissions and running modes

- `permissions.allow`: `Bash(just *)`, `Bash(./gradlew *)`, `Bash(swift *)`, `Bash(xcodebuild *)`,
  `Bash(git status*)`, `Bash(git diff*)`, `Bash(git log*)`, `Bash(git switch*)`, `Bash(git commit*)`,
  `Bash(git push -u origin feature/*)`, `Bash(gh pr *)`, `Bash(gh issue *)`.
- **Interactive (default):** owner runs `/loop-run` in Claude Code on the Mac (auto mode or
  `acceptEdits`), so iOS builds work.
- **Cloud / scheduled:** Claude Code on the web and scheduled cloud tasks run in Linux VMs
  [D] → research, issue writing, Android and iOS-core work only. Hourly minimum on schedules [D].
- **GitHub Action** (`anthropics/claude-code-action@v1` [D]) is **not** used in Phase 1: it costs
  Actions minutes and API usage. Revisit for `@claude` mentions later if useful.

---

## 8. What Phase 1 setup would deliver (from HARNESS-BRIEF §8)

After approval, the lead writes these as issues (each with scope, acceptance criteria, tests):

1. Repo basics: EditorConfig, `.gitignore`, `justfile`, lefthook, cocogitto, CODEOWNERS, labels,
   issue + PR templates.
2. `scripts/affected` with its tests.
3. Android skeleton: `build-logic`, version catalog, one core JVM module with one test, app with
   one Compose screen; Spotless, detekt, Lint, Kover, module-graph rules.
4. iOS skeleton: `Packages/Core` (one target + Swift Testing test, builds on Linux),
   `Packages/Platform` stub, thin app target with one screen; swift-format, SwiftLint, Periphery.
5. `docs/test-vectors/` with one vector consumed by both platforms.
6. CI workflow + gate + caching + usage report; self-hosted runner instructions.
7. Claude harness: `CLAUDE.md` files, skills, agents, hooks, permissions.
8. `docs/ARCHITECTURE.md`, `docs/TESTING.md` stub, ADRs for every choice above.
9. Proof: a deliberate violation per gate fails CI, then is removed; affected-detection proof
   (one-module change vs build-config change); measured minutes for docs / Android / iOS PRs and
   cache hit rate on a second run; one trivial PR that auto-merges.

## 9. Things to verify during setup (from [U]/[S] items)

- Xcode 27.2 JSON project format: works with `xcodebuild` on CI and synchronized folders.
- Swift version match between the Mac's Xcode and the Linux CI container.
- SwiftLint path-scoped `custom_rules` for import bans.
- Konsist parses Kotlin 2.4; AffectedModuleDetector with configuration cache.
- detekt 2.0 alpha with AGP 9 built-in Kotlin.
- Plain Pitest on Kotlin vs needing Arcmutate.
- GitHub Pro price, the Actions budget "stop usage" setting, CodeRabbit data terms.
- LocalOnlyHotspot API level and permissions (`NEARBY_WIFI_DEVICES` on API 33+).

## 10. Diagnostics: crash reports and logs from users (Sentry)

Owner request (2026-11-29): a way to get logs and errors from users for debugging. The owner
already uses **Sentry** on another project.

**Conflict to resolve first (F5):** hard requirement 1 says "No internet. No servers, no
accounts". A session runs on a local hotspot with no internet, so nothing can be sent *during* a
table anyway. The proposal keeps the app fully offline-capable and makes diagnostics a deferred,
opt-in extra:

- **The app never needs the internet to work.** Diagnostics are best-effort and never block or
  slow a session.
- **Sentry SDKs queue events on disk when offline and send them on a later launch or when
  connectivity returns** (sentry-cocoa and sentry-android both cache envelopes [S]; confirm the
  exact behaviour and cache limits during setup).
- **Opt-in** on first launch ("Send crash reports to help fix bugs"), changeable in settings.
- **No audio, ever. No PII:** no names, no IPs, no Wi-Fi SSIDs or passwords from the QR code.
  `sendDefaultPii = false`, plus a `beforeSend` scrubber with unit tests.

### Three layers

| Layer                                | What                                                                                                                                                                        | Network                      |
| ------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------- |
| 1. **Local structured log**          | A small ring buffer (e.g. last 2,000 events, a few hundred KB) of metadata events: session start/join, peer count, packet loss %, jitter-buffer ms, route changes, errors. Never on the audio thread (events go through a lock-free queue). Visible in the debug overlay. | None                         |
| 2. **Sentry crash + error reporting** | Native crashes (incl. NDK/C++ via sentry-android-ndk [U]), non-fatal errors from core (`Result` failures logged as Sentry events), the last N log lines as breadcrumbs, app/OS/device model, earbud route type. | Deferred, opt-in             |
| 3. **"Send debug log" button**       | User taps it after a problem: attaches the ring buffer to a Sentry user-feedback event (or, without internet, exports a `.txt` through the share sheet, e.g. AirDrop/Nearby Share/email). | Deferred, or none via share |

### Harness implications

- A `Diagnostics` port in core (`log(event)`, `recordError(error)`) with a no-op fake for tests;
  Sentry lives only in a platform adapter module, so core stays SDK-free and Linux-buildable.
- Architecture rule: no direct `print`/`Log.d`/`Logger` outside the diagnostics adapter (SwiftLint
  and detekt rules); nothing logged from real-time audio callbacks (already in §2).
- **The Sentry DSN is not a secret** (it's embedded in every app), but keep it out of the repo
  anyway via build config so debug builds report to a separate Sentry environment.
- Release builds upload **dSYMs (iOS) and ProGuard/R8 mapping + NDK symbols (Android)** to Sentry
  for readable stack traces. That needs a `SENTRY_AUTH_TOKEN` secret in CI, **release tier only**,
  never in feature-PR jobs.
- Privacy: App Store privacy label and Play data-safety form must declare crash data
  (opt-in, not linked to identity). Document in `docs/PRIVACY.md`.
- Cost: Sentry has a free Developer plan for one user [S]; check its current error and
  attachment quotas against expected volume (tiny during testing). Set Sentry's spike
  protection / rate limits so a crash loop can't burn the quota.

### Alternatives considered

| Option                               | Verdict                                                                                                     |
| ------------------------------------ | ----------------------------------------------------------------------------------------------------------- |
| **Sentry**                           | **Recommended.** Owner already uses it, both native SDKs, NDK crashes, offline queueing, user feedback.    |
| Firebase Crashlytics                 | Free, but adds Google services to an app whose pitch is "offline, no accounts"; no iOS↔Android log parity. |
| Local log + share sheet only         | Zero servers, keeps requirement 1 literally. Good fallback if F5 is rejected; relies on users sending files. |
| Self-hosted Sentry / GlitchTip       | Possible later; a server to run, not worth it now.                                                          |

When to add it: the `Diagnostics` port and local log in Phase 2 (the debug overlay needs them),
Sentry wiring at the end of Phase 2 or in Phase 3, once there is an app to test.

## Sources

Fetched or searched on 2026-11-29 by the researchers:

- GitHub Actions billing: <https://docs.github.com/en/billing/concepts/product-billing/github-actions>
- GitHub pricing changelog: <https://github.blog/changelog/2025-12-16-coming-soon-simpler-pricing-and-a-better-experience-for-github-actions/>
- Rulesets: <https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/about-rulesets>
- Protected branches: <https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches>
- Auto-merge: <https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/configuring-pull-request-merges/managing-auto-merge-for-pull-requests-in-your-repository>
- Merge queue: <https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/configuring-pull-request-merges/managing-a-merge-queue>
- GITHUB_TOKEN: <https://docs.github.com/en/actions/concepts/security/github_token>
- Dependabot ecosystems: <https://docs.github.com/en/code-security/dependabot/ecosystems-supported-by-dependabot/supported-ecosystems-and-repositories>
- CodeRabbit plans: <https://docs.coderabbit.ai/management/plans.md>
- Gemini Code Assist consumer deprecation: <https://developers.google.com/gemini-code-assist/docs/deprecations/consumer-code-review?hl=en>
- Copilot plans: <https://docs.github.com/en/copilot/get-started/plans>; Actions minutes change: <https://github.blog/changelog/2026-04-27-github-copilot-code-review-will-start-consuming-github-actions-minutes-on-june-1-2026/>
- PR-Agent: <https://github.com/The-PR-Agent/pr-agent>
- Greptile pricing: <https://www.greptile.com/pricing.md>
- Xcode releases: <https://developer.apple.com/news/releases/>; Xcode 27.2 notes: <https://developer.apple.com/documentation/xcode-release-notes/xcode-27_2-release-notes.md>
- Xcode project format: <https://developer.apple.com/documentation/xcode/updating-your-xcode-project-configuration-file-format.md>
- Swift on Linux: <https://www.swift.org/install/linux/>; Swift 6.3: <https://swift.org/blog/swift-6.3-released/>
- treatAllWarnings: <https://developer.apple.com/documentation/packagedescription/swiftsetting/treatallwarnings(as:_:).md>
- swift-testing: <https://github.com/swiftlang/swift-testing>
- swift-format: <https://github.com/swiftlang/swift-format/releases>; SwiftFormat: <https://github.com/nicklockwood/SwiftFormat/releases>
- SwiftLint: <https://github.com/realm/SwiftLint/releases>; Periphery: <https://github.com/peripheryapp/periphery/releases>
- Harmonize: <https://github.com/perrystreetsoftware/Harmonize>; Muter: <https://github.com/muter-mutation-testing/muter/releases>
- XcodeGen: <https://github.com/yonaskolb/XcodeGen/releases>; Tuist: <https://github.com/tuist/tuist/releases>, <https://tuist.dev/pricing>
- Kotlin: <https://kotlinlang.org/docs/releases.html>; AGP: <https://developer.android.com/build/releases/gradle-plugin>; Gradle: <https://gradle.org/releases/>
- Play target SDK: <https://developer.android.com/google/play/requirements/target-sdk>
- Gradle configuration cache: <https://docs.gradle.org/current/userguide/configuration_cache.html>
- Spotless: <https://plugins.gradle.org/plugin/com.diffplug.spotless>; ktlint: <https://github.com/pinterest/ktlint/releases>; ktfmt: <https://github.com/facebook/ktfmt/releases>
- detekt: <https://detekt.dev/changelog-2.0.0/>; compose-rules: <https://github.com/mrmans0n/compose-rules/releases>
- Konsist: <https://github.com/LemonAppDev/konsist/releases>; dependency-analysis: <https://github.com/autonomousapps/dependency-analysis-gradle-plugin/releases>; modules-graph-assert: <https://github.com/jraska/modules-graph-assert/releases>
- JUnit: <https://github.com/junit-team/junit-framework/releases>; android-junit-framework: <https://github.com/mannodermaus/android-junit5/releases>; Robolectric: <https://github.com/robolectric/robolectric/releases>; Kover: <https://github.com/Kotlin/kotlinx-kover/releases>
- gradle-pitest-plugin: <https://github.com/szpak/gradle-pitest-plugin/releases>; Arcmutate: <https://www.arcmutate.com/>
- AffectedModuleDetector: <https://github.com/dropbox/AffectedModuleDetector/releases>
- libopus: <https://opus-codec.org/downloads/>; Android media formats: <https://developer.android.com/media/platform/supported-formats>; Oboe: <https://github.com/google/oboe/releases>
- lefthook: <https://github.com/evilmartians/lefthook/releases>; cocogitto: <https://github.com/cocogitto/cocogitto/releases>; just: <https://github.com/casey/just/releases>; editorconfig-checker: <https://github.com/editorconfig-checker/editorconfig-checker/releases>; yamllint: <https://github.com/adrienverge/yamllint/releases>
- Sentry offline support (search, 2026-11-29): <https://sentry.zendesk.com/hc/en-us/articles/39205185672731-Can-I-use-Sentry-in-an-offline-environment>, <https://github.com/getsentry/sentry-java/issues/912>; pricing: <https://sentry.io/pricing/>
- Claude Code docs: <https://code.claude.com/docs/en/memory>, `/skills`, `/sub-agents`, `/hooks`, `/permissions`, `/headless`, `/routines`, `/github-actions`
