#!/usr/bin/env bash
# Every check a pull request must pass, in one place: CI runs exactly this (.github/workflows/ci.yml), and so should
# anyone before opening a pull request. Needs the engine built first (scripts/build-engine.sh).
#
# Usage: scripts/check.sh [--quick]
# Ends with "Checks: PASS", or stops at the first failure with a FAIL line. --quick, for the commits in between, leaves
# out the release build and what looks into its APKs, most of the time it takes, and ends with "Quick checks: PASS".
# For a release, CATHODE_VERSION (X.Y.Z) gives the version that is built; the key that signs it comes from the
# environment too (RELEASING.md).
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error check
quick=
case "$*" in
  "") ;;
  --quick) quick=1 ;;
  *) echo "usage: scripts/check.sh [--quick]" >&2; exit 2 ;;
esac
cd "$(cathode_root)"

[ -f engine/repo/engine.properties ] || { echo "FAIL check: no engine/repo; run scripts/build-engine.sh" >&2; exit 1; }

scripts/tests/run.sh

# The design-system document against FigCraft's export of its variables (docs/design-system.md, design/tokens.json).
python3 scripts/check-tokens.py

# Its card tones against the colours measured from the mockups' pictures (design/video-pictures/tones.json).
python3 scripts/check-tones.py

# The site: nothing from another site, nothing missing or unused, each page within its weight, its values the design's.
python3 scripts/check-site.py

# No size or colour written by hand outside the design system.
scripts/check-values.sh

# No layer scaled by a size that may not be measured yet.
scripts/check-layers.sh

# No name shared with the engine's resources, which could then show in place of ours.
python3 scripts/check-resources.py

tasks=(:build-logic:convention:test :core:model:test testDebugUnitTest)
if [ -z "$quick" ]; then
  # The release APKs are rebuilt from scratch, so the APK checks below see only what this run built. The linkage check
  # fails when code on the release classpath calls what its resolved libraries lack (build-logic's Linkage.kt).
  rm -rf app/build/outputs/apk/release
  tasks+=(:app:checkReleaseLinkage :app:assembleRelease)
  [ -z "${CATHODE_VERSION:-}" ] || tasks+=("-Pcathode.version=$CATHODE_VERSION")
fi
"$(gradle_wrapper)" --console=plain "${tasks[@]}"

if [ -z "$quick" ]; then
  shopt -s nullglob
  apks=(app/build/outputs/apk/release/app-*-release.apk)
  [ "${#apks[@]}" -gt 0 ] || { echo "FAIL check: the release build made no APK" >&2; exit 1; }
  for apk in "${apks[@]}"; do scripts/check-apk.sh "$apk"; done
fi

scripts/check-names.sh
# The debug build's banner is the release banner in greys (design/icon/README.md).
scripts/check-banner.sh
if [ -n "$quick" ]; then echo "Quick checks: PASS (the release build was not tried)"; else echo "Checks: PASS"; fi
