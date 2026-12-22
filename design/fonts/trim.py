#!/usr/bin/env python3
"""Makes the app's two fonts from the full variable fonts (docs/design-system.md, "Fonts").

Fixes every axis but the weight at the value the drawings use, keeps the letters of Cathode's Latin languages and the
name table, which holds the licence, and writes bricolage_grotesque.ttf and google_sans_flex.ttf.

Usage: python3 design/fonts/trim.py <fonts folder> core/designsystem/src/main/res/font
The fonts folder holds, each with its OFL.txt, bricolagegrotesque/BricolageGrotesque[opsz,wdth,wght].ttf and
googlesansflex/GoogleSansFlex[ROND,opsz,slnt,wdth,wght].ttf, as Google Fonts' repository does. Needs fontTools.
"""
import io
import sys
from pathlib import Path

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

FONTS = {
    "bricolage_grotesque.ttf": (
        "bricolagegrotesque/BricolageGrotesque[opsz,wdth,wght].ttf",
        {"wdth": 100, "opsz": 14},
    ),
    "google_sans_flex.ttf": (
        "googlesansflex/GoogleSansFlex[ROND,opsz,slnt,wdth,wght].ttf",
        {"wdth": 100, "slnt": 0, "ROND": 100, "opsz": 18},
    ),
}

# Latin and its accents (Polish and Turkish are in Extended-A), Romanian's comma letters, the capital sharp s, and the
# punctuation and signs that titles use.
LETTERS = [
    *range(0x20, 0x7F), *range(0xA0, 0x180), 0x218, 0x219, 0x21A, 0x21B, 0x1E9E,
    *range(0x2010, 0x2028), 0x202F, 0x2030, 0x2032, 0x2033, 0x2039, 0x203A, 0x20AC, 0x2122, 0x2212,
]


def trim(source: Path, axes: dict[str, float]) -> TTFont:
    fixed = instancer.instantiateVariableFont(TTFont(source), axes)
    # The subsetter trips over glyph names the instancer leaves in memory: it reads the font afresh.
    saved = io.BytesIO()
    fixed.save(saved)
    font = TTFont(io.BytesIO(saved.getvalue()))
    options = subset.Options(layout_features=["*"], name_IDs=["*"], notdef_outline=True)
    subsetter = subset.Subsetter(options)
    subsetter.populate(unicodes=LETTERS)
    subsetter.subset(font)
    return font


def main() -> None:
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    fonts, output = Path(sys.argv[1]), Path(sys.argv[2])
    for name, (source, axes) in FONTS.items():
        trim(fonts / source, axes).save(output / name)
        print(f"{name}: {(output / name).stat().st_size} bytes")


if __name__ == "__main__":
    main()
