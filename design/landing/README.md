# The landing page

The drawing of Cathode's page, and what its pictures are made from. The page is in `site/`; why it is as it is:
`docs/superpowers/specs/2026-12-25-landing-design.md`.

| File | What it is |
|---|---|
| `landing.figcraft` | FigCraft: the page's five parts at 1440 and at 390 pixels wide, the page a report from the TV opens, their components, and every state |
| `room/` | The room, modelled in Blender, and the scripts that compute its light |
| `capture.mjs` | Takes the pictures that the page itself makes: the still room, and the pictures that links to it and to the repository show |
| `pictures.py` | Makes every other picture and the two fonts from what the repository already holds |

## Making them again

    python3 design/landing/pictures.py --photos                 # after a change in design/video-pictures
    python3 design/landing/pictures.py --screens <drawings>     # after a change in the app's drawings
    python3 design/landing/pictures.py --fonts                  # after a change of the app's fonts
    node design/landing/capture.mjs && python3 design/landing/pictures.py --captured    # after a change of the room, of Home, or of the words at the door

`<drawings>` is a folder with the exports of `design/cathode.figcraft`, 1920 × 1080 PNG files named as their frames are,
the same that `scripts/compare-pictures.py` takes. The page shows the app only as it is drawn there, never redrawn.

`mark.svg` in `site/assets` is the launcher icon of `design/icon` on its black tile, `mark-no-tile.svg` the same beams
without the tile.

The repository's picture is `docs/images/social-preview.webp`. GitHub takes it only by hand, as a PNG, in the
repository's Settings, Social preview: `capture.mjs` leaves that one in `build/landing/social-preview.png`.

The whole of `site/` stays under 2 MB (`scripts/check-site.py`).
