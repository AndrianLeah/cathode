"""The mockups' videos: each picture's name, the video and channel it stands for, and the photo it is made from.

The one list of them. thumbnails.py says how each photo is edited, README.md's table is written from this list, and
the contact sheet follows its order. Titles, channels and counts are invented. The photos come from Unsplash under the
Unsplash License, which asks for no credit; the link and the photographer are kept anyway. Standard library only.
"""
from collections import namedtuple

Picture = namedtuple("Picture", "name title channel photo by live chapter", defaults=(False, False))


def _channel(name, *videos):
    return [Picture(v[0], v[1], name, v[2], v[3], "live" in v[4:], "chapter" in v[4:]) for v in videos]


PICTURES = [
    *_channel("Coastline Diaries",
              ("coast-road", "The whole coast road in one day: four hundred kilometres of cliffs",
               "ybyn2ewswIo", "Pavel Herceg"),
              ("coast-road-bend", "The lookout at the last bend, an hour before sunset",
               "WFAriFy7dnc", "Jon Matthews")),
    *_channel("Two Wheels North",
              ("autumn-trail", "Riding the ridge trail before the first snow", "pa0rr3rVB-U", "William Hook"),
              ("autumn-trail-ridge", "Every colour of the valley from the top of the climb",
               "8F47XWiUPrQ", "Greg Rosenke")),
    *_channel("Harbour Cam",
              ("harbour-dawn", "The harbour at dawn", "XsTE1ifT-WM", "Ira Kang", "live"),
              ("harbour-dawn-lamps", "The harbour lamps come on", "JSiwvI0hNpA", "sins s"),
              ("harbour-dawn-boats", "The first boat out, past the lighthouse", "gEnuJC5oEyo", "Nick Fewings")),
    *_channel("Polar Notes",
              ("aurora-lake", "Northern lights over a still lake", "Hn8N4I4eHA0", "Joshua Earle"),
              ("aurora-lake-dusk", "Waiting for the dark", "IK07OmXSnmU", "Jonatan Pie", "chapter"),
              ("aurora-lake-shore", "The first lights", "ZPbfvIN4NXs", "Niklas Jonasson", "chapter"),
              ("aurora-lake-peak", "The whole sky moves", "gBC_oFh_lQM", "Federico Di Dio", "chapter"),
              ("aurora-lake-ice", "Out on the ice", "va_nrBLonf8", "Nicolas J Leclercq", "chapter")),
    *_channel("Long Exposure",
              ("night-sky", "A beginner's guide to night photography", "ipFBX-yWHJI", "Brad Switzer"),
              ("night-sky-meteors", "Meteor shower, all night", "QeoXkIesiCo", "Manouchehr Hejazi", "live")),
    *_channel("Room Tone",
              ("synth-studio", "Studio session: a whole track from one loop", "V-W_yXsJ04U", "Federico Telesca"),
              ("synth-studio-live", "Late session, a song from scratch", "lduWlW-LLA0", "Asafh Kalebe", "live")),
    *_channel("Crumb Club",
              ("sourdough", "Sourdough from scratch, the slow way", "DNqwLdfo0b8", "Robert Stump"),
              ("sourdough-oven", "The first loaf from the new oven", "CceG6jpl19M", "ddp")),
    *_channel("Quiet Hours",
              ("beach-noon", "Ten hours on an empty beach", "R5Bq8coqA94", "Rod Long"),
              ("beach-noon-cam", "The bay, all day", "spO9vTdGtcE", "Savvas Argyrou", "live"),
              ("beach-noon-waves", "Three hours of small waves, seen from above", "qhUPDNdnROI", "Chris"),
              ("rain-window", "Twenty minutes of rain on the window", "1e60bqR1Ar0", "Max van den Oetelaar"),
              ("rain-window-umbrella", "Eight hours of rain on an umbrella", "zV-RV_SUemE", "nameless 3791"),
              ("rain-window-live", "Rain all night", "FhR46F3l9KQ", "Gil Ribeiro", "live")),
    *_channel("Slow Timber",
              ("cabin-roof", "Building a cabin by hand, week twelve: the roof goes on", "kkdfOe0iRu8",
               "Troy Mortier"),
              ("cabin-roof-walls", "Week ten: cutting every joint for the walls", "t1pwbnk2lm0", "Samuel Cruz"),
              ("cabin-roof-gables", "Week eleven: the ridge beam, measured twice", "6gzVcSYWY4I",
               "Infinity Lifespaces"),
              ("cabin-roof-boards", "Week thirteen: the cabin is finished", "l7DsAQi7Juo", "Jodie Walton")),
    *_channel("Field Notes",
              ("river-canyon", "What the river carries", "A0GV-YGm8iY", "Mick Haupt"),
              ("river-canyon-falls", "The falls at the end of the canyon", "j4PaE7E2_Ws", "Jared Erondu")),
    *_channel("Bench Test",
              ("desk-setup", "I rebuilt my desk around one monitor", "gvptKmonylk", "Linus Mimietz"),
              ("desk-setup-live", "Fixing the old desk lamp", "Ou6MDRwsFOY", "Svitlanka Dlinnaya", "live")),
]

# The videos the mockups' player plays: the bright one and the dark one, to judge text over both. A video does not have
# its thumbnail's words on it, so each has a frame without them in playing/.
PLAYING = ("beach-noon", "aurora-lake")


def table():
    """README.md's table, as its lines."""
    rows = ["| Picture | Video | Channel | Photo |", "|---|---|---|---|"]
    for p in PICTURES:
        kind = "Chapter: " if p.chapter else ""
        rows.append("| `%s` | %s%s%s | %s | [%s](https://unsplash.com/photos/%s) |" % (
            p.name, kind, p.title, " (live)" if p.live else "", p.channel, p.by, p.photo))
    return rows


if __name__ == "__main__":
    print("\n".join(table()))
