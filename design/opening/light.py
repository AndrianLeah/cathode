"""The opening's light: the icon's three beams (design/icon/README.md) across the whole screen, as light in a dark room,
with the play where they cross and the name beside it, as in the launcher's banner.

    python design/opening/light.py

Plain Python with Pillow, about a minute. It writes all of the opening that is drawn, for the app and for the TV of the
landing page, so that the pictures and the numbers always agree. Into app/src/main:

- res/drawable-nodpi/opening_steep, _flat, _rising, _cross (.webp): the three beams and what is lit where they cross, each
  a light of its own that `Opening` adds up and turns. A quarter of the screen's size, with PAD px more on every side for
  what a turning beam brings in.
- res/drawable-nodpi/opening_still.webp: their sum, which is what the window shows while Cathode starts.
- res/drawable/opening_mark.xml: the play and the name, sharp, over the light.
- res/drawable/opening_window.xml: that window.
- kotlin/.../OpeningLight.kt: where each beam's rays come from, where its sharp side points and how far it turns.

Into site/assets, the same for the page's opening.js:

- opening/steep, flat, rising, cross (.webp): the same lights, lighter to download: the page has to stay under 2 MB, and
  its TV is seen from across a room.
- opening/mark.svg: the play and the name.
- js/opening-light.js: the numbers, and where the play and the name stand.

Coordinates are px at 1920 x 1080, which is 960 x 540 dp.
"""
import math
import random
import re
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
MAIN = ROOT / "app/src/main"
PICTURES = MAIN / "res/drawable-nodpi"
SITE = ROOT / "site/assets"
WRITTEN = "Written by design/opening/light.py with the rest of the opening: change it there, not here."

W, H, PAD, STEP = 1920, 1080, 320, 4
BW, BH = (W + 2 * PAD) // STEP, (H + 2 * PAD) // STEP

# The play: its middle and how far its corners are from it. It points right, as in the icon.
CX, CY, R = 468, 540, 229
# The name, the banner's own outlines: how far from the play's tip it begins, and how wide it is.
GAP, NAME_WIDTH = 165, 660
# The same outlines in the banner's units (delta_banner.xml): where they begin, how wide they are, their middle line.
NAME_X, NAME_W, NAME_MID = 357.6, 360, 217.9
# How far outside the screen a beam's rays come from, how bright the light is, and the most a beam turns, in degrees.
MARGIN, GAIN, TURN_MOST = 220, 2.0, 62
# How well the page's copies of the lights are kept, of 100.
PAGE_QUALITY = 86

# The icon's colours, along each beam from where it enters (design/icon/README.md).
STOPS = {
    "steep": ["#FF9064", "#FF4526", "#EF0525", "#840014", "#2C000C"],
    "flat": ["#FF7294", "#FF1644", "#DB012F", "#71001E", "#23000A"],
    "rising": ["#FF9B71", "#FF362C", "#EE1537", "#8B0024", "#27000F"],
}
PLAY = ["#FFFFF3", "#FFF5DA", "#FFB59A"]  # top to bottom
NAME = "#FFFBFA"


def lin(colour):
    v = [int(colour[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    return [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in v]


def enc(v):
    v = min(1., max(0., v))
    return 255 * (v * 12.92 if v <= .0031308 else 1.055 * v ** (1 / 2.4) - .055)


def smooth(t):
    t = min(1., max(0., t))
    return t * t * (3 - 2 * t)


def wrap(a):
    return (a + math.pi) % (2 * math.pi) - math.pi


def inside(x, y):
    return 0 <= x <= W and 0 <= y <= H


def rng(seed):
    """Mulberry32, as in the drawing the opening was approved on, so that the light has the same streaks."""
    a = seed & 0xFFFFFFFF

    def imul(x, y):
        return (x * y) & 0xFFFFFFFF

    def f():
        nonlocal a
        a = (a + 0x6D2B79F5) & 0xFFFFFFFF
        t = imul(a ^ (a >> 15), 1 | a)
        t = ((t + imul(t ^ (t >> 7), 61 | t)) & 0xFFFFFFFF) ^ t
        return (t ^ (t >> 14)) / 4294967296
    return f


def noise1(seed, n=64):
    r = rng(seed); g = [r() for _ in range(n)]

    def f(x):
        i = math.floor(x); u = x - i; u = u * u * (3 - 2 * u)
        return g[i % n] * (1 - u) + g[(i + 1) % n] * u
    return f


def noise2(seed, n=32):
    r = rng(seed); g = [r() for _ in range(n * n)]

    def f(x, y):
        i, j = math.floor(x), math.floor(y); u, v = x - i, y - j; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v)
        i0, i1, j0, j1 = i % n, (i + 1) % n, j % n, (j + 1) % n
        return (g[j0 * n + i0] * (1 - u) + g[j0 * n + i1] * u) * (1 - v) + (g[j1 * n + i0] * (1 - u) + g[j1 * n + i1] * u) * v
    return f


def to_segment(x, y, a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    t = max(0., min(1., ((x - a[0]) * dx + (y - a[1]) * dy) / (dx * dx + dy * dy)))
    return math.hypot(x - a[0] - t * dx, y - a[1] - t * dy)


class Beam:
    """
    A beam has one sharp side, which runs along a side of the play `start` to `through`, and its rays come from a point
    on that line, MARGIN outside the screen. Its other side is soft, and passes the play's `opposite` corner.
    """

    def __init__(self, name, start, through, opposite, seed):
        self.name = name
        length = math.dist(start, through); d = ((through[0] - start[0]) / length, (through[1] - start[1]) / length)
        k = 0
        while inside(through[0] + d[0] * k, through[1] + d[1] * k): k += 2
        self.source = s = (through[0] + d[0] * (k + MARGIN), through[1] + d[1] * (k + MARGIN))
        self.side = math.atan2(start[1] - s[1], start[0] - s[0])
        self.span = wrap(math.atan2(opposite[1] - s[1], opposite[0] - s[0]) - self.side)
        # Opening.kt has the dark on one side of every sharp side, the one it turns to.
        assert self.span < 0, name
        axis = self.side + self.span / 2; ax = (math.cos(axis), math.sin(axis))
        self.enters = 0
        while not inside(s[0] + ax[0] * self.enters, s[1] + ax[1] * self.enters): self.enters += 2
        self.leaves = self.enters
        while inside(s[0] + ax[0] * self.leaves, s[1] + ax[1] * self.leaves): self.leaves += 2
        self.middle = math.dist((CX, CY), s)
        # Until its sharp side has left the screen, but no further than TURN_MOST: the last of the dark lifts by itself.
        clear = max(wrap(math.atan2(y - s[1], x - s[0]) - self.side) for x, y in ((0, 0), (W, 0), (0, H), (W, H)))
        self.turn = min(clear, math.radians(TURN_MOST))
        self.stops = [lin(c) for c in STOPS[name]]
        self.rays, self.dust = noise1(seed), noise2(seed + 1)

    def at(self, x, y):
        """How much of its light is here, and of which colour."""
        ex, ey = x - self.source[0], y - self.source[1]; rho = math.hypot(ex, ey)
        u = wrap(math.atan2(ey, ex) - self.side) / self.span
        if not (-.6 < u < 1.8 and rho > 1): return 0., None
        sharp = (9 + .012 * rho) / (rho * abs(self.span))
        edge = smooth(u / sharp + .5) * smooth((1 - u) / .36 + .5)
        w = 2 * u - 1
        rays = .62 + .5 * self.rays(w * 2.6 + 40) + .22 * self.rays(w * 8.3 + 11)
        dust = .5 + .75 * self.dust(x / 300, y / 300) + .25 * self.dust(x / 110 + 9, y / 110)
        # A little light beside it too, gone well before `u` ends: black stays off.
        m = edge * rays * dust + .035 * math.exp(-max(0., abs(w) - 1) * 6)
        if rho < self.middle: t = .5 * (rho - self.enters) / (self.middle - self.enters)
        else: t = .5 + .5 * (rho - self.middle) / (self.leaves - self.middle)
        f = max(0., min(.9999, t)) * 4; i = int(f); g = f - i; c0, c1 = self.stops[i], self.stops[i + 1]
        # Less blue: three reds add up to pink otherwise.
        return m, [(c0[c] * (1 - g) + c1[c] * g) * (.7 if c == 2 else 1) for c in range(3)]


def lights():
    """The four pictures, as rows of levels, and the beams they are of."""
    q = R * math.sqrt(3) / 2
    tip, top, bottom = (CX + R, CY), (CX - R / 2, CY - q), (CX - R / 2, CY + q)
    beams = [Beam("steep", bottom, top, tip, 5), Beam("flat", top, tip, bottom, 21), Beam("rising", tip, bottom, top, 33)]
    sides = []
    for a, b, c in ((top, bottom, tip), (top, tip, bottom), (tip, bottom, top)):
        n = (-(b[1] - a[1]), b[0] - a[0]); length = math.hypot(*n); n = (n[0] / length, n[1] / length)
        if (c[0] - a[0]) * n[0] + (c[1] - a[1]) * n[1] > 0: n = (-n[0], -n[1])
        sides.append((a, b, n))
    warm, bloom = lin("#FF9A4A"), lin("#FF8A5C")
    grain = random.Random(3)
    pictures = [bytearray() for _ in range(4)]

    def level(v):
        # A grain of less than one level: no bands in the dark tones.
        return max(0, min(255, round(v + (grain.random() - grain.random()) * .75))) if v > 1 else round(v)

    for j in range(BH):
        y = j * STEP + STEP / 2 - PAD
        for i in range(BW):
            x = i * STEP + STEP / 2 - PAD
            m = [0., 0., 0.]
            for n, beam in enumerate(beams):
                m[n], colour = beam.at(x, y)
                pictures[n] += bytes(level(enc(1 - math.exp(-GAIN * m[n] * c))) for c in colour) if colour else b"\0\0\0"
            # Where two cross the light is warmer, and around the play it glows. The play itself is not in this picture:
            # its edge would be as coarse as the picture, and opening_mark.xml draws it sharp. Under it the glow goes on.
            inside = max((x - a[0]) * n[0] + (y - a[1]) * n[1] for a, _, n in sides) <= 0
            sd = 0 if inside else min(to_segment(x, y, a, b) for a, b, _ in sides)
            pairs = min(1.4, m[0] * m[1] + m[1] * m[2] + m[0] * m[2]); glow = .5 * math.exp(-sd / 22)
            pictures[3] += bytes(level(enc(.3 * pairs * warm[c] + glow * bloom[c])) for c in range(3))
    return pictures, beams, (tip, top, bottom)


def even(v, up):
    """The whole dp (two px) at or past `v`."""
    return (math.ceil(v / 2) if up else math.floor(v / 2)) * 2


def number(v, digits=2):
    return f"{round(v, digits):g}"


def short_path(path):
    """
    The same outlines in fewer letters, for the page: each point from the one before, to a tenth of a unit, which is a
    fifth of a pixel. It knows the letters the banner uses: M, L, C and Z.
    """
    short, last, first = "", (0, 0), (0, 0)
    for letter, values in re.findall(r"([A-Z])([^A-Z]*)", path):
        points = [round(float(v) * 10) for v in re.findall(r"-?[\d.]+", values)]
        assert letter in "MLCZ" and len(points) == {"M": 2, "L": 2, "C": 6, "Z": 0}[letter], letter + values
        steps = [re.sub(r"^(-?)0\.", r"\1.", number((v - last[i % 2]) / 10, 1)) for i, v in enumerate(points)]
        short += letter.lower() + " ".join(steps).replace(" -", "-")
        last = tuple(points[-2:]) or first
        if letter == "M": first = last
    return short


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")


def mark(tip, top, bottom):
    """Writes the play and the name as a vector, for the app and for the page. Returns where its box stands, in px."""
    banner = (MAIN / "res/drawable/delta_banner.xml").read_text(encoding="utf-8")
    name = re.search(rf'android:fillColor="{NAME}" android:pathData="([^"]+)"', banner).group(1)
    s = NAME_WIDTH / NAME_W
    left, upper = even(top[0], up=False), even(top[1], up=False)
    width, height = even(tip[0] + GAP + NAME_WIDTH, up=True) - left, even(bottom[1], up=True) - upper
    play = "".join(f"{c}{number(p[0] - left)},{number(p[1] - upper)}" for c, p in zip("MLL", (tip, top, bottom))) + "Z"
    from_y, to_y = number(top[1] - upper), number(bottom[1] - upper)
    name_x, name_y = number(tip[0] + GAP - NAME_X * s - left), number(CY - NAME_MID * s - upper)
    offsets = [(number(n / (len(PLAY) - 1)), colour) for n, colour in enumerate(PLAY)]
    stops = "\n".join(f'                <item android:offset="{at}" android:color="{c}" />' for at, c in offsets)
    write(MAIN / "res/drawable/opening_mark.xml", f"""<?xml version="1.0" encoding="utf-8"?>
<!-- {WRITTEN} The play where the beams cross, and the banner's name beside it. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="{width // 2}dp" android:height="{height // 2}dp"
    android:viewportWidth="{width}" android:viewportHeight="{height}">
    <path android:pathData="{play}">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="0" android:startY="{from_y}"
                android:endX="0" android:endY="{to_y}">
{stops}
            </gradient>
        </aapt:attr>
    </path>
    <group android:scaleX="{number(s, 4)}" android:scaleY="{number(s, 4)}"
        android:translateX="{name_x}" android:translateY="{name_y}">
        <path android:fillColor="{NAME}" android:pathData="{name}" />
    </group>
</vector>
""")
    stops = "".join(f'<stop offset="{at}" stop-color="{c}"/>' for at, c in offsets)
    write(SITE / "opening/mark.svg", f"""<!-- {WRITTEN} -->
<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">
<linearGradient id="lit" gradientUnits="userSpaceOnUse" x1="0" x2="0" y1="{from_y}" y2="{to_y}">{stops}</linearGradient>
<path fill="url(#lit)" d="{play}"/>
<path fill="{NAME}" transform="translate({name_x} {name_y}) scale({number(s, 4)})" d="{short_path(name)}"/>
</svg>
""")
    return left, upper, width, height


def window(left, upper, width, height):
    write(MAIN / "res/drawable/opening_window.xml", f"""<?xml version="1.0" encoding="utf-8"?>
<!--
    {WRITTEN}
    The window Android shows as soon as Cathode is opened, before any of its code runs: the three beams across the whole
    screen, the play and the name. Then the app's `Opening` draws the same picture, and opens it. See design/opening.
-->
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:drawable="@android:color/black" />
    <item>
        <bitmap android:filter="true" android:gravity="fill" android:src="@drawable/opening_still" />
    </item>
    <item
        android:id="@+id/opening_mark"
        android:width="{width // 2}dp"
        android:height="{height // 2}dp"
        android:drawable="@drawable/opening_mark"
        android:gravity="left|top"
        android:left="{left // 2}dp"
        android:top="{upper // 2}dp" />
</layer-list>
""")


def numbers(beams):
    rows = "\n".join(
        f"        OpeningBeam(R.drawable.opening_{b.name}, {number(b.source[0])}f, {number(b.source[1])}f, "
        f"{number(math.degrees(b.side))}f, {number(math.degrees(b.turn))}f),"
        for b in beams
    )
    write(MAIN / "kotlin/io/github/andrianleah/cathode/OpeningLight.kt", f"""// {WRITTEN}
package io.github.andrianleah.cathode

/**
 * One of the opening's lights, whose rays come from [sourceX], [sourceY], outside the screen. Its sharp side leaves from
 * there at [side] degrees, with the dark beside it, on the side the beam turns to: by [turn] degrees as the opening leaves.
 */
internal class OpeningBeam(val picture: Int, val sourceX: Float, val sourceY: Float, val side: Float, val turn: Float)

/** The opening's light: what design/opening/light.py computed its pictures with. */
internal object OpeningLight {{
    /** The screen these numbers are for, and how far the lights' pictures reach past it on every side. */
    const val WIDTH = {W}f
    const val HEIGHT = {H}f
    const val PAD = {PAD}f

    val beams = listOf(
{rows}
    )
}}
""")


def page_numbers(beams, left, upper, width, height):
    rows = "\n".join(
        f"  {{ picture: 'opening/{b.name}.webp', x: {number(b.source[0])}, y: {number(b.source[1])}, "
        f"side: {number(math.degrees(b.side))}, turn: {number(math.degrees(b.turn))} }},"
        for b in beams
    )
    write(SITE / "js/opening-light.js", f"""// {WRITTEN}

/** The screen these numbers are for, and how far the lights' pictures reach past it on every side. */
export const WIDTH = {W};
export const HEIGHT = {H};
export const PAD = {PAD};

/**
 * The opening's lights. The rays of each come from `x`, `y`, outside the screen. Its sharp side leaves from there at
 * `side` degrees, with the dark beside it, on the side the beam turns to: by `turn` degrees as the opening leaves.
 */
export const BEAMS = [
{rows}
];
/** What is lit where the beams cross. */
export const CROSS = 'opening/cross.webp';
/** The play and the name, and where they stand. */
export const MARK = {{ picture: 'opening/mark.svg', x: {left}, y: {upper}, width: {width}, height: {height} }};
""")


def picture(levels, size=(BW, BH)):
    return Image.frombytes("RGB", size, bytes(levels))


if __name__ == "__main__":
    pictures, beams, corners = lights()
    for folder in (PICTURES, SITE / "opening"):
        folder.mkdir(parents=True, exist_ok=True)
    for levels, name in zip(pictures, [b.name for b in beams] + ["cross"]):
        picture(levels).save(PICTURES / f"opening_{name}.webp", lossless=True, quality=100, method=6)
        picture(levels).save(SITE / "opening" / f"{name}.webp", quality=PAGE_QUALITY, method=6)
    # The window shows what the app then adds up: the same levels, so going from one to the other is not seen.
    still = bytearray()
    edge = PAD // STEP
    for j in range(edge, BH - edge):
        for i in range(edge, BW - edge):
            p = (j * BW + i) * 3
            still += bytes(min(255, sum(levels[p + c] for levels in pictures)) for c in range(3))
    picture(still, (W // STEP, H // STEP)).save(PICTURES / "opening_still.webp", lossless=True, quality=100, method=6)
    box = mark(*corners)
    window(*box)
    numbers(beams)
    page_numbers(beams, *box)
    for b in beams:
        print(b.name, "from", [round(v, 1) for v in b.source], "side", round(math.degrees(b.side), 1),
              "turns", round(math.degrees(b.turn), 1))
