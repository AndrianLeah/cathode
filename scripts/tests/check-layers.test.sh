#!/usr/bin/env bash
# Tests of scripts/check-layers.sh.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
source "$here/../check-layers.sh"

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
cd "$dir" || exit 1

hits_in() {
  printf '%s\n' "$1" > Card.kt
  layer_hits Card.kt
}

assert_eq "Card.kt:1" "$(hits_in '        scaleX = growth.width(this) / size.width')" "a scale over the layer's width is a hit"
assert_eq "Card.kt:1" "$(hits_in 'scaleY = now /(size.height - gap)')" "so is one over a part of its height"
assert_eq "Card.kt:1" "$(hits_in 'val turn = 1f / this.size.minDimension')" "and one over its shorter side"
assert_eq "" "$(hits_in 'translationX = (width - size.width * scaleX) / 2')" "a size that is divided is not a hit"
assert_eq "" "$(hits_in 'scaleX = now / growth.sizes.width.roundToPx()')" "nor is dividing by the size it is laid out at"
assert_eq "" "$(hits_in 'val row = index / size.colCount')" "nor by a count"
assert_eq "" "$(hits_in ' * Never by the layer: now / size.width')" "nor what a comment says"
