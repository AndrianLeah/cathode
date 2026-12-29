# A lighter player, and compact cards everywhere

2026-12-26. Andrian asked for two things after using 0.1.0: that the compact setting reach Search, Up next and wherever
videos stand in rows, and that the player's title and controls cover less of the video. Of three drawings for the
player Andrian chose "A con il sotto di C": the title where it is, the controls lower and smaller. Every value below that
is not in those words is Claude's. Andrian approved it the same day.

## Why

With the controls up, 95 % of the picture has some black on it and 68 % is more than half black: you call the controls to
see where you are, and lose what you were watching. And whoever wants small cards on Home gets large ones on every other
page.

## Goals

- The controls leave 35 % of the picture untouched (5 % before) and 44 % more than half black (68 % before).
- Every text keeps 4.5:1, or 3:1 when large, over a white picture.
- One setting makes the cards compact wherever they stand in rows.
- No more slow frames on the Shield than before.

## Non-goals

- The buttons, their order and what each key does stay as they are.
- What stands beside the video (settings, comments, live chat…) stays as it is, the stage's own seek bar too.
- The setting stays off at first. Subscriptions and the Library are always compact, as now.
- The landing page and the README keep their pictures of the 0.1.0 player: new ones are a change of their own
  (made on 2026-12-29, with the page's own player: `2026-12-25-landing-design.md`).

## The player

| | Now | New |
|---|---|---|
| Title | headline-large emphasized (64) | headline-small emphasized (48), in the same corner |
| Black from the top | 400 tall, 100 % at the edge | 280 tall, 91 % at the edge |
| Play | 160, its icon 64 | 112, its icon 48 |
| Previous and next | 112, icon 64 | 80, icon 48: the small icon button all the others are |
| Times | under the bar | beside it, on its line |
| Black from the bottom, controls | 640 tall, 100 % at the edge | 440 tall, 95 % at the edge |
| The same, seeking | 800 | 600 |
| The same, Up next | 960 | 930, or 800 with compact cards |

- **How dark: "Level 3"** (Andrian, 2026-12-26), of five from the first drawing, which was too transparent, to solid black
  behind all the words. One curve each, the same for every reach. From the top edge down: 91 %, 73 % at .45 of the
  reach, 61 % at .56, 29 % at .75, none. From the bottom edge up: 95 %, 87 % at .4, 78 % at .54, 50 % at .69, 31 % at
  .8, none. Up next reaches higher than its cards ask, for its heading to keep 3:1 over a white picture; when a row has
  room for the wave of what was watched, its heading stands higher, and the black reaches as much further.
- **The bar never moves by itself.** Each time has a slot as wide as the longest time of this video in its widest digit
  (LIVE's badge if that is wider), and `step/8` between it and the bar. The bar is as wide in the controls as while you
  seek, since Up and Down go from one to the other: a layer slides it, and the wave is not drawn again on the way.
- **While you seek** the time stays in its white pill under the handle, the left slot is empty and the length stays on the
  right. The picture of the moment, in a video without chapters, follows the bar's new ends.
- **No border around the bar** (Andrian, 2026-12-26). Over an all white picture its red has 2.4:1 in the controls and 3.7:1
  while you seek; the times beside it have 10:1.
- **Captions** keep standing above the bar, so they come lower with it.

## Compact cards

- **Where:** Home, Live, Search (its results, also under the keyboard), a channel's page, a playlist's and Up next, with
  its tops under the controls.
- **Name:** "Compact cards" ("Schede compatte") in place of "Compact home", in the 15 languages; under the small Home:
  "Smaller cards, four in a row instead of three, wherever videos stand in rows."
- **What was set stays set:** the name it is kept under does not change, so whoever has it on keeps it after the update.

## Approaches

**The player.**

1. **A, same places, less black:** the least change; the controls still take a third of the screen.
2. **B, everything at the bottom:** the title above the bar, nothing at the top. The most picture (53 % untouched), and
   the title away from where it always was.
3. **C, the shadow only behind the title,** and the times beside the bar.

Andrian chose A's top with C's bottom.

**How the pages learn the size.**

1. **Each page's model reads the setting,** as Home's does: the same lines in five modules, and the next page forgets them.
2. **The rows read it themselves** (chosen, Claude's call): both activities give `LocalCardSize` around all they show, as
   they do the language, and `FeedPage` and Up next take it from there. Home's own way goes.

## Left to the builder

- Tokens and components change first in `docs/design-system.md` and `design/cathode.figcraft` (drawings 11 to 14 and 28,
  and new ones for Search and Up next with compact cards); `icon/transport` and the medium icon button go.
- `Size.player` as the bar's width goes from where it no longer holds.
- `scripts/smoke.sh`, `scripts/smoothness.py` and `--compact` follow the new name.

## Checks

- Tests first: the bar stands still from one second to the next and from the controls to seeking; each page has the
  setting's cards from its first frame; what was set before the update still is; what is cut in the 15 languages.
- The pages' pictures beside the drawings.
- On the Shield, with Andrian's OK: `scripts/smoothness.sh` with `--player`, and `--compact` through Home and Search.
