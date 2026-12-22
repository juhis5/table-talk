# CI: two tiers

What runs where (local, feature PR, `main`), how "affected" is decided, and how CI stays inside the free quota. Part of the [AI workflow](../AI-WORKFLOW.md).

Speed and cost both matter, so checks are scoped to the change everywhere **except on
`main`**. One entry point, two modes:

- `check` — **affected-only**: works out what changed (vs. `main`) and runs only the checks
  and tests that change can affect.
- `check --all` — **everything**, both platforms.

| Where | What runs |
|---|---|
| **Local** (git hooks + agents before pushing) | `check` (affected-only). Format + lint on changed files in pre-commit (seconds); affected tests before push. |
| **Feature PR → `main`** (auto-merge gate) | `check` (affected-only) in CI. |
| **Push to `main`** (after each merge) | `check --all`: full build of both platforms (debug + release), all tests, all integration tests, mutation testing, full coverage, dependency/license audit. The owner tags only a commit whose run is green ([ADR 0016](../adr/0016-main-only-tagged-releases.md)). |

## How "affected" is decided

- **By file path → area** (layout from ADRs 0014 and 0017): `android/` and `architecture/` →
  Kotlin checks on the JVM; `ios/` → the macOS iOS build; `shared/` → Kotlin and iOS, because
  shared code compiles into the iOS framework; `design/` (other than markdown) → Kotlin, iOS and the `tokens` check
  (the checked-in Kotlin and Swift themes still match `design/tokens.json`); markdown anywhere
  and `.claude/` → docs checks; `docs/test-vectors/` or `docs/PROTOCOL.md` → the protocol suites
  on both platforms.
- **By module graph → modules:** `affected.py` prints `kotlin_modules`, the Gradle modules to
  check. Each changed path maps to the module with the longest matching directory (from
  `settings.gradle.kts`), then every module that depends on it is added, read from the
  `project(":...")` lines of each `build.gradle.kts`. A roster change selects `:shared:roster`,
  `:shared:table` and `:android:app`. `:architecture` is added whenever any module is selected, and
  a `design/` change selects `:android:app`, which compiles the generated tokens. Kotlin changes
  that belong to no module (test vectors, an unknown folder) select every module.
- **Staged files only** for format in the pre-commit hook: `scripts/format-staged.sh` formats the
  staged version of each Kotlin file and writes only that to the index, so unstaged hunks of a
  partly staged file stay out of the commit. Architecture tests run whenever any Kotlin module
  changes (they're cheap and catch cross-module violations).
- **Conservative fallback.** Gradle build or tooling config (`*.gradle.kts`, `gradle/`,
  `build-logic/`, `config/`) runs every Kotlin module and the iOS build; a build script under
  `android/` runs every Kotlin module but not the iOS build. CI workflows, the
  `justfile`, `scripts/` or toolchain versions run everything. When in doubt, test more.
- The detection logic itself has tests (given changed paths → expected jobs/modules).

## What each affected check includes (when triggered)

1. **Format check** (Swift + Kotlin + markdown/YAML).
2. **Lint + static analysis**, warnings as errors (SwiftLint, detekt, Android Lint, …).
3. **Architecture tests** (module/layer dependency rules).
4. **Build** of the affected platform (debug; release build only in the full run on `main`).
5. **Unit tests** of affected modules + **shared test-vector suite** when the protocol is touched.
6. **Integration tests** related to the affected modules (codec round-trip, loopback transport).
7. **Coverage gate** on affected core modules; **test-count / test-weakening check**.
8. **Secret scanning** always (cheap); dependency/license check when dependencies change.
9. **PR hygiene** always: Conventional Commit title and a linked Linear issue (`title` check;
   Dependabot's PRs skip the link), no new suppressions without the `approved-suppression` label
   (only the owner/lead adds it).

Trade-off accepted: if affected-detection ever misses something, `main` can break, and the full
run after that merge catches it. Any such miss becomes a bug issue against the
detection rules. Flaky test policy: a flaky test is quarantined only via an issue with owner
approval, never silently retried until green.

## CI must be cheap (hard requirement)

The repo is public (owner decision 2026-11-29), so standard GitHub-hosted runners, macOS
included, are free. Keep CI cheap anyway: **macOS runners are slower and scarcer**, and the
repo could go private again. Design goal: **stay inside the free tier**, with a spending limit of
$0 so CI can never cost money by accident. Principles (Phase 1 designs and measures them):

1. **Affected-only everywhere except on `main`** (above). One always-running **aggregate
   "gate" job** is the required CI check, so skipped jobs don't block auto-merge. The PR title
   has its own check, `title` (`pr-title.yml`), required once the owner adds it to the `main`
   ruleset, so a title edit is checked without re-running CI.
2. **Linux for everything possible, macOS only when unavoidable.** Kotlin/Android, all format +
   lint tools (SwiftLint and swift-format run on Linux too), and **pure-logic Swift packages (no Apple
   frameworks) build and test on Linux**. macOS runs only the Xcode app build + Apple-framework
   tests, and on feature PRs only when the iOS area is affected ("How affected is decided" above).
   Every push to `main` runs it.
3. **Aggressive, correct caching.** Gradle (build cache, configuration cache, dependencies,
   wrapper), SPM / build products, tool binaries (SwiftLint etc.), the iOS libopus
   (in the Gradle build cache, rebuilt when its source, compiler flags or Xcode change). The
   Android app compiles libopus from the same source, about 40 s on a clean run. Cache keys
   from lockfiles/versions; measure hit rates. Caches are also what make affected-only builds
   fast.
4. **Fail fast and cheap first.** Format + lint (seconds) gate the expensive build/test jobs.
5. **Never waste a run:** cancel in-progress runs on a new push (`concurrency`), skip drafts,
   `timeout-minutes` on every job, no Android emulator tests in CI (JVM/Robolectric instead), no
   scheduled full runs (each push to `main` is the full run).
6. **Branch "up to date" re-runs:** requiring PRs to be up to date with `main` re-runs CI
   every time `main` moves — Phase 1 weighs that cost vs. risk (or uses a merge queue).
7. **Count bot costs too:** AI reviewers or actions that consume Actions minutes count against
   the budget.
8. **Measure:** a monthly CI-minutes report (Linux vs macOS, per workflow) in a Linear issue;
   budget per typical PR set in Phase 1 (e.g. docs PR ≈ 0–1 min, Android-only PR a few Linux
   minutes, macOS only when the iOS area is affected).

Evaluate a **self-hosted runner on the owner's Mac** for iOS jobs (free minutes but the Mac must
be on, and check GitHub's current self-hosted runner pricing/terms) vs. hosted macOS runners.

## Measured on 2026-12-01 (TAB-17)

Probe PR [#25](https://github.com/juhis5/table-talk/pull/25), closed unmerged. One planted
violation per gate failed its check for the planted reason:
[hygiene, docs, kotlin, tokens, ios](https://github.com/juhis5/table-talk/actions/runs/46605229285)
and [title](https://github.com/juhis5/table-talk/actions/runs/46605229239). With the title fixed,
the [issue-link step](https://github.com/juhis5/table-talk/actions/runs/46605433579) failed on its own.

Then one change per area, each on a clean tree. Times are wall clock from `changes` to `gate`.

| Change | Area checks that ran | Slowest check | Wall clock |
|---|---|---|---|
| [Docs only](https://github.com/juhis5/table-talk/actions/runs/46605976672) | hygiene, docs | docs, 5 s | 17 s |
| [`android/app` only](https://github.com/juhis5/table-talk/actions/runs/46605675276) | hygiene, kotlin (`:android:app :architecture`) | kotlin, 1 min 12 s | 1 min 23 s |
| [`ios/` only](https://github.com/juhis5/table-talk/actions/runs/46606128237) | hygiene, ios | ios, 9 min 14 s | 9 min 30 s |
| [`gradle.properties`](https://github.com/juhis5/table-talk/actions/runs/46607661513) | hygiene, kotlin (`--all`), ios | ios, 9 min 7 s | 9 min 19 s |

The `android/app` run compiled the shared modules it depends on but ran none of their tests.

Gradle cache hit rate on the full Kotlin run: 103 of 228 tasks (45%) came from the cache and 14
were up to date. A re-run of the same job also had 228 tasks, and 95 (42%) came from the cache,
slightly fewer, for a reason not checked.
`setup-gradle` is read-only on PR branches, so the cache fills only from pushes to `main`.
