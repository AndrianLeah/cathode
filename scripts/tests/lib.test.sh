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

lines_into read $'a b\nc'
assert_eq "2 a b" "${#read[@]} ${read[0]}" "lines_into reads a text into an array, line by line"
# As long as bash takes to fit a pipe, and it does not: a here-string of it is where the check of the names stood still.
long=$(head -c 65536 /dev/zero | tr '\0' a)
assert_eq 65536 "$(timeout 20 bash -c 'source "$1/../lib.sh"; lines_into got "$2"; echo ${#got[0]}' - "$here" "$long")" \
  "lines_into reads a text of 64 KB, which a here-string under Git Bash never does"
assert_eq "" "$(grep -n 'mapfile.*<<<' "$here"/../*.sh)" "and no script reads a list from a here-string"

assert_eq yes "$([ -f "$(cathode_root)/scripts/lib.sh" ] && echo yes)" "cathode_root holds scripts/lib.sh"

# As Compose gives a card: the focus on one node, its name on the first inside it.
card() { printf '<node index="0" text="" focused="%s" bounds="[0,0][9,9]"><node text="" content-desc="%s" focused="false" /></node>' "$1" "$2"; }
assert_eq "Rain &amp; more, Quiet Hours" \
  "$(focused_name <<<"<hierarchy>$(card false "A lake") $(card true "Rain &amp; more, Quiet Hours")</hierarchy>")" \
  "focused_name names the card with the focus"
assert_eq "" "$(focused_name <<<"<hierarchy>$(card false "A lake")</hierarchy>")" "a card without the focus is not it"
assert_eq "" "$(focused_name <<<"<hierarchy>$(card true "")$(card false "A lake")</hierarchy>")" \
  "nor is what has the focus and no name"
assert_eq "" "$(focused_name <<<"<hierarchy><node focused=\"true\" content-desc=\"\" />$(card false "A lake")</hierarchy>")" \
  "nor the one after it"
assert_eq "Pause" "$(focused_name <<<"<hierarchy><node content-desc=\"Pause\" focused=\"true\" /></hierarchy>")" "a button has its name on itself"

build=$(mktemp -d)
cat > "$build/output-metadata.json" <<'JSON'
{ "baselineProfiles": [
  { "minApi": 28, "maxApi": 30, "baselineProfiles": ["baselineProfiles/1/app-x86.dm", "baselineProfiles/1/app-arm.dm"] },
  { "minApi": 31, "maxApi": 2147483647, "baselineProfiles": ["baselineProfiles/0/app-x86.dm", "baselineProfiles/0/app-arm.dm"] }
] }
JSON
assert_contains "$(profile_of "$build/app-arm.apk" 30)" "/baselineProfiles/1/app-arm.dm" "profile_of finds an APK's own for Android 11"
assert_contains "$(profile_of "$build/app-arm.apk" 34)" "/baselineProfiles/0/app-arm.dm" "and the one for Android 12 on"
assert_eq "" "$(profile_of "$build/app-arm.apk" 26)" "Android 8 has none"
rm "$build/output-metadata.json"
assert_eq "" "$(profile_of "$build/app-arm.apk" 30)" "nor has an APK that is not a build's"
rm -r "$build"

# A device that writes down what it is asked.
sdk=$(mktemp -d)
mkdir -p "$sdk/platform-tools"
printf '#!/usr/bin/env bash\necho "$*" >> "$(dirname "$0")/asked"\n' > "$sdk/platform-tools/adb"
chmod +x "$sdk/platform-tools/adb"
cp "$sdk/platform-tools/adb" "$sdk/platform-tools/adb.exe"
started() { ANDROID_HOME=$sdk launch_cathode emulator-5999 "$@"; tail -1 "$sdk/platform-tools/asked"; }
assert_contains "$(started)" "cathode/.MainActivity --ez compact false" "Cathode starts in English, whatever is set, and with the usual cards"
assert_contains "$(started --ez compact true)" "--ez compact false --ez compact true" "or with the compact ones, if asked: the last word counts"
rm -r "$sdk"
assert_eq "scripts/lib.sh" "$(cd "$(cathode_root)" && grep -l '\.MainActivity' scripts/*.sh)" "no script starts it any other way"

assert_contains "$(check_device 192.168.1.142:5555 0 2>&1)" "Refusing the Shield" "check_device keeps off the Shield"
assert_eq ok "$(check_device 192.168.1.142:5555 1 && echo ok)" "unless Andrian has said yes"

# A check that read only what git already tracks would pass until the new file is committed.
listed=$(
  dir=$(mktemp -d) && cd "$dir" && git init -q . && mkdir -p a b
  echo "b/ignored.kt" > .gitignore && touch a/tracked.kt a/new.kt b/ignored.kt && git add a/tracked.kt
  repository_files | sort | tr '\n' ' '
  repository_files 'a/*.kt' | sort | tr '\n' ' '
  cd / && rm -rf "$dir"
)
assert_eq ".gitignore a/new.kt a/tracked.kt a/new.kt a/tracked.kt " "$listed" \
  "repository_files lists new files too, but none that git ignores"
