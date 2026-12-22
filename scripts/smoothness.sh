#!/usr/bin/env bash
# Installs a release APK and says how smoothly its first page moves, or with --player what comes over a video that plays,
# or with --lists the page of an account's channels, which needs somebody signed in: a remote's keys are tapped and held
# in many ways, and Android tells how long each frame took. Run it for every change to what a page or the player draws.
# Only the Shield's result counts, an emulator's is the PC's; keep the screen's mirror (scrcpy) closed, which costs the
# Shield frames.
#
# Usage: scripts/smoothness.sh [--shield-ok] [--player | --lists] <apk>
# Device: as scripts/smoke.sh. It wakes the Shield, and with it the TV: put it back to sleep after.
# Takes about two minutes; prints a table and "Smoothness: PASS" or FAIL (the limits are in smoothness.py).
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error smoothness
export MSYS_NO_PATHCONV=1

shield_ok=0
what=
if [ "${1:-}" = "--shield-ok" ]; then shield_ok=1; shift; fi
case "${1:-}" in --player | --lists) what=$1; shift ;; esac
apk=${1:?usage: scripts/smoothness.sh [--shield-ok] [--player | --lists] <apk>}
if command -v cygpath > /dev/null; then apk=$(cygpath -m "$apk"); fi
device="${CATHODE_DEVICE:-emulator-5580}"
adb=$(sdk_tool platform-tools/adb)
script=$(python3 "$(cathode_root)/scripts/smoothness.py" keys $what | tr -d '\r')

# Opens the first of the smoke run's videos and waits up to 60 s until Android hears that it plays.
start_video() {
  local id deadline=$((SECONDS + 60))
  id=$(sed -n 's/.*BIG_BUCK_BUNNY = "\(.*\)"/\1/p' "$(cathode_root)/app/src/main/kotlin/io/github/andrianleah/cathode/TestVideos.kt")
  "$adb" -s "$device" shell am start -S -W -n "$cathode_package/.MainActivity" --es videoId "$id" > /dev/null
  until "$adb" -s "$device" shell dumpsys media_session | grep -A 12 "$cathode_package/player" | grep -q "state=3"; do
    [ "$SECONDS" -lt "$deadline" ] || return 1
    sleep 1
  done
}

check_device "$device" "$shield_ok"
install_apk "$device" "$apk"
"$adb" -s "$device" shell input keyevent KEYCODE_WAKEUP
# The first run after an install does not count: the graphics driver compiles, once, what draws each shape.
for _ in uncounted counted; do
  if [ "$what" = --player ]; then
    start_video || { echo "FAIL smoothness: no video plays within 60 s"; exit 1; }
  else
    start_cathode "$device" || { echo "FAIL smoothness: no video card with the focus within 60 s"; exit 1; }
  fi
  sleep 4
  answer=$("$adb" -s "$device" shell "$script")
done
python3 "$(cathode_root)/scripts/smoothness.py" report $what <<<"$answer" || exit 1
