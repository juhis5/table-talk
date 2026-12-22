#!/bin/bash
# Installs the Linux toolchains `just check` needs in a Claude Code cloud session:
# just, lefthook, the Codacy analysis CLI, the Android SDK (command-line tools, platform, build
# tools, NDK, CMake), Swift for Linux and SwiftLint.
# Safe to run again: each tool is skipped when the pinned version is already installed.
# Versions are pinned here; change them in a PR, not by hand in a session.
set -euo pipefail

ANDROID_CMDLINE_TOOLS_BUILD=16111833
ANDROID_PLATFORM="platforms;android-36"
ANDROID_BUILD_TOOLS="build-tools;36.0.0"
# The versions android/app/build.gradle.kts builds its native code with.
ANDROID_NDK="ndk;29.0.14206865"
ANDROID_CMAKE="cmake;4.1.2"
SWIFT_VERSION=6.4.3
SWIFTLINT_VERSION=0.65.1
SWIFTLINT_SHA256=caeed6f4a679c35539ffaf124f6c4ab4a8416917f7d8796279dc52b74026059d
JUST_VERSION=1.59.0
LEFTHOOK_VERSION=2.2.4
CODACY_ANALYSIS_VERSION=0.33.0

TOOLS_DIR="${TABLE_TALK_TOOLS_DIR:-/opt/table-talk}"
export ANDROID_HOME="$TOOLS_DIR/android-sdk"
SWIFT_DIR="$TOOLS_DIR/swift-$SWIFT_VERSION"
SWIFTLINT_DIR="$TOOLS_DIR/swiftlint-$SWIFTLINT_VERSION"
mkdir -p "$TOOLS_DIR"

log() { echo "cloud-setup: $*" >&2; }

# Temporary download directories; removed on any exit, including a failed curl or tar.
tmp_dirs=()
cleanup() { for dir in "${tmp_dirs[@]}"; do rm -rf "$dir"; done; }
trap cleanup EXIT
new_tmp() { tmp="$(mktemp -d)"; tmp_dirs+=("$tmp"); }

need_java() {
  if ! command -v java >/dev/null; then
    log "no java on PATH: sdkmanager needs a JDK (17 or newer)"
    exit 1
  fi
}
if ! grep -q 'VERSION_ID="24.04"' /etc/os-release 2>/dev/null; then
  log "warning: the Swift download is the Ubuntu 24.04 build; this isn't Ubuntu 24.04"
fi

if ! just --version 2>/dev/null | grep -qF "just $JUST_VERSION"; then
  log "installing just $JUST_VERSION"
  python3 -m pip install --quiet --break-system-packages "rust-just==$JUST_VERSION"
fi

if [ "$(lefthook version 2>/dev/null)" != "$LEFTHOOK_VERSION" ]; then
  log "installing lefthook $LEFTHOOK_VERSION"
  python3 -m pip install --quiet --break-system-packages "lefthook==$LEFTHOOK_VERSION"
fi

if ! command -v npm >/dev/null; then
  log "no npm on PATH: skipping the Codacy analysis CLI (needs Node.js 20 or newer)"
elif [ "$(codacy-analysis --version 2>/dev/null)" != "$CODACY_ANALYSIS_VERSION" ]; then
  log "installing codacy-analysis $CODACY_ANALYSIS_VERSION"
  # Advisory tool: a failed install must not stop the toolchains `just check` needs.
  npm install --global --silent "@codacy/analysis-cli@$CODACY_ANALYSIS_VERSION" ||
    log "codacy-analysis install failed; just codacy will skip"
fi

sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
cmdline_marker="$ANDROID_HOME/cmdline-tools/latest/.table-talk-build"
if [ ! -x "$sdkmanager" ] || [ "$(cat "$cmdline_marker" 2>/dev/null)" != "$ANDROID_CMDLINE_TOOLS_BUILD" ]; then
  log "installing Android command-line tools $ANDROID_CMDLINE_TOOLS_BUILD"
  new_tmp
  curl -fsSL -o "$tmp/tools.zip" \
    "https://dl.google.com/android/repository/commandlinetools-linux-${ANDROID_CMDLINE_TOOLS_BUILD}_latest.zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  echo "$ANDROID_CMDLINE_TOOLS_BUILD" > "$cmdline_marker"
fi
if [ ! -d "$ANDROID_HOME/${ANDROID_PLATFORM//;//}" ] || [ ! -d "$ANDROID_HOME/${ANDROID_BUILD_TOOLS//;//}" ] ||
  [ ! -d "$ANDROID_HOME/${ANDROID_NDK//;//}" ] || [ ! -d "$ANDROID_HOME/${ANDROID_CMAKE//;//}" ] ||
  [ ! -x "$ANDROID_HOME/platform-tools/adb" ]; then
  need_java
  log "installing platform-tools, $ANDROID_PLATFORM, $ANDROID_BUILD_TOOLS, $ANDROID_NDK and $ANDROID_CMAKE"
  # No licence step: this sdkmanager build accepts licences itself ("--licenses is no longer
  # needed"), checked with an empty licences directory.
  "$sdkmanager" --install "platform-tools" "$ANDROID_PLATFORM" "$ANDROID_BUILD_TOOLS" \
    "$ANDROID_NDK" "$ANDROID_CMAKE" >/dev/null
fi

if [ ! -x "$SWIFT_DIR/usr/bin/swift" ]; then
  log "installing Swift $SWIFT_VERSION"
  new_tmp
  name="swift-${SWIFT_VERSION}-RELEASE-ubuntu24.04"
  # The toolchain is about 1 GB; resume if the connection drops part-way.
  curl -fsSL --retry 5 --retry-all-errors -C - -o "$tmp/swift.tar.gz" \
    "https://download.swift.org/swift-${SWIFT_VERSION}-release/ubuntu2404/swift-${SWIFT_VERSION}-RELEASE/${name}.tar.gz"
  tar -xzf "$tmp/swift.tar.gz" -C "$tmp"
  rm -rf "$SWIFT_DIR"
  mv "$tmp/$name" "$SWIFT_DIR"
fi

if [ ! -x "$SWIFTLINT_DIR/swiftlint" ]; then
  log "installing SwiftLint $SWIFTLINT_VERSION"
  new_tmp
  curl -fsSL --retry 5 -o "$tmp/swiftlint.zip" \
    "https://github.com/realm/SwiftLint/releases/download/${SWIFTLINT_VERSION}/swiftlint_linux_amd64.zip"
  echo "$SWIFTLINT_SHA256  $tmp/swiftlint.zip" | sha256sum --check --status
  # Not the static build: it can't load SourceKit, so it skips the rules that need it.
  unzip -q "$tmp/swiftlint.zip" swiftlint -d "$tmp"
  mkdir -p "$SWIFTLINT_DIR"
  mv "$tmp/swiftlint" "$SWIFTLINT_DIR/swiftlint"
fi

# Print the environment for the caller (the SessionStart hook appends it to $CLAUDE_ENV_FILE).
echo "export ANDROID_HOME=\"$ANDROID_HOME\""
# SwiftLint loads SourceKit from the Swift toolchain.
echo "export LINUX_SOURCEKIT_LIB_PATH=\"$SWIFT_DIR/usr/lib\""
echo "export PATH=\"$SWIFTLINT_DIR:$SWIFT_DIR/usr/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:\$PATH\""
