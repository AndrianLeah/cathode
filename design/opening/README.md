# The opening

The icon's three beams (`design/icon/README.md`) across the whole screen, as light in a dark room: the launcher's banner
come to life, with the play where the beams cross and the name beside it. Andrian, 2027-01-01: the way Xtra TV opens,
a still picture that then opens onto the first page.

`light.py` computes all of it that is drawn (plain Python with Pillow, ten seconds), so the pictures and the numbers
always agree:

    python design/opening/light.py

| It writes, in `app/src/main` for the app | Used by |
|---|---|
| `res/drawable-nodpi/opening_steep`, `_flat`, `_rising`, `_cross` (.webp) | `Opening`, which adds these lights up and turns them |
| `res/drawable-nodpi/opening_still.webp` | `opening_window`: their sum, level for level |
| `res/drawable/opening_mark.xml` | the play and the name, sharp, over the light; the name's outlines are read from `delta_banner.xml` |
| `res/drawable/opening_window.xml` | the window Android shows while Cathode starts, before any of its code runs |
| `kotlin/.../OpeningLight.kt` | `Opening`: where each beam's rays come from, where its sharp side points, how far it turns |

| And in `site/assets` for the landing page's TV | Used by |
|---|---|
| `opening/steep`, `flat`, `rising`, `cross` (.webp) | `js/opening.js`: the same lights, smaller files |
| `opening/mark.svg` | the play and the name |
| `js/opening-light.js` | the numbers of `OpeningLight.kt` |

## The picture

Each beam has one sharp side, which runs along a side of the play, and its rays come from a point on that line, outside
the screen; its other side is soft and passes the play's opposite corner. So the play is where all three meet, as in
the icon, and right of its tip no beam passes: the name stands there, in the dark. The colours are the icon's, along
each beam from where it enters. The lights are pictures of a quarter of the screen's size, which is enough for light;
what has an edge, the play and the name, is a vector.

## How it opens

Nothing moves while Cathode starts: the window Android shows, the app's own window (`MainActivity` gives it the same
picture until the opening leaves, or black would flash between the two) and the opening's first frames show the same
still. Once the first page has what it shows (`UnderOpening` in `Opening.kt`), and a few frames in a row have been drawn
in time, the play opens onto it in `cathode.motion.opening/beams`: the play and the name go out, all that is outside the
play stays dark, one half of the screen beside each beam's sharp side, and the three turn away around where their rays
come from, while the light goes out. The graphics chip only turns three pictures and three rectangles; the play and the
name fade as a picture made once from their vector, which Android would otherwise draw anew at every step.

The landing page's TV opens the same way: the still stands at least 0.7 s (`STANDS` in `site/assets/js/tv.js`), and until
its picture has loaded.

The drawing it was approved on, and its four moments, are on the Delta page of `design/cathode.figcraft`.
