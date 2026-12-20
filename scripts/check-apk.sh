#!/usr/bin/env bash
# Checks one APK: its manifest keeps none of the engine's components and permissions that would run, ask for access or
# clash with SmartTube installed next to it, it has exactly one TV launcher entry, and it fits the size limit.
#
# Usage: scripts/check-apk.sh <apk> [maxMegabytes]
# Prints the size and OK, or what is wrong, and exits 1.
set -euo pipefail

apk=${1:?usage: scripts/check-apk.sh <apk> [maxMegabytes]}
max=${2:-}
[ -f "$apk" ] || { echo "No APK at $apk" >&2; exit 1; }

sdk="${ANDROID_HOME:-F:/Android/Sdk}"
aapt2=$(ls -d "$sdk"/build-tools/*/ | sort -V | tail -1)aapt2
manifest=$("$aapt2" dump xmltree --file AndroidManifest.xml "$apk")

forbidden=(
  smarttube RemoteControl BackgroundPlaybackService BackupReceiverActivity SearchableActivity VideoContentProvider
  UpdateChannels FilePickerActivity update_provider SYSTEM_ALERT_WINDOW RECEIVE_BOOT_COMPLETED REQUEST_INSTALL_PACKAGES
  REQUEST_DELETE_PACKAGES EXTERNAL_STORAGE EPG_DATA
)
failed=0
for word in "${forbidden[@]}"; do
  if grep -q -- "$word" <<<"$manifest"; then
    echo "FAIL: the manifest contains $word:"
    grep -- "$word" <<<"$manifest" | sed 's/^ */  /' | head -3
    failed=1
  fi
done

launchers=$(grep -c 'LEANBACK_LAUNCHER' <<<"$manifest" || true)
if [ "$launchers" -ne 1 ]; then
  echo "FAIL: LEANBACK_LAUNCHER appears $launchers times, not once"
  failed=1
fi

bytes=$(wc -c < "$apk")
megabytes=$(awk -v b="$bytes" 'BEGIN { printf "%.1f", b / 1048576 }')
echo "$(basename "$apk"): $megabytes MB"
if [ -n "$max" ] && awk -v m="$megabytes" -v x="$max" 'BEGIN { exit !(m > x) }'; then
  echo "FAIL: $megabytes MB is over the limit of $max MB"
  failed=1
fi

[ "$failed" -eq 0 ] || exit 1
echo OK
