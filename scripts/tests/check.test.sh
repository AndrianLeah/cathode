#!/usr/bin/env bash
# Tests of scripts/check.sh: every script it runs by path is executable in git, so CI's Linux runner can start it
# even when the script was added on Windows, which keeps no executable bit.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

root=$(cd "$here/../.." && pwd)
not_executable=""
while read -r script; do
  mode=$(git -C "$root" ls-files -s -- "$script" | cut -d' ' -f1)
  [ "$mode" = 100755 ] || not_executable+="$script ($mode) "
done < <(grep -oE 'scripts/[A-Za-z0-9_./-]+\.sh' "$root/scripts/check.sh" | sort -u)

assert_eq "" "$not_executable" "every script check.sh runs is executable in git"
