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

# Ends any failure (also inside a pipeline, a function or a subshell) with "FAIL <label>: line <n>: <command>" on
# stderr, so a script never stops without saying why.
fail_on_error() {
  set -E
  trap "echo \"FAIL $1: line \$LINENO: \$BASH_COMMAND\" >&2" ERR
}
