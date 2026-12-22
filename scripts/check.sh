#!/usr/bin/env bash
# Every check a pull request must pass, in one place: CI runs exactly this (.github/workflows/ci.yml), and so should
# anyone before opening a pull request. Needs the engine built first (scripts/build-engine.sh).
#
# Usage: scripts/check.sh
# Ends with "Checks: PASS", or stops at the first failure with a FAIL line.
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error check
cd "$(cathode_root)"

[ -f engine/repo/engine.properties ] || { echo "FAIL check: no engine/repo; run scripts/build-engine.sh" >&2; exit 1; }

scripts/tests/run.sh

# The design-system document against FigCraft's export of its variables (docs/design-system.md, design/tokens.json).
python3 scripts/check-tokens.py

# Its card tones against the colours measured from the mockups' pictures (design/video-pictures/tones.json).
python3 scripts/check-tones.py

# No size or colour written by hand outside the design system.
scripts/check-values.sh

# No name shared with the engine's resources, which could then show in place of ours.
python3 scripts/check-resources.py

# The release APKs are rebuilt from scratch, so the APK checks below see only what this run built. The linkage check
# fails when code on the release classpath calls what its resolved libraries lack (build-logic's Linkage.kt).
rm -rf app/build/outputs/apk/release
"$(gradle_wrapper)" --console=plain \
  :build-logic:convention:test :core:model:test testDebugUnitTest :app:checkReleaseLinkage :app:assembleRelease

shopt -s nullglob
apks=(app/build/outputs/apk/release/app-*-release.apk)
[ "${#apks[@]}" -gt 0 ] || { echo "FAIL check: the release build made no APK" >&2; exit 1; }
for apk in "${apks[@]}"; do scripts/check-apk.sh "$apk"; done

scripts/check-names.sh
# The debug build's banner is the release banner in greys (design/icon/README.md).
scripts/check-banner.sh
echo "Checks: PASS"
