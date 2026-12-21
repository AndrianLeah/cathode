#!/usr/bin/env bash
# Fails when a file Cathode tracks names the video service (Andrian, 2026-12-21: Cathode never names it). Only the
# engine's own names may carry it, since the engine cannot be edited: its package paths, its service-manager class and
# its API module's name. engine/smarttube itself is upstream's and is not read.
#
# Usage: scripts/check-names.sh
# Prints "Names: OK", or "FAIL names: <file>:<line>" for each line that names the service, and exits 1. Sourced, it
# only defines name_hits (scripts/tests/check-names.test.sh).

source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

# Spelled in pieces, so that this script does not name the service itself.
SERVICE_NAME="you""tube"

# Prints <file>:<line> for each line of the given files that names the service once the engine's names are taken out.
name_hits() {
  awk -v word="$SERVICE_NAME" '
    {
      line = tolower($0)
      gsub(/com\.liskovsoft\.[a-z0-9_.]*/, "", line)
      gsub(word "servicemanager", "", line)
      gsub("\"" word "api\"", "", line)
      if (index(line, word)) print FILENAME ":" FNR
    }
  ' "$@"
}

check_names() {
  set -euo pipefail
  fail_on_error check-names
  cd "$(cathode_root)"
  local files hits
  # Text files only; git grep does not enter the engine's submodule.
  files=$(git grep -I -i -l "$SERVICE_NAME" -- . || true)
  if [ -n "$files" ]; then
    mapfile -t files <<<"$files"
    hits=$(name_hits "${files[@]}")
    if [ -n "$hits" ]; then
      sed 's/^/FAIL names: /' <<<"$hits"
      exit 1
    fi
  fi
  echo "Names: OK"
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then check_names "$@"; fi
