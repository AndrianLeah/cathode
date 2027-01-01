# Cathode design system

Material 3 Expressive, with Material 3's own tokens filled with Cathode's values and a `cathode.*` extension only where
Material has no token, the schema Xtra TV uses. The decisions behind it are in
`docs/superpowers/specs/2026-12-21-design-system-design.md`.

- **Where it lives:** `design/cathode.figcraft`: variables and text styles with the names below, on its Foundations
  page, and the components built on them. FigCraft's export of the variables (`variable.export`, format dtcg) is
  `design/tokens.json`, rewritten whenever a variable changes. In code it is the `:core:designsystem` module: the build
  makes its values from that export (`TokensToKotlin.kt` in `build-logic`), so none is copied by hand.
- **This document is the source:** every value is written here first; FigCraft follows it, and
  `scripts/check-tokens.py` (in `scripts/check.sh`, run by CI) fails when the export and the tables below disagree.
- **Names match one to one:** a token is `<collection>.<variable path>`, kebab-case, with `/` for groups
  (`cathode.size.card/width`), never a dot or an underscore inside the variable path. Code has an object
  per collection and camelCase (`md.sys.color.surface-container-high` → `SysColor.surfaceContainerHigh`,
  `cathode.space.page-start` → `Space.pageStart`).
- **The rule:** every colour, size, radius, type style and spring comes from a token. A value that has no token yet
  gets one here first, then in FigCraft and its export, in the same change. The one exception is the icon's art (its
  beams, their gradient stops and the wordmark), which keeps the drawables' own colours, listed in
  `design/icon/README.md`; where one of them equals a `cathode.light` value it is bound to it.
- **Units:** screens are drawn at 1920 × 1080, the Shield's drawing size at density 2.0, so **px = dp × 2 = sp × 2**.
  Values are px unless a column says dp or sp.

## The look

Material 3 Expressive on a black that stays off. M3E gives a screen its character with shape, size, weight and motion;
Cathode uses those first and colour last, so that on an OLED most of the screen is unlit.

1. **Black stays off.** Nothing at rest has a container: a row, a key, an option or an icon is its text or its glyph
   on black. A fill always means something (rule 2).
2. **Colour says what a thing is.** White: it has the focus. Deep red (`md.sys.color.primary-container`): it is
   chosen, or on. Red (`md.sys.color.primary`): it is happening, or it is the page's main action (progress, LIVE, a new
   video, voice search). A picture's own tone: it is the video you are on.
3. **Shape says it again.** Round is at rest or with the focus; squarer is chosen. What is both is white and squarer.
   So no state is told by colour alone. The rail keeps M3E's own pill for the section you are in.
4. **What you are on is bigger.** The row you are on has the large title and the others step back; the card you are on
   grows and its neighbours make room.
5. **One hero a screen.** One of M3E's scalloped shapes for the main thing to press (play and pause, voice, the account
   you are on), or one very large text (what you search for). Elsewhere a shape stays small: the avatar of a channel
   with new videos.
6. **Nothing floats over the page as a slab.** Beside a video the video steps aside (the stage); over a page the page
   gives way to black, which fades into the `scrim` over the rest of it.

What M3E gives and Cathode takes as it is: the type scale's sizes, the corner scale, the springs, the button and icon
button sizes with their round and square shapes, optical roundness (an inner corner is the outer one less the padding),
the rail's indicator, the wavy progress, the loading indicator, the switch, the supporting pane's width, the scalloped
shapes. Where Cathode departs from it, on purpose:

| M3E | Cathode | Why |
|---|---|---|
| surfaces in dark greys, and containers in five steps | black, and no containers at rest | OLED |
| a pale primary (tone 80) with dark text | the icon's red made deeper, with white text | the brand, and text that reads from the sofa |
| the focus as a 3 dp ring and a state layer | the focus as a white fill | on a TV the focus is the only pointer; Compose for TV fills it too |
| `secondary-container` for what is chosen | the same role, given the deep red of `primary-container` | one accent |
| emphasized type one step heavier (500 and 700) | 800 for the brand typeface | three metres away 500 looks the same as 400 |
| a search bar in a container | the words themselves, very large | M3E's editorial treatment: the person's own words are the hero |
| filter chips and segmented buttons in outlines | options without a container until chosen or focused | rule 1 |
| side sheets, menus and dialogs as panels | the stage and its pane; a question on black | rule 6 |
| rail and list items 56 dp tall | 48 dp | Compose for TV's items, so seven fit without scrolling |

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
| `cathode.light.hot` | #FFF8ED | light at its hottest, almost white: in the drawings only |

## md.sys.color (Dark)

One scheme, dark: a TV in a dark room, an OLED.

| Token | Value | Used for |
|---|---|---|
| `md.sys.color.primary` | #E11937 | the UI's one red: progress and watched bars, LIVE, a new-videos dot, a page's main action, switches on; the key made deeper so white sits on it |
| `md.sys.color.on-primary` | #FFFFFF | 4.8:1 on primary |
| `md.sys.color.primary-container` | #93001F | what is chosen or on: the section you are in, an option, a channel, a liked video, Subscribed; tone 30 of the key, M3's for this role in the dark |
| `md.sys.color.on-primary-container` | #FFFFFF | 9.3:1 on primary-container |
| `md.sys.color.inverse-primary` | = `md.sys.color.primary-container` | red text on the focus's white, 8.2:1 |
| `md.sys.color.secondary` | = `md.sys.color.inverse-surface` | M3E draws its focus indicator in it, so a component that keeps M3E's own shows Cathode's white |
| `md.sys.color.on-secondary` | = `md.sys.color.inverse-on-surface` |  |
| `md.sys.color.secondary-container` | = `md.sys.color.primary-container` | M3E paints what is chosen with it (the rail's indicator, lists, chips) |
| `md.sys.color.on-secondary-container` | = `md.sys.color.on-primary-container` |  |
| `md.sys.color.tertiary` | = `md.sys.color.primary` | Cathode has one accent; M3 needs the role |
| `md.sys.color.on-tertiary` | = `md.sys.color.on-primary` | |
| `md.sys.color.tertiary-container` | = `md.sys.color.primary-container` | |
| `md.sys.color.on-tertiary-container` | = `md.sys.color.on-primary-container` | |
| `md.sys.color.error` | #FF5C6C | an error's icon and text on black, 7.0:1 |
| `md.sys.color.on-error` | #0F0F0F | |
| `md.sys.color.error-container` | #3A0D13 | the shape behind an error's icon; darker than M3's tone 30, which would be the red of what is chosen |
| `md.sys.color.on-error-container` | #FFE3E6 | |
| `md.sys.color.surface` | #000000 | pure black: OLED; every screen, the open rail, the stage |
| `md.sys.color.background` | = `md.sys.color.surface` | |
| `md.sys.color.surface-dim` | = `md.sys.color.surface` | |
| `md.sys.color.surface-container-lowest` | = `md.sys.color.surface` | |
| `md.sys.color.surface-container-low` | #121212 | the base of the card tones; nothing shows it by itself |
| `md.sys.color.surface-container` | #1C1C1C | a card's tone before its picture has a colour |
| `md.sys.color.surface-container-high` | #272727 | the shape behind a message's icon, the cards of a setting's preview |
| `md.sys.color.surface-container-highest` | #333333 | placeholders while pictures load; a switch's track when off |
| `md.sys.color.surface-bright` | #3D3D3D | not used yet |
| `md.sys.color.surface-variant` | = `md.sys.color.surface-container` | M3 needs it |
| `md.sys.color.on-surface` | #F1F1F1 | text, 18.6:1 on black |
| `md.sys.color.on-background` | = `md.sys.color.on-surface` | |
| `md.sys.color.on-surface-variant` | #AAAAAA | secondary text, icons at rest and the titles of the rows you are not on, 9.0:1 on black, 7.1:1 on the scrim over white |
| `md.sys.color.outline` | #808080 | a switch's edge and handle when off, 5.3:1 on black |
| `md.sys.color.outline-variant` | #272727 | the edge of a setting's preview; space and titles part things, never lines |
| `md.sys.color.inverse-surface` | #F1F1F1 | **focus**: the white of what has the focus |
| `md.sys.color.inverse-on-surface` | #0F0F0F | text and icons on focus, 17.0:1 |
| `md.sys.color.scrim` | #000000E0 | one scrim, 88 %: over the page beside the open rail and beside a question; text on it keeps 7:1 over a white picture |
| `md.sys.color.shadow` | #000000 | |
| `md.sys.color.surface-tint` | = `md.sys.color.primary` | |

## cathode.color

| Token | Value | Used for |
|---|---|---|
| `cathode.color.on-video` | #FFFFFF | text on a badge over a picture |
| `cathode.color.on-card-tone` | #C9C9C9 | the channel, views and age on a card's tone, 8.2:1 or more on every tone |
| `cathode.color.badge-scrim` | #000000BF | the duration, 4K and NEW badges over a picture; the box behind a caption, whose text is `md.sys.color.on-surface` |
| `cathode.color.track` | #FFFFFF5C | the rest of a bar: 3.1:1 on black, so M3E asks for no stop dot at its end |
| `cathode.color.loaded` | #FFFFFF70 | what a video has loaded, over the track: 64 % white together, 8.4:1 on black |
| `cathode.color.mark-promotion` | #FFC93C | a marked part of a video that promotes: a sponsor, the channel's own things, a reminder to subscribe |
| `cathode.color.mark-bookend` | #3E8BFF | a marked part around what the video is about: its intro, its outro, a recap |
| `cathode.color.mark-not-music` | #4CD37B | a marked part of a music video that is not music. Three colours, not one for each kind: seven do not stay apart for colour-blind eyes, and the time's pill says the kind |
| `cathode.color.video-scrim` | #000000 | black that fades into the video behind the player's text. From the top edge down: 91 %, 73 % at 45 % of its height, 61 % at 56 %, 29 % at 75 %, then none. From the bottom edge up: 95 %, 87 % at 40 %, 78 % at 54 %, 50 % at 69 %, 31 % at 80 %, then none |
| `cathode.color.video-button` | #FFFFFF33 | the play button at rest: the one control with a container over a video |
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
is measured as the app will measure it, with Palette's default filter, not chosen (`design/video-pictures/tones.json`);
`scripts/check-tones.py` fails when a row disagrees with it. It is measured on the 1920 × 1080 picture. The app measures
the thumbnail it has loaded, whatever its size, so a picture of many colours can give another of them there.

| Token | Value | Picture |
|---|---|---|
| `cathode.color.card-tone.container` (Fallback) | = `md.sys.color.surface-container` | before the picture has a colour |
| `cathode.color.card-tone.container` (sourdough) | #2E2712 | #F8C010 |
| `cathode.color.card-tone.container` (cabin-roof) | #132029 | #1888D0 |
| `cathode.color.card-tone.container` (river-canyon) | #181912 | #405010 |
| `cathode.color.card-tone.container` (synth-studio) | #181117 | #400838 |
| `cathode.color.card-tone.container` (coast-road-bend) | #2C2C29 | #E8E8D0 |
| `cathode.color.card-tone.container` (beach-noon) | #2A2A2A | #D8D8D8 |
| `cathode.color.card-tone.container` (night-sky-meteors) | #171111 | #380808 |

## md.sys.typescale

M3's baseline sizes and tracking (Compose material3 `TypeScaleTokens`) at 2 px per sp, with two changes: `title-medium`
is 15 sp, not 16, for the card titles the 2026-12-17 design fixes, and the brand typeface's weights are 600 and 800
where M3E has 400 and 500, because its large sizes are what a TV screen is read by. Every role has its emphasized twin;
it marks what has the focus, what is chosen, and the title of what you are on. In FigCraft each role is two text styles,
`md.sys.typescale/<role>` and `md.sys.typescale/<role>-emphasized`, bound to these variables. Times and counts that
change while you look use tabular figures in the app.

| Token | /font | /weight | /weight-emphasized | /size | /line-height | /tracking | Used for |
|---|---|---|---|---|---|---|---|
| `md.sys.typescale.display-large` | Bricolage Grotesque | 600 | 800 | 114 | 128 | -0.5 | emphasized: what you search for; the sign-in code |
| `md.sys.typescale.display-medium` | Bricolage Grotesque | 600 | 800 | 90 | 104 | 0 | emphasized: a channel page's name; a long search, on one line |
| `md.sys.typescale.display-small` | Bricolage Grotesque | 600 | 800 | 72 | 88 | 0 | emphasized: a message's title, Listening, the code that links a phone; a longer search still |
| `md.sys.typescale.headline-large` | Bricolage Grotesque | 600 | 800 | 64 | 80 | 0 | emphasized: the title of the row you are on, a pane's title, a question |
| `md.sys.typescale.headline-medium` | Bricolage Grotesque | 600 | 800 | 56 | 72 | 0 | not used yet |
| `md.sys.typescale.headline-small` | Bricolage Grotesque | 600 | 800 | 48 | 64 | 0 | emphasized: the player's title, over the video and under the stage, a description's numbers, a step's number, what a setting asks |
| `md.sys.typescale.title-large` | Bricolage Grotesque | 600 | 800 | 44 | 56 | 0 | the titles of the other rows, in `md.sys.color.on-surface-variant`; Subscriptions' last visit |
| `md.sys.typescale.title-medium` | Google Sans Flex | 500 | 700 | 30 | 44 | 0.3 | a card's title, an option, the rail's labels, a row's text, a step, an account's name, a medium button |
| `md.sys.typescale.title-small` | Google Sans Flex | 500 | 700 | 28 | 40 | 0.2 | a Compact card's title |
| `md.sys.typescale.body-large` | Google Sans Flex | 400 | 500 | 32 | 48 | 1 | emphasized: captions on the stage |
| `md.sys.typescale.body-medium` | Google Sans Flex | 400 | 500 | 28 | 40 | 0.5 | the player's channel, views and age; the focused card's; the other comments, a description, the live chat, a question's text |
| `md.sys.typescale.body-small` | Google Sans Flex | 400 | 500 | 24 | 32 | 0.8 | a card's channel, views and age; the names in the live chat, a comment's age |
| `md.sys.typescale.label-large` | Google Sans Flex | 500 | 700 | 28 | 40 | 0.2 | small buttons, the seek bar's times |
| `md.sys.typescale.label-medium` | Google Sans Flex | 500 | 700 | 24 | 32 | 1 | badges (LIVE, duration, 4K, NEW) |
| `md.sys.typescale.label-small` | Google Sans Flex | 500 | 700 | 22 | 32 | 1 | not used yet |

## cathode.typescale

Two sizes M3 lacks between `title-medium` and `title-large`, named as M3E names a step between two (`-increased`), since
a card grows with the focus, and its title with it; and one for captions, which are read over a moving picture.

| Token | /font | /weight | /weight-emphasized | /size | /line-height | /tracking | Used for |
|---|---|---|---|---|---|---|---|
| `cathode.typescale.title-medium-increased` | Google Sans Flex | 500 | 700 | 36 | 44 | 0 | emphasized: the focused card's title; the keyboard's letters; the comment you are on |
| `cathode.typescale.title-small-increased` | Google Sans Flex | 500 | 700 | 32 | 40 | 0 | emphasized: a focused Compact card's title; a suggestion, emphasized where it adds to what you typed |
| `cathode.typescale.caption` | Google Sans Flex | 500 | 700 | 52 | 68 | 0 | captions on the whole screen; emphasized: not used |

## Fonts

M3E has two typeface slots, and Cathode fills them so:

- **Brand slot (display, headline, title-large): Bricolage Grotesque**, the wordmark's typeface, at wdth 100.
- **Plain slot (title-medium and below): Google Sans Flex**, M3E's own typeface, at wdth 100, slnt 0 and with round
  ends (its ROND axis at `cathode.font.roundness`), so the letters share the round corners of what they sit on.

| Token | Value | Used for |
|---|---|---|
| `cathode.font.roundness` | 100 | Google Sans Flex's ROND axis, in every one of its text styles |

Every text is drawn at its font's default optical size, 14 for Bricolage Grotesque and 18 for Google Sans Flex. Both
fonts are under the SIL Open Font License. In the app they are variable fonts trimmed to the Latin alphabets of
Cathode's languages, Polish and Turkish included, that keep only the weight axis (`design/fonts/trim.py`): 0.14 MB of
the APK together. Neither has Cyrillic: Russian, Ukrainian, Japanese, Korean and Chinese show in Android's system font,
as in Xtra TV.

## md.sys.shape.corner

M3E's corner scale (Compose material3 `ShapeTokens`) at 2 px per dp. A button is round (`full`) at rest and with the
focus. Chosen, it turns squarer: `medium` when small, as M3E's, and `large` for a list's row. Pressed, it morphs one
step further (`small`, or `medium` for a medium button) on the fast spatial spring and back.

| Token | dp | Value | Used for |
|---|---|---|---|
| `md.sys.shape.corner.none` | 0 | 0 | |
| `md.sys.shape.corner.extra-small` | 4 | 8 | not used yet |
| `md.sys.shape.corner.small` | 8 | 16 | a small button, an option or a key while pressed; the box behind a caption |
| `md.sys.shape.corner.medium` | 12 | 24 | thumbnails; a chosen option, small button or icon button; a medium button while pressed |
| `md.sys.shape.corner.large` | 16 | 32 | a chosen row, channel or list |
| `md.sys.shape.corner.large-increased` | 20 | 40 | not used yet |
| `md.sys.shape.corner.extra-large` | 28 | 56 | the focused card; the video on the stage; the avatar of the account in use; the square a phone scans |
| `md.sys.shape.corner.extra-large-increased` | 32 | 64 | not used yet |
| `md.sys.shape.corner.extra-extra-large` | 48 | 96 | not used yet |
| `md.sys.shape.corner.full` | | 9999 | half the height, which FigCraft draws from this value: buttons, the rail's indicator, the focus on options, rows and keys, badges, avatars |

## cathode.shape

| Token | Value | Used for |
|---|---|---|
| `cathode.shape.card-picture` | 44 | the focused card's picture: `md.sys.shape.corner.extra-large` less `cathode.space.focus-inset`, M3E's optical roundness |
| `cathode.shape.avatar-chosen` | 20 | your avatar on the rail while Accounts is open: `md.sys.shape.corner.large` less `cathode.space.focus-inset` |

**M3E's shapes** (`MaterialShapes`), used where rule 5 allows: Cookie12Sided for play and pause and for Listening,
Cookie9Sided for the voice key, for the avatar of a channel with new videos, for the account you are on and behind the
offline message's icon, Sunny behind an error's, Cookie7Sided when nobody is signed in, Cookie6Sided for an empty list,
SoftBurst as the loading indicator's first. The avatar of the account in use is a rounded square. A channel
among videos and on its own page has a shape of its own, always the same: Cookie4Sided, Cookie6Sided, Cookie7Sided,
Clover4Leaf or Clover8Leaf, which leave most of its picture. The other avatars, small ones all, are circles.

## md.sys.motion.spring

M3E's expressive springs (Compose material3 `ExpressiveMotionTokens`), unchanged: fast for small parts, default for
what covers part of the screen, slow for what changes all of it.

| Token | /damping | /stiffness | Used for |
|---|---|---|---|
| `md.sys.motion.spring.fast-spatial` | 0.6 | 800 | corners morphing, a pressed button widening while its neighbours give way (M3E's 15 %), a switch's handle |
| `md.sys.motion.spring.default-spatial` | 0.8 | 380 | a card or an account growing, a card's neighbours making room, a row's title growing, the rail opening and closing |
| `md.sys.motion.spring.slow-spatial` | 0.8 | 200 | the video stepping aside to the stage and back |
| `md.sys.motion.spring.fast-effects` | 1 | 3800 | the focus's colour moving to the next item |
| `md.sys.motion.spring.default-effects` | 1 | 1600 | a card's tone, scrims |
| `md.sys.motion.spring.slow-effects` | 1 | 800 | the page going black around the stage |

## cathode.motion

| Token | Value | Used for |
|---|---|---|
| `cathode.motion.opening/beams` | 900 | ms: the opening's beams turning away, as the play opens onto the first page |
| `cathode.motion.opening/line` | 185 | ms: the landing page's TV switching on, its point of light stretched into a line |
| `cathode.motion.opening/screen` | 520 | ms: the landing page's TV, the line opened into the picture |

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
| `cathode.space.page-top` | 48 | a page's first title, or first cards, from the top; the player's title |
| `cathode.space.row-title` | 24 | a row's title to its cards |
| `cathode.space.card-gap` | 40 | between cards across: the focused card's tone stays 28 px clear of the next picture |
| `cathode.space.row-gap` | 56 | a row's last line to the next row's title |
| `cathode.space.grid-gap` | 48 | between the rows of a grid without row titles, above the last visit's, and under a channel page's header |
| `cathode.space.player-side` | 96 | the player's title, bar and buttons from the screen's sides (TV's safe area, 5 %); a row's last card from the right edge |
| `cathode.space.stage` | 64 | the stage from the screen's left edge, and from its pane |
| `cathode.space.stage-top` | 96 | the stage and its pane's title from the top |
| `cathode.space.card-text` | 20 | a thumbnail to its title, or to its progress |
| `cathode.space.card-lines` | 8 | a card's title to its channel line |
| `cathode.space.focus-inset` | 12 | the card tone above and beside a focused card's picture |
| `cathode.space.focus-inset-bottom` | 20 | the card tone under its last line of text, and the text's inset from its picture's edges, so neither sits on the round corner |
| `cathode.space.badge-inset` | 12 | a badge from the thumbnail's edges; `step/5` on a focused card, whose corners are rounder |
| `cathode.space.comment-text` | 88 | a comment's text from the pane's edge: under its author's name, so the avatars hang in the margin |

## cathode.size

| Token | Value | Used for |
|---|---|---|
| `cathode.size.card/width` | 496 | a video card: three per row and the edge of a fourth |
| `cathode.size.card/thumbnail` | 279 | its thumbnail's height, 16:9 |
| `cathode.size.card/width-focused` | 584 | the card with the focus: its neighbours move aside |
| `cathode.size.card/thumbnail-focused` | 329 | its thumbnail's height |
| `cathode.size.card/width-compact` | 380 | with Compact cards on, and in a grid: four per row and an edge |
| `cathode.size.card/thumbnail-compact` | 214 | its thumbnail's height |
| `cathode.size.card/width-compact-focused` | 460 | the Compact card with the focus |
| `cathode.size.card/thumbnail-compact-focused` | 259 | its thumbnail's height |
| `cathode.size.card/width-compact-squeezed` | 340 | the two cards nearest the one with the focus, which give it their width: the row keeps its own |
| `cathode.size.card/thumbnail-compact-squeezed` | 191 | their thumbnails' height |
| `cathode.size.rail/item` | 96 | a rail item's height (Compose for TV's drawer item, 48 dp) |
| `cathode.size.rail/collapsed` | 112 | the rail collapsed (56 dp) |
| `cathode.size.rail/expanded` | 512 | the rail open (256 dp) |
| `cathode.size.rail/indicator-width` | 112 | the pill behind the icon of the section you are in (M3E, 56 dp) |
| `cathode.size.rail/indicator-height` | 64 | its height (32 dp); open, the pill is the item's height and hugs the icon and its label |
| `cathode.size.rail/fade` | 320 | how far the black behind the open rail, or behind a question, fades into the scrim |
| `cathode.size.icon/rail` | 48 | rail icons (24 dp) |
| `cathode.size.icon/button-small` | 40 | the icon in a small button with a label (M3E, 20 dp) |
| `cathode.size.icon/button-medium` | 48 | the icon in a medium button, in an icon button and in the play button (M3E, 24 dp) |
| `cathode.size.icon/row` | 48 | a row's chevron (24 dp) |
| `cathode.size.avatar/rail` | 64 | the account's avatar on the rail; a channel's in Subscriptions' column; a comment's |
| `cathode.size.avatar/message` | 48 | a person's avatar in the live chat (24 dp) |
| `cathode.size.avatar/new` | 72 | a scalloped avatar in the channels' column: larger, so its lobes add to the circle instead of cutting it |
| `cathode.size.avatar/row` | 80 | the channel's avatar in the player's controls and in a description (40 dp) |
| `cathode.size.avatar/row-focused` | 104 | the white around the channel's avatar in the player's controls, with the focus: `focus-inset` on each side |
| `cathode.size.avatar/page` | 192 | a channel's picture on its card beside the video and on its own page (96 dp) |
| `cathode.size.avatar/card` | 256 | a channel among videos: its picture, in the middle of where a video has its own (128 dp); in a Compact card, as much of the thumbnail's height |
| `cathode.size.avatar/card-focused` | 304 | the same, with the focus (152 dp) |
| `cathode.size.avatar/focused` | 240 | the avatar of the account you are on, Cookie9Sided (120 dp) |
| `cathode.size.avatar/chosen` | 88 | your avatar on the rail while Accounts is open, with its frame: `avatar/rail` and `focus-inset` on each side |
| `cathode.size.avatar/frame` | 6 | that frame, as thick as M3E's focus ring (3 dp) |
| `cathode.size.account` | 384 | an account on the Accounts page: its avatar, name and address, which end in an ellipsis when they are longer |
| `cathode.size.button/small` | 80 | M3E's small button (40 dp): every button, option and icon button |
| `cathode.size.button/medium` | 112 | M3E's medium button (56 dp): skipping a segment; a description's channel |
| `cathode.size.button/play` | 112 | play and pause, the player's hero, as large as M3E's medium button (56 dp): the largest of the row, and no more of the picture than it has to be |
| `cathode.size.list-row` | 96 | a list row's height (Compose for TV's one-line list item, 48 dp) |
| `cathode.size.key` | 80 | a keyboard key, square (40 dp) |
| `cathode.size.switch/track-width` | 104 | M3's switch track (52 dp) |
| `cathode.size.switch/track-height` | 64 | its height (32 dp) |
| `cathode.size.switch/handle-off` | 32 | the handle when off (16 dp) |
| `cathode.size.switch/handle-on` | 48 | the handle when on (24 dp) |
| `cathode.size.switch/icon` | 32 | the check in it (16 dp) |
| `cathode.size.switch/outline` | 4 | the track's edge when off (2 dp) |
| `cathode.size.badge` | 40 | a badge's height |
| `cathode.size.bar` | 8 | a watched bar along a thumbnail at rest |
| `cathode.size.progress/thickness` | 8 | the focused card's wave and its track (M3E's wavy progress, 4 dp) |
| `cathode.size.progress/gap` | 8 | between a wave and its track, and at a chapter's edge (4 dp) |
| `cathode.size.progress/wavelength` | 40 | the focused card's wave (20 dp, M3E's shorter one): the bar is short |
| `cathode.size.progress/amplitude` | 6 | its height from the centre line (3 dp); flat below 10 % and from 95 % |
| `cathode.size.seek/thickness` | 12 | the seek bar's wave and track, and those of a question that shows progress (6 dp): M3E's 4 dp is thin from the sofa |
| `cathode.size.seek/wavelength` | 56 | its wave's length (28 dp) |
| `cathode.size.seek/amplitude` | 8 | its height from the centre line (4 dp) |
| `cathode.size.seek/handle-width` | 8 | its handle with the focus (M3E's slider, 4 dp) |
| `cathode.size.seek/handle-height` | 56 | the handle's height, and the bar's (28 dp) |
| `cathode.size.loading/container` | 96 | M3E's loading indicator (48 dp) |
| `cathode.size.loading/indicator` | 76 | its shape inside (38 dp) |
| `cathode.size.loading/container-small` | 48 | the same, small, before a line of text (24 dp) |
| `cathode.size.loading/indicator-small` | 38 | its shape inside (19 dp) |
| `cathode.size.icon/message` | 96 | the icon of a message (48 dp) |
| `cathode.size.message-shape` | 320 | the M3E shape behind it, and Listening's (160 dp) |
| `cathode.size.message` | 1120 | a message's widest text |
| `cathode.size.dialog` | 1120 | a question's width (M3's widest dialog, 560 dp) |
| `cathode.size.qr` | 592 | the square a phone scans: 29 modules of 16 and a margin of four on each side |
| `cathode.size.qr-report` | 776 | the square a phone scans for a report: up to 89 modules of 8 and a margin of four on each side |
| `cathode.size.preview/width` | 720 | a small screen that shows what a setting does, as wide as the pane |
| `cathode.size.preview/height` | 405 | 16:9 |
| `cathode.size.moment/width` | 320 | the picture of the moment you seek to, in a video without chapters: twice what the service gives (160 × 90), and larger shows its pixels |
| `cathode.size.moment/height` | 180 | 16:9 |
| `cathode.size.caret` | 8 | the caret after what you search for |
| `cathode.size.caret-height` | 96 | its height |
| `cathode.size.column` | 384 | the column of Subscriptions (channels) and of the Library (lists): three Compact cards fit beside it |
| `cathode.size.list` | 896 | the rows of Settings: up to where the stage would end, so its pane stands where the player's does |
| `cathode.size.new-dot` | 16 | the dot of a channel with new videos (M3's small badge is 6 dp; 8 carries across a room) |
| `cathode.size.listening` | 224 | the shape behind the microphone while Cathode listens |
| `cathode.size.player` | 1728 | the player's buttons, and its bar between its times: the screen less `player-side` on both sides |
| `cathode.size.scrim/top` | 280 | how far the black from the top edge reaches, behind the title |
| `cathode.size.scrim/controls` | 440 | how far the black from the bottom edge reaches, behind the controls |
| `cathode.size.scrim/seeking` | 600 | the same behind the chapters, while seeking |
| `cathode.size.scrim/up-next` | 930 | the same behind Up next; with room for a wave its heading stands higher, and the black reaches as much further |
| `cathode.size.scrim/up-next-compact` | 800 | the same behind Up next with Compact cards, which stand lower |
| `cathode.size.peek` | 48 | how much of Up next's cards shows under the controls |
| `cathode.size.caption` | 1344 | a caption's widest box on the whole screen |
| `cathode.size.stage/width` | 1008 | the video that has stepped aside |
| `cathode.size.stage/height` | 567 | its height, 16:9 |
| `cathode.size.pane` | 720 | what stands beside it (M3E's supporting pane, 360 dp) |
| `cathode.size.pane-height` | 984 | its height (to the screen's bottom edge, where its text fades when it goes on): the screen less `stage-top` |
| `cathode.size.pane-fade` | 160 | how much of it fades |

## md.sys.state

Focus on a TV is drawn by colour roles, never by a state layer: the white of `md.sys.color.inverse-surface`, or a
card's tone. Disabled is M3's: content at `cathode.opacity.disabled`, its container at
`cathode.opacity.disabled-container`. Disabled controls are the one place text may sit under 4.5:1.

## Focus

"White" is `md.sys.color.inverse-surface` with `md.sys.color.inverse-on-surface` on it; "deep red" is
`md.sys.color.primary-container` with `md.sys.color.on-primary-container` on it. A label is emphasized in every state
but at rest.

| Component | At rest | With the focus | Chosen, or on | Both |
|---|---|---|---|---|
| Rail item | icon in `md.sys.color.on-surface-variant` | the rail opens; a white pill (`full`) around the icon and its label | a deep red pill, icon filled: behind the icon, or around both when open | white pill, icon filled |
| Your account, on the open rail | its avatar, and its name in `md.sys.color.on-surface-variant` | a white pill (`full`) around both | while Accounts is open: a deep red pill, the avatar a square with `avatar-chosen` corners | white pill, the avatar square |
| Row title | `title-large` in `md.sys.color.on-surface-variant` | the row you are on: `headline-large` emphasized in `md.sys.color.on-surface` | | |
| Video card | the thumbnail; text on black | grows (`card/width-focused`); its tone around picture and text, `extra-large` corners; what you have watched becomes a wave; title larger and emphasized; at the Default size the cards after it move aside, at Compact the two nearest narrow; the row keeps room for two lines of title, so nothing under it moves; in a grid, where the other two of its row narrow, the rows under it make room for its picture, 45 lower | | |
| Option, in a pane or a page | its label | white, round | deep red, `medium` corners; a check when several can be chosen | white, `medium` corners |
| Button | text: its label; the page's main action: filled in `md.sys.color.primary` | white, round | "Subscribed": deep red, `medium` corners | white, `medium` corners |
| Icon button | its icon | white, round | deep red, `medium` corners, icon filled | white, `medium` corners, icon filled |
| Channel's avatar, in the player | the avatar | white, round, around it (`avatar/row-focused`) | | |
| Play button | the twelve-sided cookie in `cathode.color.video-button` | the same shape in white | | |
| List row (settings, languages) | its text | white, round | deep red, `large` corners | white, `large` corners |
| Column row (a channel, a list) | avatar or icon, name in `md.sys.color.on-surface-variant`; new videos: a scalloped avatar, the name emphasized in `md.sys.color.on-surface`, a red dot | white, round, around the picture and the name; its videos show beside it | deep red, `large` corners, once the focus is among its videos | |
| Account | its avatar, a circle, over its name | the avatar grows, morphs into Cookie9Sided and turns by one lobe (40°); the name in a white pill, its address under it. After OK it keeps turning, as the loading indicator does, until Home shows | in use: the avatar a square with `extra-large` corners, as on the rail; the name on deep red, `large` corners | the cookie; the name white, `large` corners |
| Comment | avatar, author and text in `md.sys.color.on-surface-variant`, three lines at most | the author in a white pill, as in the column; the text whole, larger and in `md.sys.color.on-surface`; its likes and replies show | | |
| Channel link, in a description | avatar, name, subscribers | white, round, around them | | |
| Key | its letter or icon; voice: the nine-sided cookie in `md.sys.color.primary` | a white circle; voice: the cookie in white | | |
| Suggestion | what you typed in `md.sys.color.on-surface-variant`, the rest emphasized in `md.sys.color.on-surface` | white, round | | |
| Seek bar | the wave and the track; marked parts take their colour, watched or not | a white handle, the time under it in a white pill, with the name of the marked part it is in | | |
| Chapter, while seeking | its picture; its name in `md.sys.color.on-surface-variant` | | the one you are in: larger, `card-picture` corners, its name emphasized | |
| Switch, in a row | off: M3's outlined track; on: `md.sys.color.primary`, a white handle with a check | the row's pill; the switch keeps its colours (red on white: 4.2:1) | | |

## Icons

**Material Symbols Rounded** (Google, Apache 2.0): weight 400, grade 0, optical size 24, from the SVGs in Google's
`material-design-icons` repository (`symbols/web/<name>/materialsymbolsrounded/<name>_24px.svg` and
`<name>_fill1_24px.svg`). Each is one `Icon/<name>` set in FigCraft: `Fill=Off`, outlined, at rest; `Fill=On`, filled,
when chosen or on, as M3E does. The main is 48 × 48 (24 dp) and its glyph scales with the instance; the glyph takes the
colour role of what it sits on, and its size is a `cathode.size.icon/*` token. In the app they are
vector drawables of these icons only, exported from the sets as Android's XML at 24 dp
(`core/designsystem/src/main/res/drawable/symbol_<name>.xml`, filled `symbol_<name>_filled.xml`, unless the glyph has
nothing to fill, as `history` and `playlist_play`).

| Where | Icons |
|---|---|
| Rail | `search`, `home`, `subscriptions`, `live_tv`, `video_library`, `settings` |
| Player | `play_arrow`, `pause`, `skip_previous`, `skip_next`, `thumb_up`, `thumb_down`, `comment`, `forum` (live chat), `bookmark`, `closed_caption`, `fast_forward` (skip a segment) |
| Search and its keyboard | `mic`, `language` (the next layout), `keyboard` (Android's own), `space_bar`, `backspace`, `history` (a past search) |
| Library | `history`, `schedule` (Watch later), `playlist_play` |
| Accounts and Settings | `person_add`, `language`, `cast`, `system_update`, `info` |
| Options, switches, rows and a comment's replies | `check`, `chevron_right` |
| Empty and error states | `wifi_off`, `error` |

An icon not in this table is added here first, with its two SVGs, then as a set in FigCraft.

## Components

On the Components page of `design/cathode.figcraft`, one set per component, variants named `Property=Value`; every
colour, size, radius, gap and padding is bound to a token above. Composite components hold instances of the small ones,
never copies. Text that changes from copy to copy is a text property. In code each set is a composable in
`:core:designsystem`, or in the feature's module when only its screen has it (`Player controls`, `Stage`, `Pane`,
`Comment`, `Stat`, `Chat message`). `Channel link` is `ChannelButton` there.

| Component | Variants | Text properties | Made of |
|---|---|---|---|
| `Icon/<name>` | `Fill=Off, On` | | a 48 × 48 Material Symbols Rounded glyph (`## Icons`) |
| `Button` | `Size=Small` × `Kind=Text, Filled` × `State=Rest, Focused, Pressed, Disabled`; `Kind=Selected` × `State=Rest, Focused, Pressed`; `Size=Medium, Kind=Filled` × `State=Rest, Focused, Pressed` | Label (and Icon, on or off) | `button/small` or `button/medium` tall; label-large, or title-medium when medium. Subscribe is Filled, and Selected ("Subscribed") once you follow the channel |
| `Icon button` | `Size=Small` × `On=False, True` × `State=Rest, Focused, Pressed, Disabled` | | `button/small`, round; an icon of `icon/button-medium` |
| `Play button` | `State=Rest, Focused, Pressed` | | M3E's Cookie12Sided at `button/play`, `pause` or `play_arrow` filled, at `icon/button-medium` |
| `Transport` | | | M3E's button group: an `Icon button` for previous, the `Play button`, an `Icon button` for next, `step/6` between them |
| `Option` | `State=Rest, Focused, Pressed, Selected, Selected focused` | Label (and Check, on or off) | M3E's small toggle button: `button/small` tall, title-medium; in a row or a column, `step/1` or `step/2` apart; a row or a column that goes on fades there, over 60 dp or `pane-fade`, and the focus stays clear of it |
| `Option row` | `Active=False, True` | Label | a setting's name over its `Option`s; the name emphasized while the focus is in it |
| `List row` | `State=Rest, Focused, Selected, Selected focused` × `Trailing=None`; `State=Rest, Focused, Selected` × `Trailing=Value`; `State=Rest, Focused, Selected, Disabled` × `Trailing=Switch` | Label, Value | `list-row` tall, in Settings `list` wide, title-medium; selected while the focus is in its pane; a value in `on-surface-variant` with `chevron_right`, or that alone while there is no value |
| `Key` | `Content=Label, Icon, Space, Voice` × `State=Rest, Focused, Pressed` | Label | `key` square: a letter in title-medium-increased, an icon at `icon/button-medium`, the space key's line, or `mic` on Cookie9Sided |
| `Keyboard` | `Layout=Latin, Cyrillic` | | four rows of eleven `Key`s at `step/2`; the last: voice, the next layout, Android's keyboard, space, accents (Latin), digits and signs, backspace. In place of the letters, `123` brings digits and signs (`1234567890-`, `@#$€%&+=/*_`, `()"':;.,!?~`) and `áé` the accents (`àáâãäąçćèéê`, `ëęğìíïłñńòó`, `ôõöśşßùúüźż`); that key then says `abc`, or `абв` on Cyrillic. Ukrainian is Cyrillic with `йцукенгшщзх`, `фівапролджє`, `ячсмитьбюїґ`. Without a recogniser there is no voice key, and the space takes its room |
| `Query` | | Query (and Caret, on or off) | what you search for in display-large emphasized, and the `caret` in `primary`; when it grows too long, display-medium, then display-small, then its start fades out; with nothing typed, the `caret` and after it "Search" in `on-surface-variant` |
| `Suggestion` | `State=Rest, Focused` | Typed, Rest | `key` tall, so it lines up with the keyboard; `search`, or `history` for a past search, at `icon/button-small`; title-small-increased; a past search with the focus has an `Icon button` with `backspace` at its right, `step/2` from it, which takes it off the list |
| `Switch` | `Checked=False, True` × `State=Rest, Disabled` | | M3E's switch at `switch/*`, with its check when on |
| `Badge` | `Kind=Live, Duration, 4K, New` | Label (the length) | `badge` tall, `full`, label-medium |
| `Watched bar` | | | `bar` tall along the thumbnail's edge: `primary`, a `progress/gap`, the `track` |
| `Wave` | `Size=Card, Seek` | | M3E's wavy progress at `progress/*` or `seek/*`: the wave in `primary`, a gap, the `track` |
| `Avatar` | `Size=Rail, Row, Page, Message`; `Size=Row focused`; `Size=New, Focused`; `Size=Chosen` | Initial | a circle, on a white one at `avatar/row-focused` when Row focused; Cookie9Sided when New or Focused; or when Chosen a square with `avatar-chosen` corners in a frame of `primary-container` with `large` ones, black between the two: the picture in the app; until it loads, or without one, the initial in `on-surface` on one of `cathode.color.avatar/*` |
| `Rail item` | `Expanded=False` × `State=Rest, Selected`; `Expanded=True` × `State=Rest, Focused, Selected, Selected focused` | Label | `rail/item` tall; the pill at `rail/indicator-*`, or around the icon and the label |
| `Rail account` | `State=Rest, Focused, Selected, Selected focused` | Name | `rail/item` tall: a `Rail` avatar where the others have an icon, and the account's name in title-medium |
| `Rail` | `Expanded=False, True` | | your account and six `Rail item`s. Collapsed: an `Avatar` (`Size=Chosen` while Accounts is open), or `person_add` when nobody is signed in, `rail/collapsed` wide at `rail-start`. Open: a `Rail account`, or a `Rail item` "Sign in" with `person_add`; on `surface`, `rail/expanded` wide, fading into the `scrim` over the page |
| `Row title` | `Active=False, True` | Label | title-large in `on-surface-variant`, or headline-large emphasized |
| `Video card` | `Density=Default, Compact` × `State=Rest, Focused`; `Density=Compact, State=Squeezed` | Title, Channel, Details (and Watched, on or off) | the thumbnail (`card/*`, `medium`), a `Badge` at `badge-inset`, a `Watched bar`; the title on two lines at most, then the channel, then views and age; focused: `card-tone.container` at `focus-inset`, a `Wave` for what you have watched, the title in `title-*-increased` emphasized. A channel's is its picture alone, round, `avatar/card` or `avatar/card-focused` wide (in a Compact card as much smaller as the thumbnail) in the middle of where the thumbnail is, and under it, in the middle too, its name and its subscribers. A playlist's has the number of its videos in the `Badge`, then whose it is and "Playlist" |
| `Column row` | `State=Rest, Focused, Selected` × `New=False, True` | Name (and Avatar or Icon) | `list-row` tall in the `column`: an `Avatar`, or an icon (Subscriptions' All, the Library's lists: `history`, `schedule`, `thumb_up`, `playlist_play`); `new-dot` in `primary` at the column's end |
| `Seek bar` | `Size=Player` × `State=Rest, Focused` × `Chapters=False, True, Marked` (with chapters and marked parts); `Size=Stage`; `Size=Player, Stage` × `State=Live` | Position, Duration | `player` or `stage/width` wide: the wave and the track at `seek/*`, `loaded` over the track, chapters as `progress/gap` gaps, marked parts in `mark-*`, cut straight; label-large times. The player's stands between its two, on one line: each has as much room as the longest time of the video takes, and `step/8` to the bar, so the bar never moves by itself; with the handle, where you are stands under it in a white pill, and its room on the left stays empty. The stage's times stand under it. Live: the wave runs the whole bar, with the `Badge` LIVE in place of the length |
| `Chapter` | `State=Rest, Current` | Title, Start | a picture at the Compact card's sizes, `medium` or `card-picture` corners; title-small, or title-small-increased emphasized |
| `Player controls` | | | `player` wide: the channel's `Avatar`, Description and Subscribe; the `Transport` in the middle; like, dislike, comments, save, captions, settings; no containers at rest but the play button's. On a live stream `forum` opens the live chat in place of `comment`. Until it is known who the video is of, the avatar is its channel's initial. Comments are off, at 38 %, for a video without; the bookmark is filled, on `primary-container`, while the video is in one of your playlists. With nobody signed in there is no Subscribe, like, dislike or save. Under them show the tops of the cards of Up next |
| `Video scrim` | `Place=Top, Bottom` | | `cathode.color.video-scrim` fading out: from the top over `scrim/top`, from the bottom over `scrim/controls`, `scrim/seeking`, `scrim/up-next` or `scrim/up-next-compact`, by what stands on it |
| `Caption` | `Size=Screen, Stage` | Text | what is said, in a box of `badge-scrim` with `small` corners, as wide as its longest line: `caption` on the whole screen, `caption` wide at most, its bottom `player-side` from the screen's; body-large emphasized on the stage. It stands above the seek bar and the button that skips when they show |
| `Skipped note` | | Label | what the player has skipped by itself: `fast_forward` and "Skipped" with the kind of part, title-medium in `on-surface` on `badge-scrim`, `full`, where the button that skips would stand and as tall; it never takes the focus, and goes after 3 s |
| `Stage` | | Title, Details | the video at `stage/*` with `extra-large` corners, its title in headline-small emphasized, its details, a `Seek bar` (`Size=Stage`): what a menu, the comments, a description or the live chat leaves of the player |
| `Pane` | `Kind=Settings, Captions, Save, Comments, Description, Chat, Channel, Setting, Language, Cast, Phone` | | beside the stage, `pane` wide: a title in headline-large emphasized, then `Option row`s for settings (up and down change the setting, left and right its value), a column of `Option`s, `Comment`s, the `Stat`s, `Channel link` and text of a description, or `Chat message`s with the newest at the bottom; in Settings, a `Preview` or a title, and what the setting does, a small icon before a line that is only a fact, the languages as two columns of `Option`s, each level with a row, or `Step`s and what they lead to, with a `Loading indicator` in the code's place until it comes; under a title or `Step`s, up to two small `Button`s, the first with the focus; the channel card is a `Channel picture` at `avatar/page`, the name, the subscribers and two `Button`s; `pane-height` tall and fading over `pane-fade` where the text goes on, and as much under the title once it has scrolled. While what it shows is on its way, the `Loading indicator` in its middle; when that did not come, or there is none, a line in body-medium, `on-surface-variant`, and `step/8` under it, if it can help, a small `Button` "Try again" |
| `Comment` | `State=Rest, Focused` | Author, Age, Text, Likes, Replies (on or off) | `pane` wide: a pill with an `Avatar` and the author, the age beside it; the text at `comment-text`, body-medium, or title-medium-increased with the focus; `thumb_up` and the likes, the replies and `chevron_right`: OK opens them. One taller than the pane scrolls, until its last line is clear of the fade at the bottom. Over its replies the comment stands first, at rest: the focus passes over it |
| `Stat` | | Value, Label | headline-small emphasized over body-small |
| `Channel link` | `State=Rest, Focused` | Name, Subscribers | `button/medium` tall: an `Avatar`, title-medium, body-small; OK opens the channel card |
| `Chat message` | | Name, Text | `pane` wide: a `Message` avatar, the name in body-small, the text in body-medium |
| `Channel picture` | `Shape=Cookie 4, Cookie 6, Cookie 7, Clover 4, Clover 8` | Initial | a channel's picture, or its initial on one of the avatars' colours, in the channel's own shape; as it grows with the focus the shape turns by one lobe, and then stands as before; the picture and the letter do not turn |
| `Channel header` | | Name, Subscribers | a `Channel picture` at `avatar/page` beside the name in display-medium emphasized; under it Subscribe and the subscribers. A playlist's page has its name so too, and under it whose it is and how many videos, body-medium in `on-surface-variant` |
| `Account` | `Kind=Person, Add` × `State=Rest, Focused`; `Kind=Person` × `State=Selected, Selected focused` | Name, Address | `account` wide: a `Page` avatar, with `extra-large` corners when in use, or the `Focused` one; to add one, `person_add` at `icon/message` on the same shapes in `surface-container-high`; the name in a pill `button/small` tall, title-medium; with the focus its address in body-small |
| `Step` | | Number, Text | headline-small emphasized in `on-surface-variant` beside title-medium |
| `Waiting` | | Label | a `Loading indicator` beside title-medium: Cathode goes on by itself once the phone is done |
| `QR code` | | | `qr` square, `surface` on `on-surface` with `extra-large` corners: dark on light, since not every phone reads the opposite. In the app it holds the address the service sends with the code. `Report code` is the same in a `qr-report` square, for the longer text of a report |
| `Preview` | `Cards=3, 4` | | `preview/*`, `extra-large` corners in `outline-variant`: two rows of cards in `surface-container-high`, the one with the focus in white |
| `Question` | `Kind=Text, Progress` | Title, Body | in place of a dialog, `dialog` wide from `page-start`, halfway down, on `surface`, which fades into the `scrim` over the page as the open rail does: headline-large emphasized, body-medium, and two `Button`s, the first with the focus: the one that changes nothing (Cancel, before Remove), or the action when it undoes nothing (Update now, filled). `Progress`, while what was asked for is on its way: under the title a `Wave` (`Size=Seek`) as wide as the question, `step/4` under it how far it is ("6 of 14 MB", the Body), and one `Button`, which stops it. Once nothing can stop it any more, as while Android installs, there is no `Button`: its place stays empty |
| `Message` | `Kind=Offline, Error, Signed out, Empty` | Title, Body (and Button, on or off) | an M3E shape (Cookie9Sided, Sunny, Cookie7Sided, Cookie6Sided) at `message-shape` behind an icon at `icon/message`: `wifi_off`, `error`, or the page's own; display-small emphasized, body-medium, a `Button` with what to do |
| `Loading indicator` | `Size=Default, Small` | | `loading/container`, its first shape (SoftBurst) at `loading/indicator` in `primary`; small, at `loading/container-small` and `loading/indicator-small`, where only a line of text is on its way: `step/4` before body-medium that says so |
| `Listening` | | Title, Hint | `mic`, filled, at `icon/message` on Cookie12Sided in `primary`, `listening` wide, inside another in `primary-container` that swells with the voice, from 0.8 of `message-shape` to all of it; display-small emphasized. The words understood so far take the place of the title |
