# Code standard

How production code in this repo should read, for the agents who write it and the reviewers who
check it. Linters will enforce the measurable limits once Phase 1 configures them; this file
covers the judgement they can't make.
Comments have their own rules in [CODE-COMMENTS.md](CODE-COMMENTS.md), and tests in
[workflow/testing.md](workflow/testing.md).

It draws on Robert C. Martin's _Clean Code_ and SOLID, John Ousterhout's _A Philosophy of
Software Design_, the [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
and the [Swift API Design Guidelines](https://www.swift.org/documentation/api-design-guidelines/).
Where they disagree, this file picks the simpler option.

## The rule

Write the simplest code a reader understands on the first pass. Every rule below serves that.
When following a rule would make the code harder to read, don't follow it, and say why in the PR.

## Functions

- **One job per function.** If you need "and" to name it, split it.
- **Short, not tiny.** The starting limits in [HARNESS.md](research/HARNESS.md#complexity-limits-starting-values-tune-once-with-real-code)
  (60 lines, complexity 10, 5 parameters, nesting 4) are ceilings, not targets. Most functions
  fit on a screen. Don't split a clear 15-line function into five 3-line ones that the reader
  has to jump between.
- **One level of abstraction.** A function either coordinates steps or does one step in detail,
  not both.
- **Early returns** over nested `if`. Guard clauses first, the main path last.
- **No flag parameters** that switch behaviour (`encode(data, fast = true)`). Write two functions.
- **No hidden side effects.** A function named `peek` or `isReady` doesn't change state.

## Names

- Say what a thing is or does in the domain's words: `JitterBuffer`, `playoutDelayMs`, `peerId`.
  The glossary (`GLOSSARY.md`, once it exists) wins over invented synonyms.
- Units in the name when the type doesn't carry them: `delayMs`, `sampleRateHz`, `sizeBytes`.
- Booleans read as questions: `isMuted`, `hasJoined`.
- No `Manager`, `Helper`, `Util`, `Data` or `Impl` names. They hide what the type does.

## Types and modules

- **Deep modules.** A small interface over real work beats many thin layers that pass calls
  through. The `codebase-design` skill has the vocabulary.
- **SOLID where it pays.** Single responsibility and dependency inversion at module seams (shared
  logic depends on interfaces; platform code implements them) are required by the architecture.
  Don't add an interface with one implementation unless it is a seam for a platform or a test
  fake.
- **Immutable by default.** `val` and `let`; mutable state lives in one owner.
- **Make illegal states unrepresentable.** Sealed types and enums for state machines, not
  nullable fields and flags that must agree.
- **Errors:** handle them where something can be done; otherwise let them propagate. Expected
  outcomes (packet late, peer gone) are values, not exceptions.
- **No speculative generality.** No parameters, options or abstractions for needs that don't
  exist yet. Reuse an existing helper, but don't invent a shared abstraction from two similar
  snippets.

## Kotlin

- Follow the official conventions; the formatter and detekt settle formatting and most smells.
- `data class` for values, `sealed interface` for closed hierarchies, `object` only for stateless
  singletons.
- Prefer expression bodies and `when` over `if` chains. Don't chain scope functions (`let`,
  `also`, `apply`) more than one deep.
- No `!!` in production code. Nullable values get handled at the boundary where they appear.
- Coroutines: structured concurrency only, no `GlobalScope`.

## Swift

- Follow the API Design Guidelines: call sites read as English (`buffer.insert(frame, at: index)`).
- `struct` and `enum` by default; `class` only for identity or reference semantics; `actor` for
  shared mutable state.
- No force unwraps (`!`) or `try!` outside tests. Use `guard let` to exit early.
- Swift 6 strict concurrency: no `@unchecked Sendable` or `nonisolated(unsafe)` without a comment
  saying why it is safe.
- SwiftUI views stay thin: layout and bindings only, logic in the shared view model.

## Real-time audio code

The [audio-thread rules](REVIEW-CHECKLIST.md#3-correctness) override every readability rule
above: preallocated buffers and index loops are fine there.
