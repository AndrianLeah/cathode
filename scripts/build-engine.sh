#!/usr/bin/env bash
# Builds SmartTube's engine from engine/smarttube with SmartTube's own toolchain (its Gradle 7.5 wrapper, JDK 17) and
# publishes it to engine/repo/, the Maven repository Cathode's build reads. Upstream files are never touched: the
# publishing comes from engine/publish-engine.gradle, given as an init script.
#
# Usage: scripts/build-engine.sh
# Environment: ENGINE_JAVA_HOME (a JDK 17, default F:/Android/jdk-17; JAVA_HOME is not read, since it usually points
# at Cathode's JDK 21), ANDROID_HOME (default F:/Android/Sdk).
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error build-engine

root=$(cathode_root)
engine="$root/engine/smarttube"
repo="$root/engine/repo"

export JAVA_HOME="${ENGINE_JAVA_HOME:-F:/Android/jdk-17}"
export ANDROID_HOME="$(android_sdk)"
export ANDROID_SDK_ROOT="$ANDROID_HOME"

[ -f "$engine/gradlew" ] || { echo "engine/smarttube is empty: run git submodule update --init --recursive" >&2; exit 1; }

version=$(git -C "$engine" rev-parse --short=8 HEAD)
echo "Building the engine at $version with $JAVA_HOME"

rm -rf "$repo"
mkdir -p "$repo"

(
  cd "$engine"
  "$(gradle_wrapper)" --no-daemon --console=plain \
    --init-script "$root/engine/publish-engine.gradle" \
    -DengineRepo="$repo" -DengineVersion="$version" \
    publishEngine
)

echo "version=$version" > "$repo/engine.properties"
echo "Engine $version published to $repo"
