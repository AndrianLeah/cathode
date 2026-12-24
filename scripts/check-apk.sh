#!/usr/bin/env bash
# Checks one APK: its manifest has none of the engine's components (they would run, ask for access or clash with
# SmartTube installed next to it), no provider authority outside Cathode's, no required feature but the TV one, the
# permissions of the list below and no other, exactly one TV launcher entry, the large heap the engine assumes, Back as a
# key and no cleartext traffic; and the APK fits its ABI's size limit.
#
# Usage: scripts/check-apk.sh <apk> [maxMegabytes]   (the limit defaults to the one for the ABI in the APK's name)
# Prints the size and OK, or each problem as a FAIL line, and exits 1. Sourced, it only defines its functions
# (scripts/tests/check-apk.test.sh).

source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

# The one list of size limits, in MB: the two release ABIs, and the emulator's.
APK_LIMITS=("arm64-v8a 17.5" "armeabi-v7a 16" "x86 17.5")

# Every permission that Cathode asks for, one on each line; "." stands for the app's own name. A library that brings
# another one, as the engine's do for SmartTube's extras, is stopped here.
PERMISSIONS="
android.permission.ACCESS_NETWORK_STATE
android.permission.BLUETOOTH
android.permission.CHANGE_NETWORK_STATE
android.permission.FOREGROUND_SERVICE
android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE
android.permission.INTERNET
android.permission.RECEIVE_BOOT_COMPLETED
android.permission.RECORD_AUDIO
android.permission.REQUEST_INSTALL_PACKAGES
android.permission.SYSTEM_ALERT_WINDOW
android.permission.WAKE_LOCK
.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
"

# The size limit for an APK named app-<abi>-release.apk; nothing for other names.
apk_size_limit() {
  local name pair
  name=$(basename "$1")
  for pair in "${APK_LIMITS[@]}"; do
    if [[ "$name" == *"-${pair% *}-"* ]]; then echo "${pair#* }"; return; fi
  done
}

# One line per problem in a manifest dumped by `aapt2 dump xmltree`; nothing when it is clean.
manifest_problems() {
  awk -v app="$2" -v permissions="$(tr '\n' ' ' <<<"$PERMISSIONS")" '
    BEGIN {
      count = split(permissions, list, " ")
      for (i = 1; i <= count; i++) { if (list[i] ~ /^\./) list[i] = app list[i]; listed[list[i]] = 1 }
    }
    function value(line) { sub(/^[^=]*=/, "", line); sub(/ \(Raw:.*$/, "", line); gsub(/"/, "", line); return line }
    function flush() {
      if (type ~ /^(activity|activity-alias|service|receiver|provider)$/ &&
          name ~ /^(com\.liskovsoft\.|arte\.programar\.)/)
        print "engine component: " type " " name
      if (type == "provider") {
        n = split(authorities, parts, ";")
        for (i = 1; i <= n; i++) if (index(parts[i], app ".") != 1) print "authority outside the app: " parts[i]
      }
      # The TV feature may be required (Cathode is for TVs, and an engine library requires it); no other may.
      if (type == "uses-feature" && required != "false" && name != "android.software.leanback")
        print "required feature: " name
      if (type ~ /^uses-permission/ && name != "") {
        asked[name] = 1
        if (!(name in listed)) print "permission not on the list: " name
      }
      if (type == "category" && name == "android.intent.category.LEANBACK_LAUNCHER") launchers++
      # The engine assumes the large heap (its buffer sizes, its out-of-memory fixes); video comes over HTTPS only.
      if (type == "application" && large_heap != "true") print "largeHeap is not true"
      if (type == "application" && cleartext == "true") print "usesCleartextTraffic is true"
      # Android 16 would else keep Back from the shell, which counts it as a key.
      if (type == "application" && back_callback != "false") print "enableOnBackInvokedCallback is not false"
      type = name = authorities = required = large_heap = cleartext = back_callback = ""
    }
    { sub(/\r$/, "") }
    /^ *E: / { flush(); type = $2; next }
    /^ *A: .*:name\(/ { name = value($0) }
    /^ *A: .*:authorities\(/ { authorities = value($0) }
    /^ *A: .*:required\(/ { required = value($0) }
    /^ *A: .*:largeHeap\(/ { large_heap = value($0) }
    /^ *A: .*:usesCleartextTraffic\(/ { cleartext = value($0) }
    /^ *A: .*:enableOnBackInvokedCallback\(/ { back_callback = value($0) }
    END {
      flush()
      for (i = 1; i <= count; i++) if (!(list[i] in asked)) print "missing permission: " list[i]
      if (launchers != 1) print "LEANBACK_LAUNCHER appears " launchers + 0 " times, not once"
    }
  ' "$1"
}

check_apk() {
  set -euo pipefail
  fail_on_error check-apk
  local apk=${1:?usage: scripts/check-apk.sh <apk> [maxMegabytes]}
  local max=${2:-$(apk_size_limit "$apk")}
  [ -f "$apk" ] || { echo "No APK at $apk" >&2; exit 1; }

  local dump problems failed=0
  dump=$(mktemp)
  "$(build_tool aapt2)" dump xmltree --file AndroidManifest.xml "$apk" > "$dump"
  local app
  app=$(grep -m1 -o 'package="[^"]*"' "$dump" | cut -d'"' -f2)
  problems=$(manifest_problems "$dump" "$app")
  rm -f "$dump"
  if [ -n "$problems" ]; then
    sed 's/^/FAIL: /' <<<"$problems"
    failed=1
  fi

  local megabytes
  megabytes=$(awk -v b="$(wc -c < "$apk")" 'BEGIN { printf "%.1f", b / 1048576 }')
  echo "$(basename "$apk"): $megabytes MB"
  if [ -n "$max" ] && awk -v m="$megabytes" -v x="$max" 'BEGIN { exit !(m > x) }'; then
    echo "FAIL: $megabytes MB is over the limit of $max MB"
    failed=1
  fi

  [ "$failed" -eq 0 ] || exit 1
  echo OK
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then check_apk "$@"; fi
