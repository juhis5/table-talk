#!/bin/bash
# SessionStart hook: in Claude Code cloud sessions, install the toolchains `just check` needs
# and put them on PATH for the session. Does nothing on the owner's machines.
set -euo pipefail

if [ "${CLAUDE_CODE_REMOTE:-}" != "true" ]; then
  exit 0
fi

cd "${CLAUDE_PROJECT_DIR:-.}"
env_lines="$(./scripts/cloud-setup.sh)"
lefthook install >/dev/null 2>&1 || echo "session-start: lefthook install failed" >&2
if [ -n "${CLAUDE_ENV_FILE:-}" ]; then
  echo "$env_lines" >> "$CLAUDE_ENV_FILE"
fi
