#!/usr/bin/env bash
# Tests of scripts/check-banner.sh: the debug banner draws the release banner's shapes, in greys only.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT

# Writes the release and the debug banner, runs the check on them and prints its output, then "exit <status>".
check() {
  printf '%s\n' "$1" > "$dir/release.xml"
  printf '%s\n' "$2" > "$dir/debug.xml"
  local output status
  output=$(bash "$here/../check-banner.sh" "$dir/release.xml" "$dir/debug.xml" 2>&1)
  status=$?
  printf '%s\nexit %s' "$output" "$status"
}

release='<path android:fillColor="#000000" android:pathData="M0,0h8v4H0Z" />
<item android:offset="0" android:color="#FF6136" />
<item android:offset="1" android:color="#8C000000" />'
grey=${release/\#FF6136/\#8F8F8F}

assert_eq $'Banner: OK\nexit 0' "$(check "$release" "$grey")" "the release banner in greys passes"
assert_eq $'FAIL banner: #FF6136 in the debug banner is not grey\nexit 1' "$(check "$release" "$release")" \
  "a colour in the debug banner fails"
assert_eq $'FAIL banner: the debug banner draws other shapes than the release banner\nexit 1' \
  "$(check "$release" "${grey/h8/h9}")" "a changed shape fails"
assert_eq $'Banner: OK\nexit 0' "$(check "$release" "<!-- The debug build's banner. -->"$'\n'"$grey")" \
  "a comment of its own is allowed"
