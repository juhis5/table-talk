# iOS app builds run on hosted macOS runners

The `ios-app` CI job runs on GitHub-hosted `macos-latest`, not a self-hosted runner on the
owner's Mac. Hosted macOS is free for a public repo (ADR 0002), and GitHub advises against
self-hosted runners on public repos because a fork PR could run code on the owner's machine.
macOS jobs still run only when iOS app code is affected, because they are the slowest.
