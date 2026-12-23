#!/usr/bin/env bash
# The scripts that play videos on a device close Cathode at the end, however they end: the engine keeps what plays out of
# the history until then, and what somebody watches after belongs in it. A device that is refused is left alone.
set -uo pipefail
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

sdk=$(mktemp -d)
trap 'rm -rf "$sdk"' EXIT
mkdir -p "$sdk/platform-tools"
# Answers as a device on which nothing can be installed, and writes down what it is asked.
cat > "$sdk/platform-tools/adb" <<'ADB'
#!/usr/bin/env bash
echo "$*" >> "$(dirname "$0")/asked"
case "$*" in
  *"emu avd name") cat "$(dirname "$0")/avd" ;;
  *getprop*) echo 30 ;;
  *install*) exit 1 ;;
esac
ADB
chmod +x "$sdk/platform-tools/adb"
cp "$sdk/platform-tools/adb" "$sdk/platform-tools/adb.exe"

# What a script asks of an emulator that runs the given one: asked <avd> <script> [option]
asked() {
  echo "$1" > "$sdk/platform-tools/avd"
  : > "$sdk/platform-tools/asked"
  ANDROID_HOME=$sdk CATHODE_DEVICE=emulator-5999 bash "$here/../$2" ${3:-} "$sdk/none.apk" > /dev/null 2>&1
  cat "$sdk/platform-tools/asked"
}

for script in "smoke.sh" "smoothness.sh --player"; do
  assert_contains "$(asked Cathode_API30 $script | tail -1)" "am force-stop io.github.andrianleah.cathode" "$script closes Cathode at the end"
  assert_eq "" "$(asked XtraTV_API30 $script | grep -v "emu avd name")" "$script leaves a refused device alone"
done
