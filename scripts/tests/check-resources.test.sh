#!/usr/bin/env bash
# Tests of scripts/check-resources.py: no resource of Cathode's has the name of one of the engine's.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT

mkdir -p "$dir/app/src/main/res/values" "$dir/core/look/src/main/res/drawable" "$dir/feature/home/src/main/res/values-it" \
  "$dir/engine/repo/common/1"
echo '<resources><string name="app_name">Cathode</string><style name="Theme.Ours" /></resources>' > "$dir/app/src/main/res/values/all.xml"
echo '<vector />' > "$dir/core/look/src/main/res/drawable/symbol_home.xml"
echo '<resources><string-array name="days"><item>1</item></string-array></resources>' > "$dir/feature/home/src/main/res/values-it/days.xml"

# The engine's one library, with these lines in its R.txt.
engine() {
  python3 - "$dir/engine/repo/common/1/common-1.aar" "$@" <<'PY'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1], "w") as aar:
    aar.writestr("R.txt", "".join(line + "\n" for line in sys.argv[2:]))
PY
}
check() { python3 "$here/../check-resources.py" "$dir" 2>&1 | tr -d '\r'; }

engine "int drawable icon_home 0x0" "int string symbol_home 0x0" "int[] styleable View { 0x0 }"
assert_eq "Resources: OK (4 names)" "$(check)" "names of our own pass, also one the engine has for another type"

engine "int drawable symbol_home 0x0" "int style Theme_Ours 0x0" "int array days 0x0"
out=$(check)
assert_contains "$out" \
  "FAIL resources: drawable/symbol_home (core/look/src/main/res/drawable/symbol_home.xml) is also a name in the engine's common-1.aar" \
  "a file with the name of one of the engine's fails"
assert_contains "$out" "FAIL resources: style/Theme_Ours (app/src/main/res/values/all.xml)" "so does a value"
assert_contains "$out" "FAIL resources: array/days (feature/home/src/main/res/values-it/days.xml)" "in any language"

mkdir -p "$dir/core/look/src/main/res/values"
echo '<resources xmlns:tools="http://schemas.android.com/tools">
  <item name="text_size" type="dimen" tools:override="true">0</item>
</resources>' > "$dir/core/look/src/main/res/values/engine.xml"
engine "int dimen text_size 0x0"
assert_eq "Resources: OK (5 names)" "$(check)" "one that takes the place of the engine's on purpose says so, and passes"
engine "int dimen other_size 0x0"
assert_contains "$(check)" \
  "FAIL resources: dimen/text_size (core/look/src/main/res/values/engine.xml) takes the place of nothing in the engine" \
  "and fails once the engine has no such name"

rm "$dir/engine/repo/common/1/common-1.aar"
assert_contains "$(check)" "nothing to compare" "without the engine it fails"
