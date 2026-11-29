# iOS app builds run on hosted macOS runners

The iOS CI job runs on GitHub-hosted `macos-latest`, not a self-hosted runner on the owner's Mac.
Hosted macOS is free for a public repo (ADR 0002), and GitHub advises against self-hosted runners
on public repos because a fork PR could run code on the owner's machine. Kotlin/Native iOS targets
only compile on macOS (ADR 0014), so on feature PRs the job runs when the iOS app, shared Kotlin
code, the build or tooling config, or CI config changes (the `changes` job, ADRs 0012 and 0013).
It is the slowest job, so Android-only changes skip it. The release PR into `main` always runs it.
