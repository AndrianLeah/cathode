# The icon

Delta: three beams of red light, each from a point just outside the tile, widen as they cross it. Where two beams
overlap the light is brighter, and the play triangle in the middle, where all three meet, is almost white. Cathode is
named after the cathode-ray tube that drew the picture on old TVs; the light belongs to the icon, the banner, the
splash and the opening only.

`cathode-icon.vectorcraft` has one artboard for each drawable:

| Artboard | Drawable |
|---|---|
| Launcher | `app/src/main/res/drawable/delta_launcher.xml`, the adaptive icon's foreground, on black (`mipmap-anydpi/`) |
| One colour | `app/src/main/res/drawable/delta_monochrome.xml`, for themed launcher icons |
| Banner | `app/src/main/res/drawable/delta_banner.xml`, the TV launcher's banner |
| Banner, debug | `app/src/debug/res/drawable/delta_banner.xml`, the same banner in greys, so a debug install stands apart |

The drawables are what ships. An artboard changed here is carried into its drawable by hand (the launcher and
one-colour drawables draw the 432-unit tile from 108, 108 of a 648-unit canvas; the banners use 768 × 432 units), and
`scripts/check-banner.sh` (run by `scripts/check.sh`) fails when the debug banner stops being the release banner in
greys.

## Shape

On the 108 × 108 canvas, where the launcher shows 18 to 90, each beam is a wedge from a point outside the tile:

| Beam | From | Enters the tile | Leaves it |
|---|---|---|---|
| Steep, downwards | 46.4, 4.3 | top edge, x 46.4 to 52.7 | bottom edge, x 46.4 to 85.8 |
| Flat, to the left | 100.8, 72.2 | right edge, y 66.0 to 71.3 | left edge, y 24.4 to 64.6 |
| Rising, to the right | 14.8, 85.4 | left edge, y 80.8 to 83.6 | across the top-right corner, from 62.5 on the top edge to 42.0 on the right |

The steep beam's left side is vertical, at x 46.4. Every beam is carried on past the canvas, so no mask shows where it
ends. Where two beams overlap a lighter quadrilateral is drawn over them, and the play triangle sits where all three
meet: its corners are 46.4, 40.8; 46.4, 67.2; and 69.3, 54.0 (equilateral, pointing right).

The banner (320 × 180 dp) draws the same tile at 2.5×, so that it fills the banner's height, moved 12 dp to the left.
A black fade covers the beams' right side from x 108 to 181 dp (clear, 55 % at its middle, then black), and the
wordmark, Cathode in Bricolage Grotesque Bold as outlines, fills x 149 to 299 and y 75.8 to 104.2 dp.

## Colour

Each beam's gradient runs along it, bright where it enters the tile, at stops 0, 25, 50, 75 and 100 %:

| Beam | Gradient |
|---|---|
| Steep | #FF9064, #FF4526, #EF0525, #840014, #2C000C |
| Flat | #FF7294, #FF1644, #DB012F, #71001E, #23000A |
| Rising | #FF9B71, #FF362C, #EE1537, #8B0024, #27000F |
| Overlaps (0, 33, 67, 100 %) | #FFBD91, #FF6136, #FF2541, #D20021 |
| Triangle (0, 50, 100 %, top to bottom) | #FFFFF3, #FFF5DA, #FFB59A |

The launcher's tile is black, as is the banner's background; the wordmark is #FFFBFA.

In one colour there is no tile: the beams are white at 40 %, their overlaps white at 33 % over them, and the triangle
full white. The debug banner turns each colour into the grey of its luminance (Rec. 709 weights on linear sRGB,
encoded back to sRGB), keeping its alpha.

## The splash and the opening

The splash is pure black with a point of light: `opening_point.xml`, a 10 dp dot in a 64 dp halo
(`drawable-nodpi/phosphor.webp`), is the Android 12 splash's icon and, on black, the window background before it
(`opening_window.xml`). The opening (`Opening.kt`) is an old TV switching on: from that point and halo, the light
stretches into a line, then opens into the first screen. The halo's source is `design/phosphor.pcraft`.
