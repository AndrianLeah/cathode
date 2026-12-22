"""The contact sheet: every picture's card image in a grid, each with its name and, once tones.json has it, its
measured dominant colour and card tone (Fallback when Palette keeps no colour).

    python design/video-pictures/sheet.py            # .superpowers/video-pictures/sheet.png
"""
import json
import os

from PIL import Image, ImageDraw, ImageFont

import pictures

HERE = os.path.dirname(os.path.abspath(__file__))
WORK = os.path.join(os.path.dirname(os.path.dirname(HERE)), ".superpowers", "video-pictures")
COLUMNS, PAD, CELL_W = 4, 24, 456
CELL_H = CELL_W * 9 // 16
LABEL = 64
BACKGROUND, TEXT, MUTED = (0, 0, 0), (241, 241, 241), (170, 170, 170)
FALLBACK = "#1C1C1C"   # md.sys.color.surface-container


def font(size):
    for name in ("GoogleSansFlex-Regular.ttf", "segoeui.ttf", "arial.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            continue
    return ImageFont.load_default()


def main():
    out = os.path.join(WORK, "sheet.png")
    names = [p.name for p in pictures.PICTURES]
    tones_path = os.path.join(HERE, "tones.json")
    tones = json.load(open(tones_path, encoding="utf-8")) if os.path.exists(tones_path) else {}
    rows = (len(names) + COLUMNS - 1) // COLUMNS
    sheet = Image.new("RGB", (PAD + COLUMNS * (CELL_W + PAD), PAD + rows * (CELL_H + LABEL + PAD)), BACKGROUND)
    draw = ImageDraw.Draw(sheet)
    name_font, small = font(22), font(18)
    for i, picture in enumerate(names):
        x = PAD + (i % COLUMNS) * (CELL_W + PAD)
        y = PAD + (i // COLUMNS) * (CELL_H + LABEL + PAD)
        image = Image.open(os.path.join(HERE, picture + "-card.webp")).convert("RGB")
        sheet.paste(image.resize((CELL_W, CELL_H), Image.LANCZOS), (x, y))
        draw.text((x, y + CELL_H + 8), picture, fill=TEXT, font=name_font)
        measured = tones.get(picture)
        if measured:
            tone = measured["tone"] or FALLBACK
            draw.rectangle((x + CELL_W - 112, y + CELL_H + 8, x + CELL_W - 60, y + CELL_H + 52),
                           fill=measured["picture"] or FALLBACK)
            draw.rectangle((x + CELL_W - 52, y + CELL_H + 8, x + CELL_W, y + CELL_H + 52), fill=tone)
            draw.text((x, y + CELL_H + 36), "tone %s" % (measured["tone"] or "Fallback"), fill=MUTED, font=small)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    sheet.save(out)
    print(out)


if __name__ == "__main__":
    main()
