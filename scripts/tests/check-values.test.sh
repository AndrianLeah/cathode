#!/usr/bin/env bash
# Tests of scripts/check-values.sh.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
source "$here/../check-values.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
cd "$dir" || exit 1

# Writes one line to a file and prints what value_hits finds in it.
hits_in() {
  mkdir -p "$(dirname "$1")"
  printf '%s\n' "$2" > "$1"
  value_hits "$1"
}

page=feature/home/src/main/kotlin/HomePage.kt
assert_eq "$page:1" "$(hits_in $page 'Modifier.padding(24.dp)')" "a size in dp is a hit"
assert_eq "$page:1" "$(hits_in $page 'fontSize = 18.5.sp')" "a size in sp is a hit"
assert_eq "$page:1" "$(hits_in $page '(4f * scale).dp')" "a size worked out in dp is a hit"
assert_eq "$page:1" "$(hits_in $page 'background(Color(0xFF93001F))')" "a colour's number is a hit"
assert_eq "$page:1" "$(hits_in $page 'background(Color.Black)')" "a named colour is a hit"
assert_eq "" "$(hits_in $page 'Modifier.padding(Space.pageStart).background(SysColor.surface)')" "tokens are not a hit"
assert_eq "" "$(hits_in $page 'background(Color.Transparent)')" "no colour at all is not a hit"
assert_eq "" "$(hits_in $page 'import androidx.compose.ui.unit.dp')" "an import is not a hit"
assert_eq "" "$(hits_in core/designsystem/src/main/kotlin/Card.kt 'Color(0xFF93001F)')" "the design system itself is not read"

assert_eq "" "$(hits_in core/testing/src/main/kotlin/TvRule.kt 'background(Color.Black)')" "nor is what only tests use"

art=app/src/main/kotlin/Art.kt
assert_eq "$art:1" "$(hits_in $art '48.dp')" "a file of the app is read"
VALUES_EXEMPT="$art the icon's own art"
assert_eq "" "$(hits_in $art '48.dp')" "an exempt file is not a hit"
