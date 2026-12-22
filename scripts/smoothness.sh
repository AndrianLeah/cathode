#!/usr/bin/env bash
# Installs a release APK and says how smoothly its first page moves: a remote's keys are tapped and held in ten ways,
# and Android tells how long each frame took. Run it for every change to what a page draws. Only the Shield's result
# counts, an emulator's is the PC's; keep the screen's mirror (scrcpy) closed, which costs the Shield frames.
#
# Usage: scripts/smoothness.sh [--shield-ok] <apk>
# Device: as scripts/smoke.sh. It wakes the Shield, and with it the TV: put it back to sleep after.
# Takes about a minute and a half; prints a table and "Smoothness: PASS" or FAIL (the limits are in smoothness.py).
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error smoothness
export MSYS_NO_PATHCONV=1

shield_ok=0
if [ "${1:-}" = "--shield-ok" ]; then shield_ok=1; shift; fi
apk=${1:?usage: scripts/smoothness.sh [--shield-ok] <apk>}
if command -v cygpath > /dev/null; then apk=$(cygpath -m "$apk"); fi
device="${CATHODE_DEVICE:-emulator-5580}"
adb=$(sdk_tool platform-tools/adb)
script=$(python3 "$(cathode_root)/scripts/smoothness.py" keys | tr -d '\r')

check_device "$device" "$shield_ok"
install_apk "$device" "$apk"
"$adb" -s "$device" shell input keyevent KEYCODE_WAKEUP
# The first run after an install does not count: the graphics driver compiles, once, what draws each shape.
for _ in uncounted counted; do
  start_cathode "$device" || { echo "FAIL smoothness: no video card with the focus within 60 s"; exit 1; }
  sleep 4
  answer=$("$adb" -s "$device" shell "$script")
done
python3 "$(cathode_root)/scripts/smoothness.py" report <<<"$answer" || exit 1
