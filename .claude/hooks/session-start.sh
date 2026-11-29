#!/bin/bash
# SessionStart hook: in Claude Code cloud sessions, install the toolchains `just check` needs
# and put them on PATH for the session. Does nothing on the owner's machines.
set -euo pipefail

if [ "${CLAUDE_CODE_REMOTE:-}" != "true" ]; then
  exit 0
fi

cd "${CLAUDE_PROJECT_DIR:-.}"
env_lines="$(./scripts/cloud-setup.sh)"
if [ -n "${CLAUDE_ENV_FILE:-}" ]; then
  echo "$env_lines" >> "$CLAUDE_ENV_FILE"
fi
