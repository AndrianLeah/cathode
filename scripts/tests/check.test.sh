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

# What it runs, with everything it calls standing in for itself: each only says its name.
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
mkdir -p "$dir/scripts/tests" "$dir/engine/repo"
touch "$dir/engine/repo/engine.properties"
cp "$root/scripts/check.sh" "$root/scripts/lib.sh" "$dir/scripts/"
for script in $(grep -oE 'scripts/[A-Za-z0-9_./-]+\.sh' "$root/scripts/check.sh" | grep -vE '/(lib|check)\.sh$' | sort -u); do
  printf '#!/usr/bin/env bash\necho "ran %s"\n' "$script" > "$dir/$script"
  chmod +x "$dir/$script"
done
for script in $(grep -oE 'scripts/[A-Za-z0-9_-]+\.py' "$root/scripts/check.sh" | sort -u); do
  echo "print('ran $script')" > "$dir/$script"
done
# Gradle makes the APK only when asked for the release build.
cat > "$dir/gradlew" <<'SH'
#!/usr/bin/env bash
echo "gradle $*"
case "$*" in *assembleRelease*)
  mkdir -p app/build/outputs/apk/release
  touch app/build/outputs/apk/release/app-arm64-v8a-release.apk ;;
esac
SH
printf '@bash "%%~dp0gradlew" %%*\r\n' > "$dir/gradlew.bat"
chmod +x "$dir/gradlew" "$dir/gradlew.bat"
check() { bash "$dir/scripts/check.sh" "$@" 2>&1 | tr -d '\r'; }
# The release workflow runs these tests with its version set.
unset CATHODE_VERSION

whole=$(check)
assert_contains "$whole" ":app:checkReleaseLinkage :app:assembleRelease" "the whole check builds the release"
assert_contains "$whole" "ran scripts/check-apk.sh" "the whole check looks into the APK"
assert_eq "Checks: PASS" "$(tail -1 <<<"$whole")" "the whole check says that it passed"

quick=$(check --quick)
assert_eq "" "$(grep -E 'Release|check-apk' <<<"$quick")" "the quick check leaves the release build out"
assert_eq "$(grep '^ran ' <<<"$whole" | grep -v check-apk)" "$(grep '^ran ' <<<"$quick")" "the quick check runs every other script"
assert_contains "$quick" "testDebugUnitTest" "the quick check runs the tests"
assert_eq "Quick checks: PASS (the release build was not tried)" "$(tail -1 <<<"$quick")" \
  "the quick check never passes for the whole one"

assert_eq "" "$(grep -- '-Pcathode.version' <<<"$whole")" "with no version set, the build keeps its own"
released=$(CATHODE_VERSION=1.2.3 check)
assert_contains "$released" ":app:assembleRelease -Pcathode.version=1.2.3" "a release is built with the version it is given"
assert_eq "Checks: PASS" "$(tail -1 <<<"$released")" "and is checked like any other"

assert_contains "$(check --fast)" "usage: scripts/check.sh [--quick]" "an option it does not have stops it"
assert_eq "" "$(check --fast | grep '^ran ')" "and nothing runs"
