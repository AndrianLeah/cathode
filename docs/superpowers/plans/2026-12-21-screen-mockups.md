# Screen mockups Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every Cathode screen drawn in FigCraft at 1920 × 1080 from the design system, over real photos edited
into thumbnails, whose card tones are measured, in three batches that Andrian approves one by one.

**Architecture:** The pictures are photos from Unsplash, edited in PhotoCraft documents that export `.webp` files. (Tasks
2 and 3 first built them as 3D scenes; Andrian turned those down, and the photos took their place under the same names,
except `rain-roof`, which became `rain-window`. `design/video-pictures/README.md` describes the method in use.) A small, tested palette module measures each picture's dominant colour as Android's Palette does and gives
its card tone; `design/video-pictures/tones.json` records the measurements, and a check keeps
`docs/design-system.md` equal to them. The screens are frames of component instances in `design/cathode.figcraft`.
Anything a frame needs that the system lacks is added to the system first.

**Tech Stack:** PhotoCraft (`photocraft-cli` and its MCP server), FigCraft (MCP),
Python 3: the standard library in anything `scripts/check.sh` runs, and Pillow only in the local picture tools. Bash
tests in `scripts/tests/`.

**Spec:** `docs/superpowers/specs/2026-12-21-screen-mockups-design.md` (approved 2026-12-21). It builds on the main
spec's "Screens" (`2026-12-17-cathode-design.md`) and on `docs/design-system.md`.

## Global Constraints

- Never name the service: in files, FigCraft text and layer names, PhotoCraft names, commits, PR text.
  `scripts/check-names.sh` covers tracked text; search FigCraft's text and layer names yourself before each commit
  that changes `design/cathode.figcraft`.
- Never edit anything under `engine/smarttube`.
- Devices: only `Cathode_API30` (emulator-5580) and `Cathode_API26` (emulator-5582). Never `XtraTV_API30` or
  `ShieldLauncherTV`; the Shield only with Andrian's OK in chat.
- No push, merge, download or GitHub setting change without Andrian's OK. The icon download of Task 6 waits for his
  yes. Downloaded files go in their own new folder, and Python reads them with `-I`.
- Commit messages are plain sentences, with no attribution of any kind.
- Units: **px = dp × 2 = sp × 2**; screens are 1920 × 1080.
- Every colour, size, radius, type style and spring comes from a token. A value with no token gets one first, in
  `docs/design-system.md`, FigCraft and `design/tokens.json`, in the same commit (`variable.export` as in the design
  system's plan, then `python3 scripts/check-tokens.py`).
- No text under 4.5:1 on its background, except in `State=Disabled` variants. Red is never the focus.
- Pictures: everyday places by day, at dusk and at night; no close-up faces, logos, lettering, or real game, film or
  show; nothing that looks like a game. People, if any, are small and far away.
- Copy: English; titles, channels, counts and dates invented and plausible, never a real person, brand or service.
- `.pcraft` and `.figcraft` go through Git LFS; `.webp` is a plain binary.
- Frames are 1920 × 1080, named `<Screen> — <what it shows>`, built from component instances and text styles only.
- Save `design/cathode.figcraft` after every step: the engines stop after 30 minutes idle and lose what was not saved.

## Review Focus

1. **A picture with no colour Palette keeps** (a night that is near-black, a beach that is near-white, skin and tan
   tones): its tone is Fallback, never an error. Task 1's palette tests pin all three.
2. **A picture re-rendered after it was measured:** the document's tones stop matching the picture. Task 3's
   `check-tones.py` compares the table with `tones.json`, and `tones.json` with the files.
3. **A picture missing** (a row in the table or `tones.json` with no `.webp`, or the reverse): the check fails and
   names it. Task 3's tests.
4. **The player's text over the bright picture** (`beach-noon`): the title, the details and the times stay at 4.5:1
   or more. Task 8 measures them on the frame.
5. **The longest copy:** two-line titles cut with an ellipsis, and the rail open in German. Task 8 audits Home's
   overflow, and Task 10 draws the German frame and audits it.

---

### Task 1: Measuring a picture's tone

**Files:**
- Create: `design/video-pictures/palette.py`
- Test: `scripts/tests/palette.test.sh`

**Interfaces:**
- Produces: `palette.dominant(pixels: list[tuple[int, int, int]]) -> str | None`: the dominant colour as `#RRGGBB`, or
  `None` when Palette's default filter keeps no colour; the pixels are already scaled down.
  `palette.scaled_size(width: int, height: int) -> tuple[int, int]`: the size Palette scales a picture to before
  quantising. `palette.mix(colour: str, base: str, t: float) -> str`:
  `colour` at `t` over `base`, each channel rounded half up, `#RRGGBB`. `palette.tone(pixels) -> str | None`:
  `mix(dominant, "#121212", 0.12)`, or `None` (Fallback). Standard library only.

- [ ] **Step 1: Write the failing tests** in `scripts/tests/palette.test.sh` (bash with `assert.sh`; each case runs
  `python3 -c` with `design/video-pictures` on `sys.path`):

```bash
assert_eq "#2B2017" "$(py 'print(palette.mix("#E08A3C", "#121212", 0.12))')" "mix gives the document's Orange tone"
assert_eq "#171D2A" "$(py 'print(palette.mix("#3D6FD6", "#121212", 0.12))')" "mix gives the document's Blue tone"
# Palette works in 5 bits a channel, so a flat colour comes back with its low bits cleared.
assert_eq "#3868D0" "$(py 'print(palette.dominant([(0x3D,0x6F,0xD6)]*70 + [(0xE0,0x8A,0x3C)]*30))')" \
  "the most common colour wins, in 5-bit steps"
assert_eq "#288888" "$(py 'print(palette.dominant([(0,0,0)]*60 + [(255,255,255)]*20 + [(0x2C,0x8C,0x8C)]*20))')" \
  "near-black and near-white are set aside"
assert_eq "None" "$(py 'print(palette.dominant([(0x02,0x02,0x04)]*100))')" "a near-black picture has no colour"
assert_eq "None" "$(py 'print(palette.dominant([(0xFC,0xFC,0xF8)]*100))')" "a near-white picture has no colour"
assert_eq "None" "$(py 'print(palette.dominant([(0xC8,0xA0,0x7A)]*100))')" "a tan picture has no colour (the I line)"
assert_eq "None" "$(py 'print(palette.tone([(0,0,0)]*10))')" "no colour means the Fallback tone"
```

- [ ] **Step 2: Run them to see them fail**

Run: `bash scripts/tests/palette.test.sh`
Expected: FAIL lines with `ModuleNotFoundError: No module named 'palette'`

- [ ] **Step 3: Implement `dominant`, `mix` and `tone` in `design/video-pictures/palette.py`**

These port AndroidX Palette's defaults. `scaled_size` follows `Palette.Builder`'s scaling: to an area of at most
12 544, computed with the same double arithmetic. A picture smaller than that is left as it is, and the caller
resamples to nearest neighbour, as `createScaledBitmap(…, false)` does. `dominant` quantises with
`ColorCutQuantizer` to 16 colours in 5 bits a channel, and drops the colours its `DEFAULT_FILTER` rejects: HSL
lightness ≤ 0.05 or ≥ 0.95, or hue from 10° to 37° with saturation ≤ 0.82. It returns the swatch with the largest
population. The module's docstring names the AndroidX classes it follows, so the app can use the same rule.

- [ ] **Step 4: Run them to see them pass, then the whole suite**

Run: `bash scripts/tests/palette.test.sh && scripts/tests/run.sh`
Expected: 8 PASS lines, then `<n> passed, 0 failed`

- [ ] **Step 5: Commit**

```bash
git add design/video-pictures/palette.py scripts/tests/palette.test.sh
git commit -m "A picture's card tone can be measured the way Android's Palette finds its dominant colour"
```

### Task 2: The picture pipeline, and the two extremes

**Files:**
- Create: `design/video-pictures/lowpoly.py`, `render3d.py`, `photocraft.py`, `scenes.py`, `build.py`, `sheet.py`,
  `README.md`; `beach-noon.sc`, `aurora-lake.sc` and `aurora-lake-glow.sc`, with their pictures' `.pcraft`, `.webp`
  and `-card.webp`
- Modify: `.gitattributes` (add `*.sc filter=lfs diff=lfs merge=lfs -text`)

**Interfaces:**
- Consumes: Xtra TV's `F:\Progetti\xtra-tv\design\stream-pictures\` (`lowpoly.py`, `render3d.py`, `photocraft.py`,
  `build.py`, `sheet.py`), copied and changed here; nothing imports from that repository.
- Produces: `scenes.SCENES: dict[str, Callable[[], tuple[Scene, dict[str, Shot]]]]`, one entry per scene. The main
  shot's key is the scene's name, and other shots are `<scene>-<word>` (`aurora-lake-shore`). A picture is named after
  its shot. `<scene>.sc` holds one render setup per shot, and `<scene>-glow.sc` exists only when the scene has
  something that shines. Each picture has `<picture>.pcraft`, `<picture>.webp` (1920 × 1080) and `<picture>-card.webp`
  (960 × 540). `python design/video-pictures/build.py [names] [--render | --layers | --export | --preview]` works as
  Xtra TV's does, with scene names standing for all their shots. `sheet.py` writes the contact sheet to
  `.superpowers/video-pictures/sheet.png`; renders and previews go under `.superpowers/video-pictures/`, which git
  ignores.

- [ ] **Step 1:** Copy the five modules and adapt them. Daylight `Shot` defaults: a sun with a sky gradient instead of
  the moon. A shot can turn the glow pass off. Exports at 960 × 540 for cards. Every Xtra TV name in comments and
  generator strings is replaced. Add `*.sc` to `.gitattributes`.
- [ ] **Step 2:** Write `beach-noon` (the bright extreme: a pale beach at noon, an umbrella, the sea) and
  `aurora-lake` (the dark extreme: the aurora over a frozen lake, a cabin's window lit) in `scenes.py`, main shots
  only.
- [ ] **Step 3: Preview them**

Run: `python design/video-pictures/build.py --preview beach-noon aurora-lake`
Expected: `beach-noon: preview in <n>s` and `aurora-lake: preview in <n>s`, and two 960 × 540 PNGs in
`.superpowers/video-pictures/preview/`. Look at both: an everyday place, real light, nothing game-like, no lettering.
- [ ] **Step 4: Build them**

Run: `python design/video-pictures/build.py beach-noon aurora-lake`
Expected: a line per picture with its render times, and `.sc`, `.pcraft`, `.webp`, `-card.webp` next to the scripts.
- [ ] **Step 5:** Write `README.md` the way Xtra TV's is written: what each file is, the PhotoCraft layers, how to
  rebuild, how to retouch.
- [ ] **Step 6: Commit**, after checking with `git lfs status` that `.sc` and `.pcraft` go through LFS:

```bash
git add .gitattributes design/video-pictures
git commit -m "The mockups' pictures are 3D scenes rendered in SolidCraft and finished in PhotoCraft, starting with the brightest and the darkest"
```

### Task 3: All the pictures, their tones, and the check that keeps them

**Files:**
- Create: `design/video-pictures/tones.py`, `design/video-pictures/tones.json`, `scripts/check-tones.py`
- Modify: `design/video-pictures/scenes.py` (the other ten scenes and every shot), `scripts/check.sh`,
  `design/video-pictures/README.md`
- Test: `scripts/tests/check-tones.test.sh`

**Interfaces:**
- Consumes: `palette.dominant`, `palette.tone` (Task 1); `SCENES` and the build (Task 2).
- Produces: `tones.json`: `{"<picture>": {"picture": "#RRGGBB" | null, "tone": "#RRGGBB" | null}}`, sorted by name.
  `python design/video-pictures/tones.py` rewrites it from every `<picture>.webp`, using Pillow. `scripts/check-tones.py`
  (standard library) fails when a mode row of `cathode.color.card-tone.container` in `docs/design-system.md` disagrees
  with `tones.json` (its Picture column or its value), or when `tones.json` and the `<picture>.webp` files do not name
  the same pictures. It prints `Tones: OK (<n> pictures)`, or a `FAIL tones:` line per problem, and exits 1.

The shots, about thirty in all: `aurora-lake` 5 (the main and four moments for the chapter strip), `cabin-roof` 4
(Slow Timber's weeks, for Subscriptions with a channel chosen), `harbour-dawn`, `beach-noon` and `rain-roof` 3 each
(Quiet Hours is the channel page; harbour, beach, rain and two more scenes give the Live page its streams), and 2 for
each of `coast-road`, `autumn-trail`, `night-sky`, `synth-studio`, `sourdough`, `river-canyon` and `desk-setup`.
The scenes, channels and main titles are the spec's table; the other shots get their own titles in their channels,
listed in the README.

- [ ] **Step 1: Write the failing tests** in `scripts/tests/check-tones.test.sh`, on a temporary copy of a two-row
  table, a `tones.json` and two empty `.webp` files:

```bash
assert_eq "Tones: OK (2 pictures)" "$(check)" "the table, tones.json and the files agree"
# then, each on a fresh copy:
assert_contains "FAIL tones: coast-road is #2B2017 in the document and #2C2017 in tones.json" "$(check_tone_changed)"
assert_contains "FAIL tones: coast-road's picture is #E08A3C in the document and #E08A40 in tones.json" "$(check_picture_changed)"
assert_contains "FAIL tones: aurora-lake has no .webp" "$(check_file_missing)"
assert_contains "FAIL tones: sourdough.webp is not in tones.json" "$(check_extra_file)"
assert_contains "FAIL tones: harbour-dawn is in the document but not in tones.json" "$(check_extra_row)"
```

(`check_paths`-style helpers as in `check-banner.test.sh`; the script takes the three paths as optional arguments
and defaults to the repository's.)

- [ ] **Step 2: Run them to see them fail**

Run: `bash scripts/tests/check-tones.test.sh`
Expected: FAIL lines (no `scripts/check-tones.py`)

- [ ] **Step 3: Implement `scripts/check-tones.py`**. It joins `scripts/check.sh` in Task 4, once the document's
  table has the measured rows; until then it would fail.
- [ ] **Step 4: Run the tests and the suite**

Run: `bash scripts/tests/check-tones.test.sh && scripts/tests/run.sh`
Expected: 6 PASS lines, then `<n> passed, 0 failed`

- [ ] **Step 5:** Write the other ten scenes and every shot; preview each scene, then build them all.

Run: `python design/video-pictures/build.py`
Expected: a line per picture, about thirty, each with its `.pcraft`, `.webp` and `-card.webp`.
- [ ] **Step 6: Measure**

Run: `python design/video-pictures/tones.py && python3 scripts/check-tones.py`
Expected: `tones.json` has one entry per picture. The check fails until Task 4, because the table still has the six
colour modes.
- [ ] **Step 7: The sheet for Andrian**

Run: `python design/video-pictures/sheet.py`
Expected: `.superpowers/video-pictures/sheet.png`, with every picture and its name and measured tone. Send it to
Andrian with SendUserFile. In the same message, ask for his OK to download Task 6's 26 icon SVGs. Wait for his
reaction to the pictures before Task 5 uses them: a change he asks for goes back to Step 5.
- [ ] **Step 8: Commit**

```bash
git add design/video-pictures scripts/check-tones.py scripts/tests/check-tones.test.sh
git commit -m "Every mockup picture is rendered, and its measured tone is recorded and can be checked"
```

### Task 4: Per-picture card tones and avatar colours in the system

**Files:**
- Modify: `docs/design-system.md` (`cathode.color.card-tone`, `cathode.color`, `Avatar` in `## Components`),
  `design/cathode.figcraft`, `design/tokens.json`, `scripts/check.sh`

**Interfaces:**
- Consumes: `tones.json` (Task 3).
- Produces: `cathode.color.card-tone.container` modes named after the pictures a focused card shows in the frames
  (Tasks 8–10 name them; start with those Task 8 needs and add the rest in the tasks that need them), plus Fallback.
  `cathode.color.avatar/1` … `/6`: the colours an initial avatar sits on, each keeping its initial
  (`md.sys.color.on-surface` or `inverse-on-surface`, whichever passes) at 4.5:1 or more. `Avatar` gains an `Initial`
  text property and a colour per instance, bound to one of those tokens.

- [ ] **Step 1:** In FigCraft, delete the modes Orange, Teal, Violet, Yellow, Green and Blue. Add a mode per picture,
  set as `{mix: {from: surface-container-low, to: <picture's colour>, t: 0.12}}`, as the old modes were. Add the avatar
  colours and the `Avatar` change.
- [ ] **Step 2:** Write the same in `docs/design-system.md`: the table's rows become one per picture (Token, Value,
  Picture), and the paragraph above it says the Picture column is measured (`design/video-pictures/tones.json`).
- [ ] **Step 3:** Export the variables to `design/tokens.json`, and save the FigCraft file. Add
  `python3 scripts/check-tones.py` to `scripts/check.sh` after `check-tokens.py`, with a comment as its neighbours
  have.
- [ ] **Step 4: Run the checks**

Run: `python3 scripts/check-tokens.py && python3 scripts/check-tones.py && scripts/tests/run.sh`
Expected: `Tokens: OK (<n> values)`, `Tones: OK (<n> pictures)`, `<n> passed, 0 failed`
- [ ] **Step 5: Commit**

```bash
git add docs/design-system.md design/cathode.figcraft design/tokens.json scripts/check.sh
git commit -m "A focused card's tone comes from its own picture, measured, and avatars are initials on colours of their own"
```

### Task 5: The pictures in FigCraft

**Files:**
- Modify: `design/cathode.figcraft`

**Interfaces:**
- Consumes: every `<picture>-card.webp` and the two player pictures (`beach-noon.webp`, `aurora-lake.webp`).
- Produces: a `Pictures` frame on the Foundations page. It holds one 16:9 rectangle per picture, named after it, with
  the picture as its image fill. Screens take a picture by giving a `Video card` instance's thumbnail the same image
  fill, through the command `list_commands` finds for image fills.

- [ ] **Step 1:** Place the pictures, and change the Focus page's cards from gradients to pictures whose modes exist.
  Each focused card takes its picture's mode.
- [ ] **Step 2: Look and audit**

Run: `screenshot` of the Pictures frame and of `Focus · Home`; `design.audit {scope: <Focus page>}`
Expected: every picture shows. Each focused card's tone matches its picture, and the audit has no high findings.
- [ ] **Step 3: Save and commit**

```bash
git add design/cathode.figcraft
git commit -m "The mockups' pictures are in FigCraft, and the focus boards use them"
```

### Task 6: The new icons

Only after Andrian's yes to the download (asked in Task 3, Step 7).

**Files:**
- Create: the SVGs, downloaded into a new folder under `.superpowers/icons-dl/`, outside the repository's tracked
  files
- Modify: `docs/design-system.md` (`## Icons`), `design/cathode.figcraft`

- [ ] **Step 1:** Download the outlined and filled SVG of each of the 13 icons, from Google's `material-design-icons`:
  `symbols/web/<name>/materialsymbolsrounded/<name>_24px.svg` and `<name>_fill1_24px.svg`. The icons are `mic`,
  `keyboard`, `language`, `comment`, `forum`, `history`, `schedule`, `playlist_play`, `person_add`, `cast`,
  `system_update`, `info` and `fast_forward`. Each file must parse as an SVG with a single 24 × 24 viewBox before
  it is used.
- [ ] **Step 2:** Add each one as an `Icon/<name>` set (`Fill=Off, On`), the way the existing icons are built, and its
  row in `## Icons`.
- [ ] **Step 3: Check**

Run: `screenshot` of the Icons frame; `python3 scripts/check-tokens.py`
Expected: 33 icon sets, each pair the same glyph outlined and filled; `Tokens: OK`
- [ ] **Step 4: Save and commit**

```bash
git add docs/design-system.md design/cathode.figcraft
git commit -m "The screens' icons join the system: voice, keyboard, language, comments, chat, library, accounts, casting, updates, about and skipping"
```

### Task 7: Batch 1's components

**Files:**
- Modify: `design/cathode.figcraft` (Components page), `docs/design-system.md` (`## Components`, `cathode.size`,
  `cathode.space` as needed), `design/tokens.json`

**Interfaces:**
- Produces: a component, with a row in the document's table, for each repeated thing batch 1 shows. At least these:
  - `Keyboard` (`Layout=Latin, Cyrillic`), made of `Key` instances, with the voice, layout, Android-keyboard,
    backspace and space keys;
  - `Search field` (the query and its caret);
  - `Suggestion`;
  - `Channel row` (`State=Rest, Focused, Selected` × `New=False, True`, with an `Avatar` and the new-video dot);
  - `Last-visit line`;
  - `Row title`;
  - `Chapter thumbnail` (`State=Rest, Focused`);
  - `Skip button`, a `Button` with `fast_forward`;
  - `Menu`, a `Side sheet` of `List row`s, for the player's three menus;
  - `Listening`, an M3E shape behind `mic`.

  Composites hold instances of the small ones. A new value gets its token first.

- [ ] **Step 1:** Build each one on the Components page, with its variants and text properties, bound to tokens.
- [ ] **Step 2:** Write its row in `## Components`, and any new token in its table. Export the variables.
- [ ] **Step 3: Check**

Run: `design.audit {scope: <Components page>}`; `python3 scripts/check-tokens.py`
Expected: no high findings; every `color.contrast` finding is in a `State=Disabled` variant; `Tokens: OK`
- [ ] **Step 4: Save and commit**

```bash
git add design/cathode.figcraft docs/design-system.md design/tokens.json
git commit -m "Search, Subscriptions and the player have their components: keyboard, suggestions, channel rows, chapters, the skip button and menus"
```

### Task 8: Batch 1's frames, the daily path

**Files:**
- Modify: `design/cathode.figcraft` (new `Screens` page; the Focus page's two Player boards)

**Interfaces:**
- Consumes: Tasks 4–7.
- Produces: on the `Screens` page, a header and a note above the row of frames, and these 16 frames:
  - Home: default, rail open, Compact home;
  - Search: typing, results, Cyrillic, listening;
  - Subscriptions: All, a channel;
  - Player: controls, up next, seeking, skip a segment, settings, save, captions.

  Each shows what the spec's batch 1 table says. `Player — controls` is drawn over `beach-noon`, and the other player
  frames over `aurora-lake`. The Focus page's Player boards get the main spec's control row (channel avatar,
  Description, Subscribe; previous, play/pause, next; like, dislike, comments, save, captions, settings).

- [ ] **Step 1:** Draw the frames, from instances only, at the spacing tokens (`page-start`, `page-top`,
  `row-title`, `card-gap`, `row-gap`).
- [ ] **Step 2: Measure the player's text over `beach-noon`**

Run: read the colours under the title, the details and the times on `Player — controls`, from the layer tree and
the picture's pixels, and compute their contrast.
Expected: 4.5:1 or more for each. If one falls short, the scrim the frame needs gets a token, the frame uses it, and
the measurement is run again.
- [ ] **Step 3: Audit**

Run: `design.audit {scope: <Screens page>}`, and the same on the Focus page
Expected: no high findings; no text overflow; two-line titles end in an ellipsis
- [ ] **Step 4:** Search the page's text and layer names for the service's name; save.
- [ ] **Step 5: Send the batch.** Export each frame as a PNG into `.superpowers/screens/batch-1/` and send them to
  Andrian with SendUserFile. Apply his changes the same way: the system first, then the frames.
- [ ] **Step 6: Commit** once he approves the batch:

```bash
git add design/cathode.figcraft docs/design-system.md design/tokens.json
git commit -m "Home, Search, Subscriptions and the player are drawn, as Andrian approved them"
```

### After Task 8: the second pass

On batch 1's first screens Andrian asked for a look that is M3E throughout ("The second pass" in
`2026-12-21-design-system-design.md`). The system, the components and the 16 frames were done again. For the tasks
below: a side panel is a `Stage` with a `Pane`, a dialog is a `Question`, and `docs/design-system.md` has the components
that exist now.

### Task 9: Batch 2, around a video and the rest of the rail

**Files:**
- Modify: `design/cathode.figcraft`, `docs/design-system.md`, `design/tokens.json`

**Interfaces:**
- Produces: the components batch 2 needs (at least `Comment`, `Chat message`, `Channel card`, a `Channel header`) and
  7 frames: Player — comments, Player — description, Player — live chat (over `harbour-dawn`), Channel card, Channel
  page (Quiet Hours), Library, Live (viewers instead of views).

- [ ] **Step 1:** Components first, as in Task 7, Steps 1–2; then the frames, as in Task 8, Step 1.
- [ ] **Step 2: Check**: `design.audit` on both pages and `check-tokens.py`, as in Tasks 7 and 8. Expected the same.
- [ ] **Step 3:** Send the batch from `.superpowers/screens/batch-2/`, apply Andrian's changes, and commit once he
  approves:

```bash
git add design/cathode.figcraft docs/design-system.md design/tokens.json
git commit -m "The side panels, channels, Library and Live are drawn, as Andrian approved them"
```

### Task 10: Batch 3, accounts, settings and states

**Files:**
- Modify: `design/cathode.figcraft` (`Screens` and a new `States` page), `docs/design-system.md`,
  `design/tokens.json`

**Interfaces:**
- Produces: the components batch 3 needs (at least `Sign-in code`, `Account row`), the 7 frames of batch 3 on
  `Screens`, and the States frames on `States`:
  - Screens: Sign in, Accounts, Settings, Settings — Language, Settings — cast wake-up, Settings — link a phone,
    Update available;
  - States: Loading, Offline, Error, Signed out (Subscriptions, Library), Home signed out and empty, Empty (Watch
    later), Long labels (the rail open in German).

- [ ] **Step 1: Check the live feed without an account,** before drawing `Home, signed out and empty`. Make a
  throwaway change to `SmokeRun` that loads the live feed through the engine's `ContentService` call that SmartTube's
  Live section uses, as `HomeFeed` loads Home. Run it signed out on `Cathode_API30`
  (`scripts/smoke.sh <debug apk>`), then undo the change, uncommitted.
  Expected: rows of live streams. If none come, stop and tell Andrian before drawing the frame: his choice ("Live
  rows and sign-in") rests on it.
- [ ] **Step 2:** Components, then the frames, as in Task 9, Step 1. The German frame uses the app's German labels,
  written for the frame (Claude translates, as the main spec says).
- [ ] **Step 3: Check**: `design.audit` on `Screens`, `States` and Components, and `check-tokens.py`. Expected: no
  high findings, and no overflow in the German rail.
- [ ] **Step 4:** Send the batch from `.superpowers/screens/batch-3/`, apply Andrian's changes, and commit once he
  approves:

```bash
git add design/cathode.figcraft docs/design-system.md design/tokens.json
git commit -m "Signing in, accounts, Settings and every state are drawn, as Andrian approved them"
```

### Task 11: The main spec follows the mockups, and the branch is checked

**Files:**
- Modify: `docs/superpowers/specs/2026-12-17-cathode-design.md` ("Screens", "Settings"), only where Andrian's
  approvals changed or added something (linking a phone, Home signed out, the player's menus)

- [ ] **Step 1:** Update the main spec's "Screens" with what the approved mockups decided, each change with
  Andrian's words where he gave them.
- [ ] **Step 2: Run every check**

Run: `ANDROID_HOME=F:/Android/Sdk scripts/check.sh`
Expected: `Checks: PASS`
- [ ] **Step 3: Commit**

```bash
git add docs/superpowers/specs/2026-12-17-cathode-design.md
git commit -m "The main spec's screens say what the approved mockups decided"
```

- [ ] **Step 4:** The whole-branch review, then ask Andrian before pushing and opening the pull request.
