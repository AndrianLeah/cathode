# The mockups' video pictures

The pictures behind the mockups' video cards and player, in `design/cathode.figcraft`. Each is a real photo edited
into a video's thumbnail, and each channel has a look of its own, so the screens can be judged with the mix a real
feed has: loud words next to plain photos, very dark next to very bright. Why they exist and what each is for:
`docs/superpowers/specs/2026-12-21-screen-mockups-design.md`.

| File | What it is |
|---|---|
| `<picture>.pcraft` | PhotoCraft: the photo as a smart object, its retouching and grading, and the words on it |
| `<picture>.webp`, `<picture>-card.webp` | Exported from the `.pcraft`: 1920 × 1080 for the player, 960 × 540 for the cards |
| `playing/<picture>.webp` | The same picture without the words, for the two videos the mockups' player plays |
| `pictures.py` | The one list: each picture's video, channel and photo |
| `thumbnails.py`, `layers.py` | How each photo is edited, channel by channel, and the kinds of layer it is made with |
| `build.py`, `photocraft.py` | The command that builds them, and the PhotoCraft step |
| `sheet.py` | The contact sheet of every picture with its measured tone |
| `palette.py`, `tones.py`, `tones.json` | Each picture's dominant colour, found as Android's Palette finds it, and the card tone it gives |

## Pictures

Each picture is a video in the mockups, with an invented title and channel; "live" marks a live stream, and a chapter
is a moment of `aurora-lake`, for the player's chapter strip.

The photos are from Unsplash, under the [Unsplash License](https://unsplash.com/license): free to use and change, with
no credit asked. They are not under Cathode's own licence. Each photo's link and photographer are here anyway.

<!-- pictures.py writes this table -->
| Picture | Video | Channel | Photo |
|---|---|---|---|
| `coast-road` | The whole coast road in one day: four hundred kilometres of cliffs | Coastline Diaries | [Pavel Herceg](https://unsplash.com/photos/ybyn2ewswIo) |
| `coast-road-bend` | The lookout at the last bend, an hour before sunset | Coastline Diaries | [Jon Matthews](https://unsplash.com/photos/WFAriFy7dnc) |
| `autumn-trail` | Riding the ridge trail before the first snow | Two Wheels North | [William Hook](https://unsplash.com/photos/pa0rr3rVB-U) |
| `autumn-trail-ridge` | Every colour of the valley from the top of the climb | Two Wheels North | [Greg Rosenke](https://unsplash.com/photos/8F47XWiUPrQ) |
| `harbour-dawn` | The harbour at dawn (live) | Harbour Cam | [Ira Kang](https://unsplash.com/photos/XsTE1ifT-WM) |
| `harbour-dawn-lamps` | The harbour lamps come on | Harbour Cam | [sins s](https://unsplash.com/photos/JSiwvI0hNpA) |
| `harbour-dawn-boats` | The first boat out, past the lighthouse | Harbour Cam | [Nick Fewings](https://unsplash.com/photos/gEnuJC5oEyo) |
| `aurora-lake` | Northern lights over a still lake | Polar Notes | [Joshua Earle](https://unsplash.com/photos/Hn8N4I4eHA0) |
| `aurora-lake-dusk` | Chapter: Waiting for the dark | Polar Notes | [Jonatan Pie](https://unsplash.com/photos/IK07OmXSnmU) |
| `aurora-lake-shore` | Chapter: The first lights | Polar Notes | [Niklas Jonasson](https://unsplash.com/photos/ZPbfvIN4NXs) |
| `aurora-lake-peak` | Chapter: The whole sky moves | Polar Notes | [Federico Di Dio](https://unsplash.com/photos/gBC_oFh_lQM) |
| `aurora-lake-ice` | Chapter: Out on the ice | Polar Notes | [Nicolas J Leclercq](https://unsplash.com/photos/va_nrBLonf8) |
| `night-sky` | A beginner's guide to night photography | Long Exposure | [Brad Switzer](https://unsplash.com/photos/ipFBX-yWHJI) |
| `night-sky-meteors` | Meteor shower, all night (live) | Long Exposure | [Manouchehr Hejazi](https://unsplash.com/photos/QeoXkIesiCo) |
| `synth-studio` | Studio session: a whole track from one loop | Room Tone | [Federico Telesca](https://unsplash.com/photos/V-W_yXsJ04U) |
| `synth-studio-live` | Late session, a song from scratch (live) | Room Tone | [Asafh Kalebe](https://unsplash.com/photos/lduWlW-LLA0) |
| `sourdough` | Sourdough from scratch, the slow way | Crumb Club | [Robert Stump](https://unsplash.com/photos/DNqwLdfo0b8) |
| `sourdough-oven` | The first loaf from the new oven | Crumb Club | [ddp](https://unsplash.com/photos/CceG6jpl19M) |
| `beach-noon` | Ten hours on an empty beach | Quiet Hours | [Rod Long](https://unsplash.com/photos/R5Bq8coqA94) |
| `beach-noon-cam` | The bay, all day (live) | Quiet Hours | [Savvas Argyrou](https://unsplash.com/photos/spO9vTdGtcE) |
| `beach-noon-waves` | Three hours of small waves, seen from above | Quiet Hours | [Chris](https://unsplash.com/photos/qhUPDNdnROI) |
| `rain-window` | Twenty minutes of rain on the window | Quiet Hours | [Max van den Oetelaar](https://unsplash.com/photos/1e60bqR1Ar0) |
| `rain-window-umbrella` | Eight hours of rain on an umbrella | Quiet Hours | [nameless 3791](https://unsplash.com/photos/zV-RV_SUemE) |
| `rain-window-live` | Rain all night (live) | Quiet Hours | [Gil Ribeiro](https://unsplash.com/photos/FhR46F3l9KQ) |
| `cabin-roof` | Building a cabin by hand, week twelve: the roof goes on | Slow Timber | [Troy Mortier](https://unsplash.com/photos/kkdfOe0iRu8) |
| `cabin-roof-walls` | Week ten: cutting every joint for the walls | Slow Timber | [Samuel Cruz](https://unsplash.com/photos/t1pwbnk2lm0) |
| `cabin-roof-gables` | Week eleven: the ridge beam, measured twice | Slow Timber | [Infinity Lifespaces](https://unsplash.com/photos/6gzVcSYWY4I) |
| `cabin-roof-boards` | Week thirteen: the cabin is finished | Slow Timber | [Jodie Walton](https://unsplash.com/photos/l7DsAQi7Juo) |
| `river-canyon` | What the river carries | Field Notes | [Mick Haupt](https://unsplash.com/photos/A0GV-YGm8iY) |
| `river-canyon-falls` | The falls at the end of the canyon | Field Notes | [Jared Erondu](https://unsplash.com/photos/j4PaE7E2_Ws) |
| `desk-setup` | I rebuilt my desk around one monitor | Bench Test | [Linus Mimietz](https://unsplash.com/photos/gvptKmonylk) |
| `desk-setup-live` | Fixing the old desk lamp (live) | Bench Test | [Svitlanka Dlinnaya](https://unsplash.com/photos/Ou6MDRwsFOY) |
<!-- end of the table -->

Makers' names and marks on things in the photos are painted out, on layers called `Retouch`. No face is close up.

## Building

    python design/video-pictures/build.py [names] [--export]

Without a flag it downloads the photo when it is not in `.superpowers/video-pictures/photos` yet, makes the `.pcraft`
anew from `thumbnails.py`, exports the images next to this file and writes the table above from `pictures.py`. With
`--export` it only exports, which keeps what was changed by hand in a `.pcraft`. All 32 take under a minute.

After that, `python design/video-pictures/tones.py` measures every picture again into `tones.json`, and
`python design/video-pictures/sheet.py` draws the contact sheet into `.superpowers/video-pictures/sheet.png`.
`scripts/check-tones.py` holds the card-tone table in `docs/design-system.md` to `tones.json`, and fails when a
picture changed after it was measured.

PhotoCraft must be installed in `C:\Program Files`, and Python needs Pillow (12.3 made these); the checks in
`scripts/check.sh` use the standard library only. The words use Big Shoulders Display, Bricolage Grotesque, Dosis, Geist, Geist Mono, Georgia and
Impact, which must be installed to change them.

A new thumbnail keeps its words out of the bottom right corner, where a card shows the video's length, and off the
bottom edge, where it shows how much was watched.
