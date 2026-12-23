#!/usr/bin/env bash
# Runs every scripts/tests/*.test.sh in its own bash, all at once, and counts the PASS and FAIL lines they print
# (scripts/tests/assert.sh). Prints each failure, then "<n> passed, <m> failed"; exits 1 on any failure, or when a test
# file exits non-zero without saying why.
#
# Usage: scripts/tests/run.sh
set -uo pipefail

here=$(cd "$(dirname "$0")" && pwd)
said=$(mktemp -d)
trap 'rm -rf "$said"' EXIT
for test in "$here"/*.test.sh; do
  name=$(basename "$test")
  { bash "$test" > "$said/$name" 2>&1; echo $? > "$said/$name.status"; } &
done
wait

passed=0
failed=0
for test in "$here"/*.test.sh; do
  name=$(basename "$test")
  output=$(<"$said/$name")
  status=$(<"$said/$name.status")
  passed=$((passed + $(grep -c '^PASS ' <<<"$output")))
  failures=$(grep '^FAIL ' <<<"$output")
  if [ -n "$failures" ]; then
    sed "s/^/$name: /" <<<"$failures"
    failed=$((failed + $(wc -l <<<"$failures")))
  elif [ "$status" -ne 0 ]; then
    echo "$name: FAIL: exited $status"
    tail -5 <<<"$output" | sed 's/^/  /'
    failed=$((failed + 1))
  fi
done

echo "$passed passed, $failed failed"
[ "$failed" -eq 0 ]
