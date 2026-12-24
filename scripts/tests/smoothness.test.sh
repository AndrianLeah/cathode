#!/usr/bin/env bash
# Tests of scripts/smoothness.py: what it makes of the frames Android reports.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

# A scenario's part of the device's answer: how many frames missed their turn, then how long each took, in ms.
part() {
  local missed=$1 ms
  shift
  echo "@@"
  echo "Number Missed Vsync: $missed"
  echo "Flags,IntendedVsync,Vsync,SyncQueued,SyncStart,FrameCompleted,"
  for ms in "$@"; do echo "0,1000000,1000000,$((ms * 500000 + 1000000)),$((ms * 500000 + 1000000)),$((ms * 1000000 + 1000000)),"; done
  echo "1,1000000,1000000,1000000,1000000,900000000," # Flagged: Android itself says not to count it.
}
report() { python3 "$here/../smoothness.py" report 2>&1 | tr -d '\r'; }
smooth() { for _ in 1 2 3 4 5 6 7 8 9; do part 0 10 10 10 10 10; done; }

out=$({ smooth; part 0 10 10 10 12 14; } | report)
assert_contains "$out" "50 frames, 0 missed, 0 (0 %) over 16.7 ms, the longest 14 ms" "it counts the frames"
assert_contains "$out" "Smoothness: PASS" "a page whose frames are all in time passes"
assert_contains "$out" "$(printf '%-14s%6d%8d%8d%9d' "quick mix" 5 0 0 14)" "and it says so for each way of moving"

frame() { echo "0,1000000,$(($1 * 1000000 + 1000000)),$((($1 + $2) * 1000000 + 1000000)),$((($1 + $2) * 1000000 + 1000000)),$((($1 + $2 + $3) * 1000000 + 1000000)),"; }
out=$({ smooth; part 0 10; frame 0 26 6; frame 20 5 15; } | report)
assert_contains "$out" "$(printf '%9d   26, 15   5 + 15 + 20' 40)" "of the longest it says what it was made of, waiting for the one before too"
assert_contains "$({ smooth; part 1 10 10 10 10 60; } | report)" "Smoothness: FAIL" "one long frame fails"
assert_contains "$({ smooth; part 0 10 10 10 18 18; } | report)" "Smoothness: FAIL" "so do too many slightly slow ones"
assert_contains "$(smooth | report)" "FAIL smoothness: 9 of 10" "an answer cut short is no result"
assert_contains "$({ smooth; part 0 10; } | python3 "$here/../smoothness.py" report --player)" "FAIL smoothness: 10 of" "the player has its own ways of moving"
keys=$(python3 "$here/../smoothness.py" keys | tr -d '\r')
assert_contains "$keys" "hid -" "it presses the keys of a remote"
assert_eq "" "$(bash -n <<<"$keys" 2>&1)" "with a script that a shell can read"
keys=$(python3 "$here/../smoothness.py" keys --player | tr -d '\r')
assert_eq "" "$(bash -n <<<"$keys" 2>&1)" "and so is the player's"
player=$keys
chat=$(python3 "$here/../smoothness.py" keys --chat | tr -d '\r')
assert_eq "" "$(bash -n <<<"$chat" 2>&1)" "and a live chat's"
keys=$(python3 "$here/../smoothness.py" keys --lists | tr -d '\r')
assert_contains "$keys" "hid -" "an account's lists have their own ways of moving too"
assert_eq "" "$(bash -n <<<"$keys" 2>&1)" "in a script that a shell can read"
assert_contains "$({ smooth; part 0 10; } | python3 "$here/../smoothness.py" report --lists)" "FAIL smoothness: 10 of 9" "and are measured whole"
assert_contains "$(bash "$here/../smoothness.sh" --lists 2>&1)" "usage: scripts/smoothness.sh [--shield-ok] [--compact | --settings | --player | --lists | --search | --chat <video id>] <apk>" "smoothness.sh knows them"
keys=$(python3 "$here/../smoothness.py" keys --search | tr -d '\r')
assert_eq "" "$(bash -n <<<"$keys" 2>&1)" "a search has a script that a shell can read"
# N, A, S and A as a keyboard sends them.
assert_contains "$(grep -oE '"report":\[0,0,(17|4|22),' <<<"$keys" | tr -dc '0-9,\n' | tr '\n' ' ')" "0,0,17, 0,0,4, 0,0,22, 0,0,4," "in which it types a word"
searched=$(for _ in {1..13}; do part 0 10; done)
assert_contains "$(python3 "$here/../smoothness.py" report --search <<<"$searched")" "Smoothness: PASS" "and is measured whole"
assert_contains "$(python3 "$here/../smoothness.py" report --search <<<"$searched
a video opened")" "FAIL smoothness: the first result is a video" "unless it opens a video, not a channel"
# On a device that shows $1, and does the rest in no time: the ways it measured, of $2 or of a search.
ways_with() {
  (
    screen=$1
    sleep() { :; }
    dumpsys() { :; }
    hid() { cat > /dev/null; }
    uiautomator() { [ "$2" != /dev/stdout ] || echo "$screen"; } # /dev/tty is not what a script reads.
    input() { :; }
    eval "${2:-$keys}"
  ) | grep -c "@@"
}
assert_eq 13 "$(ways_with '<node content-desc="NASA, 15.2M subscribers" focused="true" />')" "it goes down to what was found while typing"
assert_eq 9 "$(ways_with '<node content-desc="NASA, 15.2M subscribers" focused="false" />')" "and presses OK on the channel alone: on a key it would type"
assert_eq 6 "$(ways_with '<node content-desc="nasa live" />')" "and stops before, should that not be there: it would search as who is signed in"
assert_contains "$(bash "$here/../smoothness.sh" --search 2>&1)" "usage: scripts/smoothness.sh" "smoothness.sh knows it"
# A button that is a word has it in a node of its own.
word='<node text="" content-desc="" focused="true" bounds="[1,1][2,2]"><node text="Description" content-desc="" focused="false" /></node>'
beside="$word"'<node content-desc="Comments" focused="true" />'
assert_eq 19 "$(ways_with "$beside" "$player")" "over a video it goes to the comments and the description, too"
assert_eq 12 "$(ways_with '<node content-desc="Comments" focused="false" />' "$player")" "and stops before, should the focus not get there"
assert_eq 16 "$(ways_with "${beside/true/false}" "$player")" "nor to a word"
assert_eq 12 "$(ways_with '' "$player")" "or the screen not be told"
assert_eq 3 "$(grep -oE 'MEDIA_PAUSE; sleep 1; echo [^;]*\[0,0,79,' <<<"$player$chat" | wc -l)" "it looks from the last button on: controls that went and came again have the focus on play"
assert_eq "" "$(grep -oE 'exit 1; [^@]*MEDIA_PLAY' <<<"$player$chat")" "it presses the button first and plays after: that puts the controls away"
assert_eq 17 "$(ways_with '<node content-desc="Live chat" focused="true" />' "$chat")" "a live chat is measured for thirty seconds"
assert_eq 1 "$(ways_with "$beside" "$chat")" "unless the video has none"
assert_contains "$(bash "$here/../smoothness.sh" --chat 2>&1)" "usage: scripts/smoothness.sh" "smoothness.sh asks which stream"
assert_eq "$(python3 "$here/../smoothness.py" keys)" "$(python3 "$here/../smoothness.py" keys --compact)" "a compact Home is gone through as the other is"
assert_contains "$({ smooth; part 0 10; } | python3 "$here/../smoothness.py" report --compact)" "Smoothness: PASS" "and measured as whole"
assert_contains "$(bash "$here/../smoothness.sh" --compact 2>&1)" "usage: scripts/smoothness.sh" "smoothness.sh knows it"
settings=$(python3 "$here/../smoothness.py" keys --settings | tr -d '\r')
assert_eq "" "$(bash -n <<<"$settings" 2>&1)" "Settings has a script that a shell can read"
assert_eq 9 "$(ways_with '<node content-desc="Settings" focused="true" />' "$settings")" "and ways of moving of its own"
assert_contains "$(for _ in {1..9}; do part 0 10; done | python3 "$here/../smoothness.py" report --settings)" "Smoothness: PASS" "and is measured whole"
assert_contains "$(bash "$here/../smoothness.sh" --settings 2>&1)" "usage: scripts/smoothness.sh" "smoothness.sh knows it too"
