#!/usr/bin/env bash
# Installs an APK, starts it and waits for a video card with the focus on its screen, goes by the rail to Settings and
# down its rows, then runs the smoke run (SmokeRun in the app): Home loads, then a video plays past two seconds, its
# comments, the replies to one and its description load, then a second one plays in the same player screen, then the
# lists of whoever is signed in load or, with nobody signed in, a search and the page of a channel. Last, the remote's
# pause key stops the video and brings the controls, with the focus on the play button. The videos stay out of the
# history of whoever is signed in, and what is set stays as it is.
#
# Usage: scripts/smoke.sh [--shield-ok] <apk> [extra am-start arguments, e.g. --ei dataSource 2]
# Device: $CATHODE_DEVICE, default emulator-5580 (Cathode_API30). An emulator must be Cathode_API30 or Cathode_API26;
# the Shield (192.168.1.142:5555) only with --shield-ok, given once Andrian has said yes in chat.
# Prints "PASS screen", "PASS settings", the run's lines (PASS, SKIP, FAIL, DONE) and "PASS controls"; exits 1 on a FAIL,
# or when no card comes within 60 s or no DONE within 180 s. The lists are SKIPped with nobody signed in, the search with
# somebody, and Home when the service sends an empty one, as it sometimes does with nobody.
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
package=$cathode_package

check_device "$device" "$shield_ok"
trap 'close_cathode "$device"' EXIT
install_apk "$device" "$apk"
start_cathode "$device" || { echo "FAIL screen: no video card with the focus within 60 s"; exit 1; }
echo "PASS screen"

# By the rail to Settings, its last section, and down its rows, none of which is changed.
press() { "$adb" -s "$device" shell input keyevent "$@"; }
press KEYCODE_DPAD_LEFT
await_focus "$device" 10 Home && press KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN &&
  await_focus "$device" 10 Settings && press KEYCODE_DPAD_CENTER && sleep 1 && press KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN &&
  await_focus "$device" 10 "Compact cards" &&
  press KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN KEYCODE_DPAD_DOWN &&
  await_focus "$device" 10 About || { echo "FAIL settings: the rail does not lead there, or its rows are not as they should"; exit 1; }
echo "PASS settings"

# The run's lines are streamed to a file from before the start: the engine logs so much that logcat's ring buffer
# would drop the early ones before the end of the run.
log=$(mktemp)
"$adb" -s "$device" logcat -c || true  # hygiene only: lines are told apart by PID
"$adb" -s "$device" logcat -v brief -s CathodeSmoke:* > "$log" 2>&1 &
logcat_pid=$!
trap 'kill "$logcat_pid" 2>/dev/null || true; rm -f "$log"; close_cathode "$device"' EXIT

launch_cathode "$device" --ez smoke true "$@"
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

# Paused, the controls stay: over a video that plays they are gone after 3 s, and one look at the screen can take longer.
"$adb" -s "$device" shell input keyevent KEYCODE_MEDIA_PAUSE
await_focus "$device" 10 Play || { echo "FAIL controls: the play button does not have the focus within 10 s"; exit 1; }
echo "PASS controls"
