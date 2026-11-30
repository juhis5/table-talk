# Where agents run

Most of this project is built by Claude Code agents in **Claude Code cloud sessions**. Only the
steps that can't run there go to the owner's Mac or Linux machine.

## Cloud sessions (default)

Each session is a fresh Linux container (x86_64) with the repo cloned. It is reclaimed after
the session, so anything worth keeping is committed and pushed to a branch.

Works there: editing code and docs, the shared Kotlin code and the Android app built and tested on
the JVM (including Robolectric), format and lint, research, Linear and GitHub work. The iOS targets
of the shared code and the SwiftUI app need macOS (ADRs 0014 and 0017). Running all of this through
`just check` is the target; it works once Phase 1 adds the `justfile`.

The toolchains come from `scripts/cloud-setup.sh`, which the `SessionStart` hook in
`.claude/settings.json` runs at the start of every cloud session: `just`, the Android SDK, Swift
for Linux and SwiftLint, at the versions pinned in that script. The first run in a fresh container took about 90
seconds when measured on 2026-11-29; later runs skip what is installed. Nothing for the owner to set
up while the environment's network access is Full. On Limited access it also needs `dl.google.com`, `github.com`
and `download.swift.org` allowed, with package managers (PyPI) left on.

Doesn't work there:

- Anything needing macOS: Xcode, the iOS app target, the iOS simulator, Apple-framework tests.
- Android emulator (the container has no KVM).
- Code signing, App Store Connect, Play Console, provisioning profiles.
- Real devices: audio, Bluetooth, hotspot, latency and battery tests.
- Hosts outside the environment's network policy.

## Owner's machine (only when needed)

Use it for the list above, and nothing else. This replaces the "interactive (default)" mode
on the Mac in [`running-the-loop.md`](../workflow/running-the-loop.md); that file gets updated
in Phase 1. Two ways:

1. **Hand off.** Add the `status:needs-owner` label to the Linear issue (team `TAB`, see
   [`issue-tracker.md`](issue-tracker.md)) and write the exact steps:
   commands to run, what to check, what to report back. In the PR, say plainly what wasn't
   verified in the cloud ("iOS app build not run: needs macOS").
2. **Remote Control.** When the owner has linked their Mac, a Remote Control session can run
   builds and tests there with the owner's tools. The owner approves it, and the Mac must stay
   on.

Device test results go in the issue or the release issue, as [`AI-WORKFLOW.md`](../AI-WORKFLOW.md)
describes.

## Rules for agents

- Assume you are in the cloud unless told otherwise.
- Don't try to work around a missing capability (for example by installing an emulator or
  faking an iOS build). Hand it off.
- Keep `just` recipes runnable on Linux where possible. Mac-only recipes stop early with a
  clear message.
