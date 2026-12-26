#!/usr/bin/env bash
# Installs a release APK and says how smoothly its first page moves, or with --settings the page of the settings, with
# --player what comes over a video that plays, and beside it, with --lists the page of an account's channels, which
# needs somebody signed in, with --search the way from the keyboard to what a word finds, into a channel and back, or
# with --chat half a minute of the live chat of a stream, which must be live; any of them with --compact before it has
# the smaller cards. A remote's keys are tapped and held in many ways, and Android tells how long each frame took. The
# word is searched for without the account, and taken off the past searches after; the videos stay out of the history of
# whoever is signed in, and what is set on the device stays as it is.
# Run it for every change to what a page or the player draws.
# Only the Shield's result counts, an emulator's is the PC's; keep the screen's mirror (scrcpy) closed, which costs the
# Shield frames.
#
# Usage: scripts/smoothness.sh [--shield-ok] [--compact]
#          [--settings | --player | --lists | --search | --chat <video id>] <apk>
# Device: as scripts/smoke.sh, but not Android 8, whose `hid` cannot be a remote. It wakes the Shield, and with it the
# TV: put it back to sleep after.
# Takes about two minutes; prints a table and "Smoothness: PASS" or FAIL (the limits are in smoothness.py).
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error smoothness
export MSYS_NO_PATHCONV=1

shield_ok=0
compact=false
what=
if [ "${1:-}" = "--shield-ok" ]; then shield_ok=1; shift; fi
if [ "${1:-}" = "--compact" ]; then compact=true; shift; fi
stream=
case "${1:-}" in
  --settings | --player | --lists | --search) what=$1; shift ;;
  --chat) what=$1; stream=${2:-}; shift; [ $# -eq 0 ] || shift ;;
esac
apk=${1:?usage: scripts/smoothness.sh [--shield-ok] [--compact] [--settings | --player | --lists | --search | --chat <video id>] <apk>}
if command -v cygpath > /dev/null; then apk=$(cygpath -m "$apk"); fi
device="${CATHODE_DEVICE:-emulator-5580}"
adb=$(sdk_tool platform-tools/adb)
script=$(python3 "$(cathode_root)/scripts/smoothness.py" keys $what | tr -d '\r')

# Opens a video, by default the smoke run's with much to read beside it, and waits up to 60 s until Android hears that
# it plays.
start_video() {
  local id=${1:-} deadline=$((SECONDS + 60))
  [ -n "$id" ] || id=$(sed -n 's/.*SINTEL = "\(.*\)"/\1/p' "$(cathode_root)/app/src/main/kotlin/io/github/andrianleah/cathode/TestVideos.kt")
  launch_cathode "$device" --ez compact $compact --es videoId "$id"
  until "$adb" -s "$device" shell dumpsys media_session | grep -A 12 "$cathode_package/player" | grep -q "state=3"; do
    [ "$SECONDS" -lt "$deadline" ] || return 1
    sleep 1
  done
}

# Starts Cathode again and opens Search, where the last search stands first, and removes the word searched for, that one
# alone.
forget_searched() {
  local word
  word=$(sed -n 's/^SEARCHED = "\(.*\)".*/\1/p' "$(cathode_root)/scripts/smoothness.py")
  start_cathode "$device"
  "$adb" -s "$device" shell 'input keyevent KEYCODE_DPAD_LEFT; sleep 1; input keyevent KEYCODE_DPAD_UP; sleep 1; input keyevent KEYCODE_DPAD_CENTER'
  sleep 2
  "$adb" -s "$device" shell input keyevent $(printf 'KEYCODE_DPAD_UP %.0s' {1..3}) $(printf 'KEYCODE_DPAD_RIGHT %.0s' {1..12})
  await_focus "$device" 10 "Remove $word" && "$adb" -s "$device" shell input keyevent KEYCODE_DPAD_CENTER
}

check_device "$device" "$shield_ok"
trap 'close_cathode "$device"' EXIT
install_apk "$device" "$apk"
"$adb" -s "$device" shell input keyevent KEYCODE_WAKEUP
# The first run after an install does not count: the graphics driver compiles, once, what draws each shape.
for _ in uncounted counted; do
  if [ "$what" = --player ] || [ "$what" = --chat ]; then
    start_video "$stream" || { echo "FAIL smoothness: no video plays within 60 s"; exit 1; }
  else
    start_cathode "$device" --ez compact $compact || { echo "FAIL smoothness: no video card with the focus within 60 s"; exit 1; }
  fi
  sleep 4
  answer=$("$adb" -s "$device" shell "$script")
done
if [ "$what" = --search ]; then forget_searched || echo "The word searched for may still be among the past searches"; fi
python3 "$(cathode_root)/scripts/smoothness.py" report $what <<<"$answer" || exit 1
