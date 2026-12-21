#!/usr/bin/env bash
# Tests of design/video-pictures/pictures.py, the one list of the mockups' videos: every picture has its files, its
# edit in thumbnails.py and its photo's source in the README, and nothing else is there.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
folder=$(cd "$here/../../design/video-pictures" && pwd)

# Runs Python with the folder's modules importable and prints what it prints (errors too).
py() {
  python3 -c "import sys; sys.path.insert(0, sys.argv[1]); import pictures; $1" "$folder" 2>&1 | tr -d '\r'
}

names=$(py 'print("\n".join(sorted(p.name for p in pictures.PICTURES)))')

assert_eq "$names" "$(printf '%s\n' "$names" | LC_ALL=C sort -u)" "no picture is listed twice"
assert_eq "$names" "$(py 'import thumbnails; print("\n".join(sorted(thumbnails.THUMBNAILS)))')" \
  "every picture is edited in thumbnails.py"
for ending in .pcraft .webp -card.webp; do
  files=$(cd "$folder" && for file in *"$ending"; do echo "${file%"$ending"}"; done)
  if [ "$ending" = .webp ]; then files=$(grep -v -- '-card$' <<<"$files"); fi
  assert_eq "$names" "$(LC_ALL=C sort <<<"$files")" "every picture has its $ending, and no other is there"
done
assert_eq "$(py 'print("\n".join(sorted(pictures.PLAYING)))')" \
  "$(cd "$folder/playing" 2>/dev/null && for file in *; do echo "${file%.webp}"; done | LC_ALL=C sort)" \
  "every video the player plays has its frame without words, and no other is there"
assert_eq "$(py 'print("\n".join(pictures.table()))')" \
  "$(sed -n '/^<!-- pictures.py writes this table -->$/,/^<!-- end of the table -->$/p' "$folder/README.md" \
    | sed '1d;$d')" "the README's table is the one pictures.py writes"
assert_eq "[]" "$(py 'import re
print([p.name for p in pictures.PICTURES if not re.fullmatch("[A-Za-z0-9_-]{11}", p.photo)])')" \
  "every photo has its Unsplash id"
