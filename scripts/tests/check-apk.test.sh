#!/usr/bin/env bash
# Tests of scripts/check-apk.sh: its manifest rules on a real manifest dump (fixtures/clean.xmltree, from a debug
# build), with one element added per case, and its size limits.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
source "$here/../check-apk.sh"

app=io.github.andrianleah.cathode
fixture="$here/fixtures/clean.xmltree"

# One attribute line as aapt2 prints it.
attr() {
  echo "            A: http://schemas.android.com/apk/res/android:$1(0x01010000)=\"$2\" (Raw: \"$2\")"
}

# Prints the problems found in the fixture with the given lines added at its end.
problems_with() {
  local copy
  copy=$(mktemp)
  { cat "$fixture"; printf '%s\n' "$@"; } > "$copy"
  manifest_problems "$copy" "$app"
  rm -f "$copy"
}

# Prints the problems found in the fixture without its lines that match the given pattern.
problems_without() {
  local copy
  copy=$(mktemp)
  grep -v -- "$1" "$fixture" > "$copy"
  manifest_problems "$copy" "$app"
  rm -f "$copy"
}

assert_eq "" "$(manifest_problems "$fixture" "$app")" "a clean manifest has no problems"

assert_contains "$(problems_without ':largeHeap(')" largeHeap "an application without the large heap is a problem"

assert_contains "$(problems_without ':enableOnBackInvokedCallback(')" enableOnBackInvokedCallback \
  "an application for which Android 16 makes Back no key is a problem"

assert_contains "$(problems_with "      E: application (line=1)" \
  "            A: http://schemas.android.com/apk/res/android:usesCleartextTraffic(0x010104ec)=true")" \
  usesCleartextTraffic "an application that allows cleartext traffic is a problem"

engine_activity=com.liskovsoft.leanbackassistant.search.SearchableActivity
assert_contains "$(problems_with "          E: activity (line=1)" "$(attr name "$engine_activity")")" \
  "$engine_activity" "an engine component is a problem"

assert_contains "$(problems_with "          E: provider (line=1)" "$(attr name com.example.Provider)" \
  "$(attr authorities org.smarttube)")" \
  org.smarttube "a provider authority outside the app is a problem"

assert_contains "$(problems_with "      E: uses-feature (line=1)" "$(attr name android.hardware.usb.host)")" \
  android.hardware.usb.host "a feature with no required attribute is required, and a problem"

assert_contains \
  "$(problems_with "                  E: category (line=1)" "$(attr name android.intent.category.LEANBACK_LAUNCHER)")" \
  LEANBACK_LAUNCHER "a second TV launcher entry is a problem"

assert_eq "permission not on the list: android.permission.FOREGROUND_SERVICE_DATA_SYNC" \
  "$(problems_with "      E: uses-permission (line=1)" "$(attr name android.permission.FOREGROUND_SERVICE_DATA_SYNC)")" \
  "a permission that is not on the list is a problem"

assert_eq "permission not on the list: com.example.OTHER" \
  "$(problems_with "      E: uses-permission-sdk-23 (line=1)" "$(attr name com.example.OTHER)")" \
  "so is one asked for from Android 6 on only"

assert_eq "missing permission: android.permission.FOREGROUND_SERVICE" \
  "$(problems_without '"android.permission.FOREGROUND_SERVICE"')" "a permission of the list that is not there is a problem"

assert_eq 17.5 "$(apk_size_limit app/build/outputs/apk/release/app-arm64-v8a-release.apk)" "arm64-v8a's size limit"
assert_eq 16 "$(apk_size_limit app-armeabi-v7a-release.apk)" "armeabi-v7a's size limit"
assert_eq 17.5 "$(apk_size_limit app-x86-release.apk)" "x86's size limit"
assert_eq "" "$(apk_size_limit app-debug.apk)" "a debug APK has no size limit"
