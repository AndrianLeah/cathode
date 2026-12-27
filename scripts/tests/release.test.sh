#!/usr/bin/env bash
# Tests of .github/workflows/release.yml's steps that name the files and publish them, run as GitHub runs them, with a gh
# that stands in for GitHub.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

root=$(cd "$here/../.." && pwd)
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
# What follows the "run: |" of the workflow's step of that name, up to the next step.
step() {
  awk -v name="- name: $1" '
    /^      - / { step = index($0, name) == 7; run = 0 }
    /^  [a-z]/ { step = run = 0 }
    run { sub(/^          /, ""); print }
    step && /run: \|/ { run = 1 }' "$root/.github/workflows/release.yml" | tr -d '\r'
}
step Publish > "$dir/publish.sh"
step "Name the files" > "$dir/name.sh"

# The releases there are (RELEASED, the newest first), or GitHub not answering (DOWN).
cat > "$dir/gh" <<'SH'
#!/usr/bin/env bash
case "$2" in
  create) echo "created $3"; printf 'with %s\n' "${@:4}" ;;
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

# What a release holds: what Cathode's updater looks for by name, and what gives a report its lines back.
given=$(publish v1.0.0 | sed -n 's/^with \(cathode-.*\)/\1/p' | tr '\n' ' ')
assert_eq "cathode-arm64-v8a.apk cathode-armeabi-v7a.apk cathode-mapping.txt.gz " "$given" "the APKs and the mapping are published"

outputs=$dir/work/app/build/outputs
mkdir -p "$outputs/apk/release" "$outputs/mapping/release"
for abi in arm64-v8a armeabi-v7a; do echo "$abi" > "$outputs/apk/release/app-$abi-release.apk"; done
echo "com.example.Card -> com.example.Card:" > "$outputs/mapping/release/mapping.txt"
echo "- New" > "$dir/notes.md"
(cd "$dir/work" && RUNNER_TEMP=$dir bash -e "$dir/name.sh" 2>&1)
assert_eq "cathode-arm64-v8a.apk cathode-armeabi-v7a.apk cathode-mapping.txt.gz notes.md " \
  "$(ls "$dir/work/release" 2>/dev/null | tr '\n' ' ')" "all of them come from the build"
assert_eq "com.example.Card -> com.example.Card:" "$(gzip -dc "$dir/work/release/cathode-mapping.txt.gz" 2>/dev/null)" \
  "the mapping packed, whole"
rm "$outputs/mapping/release/mapping.txt" && rm -r "$dir/work/release" 2>/dev/null
(cd "$dir/work" && RUNNER_TEMP=$dir bash -e "$dir/name.sh" > /dev/null 2>&1)
assert_eq 1 $? "without a mapping there is no release"
