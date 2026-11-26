#!/usr/bin/env bash
# Disable only QuickUnlock, then restart SystemUI. Does not touch lock credentials.
set -euo pipefail

adb="${ADB:-adb.exe}"
if [[ $# -gt 1 || ( $# -eq 1 && "$1" != "--check" ) ]]; then
    printf 'Usage: %s [--check]\n' "$0" >&2
    exit 2
fi
if [[ "${1:-}" == "--check" ]]; then
    "$adb" get-state
    "$adb" shell 'su -c "/data/adb/lspd/cli status"'
    "$adb" shell 'command -v killall'
    exit 0
fi

"$adb" wait-for-device
# Confirm the module is disabled before terminating the current hooked process.
"$adb" shell 'su -c "/data/adb/lspd/cli modules disable io.github.libxposed.example"'
status=$("$adb" shell 'su -c "/data/adb/lspd/cli --json modules ls"')
printf '%s' "$status" | python3 -c '
import json, sys
result = json.load(sys.stdin)
assert result.get("success"), "Cannot verify module state"
assert any(row.get("PACKAGE") == "io.github.libxposed.example"
           and row.get("STATUS") == "disabled" for row in result.get("data", [])), \
    "QuickUnlock is not confirmed disabled; refusing to restart SystemUI"
'
printf 'QuickUnlock disabled. Restarting SystemUI.\n'
"$adb" shell 'su -c "killall com.android.systemui"'
