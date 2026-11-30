#!/usr/bin/env bash
# Starts the desktop launcher, waits, and fails if it died or logged a crash. Usage: desktop-smoke.sh <launcher-path>
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "usage: desktop-smoke.sh <launcher-path>" >&2
  exit 2
fi

LOG=$(mktemp)
"$1" >"$LOG" 2>&1 &
PID=$!
trap 'kill "$PID" 2>/dev/null || true; rm -f "$LOG"' EXIT

sleep 20

# Narrow on purpose: a crash or launcher failure fails, a renderer fallback line does not.
if ! kill -0 "$PID" 2>/dev/null; then
  echo "app exited early:" >&2
  cat "$LOG" >&2
  exit 1
fi
if grep -E 'Exception in thread|Caused by:|Failed to launch JVM' "$LOG" >/dev/null; then
  echo "app logged a crash:" >&2
  cat "$LOG" >&2
  exit 1
fi
echo "smoke ok"
