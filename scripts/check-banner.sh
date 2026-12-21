#!/usr/bin/env bash
# Fails when the debug build's launcher banner is not the release banner in greys: debug builds show the same drawing
# without its colours, so the two installs can be told apart on the launcher (design/icon/README.md). The two files
# must be the same once their XML comments are dropped and every colour is set aside, and every colour of the debug
# banner must be a grey (red = green = blue; alpha is free).
#
# Usage: scripts/check-banner.sh [release] [debug]
#   (defaults: app/src/main/res/drawable/delta_banner.xml and app/src/debug/res/drawable/delta_banner.xml)
# Prints "Banner: OK", or a "FAIL banner: …" line for each missing file (then checks nothing else), for a changed
# drawing and for each colour that is not grey, and exits 1.
set -euo pipefail
source "$(dirname "$0")/lib.sh"
fail_on_error check-banner

# A colour literal, #AARRGGBB or #RRGGBB (POSIX ERE takes the longest match, so eight digits win).
_COLOUR='#([0-9A-Fa-f]{8}|[0-9A-Fa-f]{6})'

# Prints a drawable without its XML comments and the blank lines they leave.
_banner_text() {
  awk '{ text = text $0 "\n" } END { gsub(/<!--([^-]|-[^-])*-->/, "", text); printf "%s", text }' "$1" |
    sed '/^[[:space:]]*$/d'
}

# Prints the drawing a drawable describes: its text with every colour set aside.
_banner_shapes() {
  _banner_text "$1" | sed -E "s/$_COLOUR/#colour/g"
}

root=$(cathode_root)
release=${1:-$root/app/src/main/res/drawable/delta_banner.xml}
debug=${2:-$root/app/src/debug/res/drawable/delta_banner.xml}

problems=()
for file in "$release" "$debug"; do
  [ -f "$file" ] || problems+=("there is no file at $file")
done
if [ "${#problems[@]}" -gt 0 ]; then
  printf 'FAIL banner: %s\n' "${problems[@]}"
  exit 1
fi
if [ "$(_banner_shapes "$release")" != "$(_banner_shapes "$debug")" ]; then
  problems+=("the debug banner draws other shapes than the release banner")
fi
while read -r colour; do
  rgb=${colour: -6}
  rgb=${rgb^^}
  if [ "${rgb:0:2}" != "${rgb:2:2}" ] || [ "${rgb:2:2}" != "${rgb:4:2}" ]; then
    problems+=("$colour in the debug banner is not grey")
  fi
done < <(_banner_text "$debug" | grep -oE "$_COLOUR" | awk '!seen[$0]++')

if [ "${#problems[@]}" -gt 0 ]; then
  printf 'FAIL banner: %s\n' "${problems[@]}"
  exit 1
fi
echo "Banner: OK"
