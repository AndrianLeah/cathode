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

# The spoken name of the video card with the focus, from a uiautomator dump on stdin; nothing when there is none. In
# Cathode only cards have such a name: what else takes the focus shows its text. Compose puts it on the first node inside
# the one with the focus.
focused_card() {
  tr '\n' ' ' | grep -oE '<node [^>]*>' | awk '
    inside && match($0, /content-desc="[^"]+"/) { print substr($0, RSTART + 14, RLENGTH - 15); exit }
    { inside = /focused="true"/ && !/\/>$/ }
  '
}
