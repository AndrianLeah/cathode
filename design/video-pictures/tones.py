"""Measures every picture's dominant colour and card tone (palette.py) into tones.json, next to this file.

    python design/video-pictures/tones.py

Each <picture>.webp (the card images aside) is scaled down as Palette.Builder scales a bitmap (palette.scaled_size,
nearest neighbour as createScaledBitmap(..., false)), then measured. tones.json maps each picture to
{"picture": its dominant colour, "tone": its card tone, "sha256": the file's}, the first two null when Palette keeps no
colour (the Fallback tone). scripts/check-tones.py holds docs/design-system.md and the pictures to it. Needs Pillow.
"""
import hashlib
import json
import os

from PIL import Image

import palette

HERE = os.path.dirname(os.path.abspath(__file__))


def measure(path):
    image = Image.open(path).convert("RGB")
    image = image.resize(palette.scaled_size(*image.size), Image.NEAREST)
    pixels = list(image.get_flattened_data())
    colour = palette.dominant(pixels)
    with open(path, "rb") as f:
        sha256 = hashlib.sha256(f.read()).hexdigest()
    return {"picture": colour, "tone": palette.mix(colour, palette.SURFACE, palette.TONE) if colour else None,
            "sha256": sha256}


def main():
    names = sorted(n[:-len(".webp")] for n in os.listdir(HERE) if n.endswith(".webp") and not n.endswith("-card.webp"))
    tones = {name: measure(os.path.join(HERE, name + ".webp")) for name in names}
    with open(os.path.join(HERE, "tones.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(tones, f, indent=2, sort_keys=True)
        f.write("\n")
    for name, t in tones.items():
        print("%-22s %-8s %s" % (name, t["picture"] or "none", t["tone"] or "Fallback"))


if __name__ == "__main__":
    main()
