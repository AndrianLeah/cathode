#!/usr/bin/env python3
"""What scripts/smoothness.sh asks of a device, and what it makes of the answer.

Usage: smoothness.py keys [--compact | --settings | --player | --lists | --search | --chat]
           prints the script to run on the device: it presses a remote's keys, in many ways of moving through a page of
           rows, through the settings, over a video that plays and through what stands beside it, from the first page to
           an account's channels and through their videos, or to Search, through what a word finds and into the channel
           it finds first, or it watches a live chat, and prints what Android says of the frames of each
       smoothness.py report [--compact | --settings | --player | --lists | --search | --chat]
           reads that on stdin and prints a table; exits 1 past the limits below
"""
import json
import re
import sys

PACKAGE = "io.github.andrianleah.cathode"
FRAME = 16.7  # ms, at 60 Hz.
MOST_SLOW, LONGEST = 0.03, 50  # The share of frames that may take longer than FRAME, and the ms none may take.

# A USB keyboard, which Android takes for a remote; a key held on it repeats as a remote's does.
KEYBOARD = [5, 1, 9, 6, 161, 1, 5, 7, 25, 224, 41, 231, 21, 0, 37, 1, 117, 1, 149, 8, 129, 2, 149, 1, 117, 8, 129, 1,
            149, 6, 117, 8, 21, 0, 38, 241, 0, 5, 7, 25, 0, 41, 241, 129, 0, 192]
RIGHT, LEFT, DOWN, UP, OK, BACK = 0x4F, 0x50, 0x51, 0x52, 0x28, 0xF1

SEARCHED = "nasa"  # A name whose own channel is the first thing found.
VIDEO_OPENED = "a video opened"


def say(**command):
    return "echo '" + json.dumps({"id": 1, **command}, separators=(",", ":")) + "'; "


def hold(key, seconds):
    keyboard = lambda pressed: say(command="report", report=[0, 0, pressed, 0, 0, 0, 0, 0])
    return f"{keyboard(key)}sleep {seconds}; {keyboard(0)}"


def tap(key, times, pause=0.3):
    return (hold(key, 0.04) + f"sleep {pause}; ") * times


def type_letters(letters):
    return "".join(tap(ord(letter) - ord("a") + 4, 1) for letter in letters)


# Each way of moving, and how to come back from it uncounted. Android keeps the last 120 frames, two seconds of them.
PAGE = {
    "taps right": (tap(RIGHT, 5), ""),
    "hold right": (hold(RIGHT, 1.5), ""),
    "hold left": (hold(LEFT, 1.8), ""),
    "taps down": (tap(DOWN, 4, 0.4), ""),
    "taps right 2": (tap(RIGHT, 5), ""),
    "hold up": (hold(UP, 1.4), ""),
    "hold down": (hold(DOWN, 1.4), ""),
    "hold right 2": (hold(RIGHT, 1.5), hold(LEFT, 1.8)),
    "menu": (tap(LEFT, 1, 0.7) + tap(RIGHT, 1, 0.7), ""),
    "quick mix": (tap(DOWN, 3, 0.08) + tap(RIGHT, 4, 0.08) + tap(UP, 3, 0.08) + tap(LEFT, 3, 0.08), ""),
}


# From the first page, in English and with nothing set: what is changed here goes when the app closes.
SETTINGS = {
    "page opens": (tap(LEFT, 1, 0.7) + tap(DOWN, 4, 0.15) + tap(OK, 1, 1.5), ""),
    "taps down": (tap(DOWN, 7, 0.25), ""),
    "hold up": (hold(UP, 1.2), ""),
    "hold down": (hold(DOWN, 1.2), hold(UP, 1.2) + tap(DOWN, 1)),
    "languages": (tap(RIGHT, 1, 0.5) + tap(DOWN, 3) + tap(RIGHT, 1) + tap(LEFT, 1) + tap(UP, 2), ""),
    "another one": (tap(OK, 1, 1.2), tap(UP, 1)),
    "and back": (tap(OK, 1, 1.2), tap(LEFT, 1) + tap(DOWN, 1)),
    "compact home": (tap(OK, 2, 0.7), tap(DOWN, 1)),
    "what to skip": (tap(OK, 1, 1) + tap(DOWN, 3) + tap(OK, 2) + tap(BACK, 1, 0.8), ""),
}


def go_to(button):
    """Goes to a button of the player's controls, or behind what is beside the video, from the last one on, and stops
    where there is none: which are there depends on who is signed in. The video waits from here on, or the screen could
    not be looked at: [PLAY] once something is open."""
    look = "seen=$(uiautomator dump /dev/stdout 2> /dev/null); "
    # A button that is an icon is described, one that is a word has it in the node that follows.
    focused = f"""desc="{button}"[^>]*focused="true"|focused="true"[^>]*><node[^>]* text="{button}\""""
    there = f"""echo "$seen" | grep -qE '{focused}' && break; """
    way = f"""case "$seen" in "") continue ;; *'="{button}"'*) {tap(LEFT, 1)};; *) {tap(BACK, 1, 1)};; esac; """
    return f"input keyevent KEYCODE_MEDIA_PAUSE; sleep 1; {tap(RIGHT, 8, 0.1)}at=; for at in $(seq 12) lost; do {look}{there}{way}done; " + \
        '[ "$at" != lost ] || exit 1; '


PLAY = "input keyevent KEYCODE_MEDIA_PLAY; "  # Beside the video, that is: over it, it puts the controls away.
JUMP = "sleep 3; "  # The video goes where you aimed, and loads there.
PLAYER = {
    "controls come": (tap(UP, 1, 0.6), ""),
    "controls go": (tap(BACK, 1, 0.6), ""),
    "aim": (tap(RIGHT, 4, 0.25), JUMP),
    "hold right": (hold(RIGHT, 1.3), JUMP),
    "hold left": (hold(LEFT, 1.4), JUMP + tap(UP, 1, 1)),
    "up next": (tap(DOWN, 1, 0.7), ""),
    "its row": (tap(RIGHT, 5), ""),
    "its row held": (hold(LEFT, 1.4), ""),
    "controls again": (tap(UP, 1, 0.7), tap(RIGHT, 8)),
    "step aside": (tap(OK, 1, 1), ""),
    "settings": (tap(RIGHT, 2) + tap(DOWN, 2) + tap(UP, 2), ""),
    "step back": (tap(BACK, 1, 1), go_to("Comments")),
    "comments": (tap(OK, 1, 1), PLAY + "sleep 3; "),
    "down them": (tap(DOWN, 8, 0.4), ""),
    "held up": (hold(UP, 1.6), "sleep 1; "),
    "replies": (tap(OK, 1, 2) + tap(DOWN, 2, 0.4) + tap(BACK, 1, 0.8), go_to("Description")),
    "description": (tap(OK, 1, 1), PLAY + "sleep 0.5; "),
    "down it": (tap(DOWN, 4) + hold(DOWN, 1.2) + hold(UP, 1), ""),
    "and back": (tap(BACK, 1, 1), ""),
}
# Half a minute of it, in parts: Android keeps no more than two seconds.
CHAT = {
    "controls come": (tap(UP, 1, 0.6), go_to("Live chat")),
    "chat opens": (tap(OK, 1, 1.5), PLAY + "sleep 2; "),
    **{f"chat {part}": ("sleep 1.5; ", "") for part in range(1, 16)},
}

LISTS = {
    "page opens": (tap(LEFT, 1, 0.7) + tap(DOWN, 1, 0.5) + tap(OK, 1, 2), "sleep 2; " + tap(LEFT, 1, 1)),
    "taps down": (tap(DOWN, 5, 0.5), "sleep 2; "),
    "hold down": (hold(DOWN, 1.5), ""),
    "hold up": (hold(UP, 1.8), "sleep 2; "),
    "to the grid": (tap(RIGHT, 3) + tap(LEFT, 2), ""),
    "grid taps down": (tap(DOWN, 4, 0.4), ""),
    "grid held down": (hold(DOWN, 1.5), ""),
    "grid held up": (hold(UP, 1.5), ""),
    "to the column": (tap(LEFT, 1, 0.7) + tap(RIGHT, 1, 0.7), ""),
}

def stop_unless_channel(focused=""):
    """Stops where the channel searched for does not show or, if asked, is not [focused]."""
    return f"uiautomator dump /dev/stdout 2> /dev/null | grep -qiE 'desc=\"{SEARCHED}, [^>]*{focused}' || exit 1; "


# What is found may be a single row: more of them are gone through in the channel.
SEARCH = {
    "page opens": (tap(LEFT, 1, 0.7) + tap(UP, 1, 0.5) + tap(OK, 1, 2), "sleep 1; "),
    "hold right": (hold(RIGHT, 1.5), ""),
    "hold left": (hold(LEFT, 1.8), ""),
    "keys up, down": (tap(DOWN, 3) + tap(UP, 3), ""),
    "types": (type_letters(SEARCHED[:-1]), ""),
    # Down before there are results would be a search of the account's, if somebody is signed in.
    "results come": (type_letters(SEARCHED[-1]) + "sleep 3; ", stop_unless_channel()),
    "down to them": (tap(DOWN, 4, 0.6), ""),
    "hold right 2": (hold(RIGHT, 1.5), hold(LEFT, 1.8)),
    "to the keys": (tap(UP, 1, 1) + tap(DOWN, 1, 1), stop_unless_channel('focused="true"')),
    "a channel": (
        tap(OK, 1, 2),
        f"sleep 2; dumpsys activity activities | grep -q 'ResumedActivity.*PlaybackActivity' && echo '{VIDEO_OPENED}' >&3; ",
    ),
    "its rows": (tap(DOWN, 3, 0.5) + tap(RIGHT, 3), ""),
    "its rows held": (hold(DOWN, 1.4) + hold(UP, 1.4), ""),
    "back": (tap(BACK, 1, 1.5), ""),
}


def keys(moves):
    frames = f"dumpsys gfxinfo {PACKAGE}"
    steps = say(command="register", name="Cathode remote", vid=0x18D1, pid=0x2C42, bus="usb", descriptor=KEYBOARD)
    steps += "sleep 3; "
    for move, back in moves.values():
        steps += f"{frames} reset > /dev/null; {move}sleep 0.5; echo @@ >&3; {frames} framestats >&3; {back}sleep 0.4; "
    # Only what Android says of the frames goes to the answer: the rest is for the keyboard.
    return f"{{ {{ {steps}}} | hid -; }} 3>&1 > /dev/null 2>&1"


def frames(part):
    """How long each frame of a part took, with its share on the main thread and in drawing, in ms."""
    head = None
    for line in map(str.strip, part.splitlines()):
        values = line.strip(",").split(",")
        if values[0] == "Flags":
            head = values
        elif head and len(values) == len(head) and values[0] == "0":
            frame = dict(zip(head, map(int, values)))
            took = lambda start, end: (frame[end] - frame[start]) / 1e6
            yield (took("IntendedVsync", "FrameCompleted"), took("Vsync", "SyncQueued"), took("SyncStart", "FrameCompleted"))


def report(moves, answer):
    if VIDEO_OPENED in answer:
        print(f"FAIL smoothness: the first result is a video, not the channel \"{SEARCHED}\"")
        return 1
    parts = answer.split("@@")[1:]
    if len(parts) != len(moves):
        print(f"FAIL smoothness: {len(parts)} of {len(moves)} ways of moving were measured")
        return 1
    print(f"{'':14}{'frames':>6}{'missed':>8}{'slow':>8}{'longest':>9}   main thread, drawing: the longest"
          "   the longest frame: main thread + drawing + waiting for its turn")
    all_frames, all_missed = [], 0
    for name, part in zip(moves, parts):
        took = list(frames(part))
        if not took:
            print(f"FAIL smoothness: nothing moved with \"{name}\"")
            return 1
        missed = int(re.search(r"Number Missed Vsync: (\d+)", part)[1])
        total, main, drawing = zip(*took)
        longest, its_main, its_drawing = max(took)
        print(f"{name:14}{len(took):6}{missed:8}{sum(ms > FRAME for ms in total):8}{longest:9.0f}"
              f"   {max(main):.0f}, {max(drawing):.0f}   {its_main:.0f} + {its_drawing:.0f} + {longest - its_main - its_drawing:.0f}")
        all_frames += total
        all_missed += missed
    slow = sum(ms > FRAME for ms in all_frames)
    share = slow / len(all_frames)
    print(f"{len(all_frames)} frames, {all_missed} missed, {slow} ({share * 100:.0f} %) over {FRAME} ms, "
          f"the longest {max(all_frames):.0f} ms")
    smooth = share <= MOST_SLOW and max(all_frames) <= LONGEST
    print("Smoothness: PASS" if smooth else f"Smoothness: FAIL (at most {MOST_SLOW * 100:.0f} % over {FRAME} ms, none over {LONGEST})")
    return 0 if smooth else 1


if __name__ == "__main__":
    asked, *of = sys.argv[1:] or [""]
    ways = {(): PAGE, ("--compact",): PAGE, ("--settings",): SETTINGS, ("--player",): PLAYER, ("--lists",): LISTS, ("--search",): SEARCH,
            ("--chat",): CHAT}.get(tuple(of))
    if asked == "keys" and ways:
        print(keys(ways))
    elif asked == "report" and ways:
        sys.exit(report(ways, sys.stdin.read()))
    else:
        sys.exit(__doc__)
