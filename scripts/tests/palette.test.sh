#!/usr/bin/env bash
# Tests of design/video-pictures/palette.py: a picture's dominant colour found as Android's Palette finds it by
# default, and the card tone the design system's 12 % rule makes of it.
here=$(cd "$(dirname "$0")" && pwd)
source "$here/assert.sh"
pictures=$(cd "$here/../../design/video-pictures" && pwd)

# Runs Python with the palette module imported and prints what it prints (errors too).
py() {
  python3 -c "import sys; sys.path.insert(0, sys.argv[1]); import palette; $1" "$pictures" 2>&1 | tail -n 1
}

assert_eq "#2B2017" "$(py 'print(palette.mix("#E08A3C", "#121212", 0.12))')" "mix gives the document's Orange tone"
assert_eq "#171D2A" "$(py 'print(palette.mix("#3D6FD6", "#121212", 0.12))')" "mix gives the document's Blue tone"
# Palette works in 5 bits a channel, so a flat colour comes back with its low bits cleared.
assert_eq "#3868D0" "$(py 'print(palette.dominant([(0x3D,0x6F,0xD6)]*70 + [(0xE0,0x8A,0x3C)]*30))')" \
  "the most common colour wins, in 5-bit steps"
assert_eq "#288888" "$(py 'print(palette.dominant([(0,0,0)]*60 + [(255,255,255)]*20 + [(0x2C,0x8C,0x8C)]*20))')" \
  "near-black and near-white are set aside"
assert_eq "None" "$(py 'print(palette.dominant([(0x02,0x02,0x04)]*100))')" "a near-black picture has no colour"
assert_eq "None" "$(py 'print(palette.dominant([(0xFC,0xFC,0xF8)]*100))')" "a near-white picture has no colour"
assert_eq "None" "$(py 'print(palette.dominant([(0xC8,0xA0,0x7A)]*100))')" "a tan picture has no colour (the I line)"
assert_eq "None" "$(py 'print(palette.tone([(0,0,0)]*10))')" "no colour means the Fallback tone"
# A real picture has far more than 16 colours, so its boxes of colour are split and averaged: 32 blues outnumber
# 20 greens, and the dominant colour is one of the blues.
assert_eq "True" "$(py '
blues = [(40, 48, 128 + 4 * i) for i in range(32)] * 10
greens = [(30, 120 + 4 * i, 50) for i in range(20)] * 5
r, g, b = palette.hexrgb(palette.dominant(blues + greens))
print(b > 120 and b > 2 * g and b > 2 * r)')" "many colours are split into boxes, and the largest wins"
