# Cathode design system

Material 3 Expressive, with Material 3's own tokens filled with Cathode's values and a `cathode.*` extension only where
Material has no token, the schema Xtra TV uses. The decisions behind it are in
`docs/superpowers/specs/2026-12-21-design-system-design.md`.

- **Where it lives:** `design/cathode.figcraft`: variables and text styles with the names below, on its Foundations
  page, and the components built on them. FigCraft's export of the variables (`variable.export`, format dtcg) is
  `design/tokens.json`, rewritten whenever a variable changes. In code it will be a `core:designsystem` module, with
  the app's skeleton.
- **This document is the source:** every value is written here first; FigCraft follows it, and
  `scripts/check-tokens.py` (in `scripts/check.sh`, run by CI) fails when the export and the tables below disagree.
- **Names match one to one:** a token is `<collection>.<variable path>`, kebab-case, with `/` for groups
  (`cathode.size.card/width`), never a dot or an underscore inside the variable path. Code will use camelCase
  (`surface-container-high` → `surfaceContainerHigh`, `cathode.space.page-start` → `space.pageStart`).
- **The rule:** every colour, size, radius, type style and spring comes from a token. A value that has no token yet
  gets one here first, then in FigCraft and its export, in the same change. The one exception is the icon's art (its
  beams, their gradient stops and the wordmark), which keeps the drawables' own colours, listed in
  `design/icon/README.md`; where one of them equals a `cathode.light` value it is bound to it.
- **Units:** screens are drawn at 1920 × 1080, the Shield's drawing size at density 2.0, so **px = dp × 2 = sp × 2**.
  Values are px unless a column says dp or sp.

## md.ref.palette

| Token | Value | What it is |
|---|---|---|
| `md.ref.palette.primary-key` | #FF3046 | the icon's red, the key the UI's red is made from |

## cathode.light

The light of the beams belongs to the icon, the banner, the splash and the opening only; screens use the roles below.

| Token | Value | What it is |
|---|---|---|
| `cathode.light.accent` | #FF3046 | the beams' red |
| `cathode.light.beam` | #FF6136 | the beams' orange |
| `cathode.light.flare` | #FFB59A | where beams overlap |
| `cathode.light.core` | #FFF5DA | the play triangle |
| `cathode.light.hot` | #FFF8ED | the opening's point of light |

## md.sys.color (Dark)

One scheme, dark: a TV in a dark room, an OLED.

| Token | Value | Used for |
|---|---|---|
| `md.sys.color.primary` | #E11937 | the UI's one red: progress and watched bars, the seek bar's wave, LIVE, the section mark, a new-videos dot, switches on; the key made deeper so white sits on it |
| `md.sys.color.on-primary` | #FFFFFF | 4.8:1 on primary |
| `md.sys.color.primary-container` | #2D050B | a toggle that is on (liked, saved, captions on), at rest |
| `md.sys.color.on-primary-container` | #FFE3E7 | 15.3:1 on primary-container |
| `md.sys.color.inverse-primary` | = `md.ref.palette.primary-key` | |
| `md.sys.color.secondary` | #BDBDBD | not used by itself (M3 needs it) |
| `md.sys.color.on-secondary` | #0F0F0F | |
| `md.sys.color.secondary-container` | #272727 | buttons at rest (M3's tonal button), a selected chip |
| `md.sys.color.on-secondary-container` | #F1F1F1 | 13.2:1 on secondary-container |
| `md.sys.color.tertiary` | = `md.sys.color.primary` | Cathode has one accent; M3 needs the role |
| `md.sys.color.on-tertiary` | = `md.sys.color.on-primary` | |
| `md.sys.color.tertiary-container` | = `md.sys.color.primary-container` | |
| `md.sys.color.on-tertiary-container` | = `md.sys.color.on-primary-container` | |
| `md.sys.color.error` | #FF5C6C | an error's icon and text on black, 7.0:1 |
| `md.sys.color.on-error` | #0F0F0F | |
| `md.sys.color.error-container` | #3A0D13 | |
| `md.sys.color.on-error-container` | #FFE3E6 | |
| `md.sys.color.surface` | #000000 | pure black: OLED |
| `md.sys.color.background` | = `md.sys.color.surface` | |
| `md.sys.color.surface-dim` | = `md.sys.color.surface` | |
| `md.sys.color.surface-container-lowest` | = `md.sys.color.surface` | |
| `md.sys.color.surface-container-low` | #121212 | side sheets (comments, description, live chat), the expanded rail |
| `md.sys.color.surface-container` | #1C1C1C | chips and keyboard keys at rest, a card's tone before its picture has a colour |
| `md.sys.color.surface-container-high` | #272727 | dialogs |
| `md.sys.color.surface-container-highest` | #333333 | placeholders while pictures load |
| `md.sys.color.surface-bright` | #3D3D3D | a switch's track when off |
| `md.sys.color.surface-variant` | = `md.sys.color.surface-container` | M3 needs it |
| `md.sys.color.on-surface` | #F1F1F1 | text, 18.6:1 on black |
| `md.sys.color.on-background` | = `md.sys.color.on-surface` | |
| `md.sys.color.on-surface-variant` | #AAAAAA | secondary text and icons at rest, 9.0:1 on black, 6.4:1 on #272727 |
| `md.sys.color.outline` | #808080 | a third text level (the time of a comment), 5.3:1 on black |
| `md.sys.color.outline-variant` | #272727 | dividers |
| `md.sys.color.inverse-surface` | #F1F1F1 | **focus**: the white of what has the focus |
| `md.sys.color.inverse-on-surface` | #0F0F0F | text and icons on focus, 17.0:1 |
| `md.sys.color.scrim` | #000000CC | one scrim, 80 %: under dialogs, beside the expanded rail |
| `md.sys.color.shadow` | #000000 | |
| `md.sys.color.surface-tint` | = `md.sys.color.primary` | |

## cathode.color

| Token | Value | Used for |
|---|---|---|
| `cathode.color.on-video` | #FFFFFF | text on a badge over a picture |
| `cathode.color.badge-scrim` | #000000BF | the duration, 4K and NEW badges over a picture |
| `cathode.color.track` | #FFFFFF40 | the rest of a bar |
| `cathode.color.video-scrim` | #000000E0 | black that fades into the video behind the player's text, which keeps 6.5:1 or more over a white picture; flat over the whole video under Up next |
| `cathode.color.video-button` | #FFFFFF29 | the player's buttons at rest: lighter than whatever the scrim leaves behind them, so they keep their shape over any video |
| `cathode.color.avatar/1` | #35608F | an avatar's initial sits on one of these six, a channel always on the same one; `md.sys.color.on-surface` is 5.3:1 or more on each |
| `cathode.color.avatar/2` | #2B6E5D | |
| `cathode.color.avatar/3` | #8F4E27 | |
| `cathode.color.avatar/4` | #6A4FA3 | |
| `cathode.color.avatar/5` | #92406D | |
| `cathode.color.avatar/6` | #6B6224 | |

## cathode.color.card-tone (one mode per picture)

A focused video card sits on a soft tone of its own picture: the thumbnail's dominant colour at 12 % over
`md.sys.color.surface-container-low` (#121212). Mixed over #121212 rather than black, a dark picture still makes a card
that shows; white, the brightest picture, still leaves `md.sys.color.on-surface-variant` at 5.8:1. Before the picture
has a colour, the tone is `md.sys.color.surface-container`, about what a grey picture gives (#1F1F1F), so a focused
card does not darken when its picture's colour arrives. In FigCraft each picture a mockup shows with the focus is a
mode named after it, holding the rule's result for it (a `mix` value), and its card takes that mode. The Picture column
is measured the way the app will measure it, not chosen (`design/video-pictures/tones.json`);
`scripts/check-tones.py` fails when a row disagrees with it.

| Token | Value | Picture |
|---|---|---|
| `cathode.color.card-tone.container` (Fallback) | = `md.sys.color.surface-container` | before the picture has a colour |
| `cathode.color.card-tone.container` (sourdough) | #2E2712 | #F8C010 |
| `cathode.color.card-tone.container` (cabin-roof) | #132029 | #1888D0 |
| `cathode.color.card-tone.container` (river-canyon) | #181912 | #405010 |
| `cathode.color.card-tone.container` (synth-studio) | #181117 | #400838 |
| `cathode.color.card-tone.container` (coast-road-bend) | #2C2C29 | #E8E8D0 |

## md.sys.typescale

M3's baseline sizes, weights and tracking (Compose material3 `TypeScaleTokens`) at 2 px per sp, with one change:
`title-medium` is 15 sp, not 16, for the card titles the 2026-12-17 design fixes. Every role has its emphasized twin,
M3E's, one step heavier; it marks what has the focus or is chosen (the focused card's title, the selected rail item's
label, a selected chip, LIVE). In FigCraft each role is two text styles, `md.sys.typescale/<role>` and
`md.sys.typescale/<role>-emphasized`, bound to these variables.

| Token | /font | /weight | /weight-emphasized | /size | /line-height | /tracking | Used for |
|---|---|---|---|---|---|---|---|
| `md.sys.typescale.display-large` | Bricolage Grotesque | 400 | 500 | 114 | 128 | -0.5 | the sign-in code's letters |
| `md.sys.typescale.display-medium` | Bricolage Grotesque | 400 | 500 | 90 | 104 | 0 | not used yet |
| `md.sys.typescale.display-small` | Bricolage Grotesque | 400 | 500 | 72 | 88 | 0 | a message's title |
| `md.sys.typescale.headline-large` | Bricolage Grotesque | 400 | 500 | 64 | 80 | 0 | a channel page's name |
| `md.sys.typescale.headline-medium` | Bricolage Grotesque | 400 | 500 | 56 | 72 | 0 | not used yet |
| `md.sys.typescale.headline-small` | Bricolage Grotesque | 400 | 500 | 48 | 64 | 0 | the player's title, a side sheet's title, a dialog's title |
| `md.sys.typescale.title-large` | Bricolage Grotesque | 400 | 500 | 44 | 56 | 0 | a row's title on Home, a settings section |
| `md.sys.typescale.title-medium` | Google Sans Flex | 500 | 700 | 30 | 44 | 0.3 | a card's title, the rail's labels, a row's text |
| `md.sys.typescale.title-small` | Google Sans Flex | 500 | 700 | 28 | 40 | 0.2 | a card's title in Compact home |
| `md.sys.typescale.body-large` | Google Sans Flex | 400 | 500 | 32 | 48 | 1 | the search field |
| `md.sys.typescale.body-medium` | Google Sans Flex | 400 | 500 | 28 | 40 | 0.5 | comments, a description, a dialog's text |
| `md.sys.typescale.body-small` | Google Sans Flex | 400 | 500 | 24 | 32 | 0.8 | a card's channel, views and age |
| `md.sys.typescale.label-large` | Google Sans Flex | 500 | 700 | 28 | 40 | 0.2 | buttons, chips, keys, the seek bar's times |
| `md.sys.typescale.label-medium` | Google Sans Flex | 500 | 700 | 24 | 32 | 1 | badges (LIVE, duration, 4K, NEW) |
| `md.sys.typescale.label-small` | Google Sans Flex | 500 | 700 | 22 | 32 | 1 | not used yet |

## Fonts

M3E has two typeface slots, and Cathode fills them so:

- **Brand slot (display, headline, title-large): Bricolage Grotesque**, the wordmark's typeface, at wdth 100.
- **Plain slot (title-medium and below): Google Sans Flex**, M3E's own typeface, at wdth 100, ROND 0 and slnt 0.

The optical size follows the text's size. Both fonts are under the SIL Open Font License. In the app they will ship as
variable fonts trimmed to the Latin alphabets of Cathode's languages, Polish and Turkish included, keeping only the
weight and optical size axes: about 0.36 MB together. Neither has Cyrillic: Russian, Ukrainian, Japanese, Korean and
Chinese show in Android's system font, as in Xtra TV.

## md.sys.shape.corner

M3E's corner scale (Compose material3 `ShapeTokens`) at 2 px per dp. A button is round (`full`) at rest and with the
focus; pressed, it morphs to `medium` on the fast spatial spring and back, and chips and the rail's pill do the same.
M3E's shapes (`MaterialShapes`) draw the loading indicator and a message's large shape; avatars stay circles.

| Token | dp | Value | Used for |
|---|---|---|---|
| `md.sys.shape.corner.none` | 0 | 0 | |
| `md.sys.shape.corner.extra-small` | 4 | 8 | badges |
| `md.sys.shape.corner.small` | 8 | 16 | keyboard keys, chips' inner corners in a group |
| `md.sys.shape.corner.medium` | 12 | 24 | thumbnails, a pressed button |
| `md.sys.shape.corner.large` | 16 | 32 | placeholders, side sheets' inner corners, the focused card's tone |
| `md.sys.shape.corner.large-increased` | 20 | 40 | |
| `md.sys.shape.corner.extra-large` | 28 | 56 | dialogs, side sheets |
| `md.sys.shape.corner.extra-large-increased` | 32 | 64 | |
| `md.sys.shape.corner.extra-extra-large` | 48 | 96 | a message's large shape |
| `md.sys.shape.corner.full` | | 9999 | half the height, which FigCraft draws from this value: buttons, chips, the rail's focus pill, avatars |

## md.sys.motion.spring

M3E's expressive springs (Compose material3 `ExpressiveMotionTokens`), unchanged.

| Token | /damping | /stiffness | Used for |
|---|---|---|---|
| `md.sys.motion.spring.fast-spatial` | 0.6 | 800 | shape morphs, a switch's handle |
| `md.sys.motion.spring.default-spatial` | 0.8 | 380 | a card's lift, the rail opening and closing, a side sheet or dialog coming in |
| `md.sys.motion.spring.slow-spatial` | 0.8 | 200 | not used yet |
| `md.sys.motion.spring.fast-effects` | 1 | 3800 | the focus's colour moving to the next item |
| `md.sys.motion.spring.default-effects` | 1 | 1600 | a card's tone, scrims |
| `md.sys.motion.spring.slow-effects` | 1 | 800 | not used yet |

## cathode.motion

| Token | Value | Used for |
|---|---|---|
| `cathode.motion.card-lift` | 1.06 | the focused card's scale; nothing else scales, the white is the focus |
| `cathode.motion.opening/line` | 185 | ms: the opening's point of light stretched into a line |
| `cathode.motion.opening/screen` | 520 | ms: the line opened into the first screen |

## cathode.opacity

In percent, as FigCraft and Figma read an opacity variable; the app divides by 100.

| Token | Value | Used for |
|---|---|---|
| `cathode.opacity.disabled` | 38 | disabled content, M3's |
| `cathode.opacity.disabled-container` | 12 | a disabled container, M3's |

## cathode.space

A 4 px grid, with roles named for what they space; components and screens add their own as they are drawn.

| Token | Value | Used for |
|---|---|---|
| `cathode.space.step/1` | 4 | |
| `cathode.space.step/2` | 8 | |
| `cathode.space.step/3` | 12 | |
| `cathode.space.step/4` | 16 | |
| `cathode.space.step/5` | 20 | |
| `cathode.space.step/6` | 24 | |
| `cathode.space.step/7` | 28 | |
| `cathode.space.step/8` | 32 | |
| `cathode.space.step/10` | 40 | |
| `cathode.space.step/12` | 48 | |
| `cathode.space.step/14` | 56 | |
| `cathode.space.step/16` | 64 | |
| `cathode.space.step/20` | 80 | |
| `cathode.space.step/24` | 96 | |
| `cathode.space.rail-start` | 24 | the rail from the screen's left edge |
| `cathode.space.page-start` | 176 | where content starts, right of the collapsed rail |
| `cathode.space.page-top` | 64 | a page's first row title from the top |
| `cathode.space.row-title` | 32 | a row's title to its cards, so a lifted card's tone stays clear of the title |
| `cathode.space.card-gap` | 40 | between cards across: a lifted card's tone stays 12 px clear of the next picture |
| `cathode.space.row-gap` | 56 | a row's last line to the next row's title |
| `cathode.space.grid-gap` | 48 | between the rows of a grid without row titles, and around the last-visit line: a lifted card's tone stays 12 px clear of what is under it |
| `cathode.space.player-side` | 96 | the player's title, bar and buttons from the screen's sides (TV's safe area, 5 %) |
| `cathode.space.card-text` | 20 | a thumbnail to its title |
| `cathode.space.card-lines` | 8 | a card's title to its channel line |
| `cathode.space.focus-inset` | 12 | the card tone above and beside a focused card |
| `cathode.space.focus-inset-bottom` | 20 | the card tone under its last line of text, so the text does not sit on the edge |
| `cathode.space.badge-inset` | 12 | a badge from the thumbnail's edges |

## cathode.size

| Token | Value | Used for |
|---|---|---|
| `cathode.size.card/width` | 496 | a video card: three per row and the edge of a fourth |
| `cathode.size.card/thumbnail` | 279 | its thumbnail's height, 16:9 |
| `cathode.size.card/width-compact` | 380 | Compact home: four per row and an edge |
| `cathode.size.card/thumbnail-compact` | 214 | its thumbnail's height |
| `cathode.size.rail/item` | 96 | a rail item's height (Compose for TV's drawer item, 48 dp) |
| `cathode.size.rail/collapsed` | 112 | the rail collapsed (56 dp) |
| `cathode.size.rail/expanded` | 512 | the rail open (256 dp) |
| `cathode.size.rail/mark-width` | 6 | the section mark's width |
| `cathode.size.rail/mark-height` | 40 | the section mark's height |
| `cathode.size.icon/rail` | 48 | rail icons (24 dp) |
| `cathode.size.icon/button-small` | 40 | the icon in a small button (M3E, 20 dp) |
| `cathode.size.icon/button-medium` | 48 | the icon in a medium button and in a toggle button (M3E, 24 dp) |
| `cathode.size.icon/chip` | 36 | a chip's check (M3's filter chip, 18 dp) |
| `cathode.size.icon/row` | 48 | a row's chevron (24 dp) |
| `cathode.size.avatar/rail` | 64 | the account's avatar on the rail |
| `cathode.size.avatar/row` | 80 | a channel's avatar in a row (40 dp) |
| `cathode.size.avatar/page` | 192 | a channel page's avatar (96 dp) |
| `cathode.size.button/extra-small` | 64 | M3E's extra-small button (32 dp) |
| `cathode.size.button/small` | 80 | M3E's small button (40 dp): every button |
| `cathode.size.button/medium` | 112 | M3E's medium button (56 dp): the player's play and pause |
| `cathode.size.chip` | 64 | a chip's height (M3's filter chip, 32 dp) |
| `cathode.size.list-row` | 96 | a list row's height (Compose for TV's one-line list item, 48 dp) |
| `cathode.size.key` | 80 | a keyboard key, square (40 dp) |
| `cathode.size.switch/track-width` | 104 | M3's switch track (52 dp) |
| `cathode.size.switch/track-height` | 64 | its height (32 dp) |
| `cathode.size.switch/handle-off` | 32 | the handle when off (16 dp) |
| `cathode.size.switch/handle-on` | 48 | the handle when on (24 dp) |
| `cathode.size.badge` | 40 | a badge's height |
| `cathode.size.bar` | 8 | a watched bar along a thumbnail |
| `cathode.size.progress/thickness` | 8 | the seek bar's wave and track (M3E's wavy progress, 4 dp) |
| `cathode.size.progress/gap` | 8 | between the wave and the track, and at a chapter's edge (4 dp) |
| `cathode.size.progress/wavelength` | 80 | the wave's length (M3E's determinate linear wavelength, 40 dp) |
| `cathode.size.progress/amplitude` | 6 | the wave's height from its centre line (3 dp); flat below 10 % and from 95 % |
| `cathode.size.progress/handle-height` | 40 | the seek bar's handle with the focus, and the bar's height (20 dp) |
| `cathode.size.loading/container` | 96 | M3E's loading indicator (48 dp) |
| `cathode.size.loading/indicator` | 76 | its shape inside (38 dp) |
| `cathode.size.icon/message` | 96 | the icon of a message (48 dp) |
| `cathode.size.message-shape` | 320 | the M3E shape behind it (160 dp) |
| `cathode.size.side-sheet` | 800 | a side sheet's width (M3's widest, 400 dp) |
| `cathode.size.dialog` | 1120 | a dialog's width (M3's widest, 560 dp) |
| `cathode.size.search-field` | 112 | M3E's search bar (56 dp) |
| `cathode.size.suggestion` | 80 | a suggestion's height: a key's, so the two line up |
| `cathode.size.caret` | 4 | the search field's caret |
| `cathode.size.channel-list` | 384 | Subscriptions' column of channels: three Compact cards fit beside it |
| `cathode.size.new-dot` | 16 | the dot of a channel with new videos |
| `cathode.size.menu` | 672 | a player's menu: list rows of 640 and 16 around them |
| `cathode.size.listening` | 224 | the shape behind the microphone while Cathode listens |
| `cathode.size.player` | 1728 | the player's bar and buttons: the screen less `player-side` on both sides |

## md.sys.state

Focus on a TV is drawn by colour roles, never by a state layer: the white of `md.sys.color.inverse-surface`, or a
card's tone. Disabled is M3's: content at `cathode.opacity.disabled`, its container at
`cathode.opacity.disabled-container`. Disabled controls are the one place text may sit under 4.5:1.

## Focus

| Component | At rest | With the focus | Chosen |
|---|---|---|---|
| Rail item | icon in `md.sys.color.on-surface-variant` | the rail opens; a `md.sys.shape.corner.full` pill in `md.sys.color.inverse-surface`, icon and label in `md.sys.color.inverse-on-surface` | the section you are in: the `md.sys.color.primary` mark at the rail's edge, icon filled in `md.sys.color.on-surface` |
| Button | `md.sys.color.secondary-container`, label `md.sys.color.on-secondary-container` | `md.sys.color.inverse-surface`, `md.sys.color.inverse-on-surface` | |
| Button on the player | `cathode.color.video-button`, label `md.sys.color.on-surface` | as a button | |
| Toggle button (like, dislike, save, captions) | as a button; on: `md.sys.color.primary-container`, icon filled | `md.sys.color.inverse-surface`; on: icon filled | |
| Chip | `md.sys.color.surface-container`, label `md.sys.color.on-surface-variant` | `md.sys.color.inverse-surface` | `md.sys.color.secondary-container`, a check, label emphasized |
| List row (settings, a player's menu, a channel in Subscriptions) | no container, text `md.sys.color.on-surface` | a `md.sys.shape.corner.full` pill in `md.sys.color.inverse-surface` | a channel you are looking at: the `md.sys.color.primary` mark |
| Keyboard key | `md.sys.color.surface-container` | `md.sys.color.inverse-surface` | |
| Suggestion | no container, text `md.sys.color.on-surface` | a `md.sys.shape.corner.full` pill in `md.sys.color.inverse-surface` | |
| Chapter thumbnail, while seeking | the picture and its text on the scrim | the chapter you are in: `md.sys.color.inverse-surface` around both, spaced as a video card's tone | |
| Video card | the thumbnail; text on black | lifts to `cathode.motion.card-lift`; `cathode.color.card-tone.container` around thumbnail and text, `md.sys.shape.corner.large` corners, `cathode.space.focus-inset` wide and `focus-inset-bottom` under the text; title emphasized | |
| Switch, in a row | off: `md.sys.color.surface-bright` track; on: `md.sys.color.primary` track, white handle | the row's pill; the switch keeps its colours (red on white: 4.2:1) | |

## Icons

**Material Symbols Rounded** (Google, Apache 2.0): weight 400, grade 0, optical size 24, from the SVGs in Google's
`material-design-icons` repository (`symbols/web/<name>/materialsymbolsrounded/<name>_24px.svg` and
`<name>_fill1_24px.svg`). Each is one `Icon/<name>` set in FigCraft: `Fill=Off`, outlined, at rest; `Fill=On`, filled,
when chosen or on, as M3E does. The main is 48 × 48 (24 dp) and its glyph scales with the instance; the glyph takes the
colour role of what it sits on, and its size is a `cathode.size.icon/*` token. In the app (with the skeleton) they
become vector drawables of these icons only.

| Where | Icons |
|---|---|
| Rail | `search`, `home`, `subscriptions`, `live_tv`, `video_library`, `settings` |
| Player | `play_arrow`, `pause`, `skip_previous`, `skip_next`, `thumb_up`, `thumb_down`, `comment`, `forum` (live chat), `bookmark`, `closed_caption`, `fast_forward` (skip a segment) |
| Search and its keyboard | `mic`, `language` (the next layout), `keyboard` (Android's own), `space_bar`, `backspace`, `history` (a past search) |
| Library | `history`, `schedule` (Watch later), `playlist_play` |
| Accounts and Settings | `person_add`, `language`, `cast`, `system_update`, `info` |
| Chips and rows | `check`, `chevron_right` |
| Empty and error states | `wifi_off`, `error` |

An icon not in this table is added here first, with its two SVGs, then as a set in FigCraft.

## Components

On the Components page of `design/cathode.figcraft`, one set per component, variants named `Property=Value`; every
colour, size, radius, gap and padding is bound to a token above. Composite components hold instances of the small ones,
never copies. Text that changes from copy to copy is a text property.

| Component | Variants | Text properties | Made of |
|---|---|---|---|
| `Icon/<name>` | `Fill=Off, On` | | a 48 × 48 Material Symbols Rounded glyph (`## Icons`) |
| `Button` | `Size=Small, Medium` × `State=Rest, Focused, Pressed, Disabled` × `Icon=None, Leading` | Label | `button/small` or `button/medium` tall; `secondary-container` → `inverse-surface`; `full`, `medium` pressed |
| `Toggle button` | `On=False, True` × `State=Rest, Focused, Pressed, Disabled` | | `button/small` round, an icon of `icon/button-medium`; on: `primary-container`, icon filled |
| `Chip` | `State=Rest, Focused, Selected, Selected focused` | Label | `chip` tall, `full`; selected: `secondary-container`, `check`, label emphasized |
| `List row` | `State=Rest, Focused, Selected` × `Trailing=None, Switch, Value`, `Trailing=Check` at rest and focused, and `State=Disabled, Trailing=Switch` | Label, Value | `list-row` tall; a `full` pill in `inverse-surface` with the focus; the `primary` mark when selected; disabled: the label at `cathode.opacity.disabled`, the `Switch` at `State=Disabled` |
| `Key` | `State=Rest, Focused, Pressed` × `Content=Label, Icon` | Label | `key` square, `small` corners (`extra-small` pressed); a letter, or an icon at `icon/button-small` |
| `Switch` | `Checked=False, True` × `State=Rest, Disabled` | | M3's switch at `switch/*` |
| `Badge` | `Kind=Live, Duration, 4K, New` | Label (the length) | `badge` tall, `extra-small` corners, label-medium |
| `Watched bar` | | | `bar` tall: `track` with `primary` |
| `Avatar` | `Size=Rail, Row, Page` | Initial | a circle: the picture in the app; until it loads, or without one, the initial in `on-surface` on one of `cathode.color.avatar/*` |
| `Rail item` | `State=Rest, Focused, Selected` × `Expanded=False, True` | Label | `rail/item` tall; `full` pill with the focus; the `rail/mark-*` mark, a filled icon and an emphasized label when selected |
| `Rail` | `Expanded=False, True` | | an `Avatar` and six `Rail item`s; collapsed `rail/collapsed` wide at `rail-start`; expanded `rail/expanded` on `surface-container-low` beside the `scrim` |
| `Video card` | `Density=Default, Compact` × `State=Rest, Focused` | Title, Channel, Details (and Watched, on or off) | the thumbnail (`card/*`, `medium`), a `Badge` at `badge-inset`, a `Watched bar`; the title on two lines at most, then the channel, then views and age; focused: `card-tone.container` at `focus-inset` and `focus-inset-bottom`, `large`, the title emphasized; the lift (`card-lift`) is the instance's scale on screens |
| `Seek bar` | `State=Rest, Focused` × `Chapters=False, True` | Position, Duration | `player` wide: M3E's wavy progress at `progress/*`: the wave in `primary`, the `track`, a stop dot; chapters as `progress/gap` gaps; focused: a `progress/handle-height` handle in `inverse-surface`; label-large times |
| `Button group` | | | the player's transport: a `Button` (`Size=Medium`), play and pause, between the `Toggle button`s for previous and next |
| `Loading indicator` | | | `loading/container`, its first shape (SoftBurst) at `loading/indicator` in `primary` |
| `Side sheet` | | Title, Body | `side-sheet` wide on `surface-container-low`; `large` corners towards the page (its inner corners), `extra-large` at the screen's edge |
| `Dialog` | | Title, Body | `dialog` wide on `surface-container-high`, `extra-large` corners; two `Button`s |
| `Message` | `Kind=Offline, Error` | Title, Body | an M3E shape (Cookie9Sided, Sunny) at `message-shape` behind an icon at `icon/message`; display-small, body-medium |
| `Keyboard` | `Layout=Latin, Cyrillic` | | four rows of eleven `Key`s at `step/2`; the last: voice, the next layout, Android's keyboard, space, accents (Latin), digits and signs, backspace |
| `Search field` | | Query (and Caret, on or off) | `search-field` tall on `surface-container`, `full`; `search`, the query in body-large, the `caret` in `primary` |
| `Suggestion` | `State=Rest, Focused` | Label | `suggestion` tall; `search`, or `history` for a past search, at `icon/button-small` |
| `Channel row` | `State=Rest, Focused, Selected` × `New=False, True` | Name (and Avatar or All) | `list-row` tall, `channel-list` wide; an `Avatar`, or the `subscriptions` icon on All; `new-dot` in `primary`; the `primary` mark and an emphasized name when selected |
| `Last-visit line` | | Label | label-large and a line in `outline-variant` |
| `Listening` | | Title | `mic` at `icon/message` on M3E's twelve-sided cookie in `primary`, `listening` wide, inside another in `primary-container` that swells with the voice |
| `Chapter thumbnail` | `State=Rest, Focused` | Title, Start | a picture at the Compact card's size, `focus-inset` around it and `focus-inset-bottom` under its text |
| `Menu` | `Kind=Settings, Save, Captions` | | `menu` wide on `surface-container`, `extra-large-increased`; a title and `List row`s with `step/4` around them |
| `Player controls` | | | `player` wide: the channel's `Avatar`, Description and Subscribe; the `Button group` in the middle; like, dislike, comments, save, captions, settings; at rest every button on `cathode.color.video-button` |
| `Video scrim` | `Place=Top, Bottom` | | `cathode.color.video-scrim` fading out over 400 px and 640 px |
