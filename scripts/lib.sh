# What every script shares: where things are, which tool to call, how a failure is reported. Source it, never run it.
# Works under Git Bash on Windows and bash on Linux; tested by scripts/tests/lib.test.sh.

_cathode_scripts=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

_cathode_on_windows() {
  case "${OSTYPE:-}" in msys* | cygwin*) return 0 ;; esac
  return 1
}

# The repository root, in a form Gradle and Windows tools accept (F:/… under Git Bash).
cathode_root() {
  (cd "$_cathode_scripts/.." && (pwd -W 2>/dev/null || pwd))
}

# The files git tracks and those it would, given the patterns: a new file is read before it is committed, too.
repository_files() {
  git ls-files --cached --others --exclude-standard -- "$@"
}

# Reads the lines of a text into an array. Usage: lines_into <array> <text>
# Never with a here-string (<<<): bash writes one of about 64 KB into a pipe that nobody reads yet, and under Git Bash it
# then waits for good. The list of the repository's files is that long.
lines_into() {
  mapfile -t "$1" < <(printf '%s\n' "$2")
}

android_sdk() {
  echo "${ANDROID_HOME:-F:/Android/Sdk}"
}

exe_suffix() {
  if _cathode_on_windows; then echo .exe; fi
}

# A tool of the Android SDK by its path inside it: sdk_tool platform-tools/adb.
sdk_tool() {
  echo "$(android_sdk)/$1$(exe_suffix)"
}

# A tool from the newest build-tools: build_tool aapt2.
build_tool() {
  local newest
  newest=$(ls -d "$(android_sdk)"/build-tools/*/ 2>/dev/null | sort -V | tail -1)
  [ -n "$newest" ] || { echo "No build-tools in $(android_sdk)" >&2; return 1; }
  echo "$newest$1$(exe_suffix)"
}

# The Gradle wrapper to run from a project's directory.
gradle_wrapper() {
  if _cathode_on_windows; then echo ./gradlew.bat; else echo ./gradlew; fi
}

# Ends any failure (also inside a pipeline, a function or a subshell) with one "FAIL <label>: line <n>: <command>"
# on stderr, then the optional hint (what to do next), so a script never stops without saying why. A failing subshell
# or $(…) is reported once, by the shell that called fail_on_error, at the line that ran it.
# Usage: fail_on_error <label> [hint]
fail_on_error() {
  set -E
  _cathode_fail_hint=${2:-}
  trap "[ \"\$BASH_SUBSHELL\" -gt $BASH_SUBSHELL ] || {
    echo \"FAIL $1: line \$LINENO: \$BASH_COMMAND\" >&2
    [ -z \"\$_cathode_fail_hint\" ] || echo \"\$_cathode_fail_hint\" >&2
  }" ERR
}

# The spoken name of the video card or the icon with the focus, from a uiautomator dump on stdin; nothing when there is
# none: what else takes the focus shows its text. A button has it on itself, a card on the first node inside.
focused_name() {
  tr '\n' ' ' | grep -oE '<node [^>]*>' | awk '
    (inside || /focused="true"/) && match($0, /content-desc="[^"]+"/) { print substr($0, RSTART + 14, RLENGTH - 15); exit }
    { inside = /focused="true"/ && !/\/>$/ }
  '
}

# Waits until what has the focus on a device's screen has a spoken name, or the one given; fails after that many
# seconds. Usage: await_focus <device> <seconds> [name]
await_focus() {
  local adb name= deadline=$((SECONDS + $2))
  adb=$(sdk_tool platform-tools/adb)
  until [ -n "$name" ] && [ "$name" = "${3:-$name}" ]; do
    [ "$SECONDS" -lt "$deadline" ] || return 1
    # It answers with an error, not a dump, while the screen moves.
    name=$("$adb" -s "$1" exec-out uiautomator dump /dev/tty 2>/dev/null | focused_name) || true
  done
}

cathode_package=io.github.andrianleah.cathode

# Stops unless a script may use that device: one of Cathode's own emulators, or the Shield once Andrian has said yes in
# chat, which the caller passes on as --shield-ok. Usage: check_device <device> <1 with --shield-ok, else 0>
check_device() {
  local avd
  if [ "$1" = "192.168.1.142:5555" ] && [ "$2" -ne 1 ]; then
    echo "Refusing the Shield without --shield-ok (Andrian's OK in chat)" >&2
    return 1
  fi
  if [[ "$1" == emulator-* ]]; then
    avd=$("$(sdk_tool platform-tools/adb)" -s "$1" emu avd name | head -1 | tr -d '\r')
    case "$avd" in
      Cathode_API30 | Cathode_API26) ;;
      *) echo "Refusing $1: it runs '$avd', not Cathode_API30 or Cathode_API26" >&2; return 1 ;;
    esac
  fi
}

# The profile the release build made for an APK and an Android API level: with it Android compiles what draws the pages
# as it installs the app, and without it only days later. Nothing when there is none. Usage: profile_of <apk> <api>
profile_of() {
  python3 - "$1" "$2" <<'PY' | tr -d '\r'
import json, pathlib, sys
apk, api = pathlib.Path(sys.argv[1]), int(sys.argv[2])
build = apk.with_name("output-metadata.json")
for made in json.loads(build.read_text()).get("baselineProfiles", []) if build.exists() else []:
    if made["minApi"] <= api <= made["maxApi"]:
        for profile in made["baselineProfiles"]:
            if pathlib.Path(profile).stem == apk.stem:
                print((apk.parent / profile).as_posix())
PY
}

# Installs an APK, with its profile if it has one. Usage: install_apk <device> <apk>
install_apk() {
  local adb api profile
  adb=$(sdk_tool platform-tools/adb)
  api=$("$adb" -s "$1" shell getprop ro.build.version.sdk | tr -d '\r')
  profile=$(profile_of "$2" "$api")
  "$adb" -s "$1" install-multiple -r "$2" ${profile:+"$profile"} > /dev/null
}

# Ends Cathode's process: until then the engine keeps what plays after a script's video out of the history, too, and that
# may be what somebody watches next. Android may show Home again, in a new process. Usage: close_cathode <device>
close_cathode() {
  "$(sdk_tool platform-tools/adb)" -s "$1" shell am force-stop "$cathode_package" || true
}

# Starts Cathode again, in English and with the usual cards, whatever is set on the device, which stays as it is: the
# scripts find things by their English names. Usage: launch_cathode <device> [am start's options, e.g. --ez compact true]
launch_cathode() {
  local device=$1
  shift
  "$(sdk_tool platform-tools/adb)" -s "$device" shell \
    am start -S -W -n "$cathode_package/.MainActivity" --ez compact false "$@" > /dev/null
}

# The same, then waits up to 60 s for a video card with the focus; fails when none comes. Usage: as launch_cathode's.
start_cathode() {
  launch_cathode "$@"
  await_focus "$1" 60
}
