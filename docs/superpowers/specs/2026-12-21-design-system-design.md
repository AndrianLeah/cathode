# Cathode's design system and icon files

2026-12-21. Andrian asked for it after seeing the first mockups: "l'icona sì ci sta, il problema è il colore di accent
con il testo nero … devi creare tutto il design system a partire dall'idea dell'icona". He chose the background, the
focus, the typeface and the look himself (below, with his words); every other choice is Claude's, as he leaves the
technical ones to Claude ("per le scelte tecniche devi scegliere te"). He approved this design the same day, with the
card tone at 18 % ("il resto ok"); his approval also confirmed the calls Claude made in it. On seeing the
boards he lowered the card tone to 12 % ("questi mi sembrano esageratamente visibili no?", then "12 %"). After the
final review found the lifted card's tone touching its neighbours and its row's title, he chose, from a comparison, the
thinner frame: `focus-inset` 8, `row-title` 32 and `large` corners ("Thinner frame"). On the first boards with real
pictures he found it too thin ("il bordo delle card dovrebbe essere più spesso, vedi in basso che il testo tocca la
fine?"): `focus-inset` is 12 with 20 under the text, and `card-gap` 40.

On the first 16 screens he found the whole look half old ("sembra un pochettino un mix tra material 1/2 e M3E"), so the
system was gone over again, part by part; "The second pass" below has what changed and why. Where the sections after
it give another value or component, that is how the system began: **`docs/design-system.md` has the values in use.**

## The second pass: M3E on black

Same day, after batch 1's first screens. What made them look old: a grey container behind everything at rest (M2's
raised surfaces), one corner for every state, a thin red mark for the section, menus and side sheets as floating
slabs, type too light to carry a page, and progress as a plain bar. The colours were M3's; the character was not.

**What Andrian decided**, over three rounds of trial screens:

- The look must stay OLED first ("è comunque oled focused consideralo quando mi fai la proposta"): the first round's
  tinted panels were turned down.
- The player's menu is not a slab over the video ("non mi piace questo menu ma la direzione si è quella che voglio
  prendere"). From the proposals he chose A ("va bene A"): the video steps aside and the options stand on black.
- The whole system follows, not only the screens ("controlla tutto il design system, che sia coerente ccon M3E").

**What changed** (Claude's calls, from those):

- **No container at rest.** Rows, keys, options, icons and text buttons are bare on black. The one exception is the
  player's play button, which has to be seen over any picture.
- **Two reds with one meaning each.** `primary` is what is happening, or the page's main action; `primary-container`,
  now #93001F (M3's tone 30 of the key), is what is chosen or on. The section mark goes: the section is M3E's pill, in
  that deep red.
- **Shape tells the state too:** round at rest and with the focus, squarer when chosen, as M3E's toggle buttons do.
- **Size tells where you are:** the row with the focus has the large title, the card with the focus grows (584 for 496)
  and its neighbours make room instead of being covered. `cathode.motion.card-lift` goes with the scaling it gave.
- **Type carries the page:** the brand typeface is 600 and 800 (was 400 and 500), and the plain one has Google Sans
  Flex's round ends (`cathode.font.roundness`).
- **Waves and shapes where M3E has them:** the wave for what you have watched on the card with the focus and on the
  seek bar; a twelve-sided cookie for play and pause, a nine-sided one for voice and for a channel with new videos.
- **The stage and its pane** replace the menu and the side sheet; a question on black, which fades into the
  scrim over the page, replaces the dialog. The
  search field becomes the words themselves, very large; chips become options.

**Turned down:** M3E's tinted dark surfaces (brown beside pure black, and lit pixels); a white ring for the focus
(thin from the sofa, and he had chosen the white fill); a third accent (one red is the brand).

## Why

- **Focus reads badly.** The mockups put black text on the icon's red (#FF3046). The ratio passes (5.8:1), but
  saturated red behind text shimmers from the sofa, and white on that red is worse (3.6:1).
- **The icon has no source file.** Its drawables were written by hand from two separate VectorCraft files
  (`design/launcher.vectorcraft`, `design/banner.vectorcraft`). There is no file with every version side by side, no
  debug banner and no README, as Xtra TV has (`design/icon/` in `F:\Progetti\xtra-tv`).
- **There is no system to draw screens with.** `design/cathode.figcraft` holds the brand board, a focus board and 25
  variables. Screens need approved mockups before any UI code, and mockups need tokens and components first.

## What Andrian decided

- **Pure black background**, for OLED ("lo sfondo deve essere pure black perché OLED").
- **Focus is white with black text** on the rail, buttons, chips, rows and keys. He picked "2 · White" from four boards
  on pure black (the `Explorations · Focus` page). Turned down: ivory focus ("troppo giallo"), black on red, a deeper
  red with white text, a red-to-orange beam, a soft grey veil.
- **Video cards** lift and take a soft tone from their own picture, as the service's TV app does with a video's colour
  and Xtra TV with a streamer's ("sulle card dei video utilizza il colore del video per mettere un colore soft alla card").
- **The look** stays Material 3 Expressive, with colour roles and spacing like Xtra TV, and an aesthetic slightly closer
  to the service's TV app. Everything is named and built in M3E's language ("tutto deve essere nel linguaggio di M3E").
  This updates the 2026-12-17 design, which kept the service's TV app for structure only.
- **Type:** Bricolage Grotesque and Google Sans Flex together ("a me va bene che ci sia un mix tra bricolage grotesque
  e google sans flex"), option D of the `Explorations · Type` page. Roboto felt like Material 1 and 2 to him.
- **Who designs:** Claude completes the FigCraft file and makes the icon's source file ("devi completarlo te").

## Approaches

How to build the system (Claude's call):

1. **Xtra TV's schema, filled with Cathode's values** (chosen). Material 3's own tokens (`md.ref.*`, `md.sys.*`) with
   Cathode's values, and a `cathode.*` extension only where M3 has no token; FigCraft variables and text styles with
   those names; a reference document like Xtra TV's `docs/design-system.md`. It is what Andrian pointed at, and the
   same names carry straight into code later.
2. **Copy Xtra TV's FigCraft file and recolour it.** Fast, but its tokens are full of roles Cathode has no use for
   (points, polls, predictions, raids, a sign-in code), its corner and type steps are tuned to its own screens, and
   leftovers would leak another app into this one.
3. **Generate the scheme with Material's theme builder** (tonal palettes from the red key). Its dark scheme gives a
   pastel primary (tone 80) and red-tinted surfaces, against pure black and white focus; Cathode's roles are few and
   fixed, so a generator adds nothing.

## Units and names

- **Units:** screens are drawn at 1920 × 1080, the Shield's drawing size at density 2.0: **px = dp × 2 = sp × 2**.
  Tables give px, the mockup's unit, with dp or sp where M3 defines the value.
- **Names:** kebab-case in FigCraft and in the reference document (`surface-container-high`,
  `cathode.space.page-start`); camelCase in code later (`surfaceContainerHigh`, `space.pageStart`), one to one.
- **The rule:** every colour, size, radius, type style and spring comes from a token. A value with no token gets one
  first, in FigCraft and in the document in the same change.
- **Never named:** the service, as everywhere in Cathode.

## Colour

### md.ref.palette and the light

| Token | Value | What it is |
|---|---|---|
| `md.ref.palette.primary-key` | #FF3046 | the icon's red, the key the UI's red is made from |
| `cathode.light.accent` | #FF3046 | the beams' red |
| `cathode.light.beam` | #FF6136 | the beams' orange |
| `cathode.light.flare` | #FFB59A | where beams overlap |
| `cathode.light.core` | #FFF5DA | the play triangle |
| `cathode.light.hot` | #FFF8ED | the opening's point of light |

The light belongs to the icon, the banner, the splash and the opening only, as the 2026-12-17 design says. Screens use
the roles below.

### md.sys.color (dark only)

| Role | Value | Used for |
|---|---|---|
| `primary` | #E11937 | the UI's one red: progress and watched bars, the seek bar's wave, LIVE, the section mark, a new-videos dot, switches on. The key made deeper so white sits on it |
| `on-primary` | #FFFFFF | 4.8:1 on primary |
| `primary-container` | #2D050B | a toggle that is on (liked, saved, captions on), at rest |
| `on-primary-container` | #FFE3E7 | 15.3:1 |
| `inverse-primary` | #FF3046 | = `md.ref.palette.primary-key` |
| `secondary` | #BDBDBD | not used by itself (M3 needs it) |
| `on-secondary` | #0F0F0F | |
| `secondary-container` | #272727 | buttons at rest (M3's tonal button), a selected chip |
| `on-secondary-container` | #F1F1F1 | 13.2:1 |
| `tertiary`, `on-tertiary`, `tertiary-container`, `on-tertiary-container` | = the primary roles | Cathode has one accent; M3 needs the roles |
| `error` | #FF5C6C | an error's icon and text on black, 7.0:1 |
| `on-error` | #0F0F0F | |
| `error-container` | #3A0D13 | |
| `on-error-container` | #FFE3E6 | |
| `background`, `surface`, `surface-dim`, `surface-container-lowest` | #000000 | pure black: OLED |
| `surface-container-low` | #121212 | side sheets (comments, description, live chat), the expanded rail |
| `surface-container` | #1C1C1C | chips and keyboard keys at rest, a card's tone before its picture has a colour |
| `surface-container-high` | #272727 | dialogs |
| `surface-container-highest` | #333333 | placeholders while pictures load |
| `surface-bright` | #3D3D3D | a switch's track when off |
| `surface-variant` | = surface-container | M3 needs it |
| `on-surface`, `on-background` | #F1F1F1 | text, 18.6:1 on black |
| `on-surface-variant` | #AAAAAA | secondary text and icons at rest, 9.0:1 on black, 6.4:1 on #272727 |
| `outline` | #808080 | a third text level (the time of a comment), 5.3:1 on black |
| `outline-variant` | #272727 | dividers |
| `inverse-surface` | #F1F1F1 | **focus**: the white of what has the focus |
| `inverse-on-surface` | #0F0F0F | text and icons on focus, 17.0:1 |
| `scrim` | #000000CC | one scrim, 80 %: under dialogs, beside the expanded rail |
| `shadow` | #000000 | |
| `surface-tint` | = primary | |

### cathode.color

| Token | Value | Used for |
|---|---|---|
| `cathode.color.on-video` | #FFFFFF | text on a badge over a picture |
| `cathode.color.badge-scrim` | #000000BF | the duration, 4K and NEW badges over a picture |
| `cathode.color.track` | #FFFFFF40 | the rest of a bar |
| `cathode.color.card-tone` | a rule, below | the focused video card's container |

**The card tone:** the picture's colour (the thumbnail's dominant swatch) at 12 % over `surface-container-low`
(#121212). Xtra TV mixes one dark brand at 16 % over its own near-black; a picture can be far brighter than that
brand, so Cathode's tone is lower (Andrian chose 12 % after seeing 18 % on the boards, which followed his "non ha più
senso un 18% tipo xtra?" instead of the 34 % first proposed). Mixed over #121212 rather than black, a dark picture
still makes a card that shows (a dark blue gives #131518, where over black it would give #030508). White is the
brightest picture and still leaves `on-surface-variant` at 5.8:1, so no other rule is needed. Before the picture has a colour, the tone is
`surface-container`, about what a grey picture gives (#1F1F1F), so a focused card does not darken when its picture's
colour arrives (at 12 % `surface-container-high` was lighter than most tones; Claude's call, after the final review).
Measured: an orange picture gives #2B2017, teal #152121, violet #1D1927, yellow #2C2718,
white #2E2E2E.

In FigCraft the tone is a collection of its own, `cathode.color.card-tone`, with one mode for each mockup picture and a
`Fallback` mode (= `surface-container-high`), as Xtra TV keeps one mode per brand in `xtra.color.focus`: each mode holds
the rule's result for that picture, and a focused card takes its picture's mode. The document gives the rule and the
modes. (Claude's call.)

## Type

### The two fonts

M3E has two typeface slots. Cathode fills them so:

- **Brand slot (display, headline, title-large): Bricolage Grotesque**, the wordmark's typeface.
- **Plain slot (title-medium and below): Google Sans Flex**, M3E's own typeface.

Both are under the SIL Open Font License. In the app (with the skeleton, not in this work) they ship as variable fonts
trimmed to the Latin alphabets of Cathode's languages, Polish and Turkish included, with only the weight and optical
size axes kept: about 0.36 MB together, measured. Neither font has Cyrillic: Russian, Ukrainian, Japanese, Korean and
Chinese show in Android's system font, as in Xtra TV.

### md.sys.typescale

M3's baseline sizes, weights and tracking (Compose material3 `TypeScaleTokens`), at 2 px per sp. Every role has its
emphasized twin, M3E's: one step heavier. One change from the baseline: `title-medium` is 15 sp, not 16, because the
2026-12-17 design fixes card titles at 15 sp.

| Role | Font | Weight → emphasized | Size / line (px) | Tracking (px) | Used for |
|---|---|---|---|---|---|
| `display-large` | Bricolage Grotesque | 400 → 500 | 114 / 128 | -0.5 | the sign-in code's letters |
| `display-medium` | Bricolage Grotesque | 400 → 500 | 90 / 104 | 0 | not used yet |
| `display-small` | Bricolage Grotesque | 400 → 500 | 72 / 88 | 0 | a message's title ("Can't reach the service") |
| `headline-large` | Bricolage Grotesque | 400 → 500 | 64 / 80 | 0 | a channel page's name |
| `headline-medium` | Bricolage Grotesque | 400 → 500 | 56 / 72 | 0 | not used yet |
| `headline-small` | Bricolage Grotesque | 400 → 500 | 48 / 64 | 0 | the player's title, a side sheet's title, a dialog's title |
| `title-large` | Bricolage Grotesque | 400 → 500 | 44 / 56 | 0 | a row's title on Home ("Recommended"), a settings section |
| `title-medium` | Google Sans Flex | 500 → 700 | 30 / 44 | 0.3 | a card's title, the rail's labels, a row's text |
| `title-small` | Google Sans Flex | 500 → 700 | 28 / 40 | 0.2 | a card's title in Compact home |
| `body-large` | Google Sans Flex | 400 → 500 | 32 / 48 | 1.0 | the search field |
| `body-medium` | Google Sans Flex | 400 → 500 | 28 / 40 | 0.5 | comments, a description, a dialog's text |
| `body-small` | Google Sans Flex | 400 → 500 | 24 / 32 | 0.8 | a card's channel, views and age |
| `label-large` | Google Sans Flex | 500 → 700 | 28 / 40 | 0.2 | buttons, chips, keys, the seek bar's times |
| `label-medium` | Google Sans Flex | 500 → 700 | 24 / 32 | 1.0 | badges (LIVE, duration, 4K, NEW) |
| `label-small` | Google Sans Flex | 500 → 700 | 22 / 32 | 1.0 | not used yet |

**Emphasized** marks what has the focus or is chosen: the focused card's title, the selected rail item's label, a
selected chip, LIVE.

## Shape

### md.sys.shape.corner

M3E's corner scale (Compose material3 `ShapeTokens`), at 2 px per dp.

| Step | dp | px | Used for |
|---|---|---|---|
| `none` | 0 | 0 | |
| `extra-small` | 4 | 8 | badges |
| `small` | 8 | 16 | keyboard keys, chips' inner corners in a group |
| `medium` | 12 | 24 | thumbnails, a pressed button |
| `large` | 16 | 32 | placeholders, side sheets' inner corners, the focused card's tone (the thumbnail's 24 plus the 8 inset) |
| `large-increased` | 20 | 40 | |
| `extra-large` | 28 | 56 | dialogs, side sheets |
| `extra-large-increased` | 32 | 64 | |
| `extra-extra-large` | 48 | 96 | a message's large shape |
| `full` | | height / 2 | buttons, chips, the rail's focus pill, avatars |

- **Shape morph:** a button is round (`full`) at rest and with the focus; pressed, it morphs to `medium` on the fast
  spatial spring and back. Chips and the rail's pill do the same.
- **M3E's shapes** (`MaterialShapes`: Cookie, Clover, Sunny, SoftBurst and the rest) draw the loading indicator and a
  message's large shape behind its icon. Avatars stay circles, as on the service's TV app.

## Motion and state

- **`md.sys.motion.spring.*`:** M3E's expressive springs (Compose material3 `ExpressiveMotionTokens`), unchanged:

  | Spring | Damping | Stiffness | Used for |
  |---|---|---|---|
  | fast spatial | 0.6 | 800 | shape morphs, a switch's handle |
  | default spatial | 0.8 | 380 | a card's lift, the rail opening and closing, a side sheet or dialog coming in |
  | slow spatial | 0.8 | 200 | not used yet |
  | fast effects | 1.0 | 3800 | colour of focus moving to the next item |
  | default effects | 1.0 | 1600 | a card's tone, scrims |
  | slow effects | 1.0 | 800 | not used yet |

- **`cathode.motion.card-lift`:** 1.06, the focused card's scale. Nothing else scales: the white is the focus.
- **The opening** keeps its own timing (point to line by 185 ms, the screen by 520 ms).
- **`md.sys.state`:** focus on a TV is drawn by colour roles (the white of `inverse-surface`, a card's tone), never by
  a state layer, as in Xtra TV. Disabled is M3's: content at 38 %, its container at 12 % (`cathode.opacity.disabled`,
  `cathode.opacity.disabled-container`).

## Focus

| Component | At rest | With the focus | Chosen |
|---|---|---|---|
| Rail item | icon in `on-surface-variant` | the rail opens; a `full` pill in `inverse-surface`, icon and label in `inverse-on-surface` | the section you are in: a 6 × 40 `primary` mark at the rail's edge, icon filled in `on-surface` |
| Button | `secondary-container`, label `on-secondary-container` | `inverse-surface`, `inverse-on-surface` | |
| Toggle button (like, dislike, save, captions) | as a button; on: `primary-container`, icon filled | `inverse-surface`; on: icon filled | |
| Chip | `surface-container`, label `on-surface-variant` | `inverse-surface` | `secondary-container`, a check, label emphasized |
| List row (settings, a channel in Subscriptions) | no container, text `on-surface` | a `full` pill in `inverse-surface` | a channel you are looking at: the `primary` mark |
| Keyboard key | `surface-container` | `inverse-surface` | |
| Video card | the thumbnail; text on black | lifts to 1.06; the card tone around thumbnail and text, `large` corners, `cathode.space.focus-inset` wide; title emphasized | |
| Switch, in a row | off: `surface-bright` track; on: `primary` track, white handle | the row's pill; the switch keeps its colours (red on white: 4.2:1) | |

## Space and size

`cathode.space` steps on a 4 px grid, as Xtra TV's: `step/1` 4, `step/2` 8, `step/3` 12, `step/4` 16, `step/5` 20,
`step/6` 24, `step/7` 28, `step/8` 32, `step/10` 40, `step/12` 48, `step/14` 56, `step/16` 64, `step/20` 80,
`step/24` 96.

Roles fixed now, from the 2026-12-17 design and the approved boards; components and screens add their own as they are
drawn:

| Token | px | Used for |
|---|---|---|
| `cathode.space.rail-start` | 24 | the rail from the screen's left edge |
| `cathode.space.page-start` | 176 | where content starts, right of the collapsed rail |
| `cathode.space.page-top` | 64 | a page's first row title from the top |
| `cathode.space.row-title` | 32 | a row's title to its cards, so a lifted card's tone stays clear of the title |
| `cathode.space.card-gap` | 32 | between cards across |
| `cathode.space.row-gap` | 56 | a row's last line to the next row's title |
| `cathode.space.card-text` | 20 | a thumbnail to its title |
| `cathode.space.card-lines` | 8 | a card's title to its channel line |
| `cathode.space.focus-inset` | 8 | the card tone around a focused card: lifted, it leaves about 9 px to the cards beside it |
| `cathode.space.badge-inset` | 12 | a badge from the thumbnail's edges |

| Token | px | Used for |
|---|---|---|
| `cathode.size.card/width` | 496 | a video card: three per row and the edge of a fourth |
| `cathode.size.card/thumbnail` | 279 | its thumbnail's height, 16:9 |
| `cathode.size.card/width-compact` | 380 | Compact home: four per row and an edge |
| `cathode.size.card/thumbnail-compact` | 214 | |
| `cathode.size.rail/item` | 96 | a rail item's height (Compose for TV's drawer item, 48 dp) |
| `cathode.size.rail/collapsed` | 112 | the rail collapsed (56 dp, Compose for TV's collapsed drawer item width): 48 dp square items in 4 dp of padding |
| `cathode.size.rail/expanded` | 512 | the rail open (256 dp, Compose for TV's open drawer item width) |
| `cathode.size.rail/mark` | 6 × 40 | the section mark |
| `cathode.size.icon/rail` | 48 | rail icons (24 dp) |
| `cathode.size.avatar/rail` | 64 | the account's avatar on the rail |
| `cathode.size.button/*` | 64, 80, 112 | M3E's button heights: extra-small (32 dp), small (40 dp, every button), medium (56 dp, the player's play and pause) |
| `cathode.size.badge` | 40 | a badge's height |
| `cathode.size.bar` | 8 | a watched bar along a thumbnail |

Buttons, chips and the wavy progress take M3E's own paddings, icon sizes and wave measures at 2 px per dp.

## Icons

**Material Symbols Rounded**, Google's icons (Apache 2.0): weight 400, grade 0, optical size 24; outlined at rest,
filled (FILL 1) when chosen or on, as M3E does. In FigCraft from the SVGs in Google's `material-design-icons`
repository, downloaded with Andrian's OK (FigCraft's font store has no Material Symbols), one `Icon/<name>` set per
icon; in the app (with the skeleton) as vector drawables of only the icons used.

## FigCraft file

`design/cathode.figcraft` after this work:

- **Foundations:** every token above as a variable, in collections named as the tokens (`md.ref.palette`,
  `md.sys.color` with one mode, Dark; `cathode.color`, `cathode.light`, `md.sys.shape.corner`, `cathode.space`,
  `cathode.size`, `cathode.opacity`, `cathode.motion`), the type scale as text styles named `md.sys.typescale/<role>`
  and `md.sys.typescale/<role>-emphasized`, and a board showing each, as Xtra TV's Foundations page does. The current
  `Identity` and `Cathode` collections are replaced, their uses rebound.
- **Components:** each component of the Focus table plus the rail, video card (Default and Compact density), channel
  avatar, badges (LIVE, duration, 4K, NEW), watched bar, seek bar (M3E's wavy progress, still, with chapters as
  segments), button group (the player's control row), loading indicator, side sheet, dialog and a message's large
  shape: FigCraft components with variants named as M3 names its states (`State=Rest`, `Focused`, `Pressed`, `Selected`,
  `Disabled`, where they apply). Every fill, radius, gap and text in them is bound to a token.
- **Focus:** the current `States · Focus` board (red) is replaced by three boards made of component instances, so each
  focus kind of the Focus table shows at least once (Claude's call):
  - **Home** at 1920 × 1080, holding only what the 2026-12-17 design lists: the rail, rows of video cards, one card
    focused;
  - **the player's controls:** the button group with its toggles, the seek bar, one button focused;
  - **Search and Settings:** keyboard keys and suggestion chips (one selected, one focused), and settings rows with
    switches (one row focused).
- **Pictures in mockups** are invented: gradients in clearly different hues, so the card tone shows, with made-up titles
  and channels. No screenshots and nothing of the service.
- **Screens · Launch:** the Delta board stays, rebound to `cathode.light`.
- **Explorations · Focus and Explorations · Type** are committed with this document, so git keeps them, and deleted in
  the work's last step, inside the pull request Andrian reviews. This document and the decision log keep what they
  decided.
- **Fonts for FigCraft:** Google Sans Flex was downloaded on 2026-12-21 with Andrian's OK; Bricolage Grotesque was
  already installed. Material Symbols Rounded is asked for before the work starts.

## The icon files

One VectorCraft file, `design/icon/cathode-icon.vectorcraft`, with an artboard for each drawable, as Xtra TV's:

| Artboard | Drawable |
|---|---|
| Launcher | `app/src/main/res/drawable/delta_launcher.xml`, the adaptive icon's foreground on black |
| One colour | `app/src/main/res/drawable/delta_monochrome.xml`, for themed launcher icons |
| Banner | `app/src/main/res/drawable/delta_banner.xml` |
| Banner, debug | `app/src/debug/res/drawable/delta_banner.xml` (new, in a new `debug` source set that debug builds pick up), the banner in greys, so a debug build is told apart on the launcher |

- **The drawing does not change** ("l'icona sì ci sta"): the beams and the triangle are today's, moved into the new file;
  `design/launcher.vectorcraft` and `design/banner.vectorcraft` are deleted once their art is in it (git keeps them).
  The drawables keep their names and are exported from the artboards.
- **`design/icon/README.md`**, like Xtra TV's: what the icon is (three beams crossing, the play triangle where they
  meet), the artboard table, the **shape** (on the 108 × 108 canvas, where the launcher shows 18 to 90: each beam's
  entry and exit points and widths, the triangle's corners, how the banner places the same drawing) and the **colour**
  (each beam's gradient stops; in one colour the beams are at 40 %, their overlaps at 33 % and the triangle full; the
  debug banner in greys). The numbers are measured from the drawables.
- **The splash and the opening** keep `phosphor.pcraft` and their drawables; the README points to them.

## The reference document

`docs/design-system.md`, like Xtra TV's: one table per collection with every token, its value and what uses it, the
names one to one with FigCraft. FigCraft and the document change together. The 2026-12-17 design's "The look" points to
it and to this document instead of saying the red is the focus.

## Not in this work

- **Code:** the `core:designsystem` module (theme, tokens, fonts, icons, the test that nothing outside it writes a value
  by hand) comes with the app skeleton, from these values. Plan 1's placeholder list keeps its look until then.
- **Screens:** each screen's mockup comes with its own plan, built from these components, and Andrian approves it
  before its UI code.
- **A light theme:** none; a TV in a dark room, an OLED.
- **The brand:** the icon's drawing, the splash and the opening stay as they are.

## Anti-goals

- Text in grey on black under 4.5:1, or a focus that is hard to see from the sofa.
- Red as the focus, or red anywhere a white focus would sit.
- A token that says one thing in FigCraft and another in the document.
- Another app's leftovers: roles, names or values copied from Xtra TV that Cathode does not use.

## Left to the builder

- Paddings, gaps and sizes inside components that M3E and the tables above do not fix, on the 4 px grid.
- How the drawables are exported from the artboards, and how FigCraft's variables are checked against the document.
- The order of the work and how it is split into commits.
