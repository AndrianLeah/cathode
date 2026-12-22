#!/usr/bin/env bash
# Fails when Cathode names the video service anywhere in the repository (Andrian, 2026-12-21: Cathode never names it), in
# a file's text or in its path: the name, spaced or not, its short link, or its two-letter short form. Only the
# engine's own identifiers may carry it, since the engine cannot be edited, and only inside the bridge (core/engine/),
# the one module that sees the engine: its package paths and its service-manager class. Its modules are published
# under names that carry none (engine/publish-engine.gradle). engine/smarttube itself is upstream's and is not read.
#
# Usage: scripts/check-names.sh
# Prints "Names: OK", or "FAIL names: <file>[:<line>]" for each hit, and exits 1. Sourced, it only defines name_hits
# and path_hits (scripts/tests/check-names.test.sh).

source "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

# The awk test for a name, shared by both checks. The names are spelled in pieces, so this script names nothing itself.
_NAMES_AWK='
  BEGIN {
    word = "you" "tube"; short = "you" "tu.be"; spaced = "you[ ._-]+tube"; two = "Y" "T"
    edge = "[^A-Za-z0-9_]"
    class_name = "(^|" edge ")" "You" "Tube" "ServiceManager" "(" edge "|$)"
  }
  # The engine identifiers that may carry the name, removed first where they are allowed.
  function without_engine_names(text) {
    gsub(/(^|[^A-Za-z0-9_.])com\.liskovsoft\.[A-Za-z0-9_.]*/, " ", text)
    gsub(class_name, " ", text)
    return text
  }
  function names_service(text,    lower) {
    if (text ~ ("(^|" edge ")" two "(" edge "|$)")) return 1
    lower = tolower(text)
    return index(lower, word) || index(lower, short) || lower ~ spaced
  }
'

# Prints <file>:<line> for each line of the given files that names the service.
name_hits() {
  awk "$_NAMES_AWK"'
    FNR == 1 { exempt = FILENAME ~ /^core\/engine\// }
    names_service(exempt ? without_engine_names($0) : $0) { print FILENAME ":" FNR }
  ' "$@"
}

# Prints each path read from stdin that names the service.
path_hits() {
  awk "$_NAMES_AWK"' names_service($0) { print }'
}

check_names() {
  set -euo pipefail
  fail_on_error check-names
  cd "$(cathode_root)"
  local files rc=0 hits
  # Every text file, new ones too (git grep does not enter the engine's submodule); 1 means none, more is an error.
  files=$(git grep --untracked -I -l -e '' -- .) || rc=$?
  if [ "$rc" -gt 1 ]; then
    echo "FAIL names: git grep exited $rc" >&2
    exit 1
  fi
  hits=$(repository_files | path_hits)
  if [ -n "$files" ]; then
    mapfile -t files <<<"$files"
    hits+=$'\n'$(name_hits "${files[@]}")
  fi
  hits=$(sed '/^$/d' <<<"$hits")
  if [ -n "$hits" ]; then
    sed 's/^/FAIL names: /' <<<"$hits"
    exit 1
  fi
  echo "Names: OK"
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then check_names "$@"; fi
