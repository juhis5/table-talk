#!/bin/bash
# Installs the Linux toolchains `just check` needs in a Claude Code cloud session:
# just, the Android SDK (command-line tools, platform, build tools) and Swift for Linux.
# Safe to run again: each tool is skipped when the pinned version is already installed.
# Versions are pinned here; change them in a PR, not by hand in a session.
set -euo pipefail

ANDROID_CMDLINE_TOOLS_BUILD=16111833
ANDROID_PLATFORM="platforms;android-36"
ANDROID_BUILD_TOOLS="build-tools;36.0.0"
SWIFT_VERSION=6.4.3
JUST_VERSION=1.59.0

TOOLS_DIR="${TABLE_TALK_TOOLS_DIR:-/opt/table-talk}"
export ANDROID_HOME="$TOOLS_DIR/android-sdk"
SWIFT_DIR="$TOOLS_DIR/swift-$SWIFT_VERSION"
mkdir -p "$TOOLS_DIR"

log() { echo "cloud-setup: $*" >&2; }

if ! just --version 2>/dev/null | grep -q "$JUST_VERSION"; then
  log "installing just $JUST_VERSION"
  python3 -m pip install --quiet --break-system-packages "rust-just==$JUST_VERSION"
fi

sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
cmdline_marker="$ANDROID_HOME/cmdline-tools/latest/.table-talk-build"
if [ ! -x "$sdkmanager" ] || [ "$(cat "$cmdline_marker" 2>/dev/null)" != "$ANDROID_CMDLINE_TOOLS_BUILD" ]; then
  log "installing Android command-line tools $ANDROID_CMDLINE_TOOLS_BUILD"
  tmp="$(mktemp -d)"
  curl -fsSL -o "$tmp/tools.zip" \
    "https://dl.google.com/android/repository/commandlinetools-linux-${ANDROID_CMDLINE_TOOLS_BUILD}_latest.zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  echo "$ANDROID_CMDLINE_TOOLS_BUILD" > "$cmdline_marker"
  rm -rf "$tmp"
fi
if [ ! -d "$ANDROID_HOME/${ANDROID_PLATFORM//;//}" ] || [ ! -d "$ANDROID_HOME/${ANDROID_BUILD_TOOLS//;//}" ]; then
  log "installing $ANDROID_PLATFORM and $ANDROID_BUILD_TOOLS"
  "$sdkmanager" --install "platform-tools" "$ANDROID_PLATFORM" "$ANDROID_BUILD_TOOLS" >/dev/null
fi

if [ ! -x "$SWIFT_DIR/usr/bin/swift" ]; then
  log "installing Swift $SWIFT_VERSION"
  tmp="$(mktemp -d)"
  name="swift-${SWIFT_VERSION}-RELEASE-ubuntu24.04"
  # The toolchain is about 1 GB; resume if the connection drops part-way.
  curl -fsSL --retry 5 --retry-all-errors -C - -o "$tmp/swift.tar.gz" \
    "https://download.swift.org/swift-${SWIFT_VERSION}-release/ubuntu2404/swift-${SWIFT_VERSION}-RELEASE/${name}.tar.gz"
  tar -xzf "$tmp/swift.tar.gz" -C "$tmp"
  rm -rf "$SWIFT_DIR"
  mv "$tmp/$name" "$SWIFT_DIR"
  rm -rf "$tmp"
fi

# Print the environment for the caller (the SessionStart hook appends it to $CLAUDE_ENV_FILE).
echo "export ANDROID_HOME=\"$ANDROID_HOME\""
echo "export PATH=\"$SWIFT_DIR/usr/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:\$PATH\""
