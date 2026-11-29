# Engineering harness — research brief (Phase 1)

Goal: before the first feature, have **rules + automated gates** that keep the codebase clean no
matter which agent (or human) writes the code. A rule that isn't checked by a tool is a wish.

The Phase 1 lead researches every area below using **current sources and latest stable
versions** (never from memory), writes the findings to `docs/research/HARNESS.md` (options →
comparison → recommendation), and records final choices in `docs/adr/` (ADRs).

Each chosen rule must say **where it is enforced**: editor/Claude hook (instant), git pre-commit
(fast, staged files), CI (everything, blocks merge). CI is the source of truth.

---

## 1. Folder structure and module boundaries

- Folder layout for `ios/`, `android/`, `docs/`, shared test vectors.
- **Module boundaries that a build tool enforces**, not just folders:
  - iOS: local Swift packages / targets per layer (e.g. `Audio`, `Codec`, `Transport`,
    `Session`, `UI`), app target thin. Compare with a single target + lint rules.
  - Android: Gradle modules per layer (`:core:audio`, `:core:transport`, `:feature:table`, …)
    with convention plugins / version catalog. Compare with a single module + architecture tests.
- Dependency direction rules (UI → Session → Transport/Audio/Codec; pure core has no platform
  imports) and how they're enforced.
- **Xcode project file strategy** — `.pbxproj` merge conflicts are a big problem with parallel AI
  agents. Evaluate generating the project (Tuist, XcodeGen) or a Swift-package-first layout.
- Naming conventions for files, types, tests.

## 2. Architecture rules (automated)

- Kotlin: **Konsist** and/or **ArchUnit**-style tests (layer dependencies, naming, no Android
  imports in pure modules), Gradle module dependency checks.
- Swift: architecture checks via target/package dependencies, **SwiftLint custom rules**,
  and evaluate Swift architecture-test libraries (e.g. Harmonize) — check maturity.
- Rules for: threading/real-time audio (no allocation/locks/logging on the audio thread),
  error handling, dependency injection approach, state management (SwiftUI Observation /
  Compose state + ViewModel), how platform APIs are wrapped behind interfaces for testability.
- Decide a lightweight architecture (not ceremony for its own sake) and write it as a skill.

## 3. Code style, formatting, linting, static analysis

- **Swift:** decided (ADR 0017): SwiftLint and Apple `swift-format` for `ios/`, no Periphery;
  research their rule sets, strictness and custom rules; compiler strictness (Swift 6 strict concurrency, warnings as errors).
- **Kotlin/Android:** ktlint vs ktfmt; **detekt** (complexity, code smells — the Kotlin
  counterpart of PMD); Android Lint (warnings as errors, baseline policy); compiler
  `allWarningsAsErrors`; evaluate whether **PMD/CPD** adds anything (e.g. copy-paste detection)
  on top of detekt for Kotlin.
- **C/C++** (libopus / native audio, if any): clang-format, clang-tidy.
- **Docs/config:** markdownlint, YAML/JSON lint, EditorConfig.
- Complexity limits: function length, cyclomatic complexity, file size, parameter count.
- Policy for baselines / suppressions: allowed only with a reason comment; the loop may never add
  a suppression to make a gate pass without the lead approving it.

## 4. Testing

- iOS: Swift Testing vs XCTest; Android: JUnit 5 / Kotest, Robolectric where needed.
- Shared **test vectors** (packet framing, jitter buffer scenarios, mixer) used by both platforms.
- Coverage tooling and gates for pure logic (not for audio/UI glue).
- What is tested where: unit (pure logic, strict test-first), integration (codec round-trip,
  loopback transport), device-only manual tests (latency, Bluetooth) with a checklist in
  `docs/TESTING.md`.
- Snapshot/UI tests are decided (owner, 2026-11-29): Roborazzi for Compose, SwiftUI snapshot
  tests on macOS CI (ADR 0017).
- **Pragmatic TDD is decided** (see `workflow/testing.md`): research how to make it stick
  with agents — test-list-in-issue format, a CI check that test count never drops and flags
  changed/removed assertions, and **mutation testing** for core modules (Pitest on the shared
  Kotlin logic; for Swift, check whether Muter or an alternative is worth it).

## 5. Build, dependencies, versions

- Command-line builds that agents can run headless: `xcodebuild` / Tuist and `./gradlew` tasks,
  wrapped in one entry point (e.g. `make check` or `just check`) with two modes: **affected-only**
  (default — detects what changed vs `main` and runs only what it can affect) and `--all`
  (everything; runs on every push to `main`). See `workflow/ci.md`. Research the best
  current tooling for change detection and affected-module testing on Gradle and SwiftPM/Xcode.
- Toolchain pinning (Xcode version, Swift, JDK, Gradle, AGP, Kotlin) and how it's documented.
- Dependency management (SPM, Gradle version catalog) and updates (Renovate vs Dependabot).
- How libopus is built/consumed on each platform.

## 6. Git and CI

- Conventional Commits + commitlint, branch naming, PR template.
- Git hooks manager (lefthook vs pre-commit vs husky) — must run Swift and Kotlin tools.
- **GitHub Actions, designed to be cheap** (hard requirement — see `workflow/ci.md` → CI must be
  cheap). Research with current sources:
  - Current private-repo free quota, macOS vs Linux minute multipliers, cache storage limits,
    self-hosted runner pricing/terms; set spending limit to $0.
  - Change detection (e.g. path filters) + the aggregate required "gate" job pattern.
  - Affected-module testing: Gradle (build cache, configuration cache, affected-module plugins),
    Swift packages (test only changed + dependents).
  - What Swift can run on Linux (pure packages, SwiftLint, SwiftFormat) to keep macOS minutes
    near zero; whether the module layout (§1) should be designed for this.
  - Caching recipes and cache-key strategy for Gradle, SPM/build products, tool binaries,
    prebuilt libopus; how to measure hit rates.
  - Hosted macOS vs self-hosted runner on the owner's Mac (trade-offs, security for a private
    repo).
  - Deliver: the workflow design, an estimated minutes-per-PR table (docs / Android / iOS-logic /
    iOS-app / both) and monthly estimate vs the free quota, and a usage-report job.
- **Branch model is decided** (see `workflow/branching.md`): feature → `main` auto-merge on green CI
  and a clean review; a release is a tag the owner creates (ADR 0016). Research and document the exact
  GitHub rulesets / branch protection and auto-merge settings, and whether a GitHub App/token is
  needed for the lead to enable auto-merge.
- The full CI gate list in `workflow/ci.md` is the minimum: design the workflows, required
  status check names, affected-detection rules + conservative fallbacks, caching, the full run on
  every push to `main`, and a flaky-test policy.
- **External AI PR reviewer** (see `workflow/ai-review.md`): compare current
  options for a **private repo** — free-tier limits, price, config against repo rules, Actions
  minutes consumed, data/privacy terms — and recommend one. Verify pricing on vendor sites; it
  changes often.
- Secret scanning; no secrets in repo (none should be needed — the app is offline).

## 7. AI harness (Claude Code)

Research current Claude Code capabilities (they change fast — read the official docs) and design:

- `CLAUDE.md` at root + per-platform `ios/CLAUDE.md`, `android/CLAUDE.md` (short, links to
  skills).
- **Skills** (`.claude/skills/`): e.g. `architecture`, `swift-style`, `kotlin-style`,
  `realtime-audio`, `testing`, `protocol`, `review-checklist`, `git-workflow`, `issue-writing`.
- **Subagents** (`.claude/agents/`): `lead`/planner, `researcher`, `implementer-ios`,
  `implementer-android`, `reviewer` (fresh context) — with model choice in frontmatter
  (Opus for lead/reviewer, Sonnet for implementers/researchers) and minimal tool sets.
- **Hooks** (`.claude/settings.json`): format on edit, lint changed file, block edits to
  generated files or lint configs/baselines, run `check` before the agent ends a task.
- **Commands** (`.claude/commands/`): `/loop-run`, `/triage`, `/research`, `/implement <issue>`,
  `/review <pr>`.
- Permissions: allowlist for build/test/lint commands so the loop doesn't stall on prompts;
  deny destructive git and edits outside the repo.
- Headless/autonomous running options (CLI print mode, scheduled runs, GitHub Action) and their
  limits — see `workflow/running-the-loop.md`.

## 8. Deliverable of Phase 1

- Empty `ios/` and `android/` skeleton apps (one placeholder screen, one trivial pure-logic unit
  each) where `check` (affected-only) and `check --all` both work locally, CI runs the same two
  tiers (feature PR vs push to `main`), and everything is green. Prove affected-detection: a change
  in one module runs only that module's (and dependents') tests; a build-config change falls back
  to the full platform suite.
- Deliberately broken sample (e.g. a layer violation, a lint error) proven to **fail** each gate,
  then removed — evidence the gates actually bite.
- `docs/adr/` (ADRs), `docs/ARCHITECTURE.md`, `CLAUDE.md` files, `.claude/` harness, `.github/`
  workflows + templates (with **measured** minutes for a docs-only, an Android-only and an iOS PR,
  plus cache hit rates on a second run), `main` ruleset + auto-merge working (proven by one trivial
  PR that auto-merges).
- Docs organised per `workflow/knowledge.md`.
