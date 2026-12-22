#!/usr/bin/env bash
# Tests of scripts/lib.sh.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
source "$here/../lib.sh"

assert_eq ./gradlew.bat "$(OSTYPE=msys gradle_wrapper)" "gradle_wrapper under Git Bash"
assert_eq ./gradlew "$(OSTYPE=linux-gnu gradle_wrapper)" "gradle_wrapper on Linux"

assert_eq /sdk/platform-tools/adb.exe "$(OSTYPE=msys ANDROID_HOME=/sdk sdk_tool platform-tools/adb)" "sdk_tool under Git Bash"
assert_eq /sdk/platform-tools/adb "$(OSTYPE=linux-gnu ANDROID_HOME=/sdk sdk_tool platform-tools/adb)" "sdk_tool on Linux"
assert_eq F:/Android/Sdk "$(unset ANDROID_HOME; android_sdk)" "android_sdk defaults to this PC's SDK"

sdk=$(mktemp -d)
mkdir -p "$sdk/build-tools/30.0.3" "$sdk/build-tools/37.0.0"
assert_eq "$sdk/build-tools/37.0.0/aapt2" "$(OSTYPE=linux-gnu ANDROID_HOME=$sdk build_tool aapt2)" "build_tool takes the newest build-tools"
rm -rf "$sdk"

error=$(bash -c "source '$here/../lib.sh'; set -euo pipefail; fail_on_error demo; false" 2>&1 > /dev/null)
assert_contains "$error" "FAIL demo: line" "fail_on_error prints a FAIL line"

error=$(bash -c "source '$here/../lib.sh'; set -euo pipefail; fail_on_error demo 'Try again && again.'; false" \
  2>&1 > /dev/null)
assert_contains "$error" "Try again && again." "fail_on_error prints its hint after the FAIL line"

error=$(bash -c "source '$here/../lib.sh'; set -euo pipefail; fail_on_error demo; x=\$(false | cat)" 2>&1 > /dev/null)
assert_eq 1 "$(grep -c FAIL <<<"$error")" "fail_on_error prints one FAIL line for a failing command substitution"

assert_eq yes "$([ -f "$(cathode_root)/scripts/lib.sh" ] && echo yes)" "cathode_root holds scripts/lib.sh"

# As Compose gives a card: the focus on one node, its name on the first inside it.
card() { printf '<node index="0" text="" focused="%s" bounds="[0,0][9,9]"><node text="" content-desc="%s" focused="false" /></node>' "$1" "$2"; }
assert_eq "Rain &amp; more, Quiet Hours" \
  "$(focused_card <<<"<hierarchy>$(card false "A lake") $(card true "Rain &amp; more, Quiet Hours")</hierarchy>")" \
  "focused_card names the card with the focus"
assert_eq "" "$(focused_card <<<"<hierarchy>$(card false "A lake")</hierarchy>")" "a card without the focus is not it"
assert_eq "" "$(focused_card <<<"<hierarchy>$(card true "")$(card false "A lake")</hierarchy>")" \
  "nor is what has the focus and no name"
assert_eq "" "$(focused_card <<<"<hierarchy><node focused=\"true\" content-desc=\"\" />$(card false "A lake")</hierarchy>")" \
  "nor the one after it"
