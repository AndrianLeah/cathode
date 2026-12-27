#!/usr/bin/env bash
# Fails when app code divides by a size that Compose measured (`/ size.width`). A layer's block may be read before what
# it draws is measured, when that size is 0: the scale is then no number, and a TV with Android 9 closes the app for it
# (issue 25). Divide by the size it is laid out at, as `Modifier.growing` does, or by one that was looked at first. A size
# that is passed on and divided by under another name is not found: there the test of the layer has to show it.
#
# Usage: scripts/check-layers.sh
# Prints "Layers: OK", or "FAIL layers: <file>:<line>" for each hit, and exits 1. Sourced, it only defines layer_hits
# (scripts/tests/check-layers.test.sh).

source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

# Prints <file>:<line> for each line of the given files that divides by a measured size.
layer_hits() {
  awk '
    /^[ \t]*(\/\/|\*|\/\*)/ { next }
    /\/ *\(?(this\.)?size\.(width|height|minDimension|maxDimension)([^A-Za-z0-9_]|$)/ { print FILENAME ":" FNR }
  ' "$@"
}

check_layers() {
  set -euo pipefail
  fail_on_error check-layers
  cd "$(cathode_root)"
  local files hits
  files=$(repository_files 'app/src/main/kotlin/*.kt' 'core/*/src/main/kotlin/*.kt' 'feature/*/src/main/kotlin/*.kt')
  mapfile -t files <<<"$files"
  hits=$(layer_hits "${files[@]}")
  if [ -n "$hits" ]; then
    sed 's/^/FAIL layers: /' <<<"$hits"
    exit 1
  fi
  echo "Layers: OK"
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then check_layers "$@"; fi
