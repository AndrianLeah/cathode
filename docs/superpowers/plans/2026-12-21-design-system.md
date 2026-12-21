# Design system Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cathode's Material 3 Expressive design system in FigCraft (tokens, type, components, focus boards), its
reference document, and the icon's source file, as the approved spec describes.

**Architecture:** `docs/design-system.md` is the one source of every token's value. FigCraft's variables follow it, and
FigCraft's export (`design/tokens.json`, DTCG) is committed beside it, so `scripts/check-tokens.py` can prove in CI that
the two agree. Components are built on the variables and the text styles; the focus boards are made only of component
instances. The icon's artboards are built from today's drawables, which stay as they are; the one new drawable, the
debug banner, is the release banner in greys, guarded by `scripts/check-banner.sh`.

**Tech Stack:** FigCraft and VectorCraft (through their MCP servers), Python 3 (standard library only) and bash with
awk for the checks, Android vector drawables, Gradle for the debug build.

**Spec:** `docs/superpowers/specs/2026-12-21-design-system-design.md` (approved 2026-12-21, card tone at 18 %).

## Global Constraints

- Never name the service, in any file, FigCraft layer name or text, VectorCraft object, commit or PR. `scripts/check-names.sh`
  covers tracked text; search FigCraft's text and layer names yourself before each commit that changes the file.
- Never edit anything under `engine/smarttube`.
- Devices: only `Cathode_API30` (emulator-5580) and `Cathode_API26` (emulator-5582). Never `XtraTV_API30` or
  `ShieldLauncherTV`; the Shield only with Andrian's OK in chat.
- No push, merge, download or GitHub setting change without Andrian's OK. The icon SVG download of Task 4 is allowed
  only once he has said yes to it.
- Commit messages are plain sentences, with no attribution of any kind.
- Units: screens at 1920 × 1080, **px = dp × 2 = sp × 2**. Every value in a table is px unless it says dp or sp.
- Every colour, size, radius, type style and spring comes from a token. A value with no token gets one first: in the
  document, in FigCraft and in `design/tokens.json`, in the same commit.
- A token's name is `<collection>.<variable path>`: kebab-case, groups with `/` (`cathode.size.card/width`), never a dot
  or an underscore inside a variable path.
- No text under 4.5:1 on its background, except in `State=Disabled` variants, which keep M3's 38 % content and 12 %
  container (WCAG exempts disabled controls). Red is never the focus.
- Fonts: Google Sans Flex pinned at wdth 100, ROND 0, slnt 0; Bricolage Grotesque at wdth 100; opsz follows the size.
- Save `design/cathode.figcraft` (and the VectorCraft file in Task 7) after every step: the engines stop after 30
  minutes idle and lose what was not saved.
- Mockup pictures are invented single-hue gradients with invented titles and channels; no screenshots.

## Review Focus

1. **Disabled variants** are flagged by FigCraft's contrast rule: expected, and never "fixed" by raising them above
   38 % / 12 %. Tasks 4 and 5 check that every `color.contrast` finding sits in a `State=Disabled` variant.
2. **The brightest card tone** (Yellow, #39321C) keeps `on-surface-variant` at 4.5:1 or more: Task 5 audits the
   focused video card in every card-tone mode.
3. **The longest copy:** a title on two lines that is cut with an ellipsis, and the rail's longest label in Cathode's
   languages ("Abonnements", German) fit without clipping: Task 6 puts both on the Home board and audits overflow.
4. **The export drifting from FigCraft:** Task 8 exports the variables again and requires `git diff --exit-code
   design/tokens.json`.
5. **Screens · Launch changing when rebound:** Task 8 compares screenshots taken before and after the rebinding.

---

### Task 1: The token check

**Files:**
- Create: `scripts/check-tokens.py`
- Test: `scripts/tests/check-tokens.test.sh`

**Interfaces:**
- Produces: `python3 scripts/check-tokens.py [document] [export]` (defaults `docs/design-system.md`,
  `design/tokens.json`). Prints `Tokens: OK (<n> values)` and exits 0, or one `FAIL tokens: …` line per problem and
  exits 1.
- **The document's token tables:** a table whose first header cell is `Token`. Each row's first cell is one
  backticked token name, optionally followed by ` (<Mode>)`. Columns by header: `Value` is that token; `/<suffix>` is
  the token `<name>/<suffix>`; any other header is free text. Values: `#RRGGBB` or `#RRGGBBAA`, a number, ``= `<name>` ``
  (an alias), or plain text (a string). Other tables are ignored.
- **The export:** FigCraft's `variable.export {format: "dtcg"}`. Each top-level key is a collection, its dots written
  as underscores (`md_sys_color`); nested keys are `/` groups; a token is an object with `$value`; a colour is
  `{hex, alpha?}`, a dimension `{value, unit}`, an alias `"{md_sys_color.on-surface}"`. A collection with more than
  one mode lists them in `$extensions["ai.storyteller.figcraft"].modes`, and each of its tokens holds every mode's
  value in its own `$extensions["ai.storyteller.figcraft"].modes`; such tokens are compared per mode, as
  `<name> (<Mode>)`, and the document must name the mode.

- [ ] **Step 1: Write the failing test** `scripts/tests/check-tokens.test.sh`, in the style of `check-names.test.sh`
  (sources `assert.sh`, builds its files in `mktemp -d`):
  - an export holding: `md_sys_color` (mode `Dark`) with `on-surface` #f1f1f1, `surface-container-high` #272727,
    `on-background` = `{md_sys_color.on-surface}`, `scrim` #000000 at alpha 0.800000011920929; `cathode_size` with
    `card` → `width` dimension 496.0; `cathode_opacity` with `disabled` number 0.3799999952316284;
    `cathode_color_card-tone` (modes `Fallback`, `Orange`) with `container` = `{md_sys_color.surface-container-high}`
    in Fallback and #37281a in Orange; `md_sys_typescale` with `title-medium` → `font` string "Google Sans Flex" and
    `size` dimension 30.0;
  - a document matching it in three token tables (`Value`; `Value` with `(Fallback)` and `(Orange)` rows; `/font` and
    `/size` columns), plus a `| Component | … |` table whose row names `` `md.sys.color.primary` ``;
  - `check_with <expression>` writes the document changed by `sed -E <expression>`, runs the check with `2>&1` and
    appends `exit <status>`.

  ```bash
  assert_eq $'Tokens: OK (10 values)\nexit 0' "$(check_with '')" "a document equal to the export passes"
  assert_eq $'FAIL tokens: md.sys.color.scrim is #000000CB in the document and #000000CC in FigCraft\nexit 1' \
    "$(check_with 's/#000000CC/#000000CB/')" "a different colour fails"
  assert_eq $'FAIL tokens: cathode.size.card/width is in FigCraft but not in the document\nexit 1' \
    "$(check_with '/card\/width/d')" "a token missing from the document fails"
  assert_eq $'FAIL tokens: md.sys.color.primary is in the document but not in FigCraft\nexit 1' \
    "$(check_with '/scrim/a | `md.sys.color.primary` | #E11937 | |')" "a token missing from FigCraft fails"
  assert_eq $'FAIL tokens: cathode.color.card-tone.container (Orange) is #37281B in the document and #37281A in FigCraft\nexit 1' \
    "$(check_with 's/#37281A/#37281B/')" "a mode's value is compared"
  assert_eq $'FAIL tokens: md.sys.color.on-background is = md.sys.color.scrim in the document and = md.sys.color.on-surface in FigCraft\nexit 1' \
    "$(check_with 's/= `md.sys.color.on-surface`/= `md.sys.color.scrim`/')" "an alias is compared by name"
  assert_eq $'FAIL tokens: md.sys.color.on-surface is twice in the document\nexit 1' \
    "$(check_with '/^\| `md.sys.color.on-surface`/p')" "a token named twice fails"
  ```
  Plus: with the export's path pointing at a missing file, the output is
  `FAIL tokens: no <path>; export it from FigCraft (variable.export, format dtcg)` and exit 1.

- [ ] **Step 2: Run it to see it fail**

  Run: `scripts/tests/run.sh`
  Expected: the check-tokens lines FAIL (no such script); every other test passes.

- [ ] **Step 3: Implement `scripts/check-tokens.py`**

  `document_values(text: str) -> dict[str, str]` and `export_values(data: dict) -> dict[str, str]` map each
  `name` or `name (Mode)` to one normalised form: colours `#RRGGBB`, with `AA` only below full alpha (alpha × 255,
  rounded), upper case; numbers rounded to 3 decimals and printed with `:g`; aliases `= <name>`; strings as they are.
  `main` compares the two maps and prints the lines above, missing-from-the-document before missing-from-FigCraft,
  each group in name order. Header comment in the style of `check-names.sh`: what it checks, usage, output.

- [ ] **Step 4: Run the tests**

  Run: `scripts/tests/run.sh`
  Expected: `<n> passed, 0 failed`.

- [ ] **Step 5: Commit**

  ```bash
  git add scripts/check-tokens.py scripts/tests/check-tokens.test.sh
  git commit -m "The token check compares the design-system document with FigCraft's export"
  ```

### Task 2: The tokens, in the document, in FigCraft and in the export

**Files:**
- Create: `docs/design-system.md`, `design/tokens.json`
- Modify: `design/cathode.figcraft`, `scripts/check.sh` (run the token check after `scripts/tests/run.sh`)

**Interfaces:**
- Consumes: Task 1's check and table format.
- Produces: these collections, every one with one mode except the card tone. Values are the spec's unless given here.

  | Collection | Variables |
  |---|---|
  | `md.ref.palette` | `primary-key` |
  | `cathode.light` | `accent`, `beam`, `flare`, `core`, `hot` |
  | `md.sys.color` (mode `Dark`) | every role of the spec's table, one variable each; the "= …" roles are aliases |
  | `cathode.color` | `on-video`, `badge-scrim`, `track` |
  | `cathode.color.card-tone` (modes `Fallback`, `Orange`, `Teal`, `Violet`, `Yellow`, `Green`, `Blue`) | `container`: Fallback = alias of `md.sys.color.surface-container-high`; the others the spec's rule (18 % of the picture over `surface-container-low`, FigCraft's `{mix}` value) for pictures #E08A3C, #2C8C8C, #6A4BC4, #E8C547, #4FA35A, #3D6FD6, which gives #37281A, #172828, #221C32, #39321C, #1D2C1F, #1A2335 |
  | `md.sys.typescale` | for each of the 15 roles: `<role>/font`, `/weight`, `/weight-emphasized`, `/size`, `/line-height`, `/tracking` |
  | `md.sys.shape.corner` | the spec's steps; `full` = 9999, which FigCraft draws as a pill |
  | `md.sys.motion.spring` | `fast-spatial`, `default-spatial`, `slow-spatial`, `fast-effects`, `default-effects`, `slow-effects`, each `/damping` and `/stiffness` |
  | `cathode.motion` | `card-lift` 1.06; `opening/line` 185 and `opening/screen` 520 (ms, the opening's timing, today in the old `Cathode` collection) |
  | `cathode.opacity` | `disabled` 0.38, `disabled-container` 0.12 |
  | `cathode.space` | the spec's steps (`step/1` to `step/24`, as listed there) and its roles |
  | `cathode.size` | the spec's sizes, with `rail/mark-width` 6, `rail/mark-height` 40, `button/extra-small` 64, `button/small` 80, `button/medium` 112 |

- [ ] **Step 1: Write `docs/design-system.md`'s token sections**, the source the rest follows. Head like Xtra TV's
  (`F:\Progetti\xtra-tv\docs\design-system.md`): where it lives (`design/cathode.figcraft`, its export
  `design/tokens.json`, checked by `scripts/check-tokens.py`), names one to one, the rule, units. Then one `##`
  section per collection above, in that order, each a token table (`Token`, `Value` or `/…` columns, `Used for`) with
  the spec's values and uses; the card tone with one row per mode and a `Picture` column. Then `## Fonts` (the spec's
  two-slot text, axes and fallback), `## md.sys.state` and `## Focus` (the spec's focus table, naming roles by full
  token name).

- [ ] **Step 2: Run the check to see it fail**

  Run: `python3 scripts/check-tokens.py`
  Expected: `FAIL tokens: no design/tokens.json; export it from FigCraft (variable.export, format dtcg)`.

- [ ] **Step 3: Create the collections and variables in FigCraft** (`design/cathode.figcraft`), by `variable.create`
  batches or by importing a scratch DTCG file and renaming its collections: your call. Leave the old `Identity` and
  `Cathode` collections in place until Task 8. Then `design.configure`: preset `recommended`, grid 4, radii the corner
  steps, brand #E11937. Save.

- [ ] **Step 4: Export and check**

  Run: FigCraft `variable.export {format: "dtcg", collections: [the new ones], path: "<worktree>/design/tokens.json"}`,
  then `python3 scripts/check-tokens.py`
  Expected: `Tokens: OK (<n> values)`. A one-unit difference from FigCraft's `{mix}` rounding is settled for FigCraft
  (ledger it) and written into the document.

- [ ] **Step 5: Wire the check into `scripts/check.sh`, run the tests and commit**

  Run: `scripts/tests/run.sh && python3 scripts/check-tokens.py && scripts/check-names.sh`
  Expected: `… 0 failed`, `Tokens: OK …`, `Names: OK`.

  ```bash
  git add docs/design-system.md design/tokens.json design/cathode.figcraft scripts/check.sh
  git commit -m "Cathode's tokens are in FigCraft and in the design-system document, and the checks keep them equal"
  ```

### Task 3: Type styles and the Foundations page

**Files:**
- Modify: `design/cathode.figcraft`

**Interfaces:**
- Consumes: `md.sys.typescale` variables.
- Produces: 30 text styles, `md.sys.typescale/<role>` and `md.sys.typescale/<role>-emphasized`, each bound to its
  role's font, weight (or weight-emphasized), size, line height and tracking variables.

- [ ] **Step 1: Create the 30 text styles** and bind them (`style.bind`); set the axes of the Global Constraints.
  Boards' captions use the new styles too (the old `Board/*` and `TV/*` styles go in Task 8).

- [ ] **Step 2: Rebuild the Foundations page** as Xtra TV's (open `F:\Progetti\xtra-tv\design\xtra-tv.figcraft`
  read-only for the layout): boards for md.sys.color (each role on its own and with its on-colour), cathode.color
  and the card tone in every mode, cathode.light, the type scale (each role and its emphasized twin, at size, named),
  corners, space, sizes, springs and opacity. Every fill, radius, gap, size and text is bound. The old Delta board's
  Interface swatches go; its launcher and light ramp move to Screens · Launch, untouched until Task 8. Save.

- [ ] **Step 3: Verify**

  Run: `text.missingFonts`; `design.audit {scope: "page"}` on Foundations; `screenshot` of each board.
  Expected: no missing fonts; `counts.high` 0; `token.hardcoded-color`, `token.hardcoded-number` and `naming.auto`
  absent from `byRule` (`type.sizes`, `type.families` and `type.weight` findings are the scale itself, and stay).
  Look at every screenshot.

- [ ] **Step 4: Commit**

  ```bash
  git add design/cathode.figcraft
  git commit -m "FigCraft has the type scale as text styles and a Foundations page bound to the tokens"
  ```

### Task 4: Icons and the small components

**Files:**
- Modify: `design/cathode.figcraft`, `docs/design-system.md` (adds `## Icons`, and any token a component needs),
  `design/tokens.json`, `docs/superpowers/specs/2026-12-21-design-system-design.md` (Icons: from SVGs, not the font)

**Interfaces:**
- Consumes: tokens and text styles.
- Produces: icon components `Icon/<name>` (variants `Fill=Off`, `Fill=On`), and the component sets below, with
  variants named `Property=Value`.

- [ ] **Step 1: Get the icons** (only after Andrian's yes). FigCraft's font store has no Material Symbols, so download
  the SVGs of only these from Google's repository (`github.com/google/material-design-icons`, Apache 2.0,
  `symbols/web/<name>/materialsymbolsrounded/<name>_24px.svg` and `<name>_fill1_24px.svg`: weight 400, grade 0,
  optical size 24) into a new empty folder in the scratchpad: `search`, `home`, `subscriptions`, `live_tv`,
  `video_library`, `settings`, `play_arrow`, `pause`, `skip_previous`, `skip_next`, `thumb_up`, `thumb_down`,
  `bookmark`, `closed_caption`, `check`, `backspace`, `space_bar`, `chevron_right`, `wifi_off`, `error`. Import each
  pair as one `Icon/<name>` set. Update the spec's Icons line and write `## Icons` in the document.

- [ ] **Step 2: Build the small components** on the Components page (its old pills and beam art go; the beam art
  moves to Screens · Launch), every value bound:

  | Component | Variants | Rest → Focused, and the rest |
  |---|---|---|
  | `Button` | `Size=Small, Medium`; `State=Rest, Focused, Pressed, Disabled`; `Icon=None, Leading` | heights `button/small`, `button/medium`; M3E's paddings, icon sizes and gaps (Compose material3 `ButtonDefaults`) at 2 px per dp; label-large; `full`, `medium` when pressed; `secondary-container` → `inverse-surface` |
  | `Toggle button` | `On=False, True`; `State=Rest, Focused, Pressed, Disabled` | M3E's small icon button (40 dp, icon 24 dp); on: `primary-container`, icon `Fill=On`; focused: `inverse-surface`, icon filled when on |
  | `Chip` | `State=Rest, Focused, Selected, Selected focused` | M3's filter chip height (32 dp, `FilterChipDefaults`); `full`; `surface-container` → `inverse-surface`; selected: `secondary-container`, `check`, label emphasized |
  | `List row` | `State=Rest, Focused, Selected`; `Trailing=None, Switch, Value` | Compose for TV's list item heights (`androidx.tv.material3.ListItemDefaults`); `full` pill in `inverse-surface` when focused; selected: the `primary` mark |
  | `Key` | `State=Rest, Focused, Pressed` | `small` corners; `surface-container` → `inverse-surface` |
  | `Switch` | `Checked=False, True`; `State=Rest, Disabled` | M3's switch (`SwitchDefaults`) at 2 px per dp; off: `surface-bright` track, `on-surface-variant` handle; on: `primary` track, white handle |
  | `Badge` | `Kind=Live, Duration, 4K, New` | height `badge`, `extra-small` corners, label-medium; LIVE `primary` with `on-primary`, the others `badge-scrim` with `on-video` |
  | `Watched bar` | | height `bar`; `track` with `primary` progress |
  | `Avatar` | `Size=Rail, Row, Page` | a circle; `surface-container-highest` while it loads |

  Any size the spec has no token for gets one (Global Constraints), named for what it sizes. Save.

- [ ] **Step 3: Export, check and verify**

  Run: export as in Task 2, `python3 scripts/check-tokens.py`, `design.audit {scope: "page"}` on Components.
  Expected: `Tokens: OK …`; every `color.contrast` finding in a `State=Disabled` variant; no other high finding; no
  `token.hardcoded-*` or `naming.auto`. Screenshot each set and look at it.

- [ ] **Step 4: Commit**

  ```bash
  git add design/cathode.figcraft docs/design-system.md design/tokens.json docs/superpowers/specs/2026-12-21-design-system-design.md
  git commit -m "FigCraft has the icons and the small components, each state bound to the tokens"
  ```

### Task 5: The composite components

**Files:**
- Modify: `design/cathode.figcraft`, `docs/design-system.md` (adds `## Components`: every set and its variants),
  `design/tokens.json`

**Interfaces:**
- Consumes: Task 4's sets, by instance only.
- Produces:

  | Component | Variants | Made of |
  |---|---|---|
  | `Rail item` | `State=Rest, Focused, Selected`; `Expanded=False, True` | `Icon/*`, label title-medium (emphasized when selected); the spec's rail sizes and mark |
  | `Rail` | `Expanded=False, True` | Avatar and six items (Search, Home, Subscriptions, Live, Library, Settings); expanded on `surface-container-low` with the `scrim` beside it |
  | `Video card` | `Density=Default, Compact`; `State=Rest, Focused` | thumbnail with `medium` corners, badges at `badge-inset`, watched bar; title-medium (title-small compact), body-small line; focused: `card-tone.container` around it at `focus-inset`, `large-increased` corners, title emphasized. The variant stays at 1.0: boards show the lift by scaling the instance to `card-lift` |
  | `Seek bar` | `State=Rest, Focused`; `Chapters=False, True` | M3E's linear wavy progress, still (measures from Compose's `WavyProgressIndicatorDefaults`, at 2 px per dp); `primary` on `track`; chapters as gaps; times label-large |
  | `Button group` | | the player's row: previous, play/pause (`Size=Medium`), next, like, dislike, save, captions |
  | `Loading indicator` | | M3E's loading indicator (48 dp), one frame of its first shape, `primary` |
  | `Side sheet` | | `surface-container-low`, `extra-large` corners, headline-small title, body-medium text |
  | `Dialog` | | `surface-container-high`, `extra-large` corners, headline-small, body-medium, buttons |
  | `Message` | `Kind=Offline, Error` | a large M3E shape (`MaterialShapes`) behind `wifi_off` or `error`, display-small title, body-medium |

- [ ] **Step 1: Build the sets** on the Components page and save.

- [ ] **Step 2: Audit the focused card in every tone**

  Run: `design.audit {ids: [the focused Default and Compact cards], modes: {"cathode.color.card-tone": <mode>}}` for
  each of the seven modes.
  Expected: no `color.contrast` finding in any mode (Review Focus 2).

- [ ] **Step 3: Export, check and verify** as in Task 4, Step 3, then write `## Components`.

- [ ] **Step 4: Commit**

  ```bash
  git add design/cathode.figcraft docs/design-system.md design/tokens.json
  git commit -m "FigCraft has the rail, the video card, the player's controls, sheets, dialogs and messages"
  ```

### Task 6: The focus boards

**Files:**
- Modify: `design/cathode.figcraft`

**Interfaces:**
- Consumes: Task 4 and 5 sets and the card-tone modes.
- Produces: page `Focus` (replacing `States · Focus`) with three frames made only of instances:
  `Focus · Home` (1920 × 1080), `Focus · Player controls` and `Focus · Search and Settings` (1920 wide).

- [ ] **Step 1: Build `Focus · Home`:** the collapsed rail with Home chosen; two rows (`page-top`, `row-title`,
  `card-gap`, `row-gap`), each three cards and the edge of a fourth, every card's picture in its own mode; one card
  focused and scaled to `card-lift`; one title on two lines cut with an ellipsis; a second Home frame beside it,
  identical but with the rail expanded on its longest label, "Abonnements" (Review Focus 3).

- [ ] **Step 2: Build the two strips:** the player's controls over an invented picture (seek bar with chapters, the
  button group with play focused and like on); then keys and suggestion chips (one selected, one focused) beside
  settings rows (one focused, one switch on, one disabled). Delete `States · Focus`. Save.

- [ ] **Step 3: Verify**

  Run: `design.audit {scope: "page"}` on Focus.
  Expected: no high finding but contrast inside disabled instances; `layout.text-overflow` and `layout.clipped`
  absent. Export each frame as PNG to the scratchpad and look at it.

- [ ] **Step 4: Commit**

  ```bash
  git add design/cathode.figcraft
  git commit -m "The focus boards show every kind of focus on Home, the player's controls, Search and Settings"
  ```

### Task 7: The icon's source file and the debug banner

**Files:**
- Create: `design/icon/cathode-icon.vectorcraft`, `design/icon/README.md`, `app/src/debug/res/drawable/delta_banner.xml`,
  `scripts/check-banner.sh`
- Delete: `design/launcher.vectorcraft`, `design/banner.vectorcraft`
- Modify: `scripts/check.sh` (run the banner check beside the name check)
- Test: `scripts/tests/check-banner.test.sh`

**Interfaces:**
- Produces: `scripts/check-banner.sh [release] [debug]` (defaults the two `delta_banner.xml`). Prints `Banner: OK`, or
  `FAIL banner: the debug banner draws other shapes than the release banner` and/or one
  `FAIL banner: <colour> in the debug banner is not grey` per colour, and exits 1.

- [ ] **Step 1: Write the failing test** `scripts/tests/check-banner.test.sh`: `check <release> <debug>` writes the
  two texts to files, runs the script with `2>&1` and appends `exit <status>`. With
  `release` = a path `android:fillColor="#000000" android:pathData="M0,0h8v4H0Z"`, a gradient item
  `android:color="#FF6136"` and one `android:color="#8C000000"`, and `grey` = the same with `#8F8F8F` for `#FF6136`:

  ```bash
  assert_eq $'Banner: OK\nexit 0' "$(check "$release" "$grey")" "the release banner in greys passes"
  assert_eq $'FAIL banner: #FF6136 in the debug banner is not grey\nexit 1' "$(check "$release" "$release")" \
    "a colour in the debug banner fails"
  assert_eq $'FAIL banner: the debug banner draws other shapes than the release banner\nexit 1' \
    "$(check "$release" "${grey/h8/h9}")" "a changed shape fails"
  assert_eq $'Banner: OK\nexit 0' "$(check "$release" "<!-- The debug build's banner. -->"$'\n'"$grey")" \
    "a comment of its own is allowed"
  ```

- [ ] **Step 2: Run it to see it fail**

  Run: `scripts/tests/run.sh`
  Expected: the check-banner lines FAIL; the rest pass.

- [ ] **Step 3: Implement `scripts/check-banner.sh`** (sources `lib.sh`): the two files must be equal once XML
  comments are removed and every colour literal (`#RRGGBB`, `#AARRGGBB`) is replaced by one placeholder; every colour
  of the debug file must have RR = GG = BB.

- [ ] **Step 4: Run the tests**

  Run: `scripts/tests/run.sh`
  Expected: `<n> passed, 0 failed`.

- [ ] **Step 5: Make the debug banner** `app/src/debug/res/drawable/delta_banner.xml`: the release banner with each
  colour turned to the grey of its luminance (Rec. 709 weights on linear sRGB, encoded back; alpha kept), by a one-off
  script in the scratchpad; its comment says it is the debug build's banner.

  Run: `scripts/check-banner.sh`
  Expected: `Banner: OK`.

- [ ] **Step 6: Make `design/icon/cathode-icon.vectorcraft`** from `design/launcher.vectorcraft` and
  `design/banner.vectorcraft`, art unchanged: artboards `Launcher` and `One colour` (432 × 432, the launcher's visible
  area, 18 to 90 on the 108 canvas), `Banner` and `Banner, debug` (768 × 432, the banner's viewport). One colour: no
  tile, white beams at 40 %, overlaps at 33 %, the triangle full, as `delta_monochrome.xml`. Banner, debug: the
  debug drawable's greys. Render each artboard (`render_preview`) and compare it with its drawable by eye. Save, then
  `git rm design/launcher.vectorcraft design/banner.vectorcraft`.

- [ ] **Step 7: Write `design/icon/README.md`** as Xtra TV's (`F:\Progetti\xtra-tv\design\icon\README.md`): what the
  icon is, the artboard-to-drawable table, the shape (each beam's entry and exit points and width on the 108 canvas,
  the triangle's corners, where the banner places the drawing), the colour (each beam's gradient stops, the
  one-colour alphas, the debug banner's rule), all measured from the drawables; that the drawables are the shipped
  truth and an artboard change is carried into its drawable by hand; the splash and opening in `design/phosphor.pcraft`.

- [ ] **Step 8: See the debug banner on the launcher**

  Run: `scripts/build-engine.sh` if `engine/repo` is missing (in the background), then
  the Gradle wrapper's `:app:installDebug` with `ANDROID_SERIAL=emulator-5580` (`Cathode_API30`), and a screenshot of
  the launcher's app row.
  Expected: Cathode's banner in greys; `git diff --stat origin/main -- app/src/main/res` empty.

- [ ] **Step 9: Wire the check into `scripts/check.sh` and commit**

  ```bash
  git add design/icon scripts/check-banner.sh scripts/tests/check-banner.test.sh scripts/check.sh app/src/debug
  git commit -m "The icon has one source file with every version, and debug builds show a grey banner"
  ```

### Task 8: Rebinding, clean-up and the main spec

**Files:**
- Modify: `design/cathode.figcraft`, `docs/superpowers/specs/2026-12-17-cathode-design.md` (The look, first bullet),
  `docs/design-system.md`, `design/tokens.json`

- [ ] **Step 1: Rebind Screens · Launch.** Screenshot its frames; bind every fill of the Delta board and the art
  moved there to `cathode.light` (and `md.sys.color` for black); screenshot again and compare (Review Focus 5).
  Delete the `Identity` and `Cathode` collections, the old `Board/*` and `TV/*` text styles, then the
  `Explorations · Focus` and `Explorations · Type` pages.
  Save.

- [ ] **Step 2: Update the main spec's first bullet of "The look"** to:

  > - **Design system:** Material 3 Expressive with Xtra TV's token schema and Cathode's own values: every token is in
  >   `docs/design-system.md`, and `2026-12-21-design-system-design.md` says why. Pure black, for OLED. What has the
  >   focus turns white with black text; a focused video card lifts and takes a soft tone from its own picture. The red
  >   (#E11937) marks progress, LIVE and the section you are in, never the focus. Bricolage Grotesque for display and
  >   headlines, Google Sans Flex for the rest; a wave says that something is playing (still, not moving, in the
  >   player); the main action is larger; things that go together are a group.

- [ ] **Step 3: Final checks**

  Run: export the variables again to `design/tokens.json`, then `git diff --exit-code design/tokens.json`,
  `scripts/tests/run.sh`, `python3 scripts/check-tokens.py`, `scripts/check-banner.sh`, `scripts/check-names.sh`,
  `design.audit {scope: "document"}`, and a search of FigCraft's text and layer names for the service's name.
  Expected: no diff (Review Focus 4); `0 failed`; `Tokens: OK`; `Banner: OK`; `Names: OK`; the audit as in Tasks 3 to
  6; no hit. Export every board as PNG for Andrian.

- [ ] **Step 4: Commit**

  ```bash
  git add design/cathode.figcraft docs design/tokens.json
  git commit -m "Screens · Launch uses the light tokens, the explorations are gone and the main spec points to the design system"
  ```

  Then record the result in `plans/cathode-decisions.md` (memory), and hand over to the final review.
