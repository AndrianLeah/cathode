#!/usr/bin/env bash
# Installs an APK, starts it and waits for a video card with the focus on its screen, then runs the smoke run (SmokeRun
# in the app): Home loads, then a video plays past two seconds, then a second one plays in the same player screen.
#
# Usage: scripts/smoke.sh [--shield-ok] <apk> [extra am-start arguments, e.g. --ei dataSource 2]
# Device: $CATHODE_DEVICE, default emulator-5580 (Cathode_API30). An emulator must be Cathode_API30 or Cathode_API26;
# the Shield (192.168.1.142:5555) only with --shield-ok, given once Andrian has said yes in chat.
# Prints "PASS screen" and the run's lines (PASS, SKIP, FAIL, DONE); exits 1 on a FAIL, or when no card comes within
# 60 s or no DONE within 180 s. Home is SKIPped when the service sends an empty Home, as it sometimes does when not
# signed in.
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error smoke
export MSYS_NO_PATHCONV=1

shield_ok=0
if [ "${1:-}" = "--shield-ok" ]; then shield_ok=1; shift; fi
apk=${1:?usage: scripts/smoke.sh [--shield-ok] <apk> [extra am-start arguments]}
shift
# adb.exe needs a Windows path, and MSYS_NO_PATHCONV (for the device paths below) stops Git Bash converting it.
if command -v cygpath > /dev/null; then apk=$(cygpath -m "$apk"); fi

device="${CATHODE_DEVICE:-emulator-5580}"
adb=$(sdk_tool platform-tools/adb)
package=io.github.andrianleah.cathode

if [ "$device" = "192.168.1.142:5555" ] && [ "$shield_ok" -ne 1 ]; then
  echo "Refusing the Shield without --shield-ok (Andrian's OK in chat)" >&2
  exit 1
fi
if [[ "$device" == emulator-* ]]; then
  avd=$("$adb" -s "$device" emu avd name | head -1 | tr -d '\r')
  case "$avd" in
    Cathode_API30 | Cathode_API26) ;;
    *) echo "Refusing $device: it runs '$avd', not Cathode_API30 or Cathode_API26" >&2; exit 1 ;;
  esac
fi

"$adb" -s "$device" install -r "$apk" > /dev/null

"$adb" -s "$device" shell am start -S -W -n "$package/.MainActivity" > /dev/null
card=
deadline=$((SECONDS + 60))
until [ -n "$card" ] || [ "$SECONDS" -ge "$deadline" ]; do
  # It answers with an error, not a dump, while the screen moves.
  card=$("$adb" -s "$device" exec-out uiautomator dump /dev/tty 2>/dev/null | focused_card) || true
done
[ -n "$card" ] || { echo "FAIL screen: no video card with the focus within 60 s"; exit 1; }
echo "PASS screen"

# The run's lines are streamed to a file from before the start: the engine logs so much that logcat's ring buffer
# would drop the early ones before the end of the run.
log=$(mktemp)
"$adb" -s "$device" logcat -c || true  # hygiene only: lines are told apart by PID
"$adb" -s "$device" logcat -v brief -s CathodeSmoke:* > "$log" 2>&1 &
logcat_pid=$!
trap 'kill "$logcat_pid" 2>/dev/null || true; rm -f "$log"' EXIT

"$adb" -s "$device" shell am start -S -W -n "$package/.MainActivity" --ez smoke true "$@" > /dev/null
# Only this run's process counts: logcat -c does not always clear the last run's lines before the stream starts.
pid=$("$adb" -s "$device" shell pidof "$package" | tr -d '\r')
[ -n "$pid" ] || { echo "FAIL smoke: $package is not running after the start" >&2; exit 1; }
ours() { grep -E "CathodeSmoke\( *$pid\): (PASS|SKIP|FAIL|DONE)" "$log" || true; }

for _ in $(seq 1 90); do
  if ours | grep -qE 'FAIL|DONE'; then break; fi
  sleep 2
done

lines=$(ours | sed -E 's/^.*CathodeSmoke\( *[0-9]+\): //')
echo "$lines"
if grep -q FAIL <<<"$lines"; then exit 1; fi
if ! grep -q DONE <<<"$lines"; then
  echo "FAIL smoke: no DONE within 180 s"
  exit 1
fi
