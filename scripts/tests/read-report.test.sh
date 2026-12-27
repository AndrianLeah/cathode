#!/usr/bin/env bash
# Tests of scripts/read-report.sh, with a small mapping of R8's own form, read by whichever tool there is.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
read_report() { bash "$here/../read-report.sh" "$@" 2> "$dir/said"; }
why() { read_report "$@" > /dev/null; cat "$dir/said"; }

# Card.draw has Look.paint written into it, as R8 does with what is short.
cat > "$dir/mapping.txt" <<'TXT'
# compiler: R8
# {"id":"com.android.tools.r8.mapping","version":"2.2"}
com.example.Card -> com.example.Card:
# {"id":"sourceFile","fileName":"Card.kt"}
    1:3:void draw():40:42 -> draw
    4:4:void com.example.Look.paint():17:17 -> draw
    4:4:void draw():45 -> draw
com.example.Look -> com.example.Look:
# {"id":"sourceFile","fileName":"Look.kt"}
    void paint() -> paint
TXT
gzip -k "$dir/mapping.txt"

# As it comes from an issue: what was written first, then the report between marks, with Windows' line ends.
tr -d '\r' <<'TXT' | sed 's/$/\r/' > "$dir/report.txt"
It closed while I went down.

```
Cathode 0.3.0
TV: Amazon AFTKA, Android 9, 32-bit
Page: Home, 13 s after the start

java.lang.IllegalStateException
at com.example.Card.draw:4
at android.os.MessageQueue.nativePollOnce:native
at com.example.Gone.away
wrapped in java.lang.RuntimeException
at libc.so abort+63
… 3 more lines
```
TXT
wanted='It closed while I went down.

```
Cathode 0.3.0
TV: Amazon AFTKA, Android 9, 32-bit
Page: Home, 13 s after the start

java.lang.IllegalStateException
at com.example.Look.paint(Look.kt:17)
at com.example.Card.draw(Card.kt:45)
at android.os.MessageQueue.nativePollOnce(Native Method)
at com.example.Gone.away(Unknown Source)
wrapped in java.lang.RuntimeException
at libc.so abort+63
… 3 more lines
```'

assert_eq "$wanted" "$(read_report --mapping "$dir/mapping.txt" "$dir/report.txt")" "a report gets its lines back"
assert_eq "$wanted" "$(read_report --mapping "$dir/mapping.txt.gz" < "$dir/report.txt")" \
  "from what is typed or pasted too, with the mapping as the release has it"

# The app leaves the video service's name out of the engine's classes. The mapping has it, in pieces here too.
service="you""tube" Service="You""Tube"
cat > "$dir/named.txt" <<TXT
# compiler: R8
# {"id":"com.android.tools.r8.mapping","version":"2.2"}
com.example.${service}api.${Service}ServiceManager -> com.example.${service}api.${Service}ServiceManager:
# {"id":"sourceFile","fileName":"Manager.java"}
    4:4:void get():45:45 -> get
TXT
assert_eq "Cathode 0.3.0

com.example.${service}api.Error
at com.example.${service}api.${Service}ServiceManager.get(Manager.java:45)" \
  "$(printf '%s\n' 'Cathode 0.3.0' '' com.example.theserviceapi.Error at\ com.example.theserviceapi.TheServiceServiceManager.get:4 |
    read_report --mapping "$dir/named.txt")" "the engine's classes get their names back"

# Without one it looks where it was put before, by the version the report names.
export CATHODE_MAPPINGS=$dir/kept
out=$(why "$dir/report.txt")
read_report "$dir/report.txt" > /dev/null
assert_eq 1 $? "without the mapping of its version it fails"
assert_contains "$out" "FAIL read-report: no mapping of Cathode 0.3.0 in $dir/kept" "says which is missing"
assert_contains "$out" "gh release download v0.3.0 --repo AndrianLeah/cathode --pattern cathode-mapping.txt.gz --output" \
  "and how to get it"
mkdir -p "$dir/kept" && cp "$dir/mapping.txt.gz" "$dir/kept/0.3.0.txt.gz"
assert_eq "$wanted" "$(read_report "$dir/report.txt")" "with it there it is found"

assert_eq "$wanted" "$(GRADLE_USER_HOME=$dir read_report "$dir/report.txt")" "the SDK's own tool reads it as well"

# A report comes from anybody: its version is a file's name, never a way to another folder.
cp "$dir/mapping.txt.gz" "$dir/other.txt.gz"
assert_contains "$(sed 's|^Cathode 0.3.0|Cathode 0/../../other|' "$dir/report.txt" | why)" "this is not a report" \
  "a version that is a path is none"

assert_contains "$(echo hello | why)" "FAIL read-report: this is not a report: no line says which Cathode it is of" \
  "what isn't a report is refused"
assert_contains "$(why --mapping "$dir/none.txt" "$dir/report.txt")" "FAIL read-report: no $dir/none.txt" \
  "and a mapping that isn't there"
assert_contains "$(why "$dir/none.txt")" "FAIL read-report: no $dir/none.txt" "and a report that isn't there"
