#!/usr/bin/env bash
# Tests of scripts/check-tones.py: the card tones in docs/design-system.md are the ones measured from the mockups'
# pictures (design/video-pictures/tones.json), and tones.json names the pictures that are there.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT

# A fresh copy of a document with two picture rows, their tones.json and their pictures.
fresh() {
  rm -rf "$dir/case" && mkdir -p "$dir/case/pictures"
  cat > "$dir/case/design-system.md" <<'EOF'
## cathode.color.card-tone (one mode per picture)

| Token | Value | Picture |
|---|---|---|
| `cathode.color.card-tone.container` (Fallback) | = `md.sys.color.surface-container` | before the picture has a colour |
| `cathode.color.card-tone.container` (coast-road) | #2B2017 | #E08A3C |
| `cathode.color.card-tone.container` (aurora-lake) | #152121 | #2C8C8C |

## md.sys.typescale
EOF
  cat > "$dir/case/tones.json" <<'EOF'
{
  "aurora-lake": {"picture": "#2C8C8C", "tone": "#152121"},
  "coast-road": {"picture": "#E08A3C", "tone": "#2B2017"}
}
EOF
  touch "$dir/case/pictures/coast-road.webp" "$dir/case/pictures/coast-road-card.webp" \
    "$dir/case/pictures/aurora-lake.webp" "$dir/case/pictures/aurora-lake-card.webp"
}

# Runs the check on the copy and prints its output (stderr too), then "exit <status>".
check() {
  local output status
  output=$(python3 "$here/../check-tones.py" "$dir/case/design-system.md" "$dir/case/tones.json" \
    "$dir/case/pictures" 2>&1)
  status=$?
  printf '%s\nexit %s' "$output" "$status"
}

fresh
assert_eq $'Tones: OK (2 pictures)\nexit 0' "$(check)" "the table, tones.json and the files agree"

fresh
sed -i 's/"tone": "#2B2017"/"tone": "#2C2017"/' "$dir/case/tones.json"
assert_contains "$(check)" "FAIL tones: coast-road is #2B2017 in the document and #2C2017 in tones.json" \
  "a tone that changed fails"

fresh
sed -i 's/"picture": "#E08A3C"/"picture": "#E08A40"/' "$dir/case/tones.json"
assert_contains "$(check)" "FAIL tones: coast-road's picture is #E08A3C in the document and #E08A40 in tones.json" \
  "a picture colour that changed fails"

fresh
rm "$dir/case/pictures/aurora-lake.webp"
assert_contains "$(check)" "FAIL tones: aurora-lake has no .webp" "a picture missing its file fails"

fresh
touch "$dir/case/pictures/sourdough.webp"
assert_contains "$(check)" "FAIL tones: sourdough.webp is not in tones.json" "a picture that was never measured fails"

fresh
sed -i 's/^## md.sys.typescale$/| `cathode.color.card-tone.container` (harbour-dawn) | #131F22 | #1F7F8A |\n\n## md.sys.typescale/' \
  "$dir/case/design-system.md"
assert_contains "$(check)" "FAIL tones: harbour-dawn is in the document but not in tones.json" \
  "a document row with no measured picture fails"

fresh
assert_eq "exit 1" "$(sed -i 's/"tone": "#152121"/"tone": "#152122"/' "$dir/case/tones.json"; check | tail -n 1)" \
  "a failure exits 1"
