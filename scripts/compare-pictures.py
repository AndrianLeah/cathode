#!/usr/bin/env python3
"""Sets the app's own pictures beside the drawings, both 1920 x 1080, for a person to look at.

The tests write what they draw to build/pictures/ (TvRule.savePicture), named as the drawings are. For each one this
writes <output>/<name>.png, the drawing on the left and the app on the right, and prints how far apart they are: the
mean difference of a pixel (0 to 255) and the share of pixels that differ by more than 16. The drawings are exports of
design/cathode.figcraft that git does not hold, so this is run by hand, never by CI. Needs Pillow.

Usage: python3 scripts/compare-pictures.py <pictures> <drawings> <output>
"""
import sys
from pathlib import Path

from PIL import Image, ImageChops


def compare(drawing: Image.Image, app: Image.Image) -> tuple[float, float]:
    """The mean difference of a pixel's strongest channel, and the percentage of pixels where it is over 16."""
    red, green, blue = ImageChops.difference(drawing, app).split()
    counts = ImageChops.lighter(ImageChops.lighter(red, green), blue).histogram()
    pixels = sum(counts)
    return sum(value * n for value, n in enumerate(counts)) / pixels, 100 * sum(counts[17:]) / pixels


def main() -> None:
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    pictures, drawings, output = map(Path, sys.argv[1:])
    output.mkdir(parents=True, exist_ok=True)
    names = [p.name for p in sorted(pictures.glob("*.png")) if (drawings / p.name).exists()]
    if not names:
        sys.exit(f"No picture in {pictures} is named as a drawing in {drawings}")
    for name in names:
        drawing, app = (Image.open(folder / name).convert("RGB") for folder in (drawings, pictures))
        if drawing.size != app.size:
            sys.exit(f"{name}: the drawing is {drawing.size}, the app's picture {app.size}")
        both = Image.new("RGB", (drawing.width * 2, drawing.height))
        both.paste(drawing, (0, 0))
        both.paste(app, (drawing.width, 0))
        both.save(output / name)
        mean, over = compare(drawing, app)
        print(f"{Path(name).stem}: {mean:.2f}, {over:.2f} %")


if __name__ == "__main__":
    main()
