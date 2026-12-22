#!/usr/bin/env bash
# Fails when app code outside :core:designsystem writes a size or a colour by hand instead of taking the token
# (docs/design-system.md): a number in dp or sp, Color(0x…) or a named Color. What a file draws then follows
# design/tokens.json. :core:testing is not read either: it is for tests and never ships.
#
# Usage: scripts/check-values.sh
# Prints "Values: OK", or "FAIL values: <file>:<line>" for each hit, and exits 1. Sourced, it only defines value_hits
# and VALUES_EXEMPT (scripts/tests/check-values.test.sh).

source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

# The files that may, each with why.
_app=app/src/main/kotlin/io/github/andrianleah/cathode
VALUES_EXEMPT="\
$_app/Opening.kt the icon's own art, drawn in light: its sizes are opening_point.xml's
$_app/MainActivity.kt the test start screen, until Home takes its place
$_app/PlaybackActivity.kt the test player, until the player is designed in code"

# Prints <file>:<line> for each line of the given files that writes a value by hand.
value_hits() {
  VALUES_EXEMPT=$VALUES_EXEMPT awk '
    BEGIN {
      n = split(ENVIRON["VALUES_EXEMPT"], lines, "\n")
      for (i = 1; i <= n; i++) { split(lines[i], word, " "); exempt[word[1]] = 1 }
    }
    FNR == 1 { skip = FILENAME ~ /^core\/(designsystem|testing)\// || FILENAME in exempt }
    skip { next }
    /[0-9)]\.(dp|sp)([^A-Za-z0-9_]|$)/ ||
    /Color\(0x/ ||
    /Color\.(Black|DarkGray|Gray|LightGray|White|Red|Green|Blue|Yellow|Cyan|Magenta)([^A-Za-z0-9_]|$)/ {
      print FILENAME ":" FNR
    }
  ' "$@"
}

check_values() {
  set -euo pipefail
  fail_on_error check-values
  cd "$(cathode_root)"
  local files hits
  files=$(git ls-files -- 'app/src/main/kotlin/*.kt' 'core/*/src/main/kotlin/*.kt' 'feature/*/src/main/kotlin/*.kt')
  mapfile -t files <<<"$files"
  hits=$(value_hits "${files[@]}")
  if [ -n "$hits" ]; then
    sed 's/^/FAIL values: /' <<<"$hits"
    exit 1
  fi
  echo "Values: OK"
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then check_values "$@"; fi
