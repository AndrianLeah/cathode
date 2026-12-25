#!/usr/bin/env python3
"""Makes the landing page's pictures and fonts, in site/, and the repository's own picture, in docs/images/, from what
Cathode's repository already holds.

Usage: python3 design/landing/pictures.py [--photos] [--screens <folder>] [--fonts] [--captured]
  --photos    what plays on the TV, from design/video-pictures
  --screens   the app's screens, from the drawings' exports (1920 x 1080 PNG, as scripts/compare-pictures.py takes them)
  --fonts     the app's two fonts, with only the letters the page can need
  --captured  the still room and the links' pictures, from what capture.mjs has taken in build/landing
Needs Pillow; the fonts need fontTools and brotli.
"""
import argparse
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "site" / "assets"
VIDEOS = ROOT / "design" / "video-pictures"
FONTS = ROOT / "core" / "designsystem" / "src" / "main" / "res" / "font"
CAPTURED = ROOT / "build" / "landing"

# Each picture of the page: where it comes from, its width and its WebP quality. All are 16 by 9.
FILM = (1600, 70)  # fills the player
BEHIND = (1440, 62)  # is only seen on the TV, from the door
RAIN = (1200, 50)  # so many drops weigh three times as much as any other picture
CARD = (480, 70)
PHOTOS = {
    "aurora-lake": ("playing/aurora-lake", FILM),
    "aurora-lake-dusk": ("aurora-lake-dusk", FILM),
    "aurora-lake-shore": ("aurora-lake-shore", FILM),
    "aurora-lake-peak": ("aurora-lake-peak", FILM),
    "aurora-lake-ice": ("aurora-lake-ice", FILM),
    "sourdough": ("sourdough", FILM),
    "beach-noon": ("playing/beach-noon", BEHIND),
    "night-sky-meteors": ("night-sky-meteors", BEHIND),
    "synth-studio-live": ("synth-studio-live", BEHIND),
    "rain-window-live": ("rain-window-live", RAIN),
    "aurora-lake-dusk-card": ("aurora-lake-dusk-card", CARD),
    "aurora-lake-shore-card": ("aurora-lake-shore-card", CARD),
    "aurora-lake-peak-card": ("aurora-lake-peak-card", CARD),
    "aurora-lake-ice-card": ("aurora-lake-ice-card", CARD),
    "desk-setup-card": ("desk-setup-live-card", CARD),
}
SCREEN = (1600, 74)
SCREENS = {
    "home": "01-home-default",
    "search": "05-search-typing",
    "subscriptions": "09-subscriptions-all",
    "player": "11-player-controls",
    "player-seeking": "14-player-seeking",
    "player-comments": "19-player-comments",
    "player-live-chat": "21-player-live-chat",
    "accounts": "27-accounts",
}

# Western and central European letters, and the punctuation the page uses.
LETTERS = "U+0020-007E,U+00A0-017F,U+2013,U+2014,U+2018-201D,U+2022,U+2026,U+20AC"
FEATURES = "kern,liga,tnum,mark,mkmk,ccmp,locl"

STILL_ROOM = (1400, 1126)
# What links show: the page, and the repository on GitHub, whose README begins with it too.
SHARED = {
    "share": ((1200, 630), ROOT / "site" / "share.webp"),
    "social-preview": ((1280, 640), ROOT / "docs" / "images" / "social-preview.webp"),
}


def said(path: Path) -> None:
    print(f"{path.relative_to(ROOT).as_posix()}: {path.stat().st_size / 1000:.0f} KB")


def shrink(source: Path, target: Path, width: int, quality: int) -> None:
    picture = Image.open(source).convert("RGB")
    picture.resize((width, width * 9 // 16), Image.Resampling.LANCZOS).save(target, quality=quality, method=6)
    said(target)


def make_photos() -> None:
    for name, (source, (width, quality)) in PHOTOS.items():
        shrink(VIDEOS / f"{source}.webp", ASSETS / "photos" / f"{name}.webp", width, quality)


def make_screens(drawings: Path) -> None:
    for name, drawing in SCREENS.items():
        shrink(drawings / f"{drawing}.png", ASSETS / "screens" / f"{name}.webp", *SCREEN)


def make_fonts() -> None:
    for source in sorted(FONTS.glob("*.ttf")):
        target = ASSETS / "fonts" / f"{source.stem.replace('_', '-')}.woff2"
        subprocess.run(
            [sys.executable, "-m", "fontTools.subset", source, f"--unicodes={LETTERS}", "--flavor=woff2",
             f"--layout-features={FEATURES}", f"--output-file={target}"],
            check=True,
        )
        said(target)


def fading_edges(size: tuple[int, int]) -> Image.Image:
    """White, going to black at the top and the foot, where the page goes on in black around the picture."""
    width, height = size
    column = Image.new("L", (1, height))
    for y in range(height):
        down = y / height
        column.putpixel((0, y), round(255 * min(1, down / 0.07) * max(0, min(1, (0.97 - down) / 0.13))))
    return column.resize(size)


def make_still_room() -> None:
    """Two pictures of the room, for a device that can't draw it live (site/assets/js/room/stills.js).

    The lit one is black with holes: the more light a spot catches, the thinner the black. A flat colour under it then
    shows as that colour's light on the room, and changing the colour costs nothing. The moonlit one is as it is.
    """
    edges = fading_edges(STILL_ROOM)
    day, night = (
        Image.open(CAPTURED / f"{name}.png").convert("RGB").resize(STILL_ROOM, Image.Resampling.LANCZOS)
        for name in ("day", "night")
    )
    lit = Image.new("RGBA", STILL_ROOM, "black")
    lit.putalpha(ImageChops.invert(ImageChops.multiply(day.convert("L"), edges)))
    target = ASSETS / "light" / "room-lit.webp"
    lit.save(target, quality=60, alpha_quality=72, method=6)
    said(target)

    target = ASSETS / "light" / "room-moonlit.webp"
    ImageChops.multiply(night, Image.merge("RGB", (edges,) * 3)).save(target, quality=62, method=6)
    said(target)


def make_shared_pictures() -> None:
    for name, (size, target) in SHARED.items():
        picture = Image.open(CAPTURED / f"{name}.png").convert("RGB")
        if picture.size != size:
            sys.exit(f"{name}.png is {picture.size}, not {size}")
        target.parent.mkdir(exist_ok=True)
        picture.save(target, quality=82, method=6)
        said(target)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--photos", action="store_true")
    parser.add_argument("--screens", type=Path, metavar="FOLDER")
    parser.add_argument("--fonts", action="store_true")
    parser.add_argument("--captured", action="store_true")
    asked = parser.parse_args()
    if not (asked.photos or asked.screens or asked.fonts or asked.captured):
        parser.error("say what to make")
    if asked.photos:
        make_photos()
    if asked.screens:
        make_screens(asked.screens)
    if asked.fonts:
        make_fonts()
    if asked.captured:
        make_still_room()
        make_shared_pictures()


if __name__ == "__main__":
    main()
