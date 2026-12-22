"""A picture's dominant colour, found as Android's Palette finds it by default, and the card tone made of it.

A focused video card sits on its picture's dominant colour at 12 % over md.sys.color.surface-container-low (#121212),
the design system's rule (docs/design-system.md, cathode.color.card-tone). The app will take that colour from
AndroidX Palette with its defaults, so this module follows the same code, to give the mockups the same tones:

- androidx.palette.graphics.Palette.Builder: the picture scaled down to an area of at most 112 x 112 (scaleBitmapDown,
  nearest neighbour as createScaledBitmap(..., false)), 16 colours, the default filter;
- androidx.palette.graphics.ColorCutQuantizer: colours cut to 5 bits a channel, the filtered ones dropped, then boxes
  of colour split (largest volume first, in java.util.PriorityQueue's order) and averaged;
- Palette.DEFAULT_FILTER: no near-black (HSL lightness <= 0.05), no near-white (>= 0.95), and nothing on the "I line"
  (hue 10 to 37 degrees with saturation <= 0.82, the colours of skin);
- androidx.core.graphics.ColorUtils.RGBToHSL, in single precision as Java computes it;
- Palette.getDominantSwatch: the swatch with the largest population, the first one on a tie.

Standard library only: scripts/tests/palette.test.sh runs it in CI. Reading an image file is the caller's job.
"""
import math
import struct

RESIZE_AREA = 112 * 112
MAX_COLORS = 16
WORD = 5                      # ColorCutQuantizer.QUANTIZE_WORD_WIDTH
MASK = (1 << WORD) - 1
SURFACE = "#121212"           # md.sys.color.surface-container-low
TONE = 0.12                   # the share of the picture's colour in a card tone


def f32(x):
    """x rounded to single precision, as a Java float holds it."""
    return struct.unpack("f", struct.pack("f", x))[0]


def scaled_size(width, height):
    """The size Palette.Builder scales a picture to before quantising it; a small picture keeps its size."""
    area = width * height
    if area <= RESIZE_AREA:
        return width, height
    ratio = math.sqrt(RESIZE_AREA / float(area))
    return int(math.ceil(width * ratio)), int(math.ceil(height * ratio))


def hexrgb(colour):
    colour = colour.lstrip("#")
    return tuple(int(colour[i:i + 2], 16) for i in (0, 2, 4))


def hexstr(rgb):
    return "#%02X%02X%02X" % tuple(rgb)


def quantize(r, g, b):
    return (r >> 3) << (2 * WORD) | (g >> 3) << WORD | (b >> 3)


def channels(q):
    return q >> (2 * WORD) & MASK, q >> WORD & MASK, q & MASK


def widen(r5, g5, b5):
    """ColorCutQuantizer.approximateToRgb888: 5 bits a channel back to 8."""
    return (r5 << 3) & 0xFF, (g5 << 3) & 0xFF, (b5 << 3) & 0xFF


def hsl(rgb):
    """ColorUtils.RGBToHSL in single precision: (hue in degrees, saturation, lightness)."""
    rf, gf, bf = (f32(c / f32(255.0)) for c in rgb)
    hi, lo = max(rf, gf, bf), min(rf, gf, bf)
    delta = f32(hi - lo)
    light = f32(f32(hi + lo) / 2.0)
    if hi == lo:
        hue = sat = 0.0
    else:
        if hi == rf:
            hue = math.fmod(f32(f32(gf - bf) / delta), 6.0)
        elif hi == gf:
            hue = f32(f32(f32(bf - rf) / delta) + 2.0)
        else:
            hue = f32(f32(f32(rf - gf) / delta) + 4.0)
        sat = f32(delta / f32(1.0 - abs(f32(f32(2.0 * light) - 1.0))))
    hue = math.fmod(f32(hue * 60.0), 360.0)
    if hue < 0:
        hue = f32(hue + 360.0)
    return min(max(hue, 0.0), 360.0), min(max(sat, 0.0), 1.0), min(max(light, 0.0), 1.0)


def ignored(rgb):
    """Palette.DEFAULT_FILTER says no."""
    hue, sat, light = hsl(rgb)
    return light <= f32(0.05) or light >= f32(0.95) or (f32(10.0) <= hue <= f32(37.0) and sat <= f32(0.82))


class Box:
    """ColorCutQuantizer.Vbox: a run of the colour list, and the colour space it covers."""

    def __init__(self, colours, hist, lower, upper):
        self.colours, self.hist, self.lower, self.upper = colours, hist, lower, upper
        self.fit()

    def fit(self):
        rgb = [channels(self.colours[i]) for i in range(self.lower, self.upper + 1)]
        self.lo = [min(c[k] for c in rgb) for k in range(3)]
        self.hi = [max(c[k] for c in rgb) for k in range(3)]
        self.population = sum(self.hist[self.colours[i]] for i in range(self.lower, self.upper + 1))

    def volume(self):
        return (self.hi[0] - self.lo[0] + 1) * (self.hi[1] - self.lo[1] + 1) * (self.hi[2] - self.lo[2] + 1)

    def can_split(self):
        return self.upper > self.lower

    def split(self):
        lengths = [self.hi[k] - self.lo[k] for k in range(3)]
        if lengths[0] >= lengths[1] and lengths[0] >= lengths[2]:
            order = (0, 1, 2)                  # red: the packed colour as it is
        elif lengths[1] >= lengths[0] and lengths[1] >= lengths[2]:
            order = (1, 0, 2)                  # green: sorted as GRB
        else:
            order = (2, 1, 0)                  # blue: sorted as BGR
        run = sorted(self.colours[self.lower:self.upper + 1], key=lambda q: tuple(channels(q)[k] for k in order))
        self.colours[self.lower:self.upper + 1] = run
        middle, count, point = self.population // 2, 0, self.lower
        for i in range(self.lower, self.upper + 1):
            count += self.hist[self.colours[i]]
            if count >= middle:
                point = min(self.upper - 1, i)
                break
        other = Box(self.colours, self.hist, point + 1, self.upper)
        self.upper = point
        self.fit()
        return other

    def average(self):
        total, sums = 0, [0, 0, 0]
        for i in range(self.lower, self.upper + 1):
            q = self.colours[i]
            n = self.hist[q]
            total += n
            for k, c in enumerate(channels(q)):
                sums[k] += n * c
        mean = [int(math.floor(f32(f32(s) / f32(total)) + 0.5)) for s in sums]
        return widen(*mean), total


class VolumeQueue:
    """java.util.PriorityQueue with ColorCutQuantizer's comparator (the largest volume first), heap order included:
    which box is split on a tie, and the order the swatches come out in, follow it."""

    def __init__(self):
        self.heap = []

    @staticmethod
    def compare(a, b):
        return b.volume() - a.volume()

    def offer(self, box):
        heap, k = self.heap, len(self.heap)
        heap.append(box)
        while k > 0:
            parent = (k - 1) >> 1
            if self.compare(box, heap[parent]) >= 0:
                break
            heap[k] = heap[parent]
            k = parent
        heap[k] = box

    def poll(self):
        heap = self.heap
        if not heap:
            return None
        top, last = heap[0], heap.pop()
        n = len(heap)
        if n:
            k, half = 0, n >> 1
            while k < half:
                child = 2 * k + 1
                if child + 1 < n and self.compare(heap[child], heap[child + 1]) > 0:
                    child += 1
                if self.compare(last, heap[child]) <= 0:
                    break
                heap[k] = heap[child]
                k = child
            heap[k] = last
        return top


def swatches(pixels):
    """ColorCutQuantizer's swatches, in its order: [(rgb, population)]."""
    hist = [0] * (1 << (3 * WORD))
    for r, g, b in pixels:
        hist[quantize(r, g, b)] += 1
    for q in range(len(hist)):
        if hist[q] and ignored(widen(*channels(q))):
            hist[q] = 0
    colours = [q for q in range(len(hist)) if hist[q]]
    if len(colours) <= MAX_COLORS:
        return [(widen(*channels(q)), hist[q]) for q in colours]
    queue = VolumeQueue()
    queue.offer(Box(colours, hist, 0, len(colours) - 1))
    while len(queue.heap) < MAX_COLORS:
        box = queue.poll()
        if box is None or not box.can_split():
            break                      # as ColorCutQuantizer.splitBoxes, which does not offer that box back
        queue.offer(box.split())
        queue.offer(box)
    return [s for s in (box.average() for box in queue.heap) if not ignored(s[0])]


def dominant(pixels):
    """The dominant colour of pixels already scaled down (scaled_size), as #RRGGBB; None when the filter keeps none."""
    best, most = None, -1
    for rgb, population in swatches(pixels):
        if population > most:
            best, most = rgb, population
    return hexstr(best) if best else None


def mix(colour, base, t):
    """colour at t over base, each channel rounded half up."""
    return hexstr(int(math.floor(t * c + (1 - t) * b + 0.5)) for c, b in zip(hexrgb(colour), hexrgb(base)))


def tone(pixels):
    """The card tone of pixels already scaled down, or None: the Fallback tone (md.sys.color.surface-container)."""
    colour = dominant(pixels)
    return mix(colour, SURFACE, TONE) if colour else None
