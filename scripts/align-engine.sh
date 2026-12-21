#!/usr/bin/env bash
# Moves the engine to another SmartTube commit and checks it: rebuilds the engine, shows whether upstream's rules
# changed, builds the shrunk x86 APK, checks its manifest and size, and smoke-runs it on the emulator. It never
# commits: a person reads the result, then commits the new engine/smarttube pointer.
#
# Usage: scripts/align-engine.sh <commit-or-ref>   (a commit, or origin/master for upstream's latest)
# Ends with "Aligned to <sha8>: PASS", or exits 1.
set -euo pipefail
source "$(dirname "$0")/lib.sh"

ref=${1:?usage: scripts/align-engine.sh <commit-or-ref>}
root=$(cathode_root)
engine="$root/engine/smarttube"
rules="$root/engine/repo/engine-rules.txt"

old_rules=$(mktemp)
trap 'rm -f "$old_rules"' EXIT
set -E
trap 'echo "Aligned to ${sha:-$ref}: FAIL at line $LINENO: $BASH_COMMAND" >&2
      echo "To go back to the committed pin: git submodule update --init --recursive && scripts/build-engine.sh" >&2' ERR

git -C "$engine" fetch --quiet origin
git -C "$engine" checkout --quiet "$ref"
git -C "$engine" submodule update --init --recursive --quiet
sha=$(git -C "$engine" rev-parse --short=8 HEAD)
echo "Engine at $sha"

if [ -f "$rules" ]; then cp "$rules" "$old_rules"; fi
"$root/scripts/build-engine.sh"
if ! cmp -s "$old_rules" "$rules"; then
  # A person must look: a new forced version or exclusion may need Cathode's build to change. The check goes on.
  echo "Engine rules changed:"
  diff -u "$old_rules" "$rules" || true
fi

(cd "$root" && "$(gradle_wrapper)" :app:assembleRelease -Pcathode.abis=x86 --console=plain -q)
apk="$root/app/build/outputs/apk/release/app-x86-release.apk"
"$root/scripts/check-apk.sh" "$apk"
"$root/scripts/smoke.sh" "$apk"

if [ -n "$(git -C "$engine" status --porcelain)" ]; then
  echo "engine/smarttube has changes of its own: it must stay as upstream has it" >&2
  false
fi
echo "Aligned to $sha: PASS"
