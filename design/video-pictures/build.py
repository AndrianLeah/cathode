"""Builds the mockups' video pictures: a photo from Unsplash, edited into a video's thumbnail in PhotoCraft.

    python design/video-pictures/build.py                      # every picture
    python design/video-pictures/build.py beach-noon rain-window
    python design/video-pictures/build.py --export beach-noon  # only export the images, after editing a .pcraft by hand

The photo (pictures.py) is downloaded once into .superpowers/video-pictures/photos and cut to the part the picture
shows; with the layers around it (thumbnails.py) it becomes <picture>.pcraft, and <picture>.webp and
<picture>-card.webp are exported from that, all next to this file, and playing/<picture>.webp, a frame without the
thumbnail's words, for the videos the player plays. Then README.md's table is written again. A build
makes the .pcraft anew: work done in it by hand is lost, unless only exported.
"""
import os
import sys
import tempfile
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor

from PIL import Image

import layers
import photocraft
import pictures
import thumbnails
from photocraft import H, W

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
PHOTOS = os.path.join(REPO, ".superpowers", "video-pictures", "photos")
PHOTO_WIDTH = 3840     # enough for the tightest crop to stay sharp at 1920 wide
README = os.path.join(HERE, "README.md")
TABLE = ("<!-- pictures.py writes this table -->", "<!-- end of the table -->")


def download(picture):
    """The picture's photo file, downloaded when it is not there; Unsplash asks for a pause after some twenty."""
    file = os.path.join(PHOTOS, picture.photo + ".jpg")
    if os.path.exists(file):
        return file
    os.makedirs(PHOTOS, exist_ok=True)
    url = "https://unsplash.com/photos/%s/download?force=true&w=%d" % (picture.photo, PHOTO_WIDTH)
    for attempt in range(8):
        try:
            with urllib.request.urlopen(url, timeout=60) as answer:
                data = answer.read()
            break
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == 7:
                raise
            time.sleep(25)
    with open(file, "wb") as f:
        f.write(data)
    return file


def cut(file, crop, out):
    """The part of the photo the picture shows, at the picture's size; the photo's edges never come into view."""
    x, y, zoom = crop
    with Image.open(file) as image:
        width, height = image.size
        scale = max(W / width, H / height) * zoom
        w, h = W / scale, H / scale
        left = min(max(x * width - w / 2, 0), width - w)
        top = min(max(y * height - h / 2, 0), height - h)
        image.convert("RGB").resize((W, H), Image.LANCZOS, (left, top, left + w, top + h)).save(
            out, quality=95, subsampling=0)


def build(picture, export_only):
    pcraft = os.path.join(HERE, picture.name + ".pcraft")
    if not export_only:
        crop, under, over = thumbnails.THUMBNAILS[picture.name]
        with tempfile.TemporaryDirectory() as folder:
            seen = os.path.join(folder, picture.name + ".jpg")
            cut(download(picture), crop, seen)
            photocraft.make(pcraft, under + layers.photo(seen) + over)
    photocraft.export(pcraft, picture.name, HERE)
    if picture.name in pictures.PLAYING:
        words = [p["name"] for command, p in thumbnails.THUMBNAILS[picture.name].over if command == "type.create"]
        photocraft.export_without(pcraft, words, os.path.join(HERE, "playing", picture.name + ".webp"))
    return picture.name


def write_table():
    with open(README, encoding="utf-8") as f:
        before, rest = f.read().split(TABLE[0])
    after = rest.split(TABLE[1])[1]
    with open(README, "w", encoding="utf-8", newline="\n") as f:
        f.write(before + "\n".join([TABLE[0], *pictures.table(), TABLE[1]]) + after)


def main(argv):
    names = [a for a in argv if not a.startswith("--")]
    unknown = set(names) - {p.name for p in pictures.PICTURES}
    if unknown:
        raise SystemExit("no picture called " + ", ".join(sorted(unknown)))
    chosen = [p for p in pictures.PICTURES if not names or p.name in names]
    with ThreadPoolExecutor(6) as pool:
        for name in pool.map(lambda p: build(p, "--export" in argv), chosen):
            print(name, flush=True)
    write_table()


if __name__ == "__main__":
    main(sys.argv[1:])
