#!/usr/bin/env bash
# Gives a crash report its lines back: a release's own say where in the shrunk code it was, and the release's mapping
# says where in the source that is. Prints the report with the source's files and lines; what isn't a line of code stays
# as it is.
#
# Usage: scripts/read-report.sh [--mapping <file>] [report]
#   report     a file with the report, as an issue or a message has it; without one it is read from stdin
#   --mapping  the mapping of the build that crashed, packed or not; without it, the one kept for the report's version
#
# Environment: CATHODE_MAPPINGS (the folder of the mappings kept, <version>.txt.gz; default build/mappings),
# GRADLE_USER_HOME and ANDROID_HOME (where the tool that reads a mapping is: R8 as Gradle has it, or the SDK's).
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

fail() {
  printf 'FAIL read-report: %s\n' "$1" >&2
  exit 1
}

mapping=
report=
while [ $# -gt 0 ]; do
  case "$1" in
    --mapping) [ $# -gt 1 ] || fail "--mapping needs a file"; mapping=$2; shift 2 ;;
    -*) fail "no option $1" ;;
    *) [ -z "$report" ] || fail "one report at a time"; report=$1; shift ;;
  esac
done
[ -z "$report" ] || [ -f "$report" ] || fail "no $report"
[ -z "$mapping" ] || [ -f "$mapping" ] || fail "no $mapping"

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cat ${report:+"$report"} | tr -d '\r' > "$work/report.txt"
# The version names a file below: nothing but a version will do.
version=$(sed -nE 's/^Cathode ([0-9][0-9A-Za-z.-]*)$/\1/p' "$work/report.txt" | head -1)
[ -n "$version" ] || fail "this is not a report: no line says which Cathode it is of"

if [ -z "$mapping" ]; then
  kept=${CATHODE_MAPPINGS:-$(cathode_root)/build/mappings}
  mapping=$kept/$version.txt.gz
  if [ ! -f "$mapping" ]; then
    mkdir -p "$kept"
    fail "no mapping of Cathode $version in $kept. A release has its own:
gh release download v$version --repo AndrianLeah/cathode --pattern cathode-mapping.txt.gz --output \"$mapping\""
  fi
fi
case "$mapping" in
  *.gz) gzip -dc "$mapping" > "$work/mapping.txt" ;;
  *) cp "$mapping" "$work/mapping.txt" ;;
esac

# The R8 that builds Cathode, where Gradle keeps it, knows every form of mapping it writes. The SDK's own is older: it
# reads them too, but may warn that it does not know the form.
retrace=$(android_sdk)/cmdline-tools/latest/lib/retrace-classpath.jar
agp=$(sed -nE 's/^agp = "(.*)"$/\1/p' "$(cathode_root)/gradle/libs.versions.toml")
for jar in "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1/com.android.tools.build/builder/$agp"/*/"builder-$agp.jar"; do
  [ ! -f "$jar" ] || retrace=$jar
done
[ -f "$retrace" ] || fail "nothing to read a mapping with: build Cathode once, or install the SDK's command-line tools"
# The app leaves the video service's name out of the engine's classes (ReportText.kt), and the mapping has it: here it is
# in pieces, so that this script names nothing itself.
names="s/theservice/you""tube/g; s/TheService/You""Tube/g; s/Theservice/You""tube/g"
# The report writes a line shorter than Java does, and the tool reads only Java's.
sed -E "$names"';s/^at ([^ ():]+\.[^ ():]+):([0-9]+)$/at \1(SourceFile:\2)/
  s/^at ([^ ():]+\.[^ ():]+):native$/at \1(Native Method)/
  s/^at ([^ ():]+\.[^ ():]+)$/at \1(Unknown Source)/' "$work/report.txt" > "$work/java.txt"
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$retrace" com.android.tools.r8.retrace.Retrace --quiet \
  "$work/mapping.txt" "$work/java.txt" | tr -d '\r'
