#!/usr/bin/env python3
"""The card tones in docs/design-system.md against the tones measured from the mockups' pictures.

`design/video-pictures/tones.py` measures each picture's dominant colour (as Android's Palette does) and its card
tone, into `design/video-pictures/tones.json`. This check fails when a picture's row in the document's
`cathode.color.card-tone` table disagrees with that measurement (its value or its Picture column), when a row names a
picture tones.json does not have, when tones.json and the pictures (`<picture>.webp`, card images aside) do not name
the same pictures, or when a picture is no longer the one that was measured (its SHA-256). A picture Palette finds no
colour in has the Fallback tone: its row's value is "= `md.sys.color.surface-container`" and its Picture column "none".

Usage: scripts/check-tones.py [design-system.md tones.json pictures-folder]
Prints "Tones: OK (<n> pictures)", or a "FAIL tones:" line per problem and exits 1. Standard library only.
"""
import hashlib
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROW = re.compile(r"^\|\s*`cathode\.color\.card-tone\.container`\s*\(([^)]+)\)\s*\|([^|]*)\|([^|]*)\|\s*$")
FALLBACK_VALUE = "= `md.sys.color.surface-container`"


def rows(document):
    """{mode: (value, picture column)} for every mode of the card-tone table but Fallback."""
    out = {}
    with open(document, encoding="utf-8") as f:
        for line in f:
            m = ROW.match(line.strip())
            if m and m.group(1) != "Fallback":
                out[m.group(1)] = (m.group(2).strip(), m.group(3).strip())
    return out


def pictures(folder):
    return sorted(n[:-len(".webp")] for n in os.listdir(folder)
                  if n.endswith(".webp") and not n.endswith("-card.webp"))


def sha256(path):
    with open(path, "rb") as f:
        return hashlib.sha256(f.read()).hexdigest()


def problems(document, tones_path, folder):
    with open(tones_path, encoding="utf-8") as f:
        tones = json.load(f)
    found = []
    for mode, (value, picture) in rows(document).items():
        if mode not in tones:
            found.append("%s is in the document but not in tones.json" % mode)
            continue
        measured = tones[mode]
        want_value = measured["tone"].upper() if measured["tone"] else FALLBACK_VALUE
        want_picture = measured["picture"].upper() if measured["picture"] else "none"
        shown_value = value.upper() if value.startswith("#") else value
        shown_picture = picture.upper() if picture.startswith("#") else picture
        if shown_value != want_value:
            found.append("%s is %s in the document and %s in tones.json" % (mode, value, want_value))
        if shown_picture != want_picture:
            found.append("%s's picture is %s in the document and %s in tones.json" % (mode, picture, want_picture))
    files = pictures(folder)
    for name in sorted(tones):
        if name not in files:
            found.append("%s has no .webp" % name)
        elif sha256(os.path.join(folder, name + ".webp")) != tones[name].get("sha256"):
            found.append("%s.webp changed after it was measured: run design/video-pictures/tones.py" % name)
    for name in files:
        if name not in tones:
            found.append("%s.webp is not in tones.json" % name)
    return found, len(tones)


def main(argv):
    document, tones_path, folder = argv if len(argv) == 3 else (
        os.path.join(ROOT, "docs", "design-system.md"),
        os.path.join(ROOT, "design", "video-pictures", "tones.json"),
        os.path.join(ROOT, "design", "video-pictures"))
    found, count = problems(document, tones_path, folder)
    if found:
        for problem in found:
            print("FAIL tones: " + problem)
        return 1
    print("Tones: OK (%d pictures)" % count)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
