"""How each photo becomes a thumbnail, by picture. Each channel has a look of its own, as in a real feed.

    Coastline Diaries   big condensed white words, a circle drawn round what matters
    Two Wheels North    no words, strong colour
    Harbour Cam         a camera's plain picture with its caption
    Polar Notes         two heavy lines, one in the aurora's green; chapters are frames of the video, untouched
    Long Exposure       a large setting, the rest of them under it in a mono face
    Room Tone           two-colour pictures
    Crumb Club          loud: a loaf cut out on yellow, outlined words
    Quiet Hours         a calm picture and how long it lasts, in the middle; the live ones have no words
    Slow Timber         the week on a strip of tape
    Field Notes         a white frame and a serif title, like a magazine
    Bench Test          a question in a yellow box

Words stay out of the bottom right corner, where a card shows the video's length, and off the bottom edge, where it
shows how much was watched.
"""
from collections import namedtuple

from layers import box, circle, cutout, dim, duotone, erase, flat, frame, grade, polygon, text, turn

SHADOW = (55, 6, 26)
LOAF = [[415, 560], [440, 440], [560, 290], [750, 150], [980, 80], [1200, 80], [1340, 95], [1520, 240], [1700, 460],
        [1760, 580], [1760, 690], [1735, 752], [1600, 800], [1500, 824], [1350, 832], [1200, 830], [1000, 825],
        [800, 815], [650, 802], [560, 770], [488, 716], [450, 650]]


def coastline(words, x, y, size):
    return text(words, x, y, size, "Big Shoulders Display", weight=900, shadow=SHADOW)


def camera(caption):
    return (box([56, 56, 34 + 27 * len(caption), 74], "#000000", opacity=0.62, name="Caption box")
            + text(caption, 74, 108, 42, "Geist Mono", weight=600))


def polar(first, second, x, y):
    size = 176
    face = {"font": "Bricolage Grotesque", "weight": 800, "tracking": -20, "shadow": SHADOW}
    return (text(first, x, y, size, **face)
            + text(second, x, y + size, size, colour="#B9FF5C", **face))


def quiet(words, y, size=190):
    return text(words, 960, y, size, "Geist", align="center", weight=600, tracking=60, shadow=(45, 0, 40))


def tape(words, x, y, width):
    angle, about = -4, (x, y)
    return (box([x, y - 168, width, 218], "#F4EBD3", name="Tape") + turn(angle, about)
            + text(words, x + 44, y, 190, "Big Shoulders Display", colour="#1C1712", weight=900, tracking=10)
            + turn(angle, about))


def magazine(*lines, y):
    size, steps = 134, frame(44, 10)
    for i, line in enumerate(lines):
        steps += text(line, 104, y + i * round(size * 1.05), size, "Georgia", weight=700, tracking=-15, shadow=SHADOW)
    return steps


# crop is (x, y, zoom): the point of the photo to centre, as fractions of its size, and how much closer than a plain
# cover fit. under and over are the layers below and above the photo, as layers.py makes them.
Thumbnail = namedtuple("Thumbnail", "crop under over")


def thumbnail(crop, *over, under=()):
    return Thumbnail(crop, list(under), [step for layer in over for step in layer])


THUMBNAILS = {
    # Coastline Diaries
    "coast-road": thumbnail(
        (0.40, 0.54, 1.15), grade(contrast=10, vibrance=30), circle(1316, 540, 150),
        coastline("400", 78, 560, 470), coastline("KM IN A DAY", 88, 720, 168)),
    "coast-road-bend": thumbnail(
        (0.56, 0.54, 1.08), grade(contrast=8, vibrance=24), coastline("LAST BEND", 84, 286, 250)),
    # Two Wheels North
    "autumn-trail": thumbnail((0.5, 0.55, 1.0), grade(contrast=20, vibrance=45, temperature=10)),
    "autumn-trail-ridge": thumbnail((0.44, 0.64, 1.5), grade(contrast=12, vibrance=35)),
    # Harbour Cam
    "harbour-dawn": thumbnail((0.5, 0.46, 1.0), grade(vibrance=20), camera("CAM 1  EAST PIER")),
    "harbour-dawn-lamps": thumbnail((0.55, 0.45, 1.05), grade(vibrance=10), camera("CAM 2  OLD QUAY")),
    "harbour-dawn-boats": thumbnail(
        (0.5, 0.62, 1.05), erase([885, 678, 118, 62]), erase([182, 708, 84, 52], "Retouch 2"),
        erase([1006, 610, 86, 46], "Retouch 3"), grade(vibrance=10), camera("CAM 3  LIGHTHOUSE")),
    # Polar Notes
    "aurora-lake": thumbnail(
        (0.56, 0.47, 1.12), grade(contrast=8, vibrance=20), polar("I waited", "9 nights", 84, 790)),
    "aurora-lake-dusk": thumbnail((0.5, 0.6, 1.0)),
    "aurora-lake-shore": thumbnail((0.5, 0.55, 1.0)),
    "aurora-lake-peak": thumbnail((0.5, 0.72, 1.0)),
    "aurora-lake-ice": thumbnail((0.5, 0.62, 1.0)),
    # Long Exposure
    "night-sky": thumbnail(
        (0.5, 0.58, 1.0), grade(contrast=6, vibrance=15),
        text("20 sec", 80, 870, 215, "Geist", weight=700, tracking=-45, shadow=SHADOW),
        text("f/2.8   ISO 3200", 94, 965, 66, "Geist Mono", weight=600, colour="#FFD9A0", shadow=SHADOW)),
    "night-sky-meteors": thumbnail((0.5, 0.45, 1.05), grade(contrast=8)),
    # Room Tone
    "synth-studio": thumbnail(
        (0.52, 0.5, 1.0), erase([1715, 440, 150, 105]),
        polygon([[1150, 187], [1271, 183], [1263, 227], [1147, 215]], "#29282B", "Retouch 2"),
        duotone("#12062E", "#D0266F", "#FFE3B8"),
        text("1 loop", 90, 960, 300, "Dosis", weight=800, tracking=-20, shadow=SHADOW)),
    "synth-studio-live": thumbnail((0.45, 0.5, 1.0), duotone("#050A24", "#2F6BFF", "#E8FBFF")),
    # Crumb Club
    "sourdough": thumbnail(
        (0.5, 0.5, 1.0), cutout(LOAF, 92, (190, 90), (16, "#FFFFFF")),
        under=flat("#FFC414") + text("72", 56, 720, 690, "Impact", colour="#17110B")
        + text("HOURS", 66, 980, 258, "Impact", colour="#17110B")),
    "sourdough-oven": thumbnail(
        (0.52, 0.45, 1.0), erase([1174, 598, 42, 44]), grade(contrast=14, vibrance=30, lift=8),
        text("LOAF #1", 70, 300, 250, "Impact", colour="#FFD400", outline=(16, "#17110B"))),
    # Quiet Hours
    "beach-noon": thumbnail((0.46, 0.62, 1.7), grade(vibrance=15), quiet("10 HOURS", 196, 180)),
    "beach-noon-cam": thumbnail((0.5, 0.6, 1.0), grade(vibrance=10)),
    "beach-noon-waves": thumbnail((0.5, 0.6, 1.0), dim(0.22), quiet("3 HOURS", 330)),
    "rain-window": thumbnail((0.5, 0.5, 1.0), quiet("20 MINUTES", 600)),
    "rain-window-umbrella": thumbnail((0.5, 0.5, 1.0), dim(0.38), quiet("8 HOURS", 600)),
    "rain-window-live": thumbnail((0.5, 0.5, 1.0), grade(vibrance=10)),
    # Slow Timber
    "cabin-roof": thumbnail((0.5, 0.45, 1.0), grade(contrast=6, vibrance=15), tape("WEEK 12", 90, 300, 725)),
    "cabin-roof-walls": thumbnail((0.55, 0.55, 1.0), grade(contrast=6, lift=8), tape("WEEK 10", 90, 960, 680)),
    "cabin-roof-gables": thumbnail((0.5, 0.5, 1.0), grade(contrast=6, lift=10), tape("WEEK 11", 1150, 330, 660)),
    "cabin-roof-boards": thumbnail((0.5, 0.45, 1.0), grade(contrast=6, vibrance=15), tape("DONE", 90, 300, 460)),
    # Field Notes
    "river-canyon": thumbnail((0.5, 0.55, 1.0), grade(vibrance=10), magazine("What the", "river carries", y=250)),
    "river-canyon-falls": thumbnail(
        (0.5, 0.6, 1.0), grade(contrast=8), magazine("The end of", "the canyon", y=250)),
    # Bench Test
    "desk-setup": thumbnail(
        (0.62, 0.55, 1.3), erase([1383, 856, 60, 34]), erase([646, 748, 50, 22], "Retouch 2"),
        box([159, 734, 82, 176], "#0B0D14", 12, name="Phone asleep"), grade(contrast=6, vibrance=15),
        box([960, 120, 900, 220], "#FFE100", name="Question box"), turn(-3, (1410, 230)),
        text("WORTH IT?", 1410, 290, 166, "Geist", colour="#111111", align="center", weight=700, tracking=-50),
        turn(-3, (1410, 230))),
    "desk-setup-live": thumbnail((0.5, 0.5, 1.0), grade(contrast=10, vibrance=30, temperature=14, lift=12)),
}
