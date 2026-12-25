# The room of the landing page

A living room at night, seen from the door: a TV on a hanging cabinet, a sofa seen from behind with its cushions, a
throw and a remote, a plant, and in one version a tall window in the left wall. Everything is modelled by `scene.py`;
nothing is downloaded. Blender computes its light ahead, and the page puts it together live with whatever the TV shows.

| File | What it does |
|---|---|
| `scene.py` | The model, its materials, the camera and the lights |
| `render.py` | Renders the light into numpy arrays, inside Blender |
| `pack.py` | Folds the renders into small pictures and numbers, inside Blender |
| `bake.py` | Runs all of it and writes `site/assets/light/` |

## Running it

    python3 design/landing/room/bake.py <work folder> [--blender <path>] [--output <folder>]

It needs Python with Pillow and Blender 5.3, which brings its own numpy and OpenImageIO. It renders on the first GPU
Cycles offers (HIP, OptiX, CUDA, oneAPI, Metal), else on the processor. With a Radeon RX 7800 XT it takes about 9
minutes; on a processor, far longer. The work folder keeps the `.blend` files, the renders and `bake.log`. Without
`--output` it overwrites the committed pictures.

A new run does not give the same bytes as the committed pictures: the renders carry a little noise, and the maps follow
the pictures of the day (below).

## What it writes

The pictures of light hold the cube root of the light, divided by the picture's `top` in `room.json`: it spends their
8 bits where the eye sees them. `site/assets/js/room/shaders.js` undoes it.

| File | What it holds | How the page uses it |
|---|---|---|
| `back.webp` | The room, without sofa and plant, under a white screen | Multiplied by the colour of the light at each point |
| `back-maps.webp` | 20 grey maps, 5 in a row | That colour: each map's share of the screen's colours |
| `front.webp` | Sofa and plant alone, under a white screen; on the right half, their shape | Drawn over the room, a little nearer to the camera |
| `front-maps.webp` | 12 grey maps, 4 in a row | As `back-maps.webp`, for the sofa and the plant |
| `sky.webp` | The room lit by the evening sky through the window | Added, in the colour the page gives the sky |
| `sun.webp` | The room lit by a low sun through the window | Added as moonlight, in the colour the page gives it |

`room.json` has, for `back` and `front`: `grid`, the screen's 16 by 9 cells; `k` maps in `cols` columns, each `size`
pixels; `b`, a k by 144 matrix that turns the colours of the cells into one colour per map; `lo` and `hi`, the range
each map's 0 to 255 stands for. `front` also has `cut`, the part of the wall its picture shows. Every entry has `top`.

The page's still pictures, `room-lit.webp` and `room-moonlit.webp`, are not made here.

## The maps are fitted to pictures

The maps keep what matters for the light of pictures a TV shows, so `bake.py` reads the 64 by 36 colours of:

- the videos' cards, `design/video-pictures/*-card.webp`;
- the videos while playing, `design/video-pictures/playing/*.webp`;
- the app's screens, `site/assets/screens/*.webp`.

Change those pictures and the maps change with them.
