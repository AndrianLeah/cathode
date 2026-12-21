#!/usr/bin/env bash
# Tests of scripts/check-names.sh. The service's name is spelled in pieces here too, since check-names.sh reads this
# file like any other.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
source "$here/../check-names.sh"

name="You""Tube"
lower="${name,,}"
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
cd "$dir" || exit 1
mkdir -p docs app core/engine build-logic

# Writes one line to a file and prints what name_hits finds in it.
hits_in() {
  printf '%s\n' "$2" > "$1"
  name_hits "$1"
}

assert_eq "docs/a.md:1" "$(hits_in docs/a.md "Plays $name videos.")" "a plain mention is a hit"
assert_eq "docs/b.md:1" "$(hits_in docs/b.md "Plays ${name:0:3} ${name:3} videos.")" "a spaced mention is a hit"
assert_eq "docs/c.md:1" "$(hits_in docs/c.md "See ${lower:0:5}.be/abc.")" "the short link is a hit"
assert_eq "docs/d.md:1" "$(hits_in docs/d.md "An ${name:0:1}${name:3:1} client.")" "the two-letter short form is a hit"
assert_eq "" "$(hits_in docs/e.md "Counts BYTES.")" "the two letters inside a word are not a hit"

engine_import="import com.liskovsoft.${lower}api.service.${name}ServiceManager"
assert_eq "" "$(hits_in core/engine/f.kt "$engine_import")" "an engine import in the bridge is not a hit"
assert_eq "build-logic/g.kts:1" "$(hits_in build-logic/g.kts "val modules = listOf(\"common\", \"${lower}api\")")" \
  "a module name is a hit, even in the build logic (the engine's is published under a neutral one)"
assert_eq "app/h.kt:1" "$(hits_in app/h.kt "$engine_import")" "an engine import outside the bridge is a hit"
assert_eq "build-logic/k.kt:1" "$(hits_in build-logic/k.kt "$engine_import")" "an engine import in the build logic is a hit"
assert_eq "core/engine/i.kt:1" "$(hits_in core/engine/i.kt "import com.liskovsoft.smart${lower}tv2.Video // a $name client")" \
  "a mention next to an engine name is a hit"
assert_eq "core/engine/j.kt:1" "$(hits_in core/engine/j.kt "class My${name}ServiceManager")" \
  "a longer name around the engine's class name is a hit"

assert_eq "res/${lower}_mark.xml" "$(printf '%s\n' "res/${lower}_mark.xml" "res/delta.xml" | path_hits)" \
  "a file path naming the service is a hit"

error=$(GIT_DIR="$dir/none" bash "$here/../check-names.sh" 2>&1)
assert_eq 1 "$?" "check-names fails when git cannot list the files"
assert_contains "$error" "FAIL names" "check-names says why it failed"
