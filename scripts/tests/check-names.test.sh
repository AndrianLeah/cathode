#!/usr/bin/env bash
# Tests of scripts/check-names.sh's name_hits. The service's name is spelled in pieces here too, since check-names.sh
# reads this file like any other.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
source "$here/../check-names.sh"

name="You""Tube"
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT

printf 'Plays %s videos.\n' "$name" > "$dir/plain.md"
printf 'import com.liskovsoft.%sapi.service.%sServiceManager\n' "${name,,}" "$name" > "$dir/engine.kt"
printf 'val modules = listOf("common", "%sapi")\n' "${name,,}" > "$dir/module.kts"
printf 'import com.liskovsoft.smart%stv2.Video // a %s client\n' "${name,,}" "$name" > "$dir/both.kt"

assert_eq "$dir/plain.md:1" "$(name_hits "$dir/plain.md")" "a plain mention is a hit"
assert_eq "" "$(name_hits "$dir/engine.kt")" "an engine import is not a hit"
assert_eq "" "$(name_hits "$dir/module.kts")" "the engine's module name is not a hit"
assert_eq "$dir/both.kt:1" "$(name_hits "$dir/both.kt")" "a mention next to an engine name is a hit"
