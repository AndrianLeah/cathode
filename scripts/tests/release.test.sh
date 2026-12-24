#!/usr/bin/env bash
# Tests of .github/workflows/release.yml's publishing step, run as GitHub runs it, with a gh that stands in for GitHub.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

root=$(cd "$here/../.." && pwd)
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
# The step is the workflow's last: what follows its "run: |".
awk '/- name: Publish/ { step = 1 } run { sub(/^          /, ""); print } step && /run: \|/ { run = 1 }' \
  "$root/.github/workflows/release.yml" | tr -d '\r' > "$dir/publish.sh"

# The releases there are (RELEASED, the newest first), or GitHub not answering (DOWN).
cat > "$dir/gh" <<'SH'
#!/usr/bin/env bash
case "$2" in
  create) echo "created $3" ;;
  view)
    [ -z "${DOWN:-}" ] || { echo "HTTP 502: Bad Gateway" >&2; exit 1; }
    if [[ "$3" == v* ]]; then
      [[ " $RELEASED " == *" $3 "* ]] || { echo "release not found" >&2; exit 1; }
    else
      [ -n "$RELEASED" ] || { echo "release not found" >&2; exit 1; }
      echo "${RELEASED%% *}"
    fi ;;
esac
SH
chmod +x "$dir/gh"

publish() {
  (cd "$dir" && PATH="$dir:$PATH" GITHUB_REF_NAME=$1 RELEASED=${2:-} DOWN=${3:-} bash -e publish.sh 2>&1)
}

assert_contains "$(publish v1.0.0)" "created v1.0.0" "the first release is published"
assert_contains "$(publish v1.10.0 v1.9.0)" "created v1.10.0" "a higher tag is published"
assert_contains "$(publish v1.0.0 v1.0.1)" "v1.0.0 is lower than v1.0.1" "a lower tag says why it is not"
assert_eq "" "$(publish v1.0.0 v1.0.1 | grep ^created)" "and is not published"
assert_eq "" "$(publish v1.0.1 v1.1.0 | grep ^created)" "nor is a mistyped one"
assert_contains "$(publish v1.0.0 v1.0.0)" "already has a release" "a release is never replaced"
assert_contains "$(publish v1.2.0 v1.1.0 down)" "could not be read" "no answer is not taken for no release"
assert_eq "" "$(publish v1.2.0 v1.1.0 down | grep ^created)" "and nothing is published then"
