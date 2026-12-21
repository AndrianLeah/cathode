# Cathode's screen mockups

Approved by Andrian on 2026-12-21 ("Approve it"), after brainstorming it with him the same day.

Every screen of Cathode drawn in FigCraft at 1920 × 1080 from the design system, before any UI code. The main spec
(`2026-12-17-cathode-design.md`, "Screens") says what each screen holds; this document says what the mockups show, how
their pictures are made, and what the screens need that the design system does not have yet. Once Andrian approves the
mockups, they are what the UI code is built to.

## Why

- The main spec's method: mockups in FigCraft, approved by Andrian before any UI code. Andrian: "ok iniziamo con i
  mockup delle schermate".
- Readability is what Andrian judged the first mockups on ("la readability fa abbastanza cagare"). The design system
  fixed the colours; the screens must now let him judge text over real pictures and the card tone a real picture
  gives. Flat colour gradients, used so far, can show neither.
- How Andrian watches (main spec): Home, then Search, then Subscriptions, and the player. Those screens come first.

## Goals

1. Every screen in the main spec drawn as Cathode will show it, with the focus where a person would have it, so
   Andrian can approve each one's layout and look.
2. Original pictures that behave like real thumbnails: real light and contrast, bright and dark ones, so text over
   them and the card tone are tested, not assumed.
3. Every value from a token. Whatever a screen needs that the system lacks (a component, an icon, a size) is added to
   the system first, in the same change: `docs/design-system.md`, FigCraft, `design/tokens.json`.

## Not in scope

- UI code, and motion beyond what the design system already specifies.
- Text in languages other than English, except one frame that checks the longest rail labels (German).
- What the main spec leaves out of the first version (Shorts, the service's other sections, writing comments or chat,
  Ask, shopping, Thanks, Join, downloads, a phone interface).

## Anti-goals

- A picture with another app's, a real person's or a brand's content: no faces close up, no logos, no lettering, no
  real game, film or show. And no picture that looks like a game: Xtra TV's pictures are games, Cathode's are
  everyday videos.
- A mockup that shows something Cathode will not do, such as a button the main spec leaves out.
- The service named anywhere, video titles and channel names included (`scripts/check-names.sh` checks the text files).
- A value that does not come from a token.

## Constraints

- **Files** (Andrian: "come sempre i file di progetto con git lfs, l'editing delle foto in photocraft ed i file 3d
  con solidcraft"):
  - The screens go in `design/cathode.figcraft`.
  - The pictures go in `design/video-pictures/`: a SolidCraft design (`.sc`) for each 3D scene, a PhotoCraft
    document (`.pcraft`) for finishing and retouching, and the exported `.webp`.
  - `.sc` joins `.figcraft`, `.pcraft` and `.vectorcraft` in `.gitattributes`, so it goes through Git LFS.
- **Tools:** SolidCraft and PhotoCraft, through the Craft hub or their command lines (`solidcraft-cli`,
  `photocraft-cli`) for batch renders.
- **Text:** English. Video titles, channel names, counts and dates are invented and plausible, and never name a real
  person, brand or service.
- **Downloads:** every new icon is a download from Google's `material-design-icons` repository and needs Andrian's
  OK (see "What the system gains").
- **Nothing pushed without Andrian's OK**, as always. Everything goes on one branch (`screens`) and into one pull
  request once all three batches are approved.

## Approaches

For the pictures, Andrian chose original 3D renders. What was weighed:

1. **Original pictures, 3D renders (chosen; Andrian: "3D renders").** Simple low-poly scenes, lit like real places
   and path-traced in SolidCraft, finished in PhotoCraft: the method behind Xtra TV's stream pictures, already
   installed. Real light and contrast make them an honest test of text over a picture and of the card tone. They are
   the most work: every scene is modelled, and a render takes 1 to 6 minutes.
2. **Colour gradients, as on the Focus boards.** The quickest, but no picture to judge text or the tone on. Turned
   down.
3. **Free-licensed stock photos.** Real and quick, but each is a download, and their licences enter the repository.
   Turned down.
4. **Vector illustrations.** Quicker than 3D, but flat areas of colour do not test readability as a picture does, and
   they look less like videos. Turned down.
5. **Painted moods** (skies, silhouettes, blur). Quick, but nothing in them is recognisable, so every card looks the
   same. Turned down.

## The pictures

Twelve scenes, two for each colour family of the current card tones, so every family appears. One is very bright and
one very dark, to test text at both extremes. All are everyday places, by day, at dusk and at night. People, if any,
are small and far away.

Each scene is rendered in several shots, from other cameras or at another time of day, about thirty pictures in all,
16:9 at 1920 × 1080. That way a channel has several videos (its page, Subscriptions with it chosen), several videos
can be live (the Live page), Search finds more than one match, and the player's chapter strip shows moments of one
video. No picture appears twice on a screen. The table gives each scene's main shot and the video it is; the other
shots get their own titles in the same channel.

| Name | Main video in the mockups | Channel | What the scene shows | Family |
|---|---|---|---|---|
| `coast-road` | The whole coast road in one day: four hundred kilometres of cliffs | Coastline Diaries | a road along sea cliffs at golden hour | Orange |
| `autumn-trail` | Riding the ridge trail before the first snow | Two Wheels North | a bike trail through an autumn forest | Orange |
| `harbour-dawn` | The harbour at dawn (live) | Harbour Cam | fishing boats moored on still water at dawn | Teal |
| `aurora-lake` | Northern lights over a frozen lake | Polar Notes | the aurora over a frozen lake, a cabin's window lit: the dark extreme | Teal |
| `night-sky` | A beginner's guide to night photography | Long Exposure | a tripod on a hill under the Milky Way | Violet |
| `synth-studio` | Studio session: a whole track from one loop | Room Tone | a dark studio, synthesizers, small coloured lights | Violet |
| `sourdough` | Sourdough from scratch, the slow way | Crumb Club | a loaf on a floured counter in morning window light | Yellow |
| `beach-noon` | Ten hours on an empty beach | Quiet Hours | a pale beach at noon, an umbrella, the sea: the bright extreme | Yellow |
| `cabin-roof` | Building a cabin by hand, week twelve: the roof goes on | Slow Timber | a timber cabin with bare rafters in a pine forest | Green |
| `river-canyon` | What the river carries | Field Notes | a river through a green canyon | Green |
| `rain-roof` | Twenty minutes of rain on a tin roof | Quiet Hours | a tin-roofed shed in the rain, at blue dusk | Blue |
| `desk-setup` | I rebuilt my desk around one monitor | Bench Test | a tidy desk, a monitor and a lamp, in blue evening light | Blue |

- **How they are made:** as Xtra TV's stream pictures are (`F:\Progetti\xtra-tv\design\stream-pictures`, its README).
  Each scene is described in code, saved as a SolidCraft design and rendered; the render goes into a PhotoCraft
  document as a smart object, with exposure, colour, a light vignette and a bloom where something shines; the
  document exports the `.webp`. Xtra TV's code is the starting point, copied and adapted to daylight; the two
  repositories share none. `design/video-pictures/README.md` says how to rebuild them, as Xtra TV's does.
- **The card tone of each picture** is measured, not chosen. A script finds each `.webp`'s dominant colour the way
  Android's Palette does by default (its dominant swatch, with Palette's default filter), and the design system's
  12 % rule gives the tone. The script has a test, and the app will use the same rule. `cathode.color.card-tone` then
  has a mode for each picture that a focused card shows in the mockups, named after it, plus Fallback; its six colour
  modes go. The document, FigCraft and the export change together, and `scripts/check-tokens.py` still passes.
- **Avatars** of channels and of the account are an initial on a colour, as in Xtra TV, from a small set of avatar
  colours added as tokens.
- **The pictures come first.** Andrian sees them all on one sheet before any screen uses them.

## Pages and frames

- The finished screens go on a **Screens** page, and loading, empty, error and signed-out on a **States** page, as in
  Xtra TV. Each frame is 1920 × 1080, named `<Screen> — <what it shows>`, with a header and a note above each row of
  frames.
- Frames are built from component instances only, and their text from the text styles.
- The **Focus** page stays as the design system's. Its Player boards get the spec's control row, which they lack today.

The player's controls are drawn over the bright picture, the hardest case for text. The other player frames use
`aurora-lake`.

**Batch 1, the daily path**

| Frame | What it shows |
|---|---|
| Home — default | rail collapsed with Home chosen; the focus on a card in the first row; about two rows |
| Home — rail open | the rail opened by the focus, its labels, Home chosen |
| Home — Compact home | four cards and an edge per row |
| Search — typing | the keyboard in the Latin layout, the voice and layout keys, suggestions while typing, the results below |
| Search — results | the focus moved down to the results |
| Search — Cyrillic | the layout key switched to Cyrillic |
| Search — listening | the voice search listening |
| Subscriptions — All | the channel column with its new-video dots, All chosen, newest first, the last-visit line |
| Subscriptions — a channel | one channel chosen, its videos |
| Player — controls | the control row as the spec gives it, title and details, the seek bar with chapters |
| Player — up next | the grid under the controls |
| Player — seeking | the controls hidden, the strip of chapter thumbnails |
| Player — skip a segment | a sponsor segment's skip button |
| Player — settings | the settings button's menu: quality, speed, audio track |
| Player — save | the save button's menu: Watch later and the playlists |
| Player — captions | the captions button's menu: off and the caption languages |

**Batch 2, around a video and the rest of the rail**

| Frame | What it shows |
|---|---|
| Player — comments | the side panel: the video shrunk to the left and playing, the comments on the right |
| Player — description | the same panel with the description |
| Player — live chat | a live stream with its chat |
| Channel card | opened from the player's avatar |
| Channel page | its header and rows of videos, lives and playlists |
| Library | history, Watch later, liked videos, playlists |
| Live | rows of live streams, viewers instead of views |

**Batch 3, accounts, settings and states**

| Frame | What it shows |
|---|---|
| Sign in | the code to enter on another device, and where to enter it |
| Accounts | switching and adding accounts, from the rail's avatar |
| Settings | the settings the main spec decides |
| Settings — Language | the fifteen languages |
| Settings — cast wake-up | the row and what turning it on asks of the TV |
| Settings — link a phone | the code a phone enters once to find Cathode in its cast list (proposed: a Settings row) |
| Update available | the in-app updater's dialog |
| States: Loading | Home while it loads |
| States: Offline, Error | each with its message and what the person can do |
| States: Signed out | Subscriptions and Library when nobody is signed in |
| States: Home, signed out and empty | when the service sends an empty Home to someone not signed in: a line inviting them to sign in, then the popular live streams in rows, so Home is never empty (Andrian: "Live rows and sign-in"); that the engine gives the live feed without an account is checked before it is drawn |
| States: Empty | an empty Watch later |
| States: Long labels | the rail open in German |

## What the system gains

- **Components:** each repeated thing the screens show becomes a component on the Components page, and a row in
  `docs/design-system.md`'s table, before a screen uses it: for example the keyboard (Keys in a layout), a suggestion,
  a channel row with its dot, the last-visit line, a chapter thumbnail, the skip button, a comment, a chat message, the
  channel card, the sign-in code, an account row. Composites hold instances of the small ones, and any new value gets
  its token first.
- **Icons** (Material Symbols Rounded, an outlined and a filled SVG each, as `## Icons` says): `mic` (voice search),
  `keyboard` (Android's keyboard), `language` (the layout key and the Language setting), `comment` (the player's
  comments), `forum` (live chat), `history`, `schedule` (Watch later), `playlist_play`, `person_add` (add account),
  `cast` (the cast wake-up setting), `system_update`, `info` (about), `fast_forward` (skip a segment). That makes 26
  SVG downloads, which need Andrian's OK. Any further icon the screens turn out to need is asked for the same way.

## How the work goes

1. Make the pictures, measure their tones, and add the per-picture modes. Show Andrian the sheet.
2. Batch 1: add the components and icons it needs, draw its frames, send Andrian the frames as images, and apply his
   changes.
3. Batch 2, then batch 3, the same way.
4. Where Andrian's approval changes what the main spec says about a screen, update its "Screens" section.
5. Checks before the pull request: `design.audit` with no high findings on the new pages, `check-tokens.py`,
   `check-names.sh` and `scripts/check.sh` passing. Then one pull request.

## Left to the builder

- Each scene's composition within its row in the table; the pipeline's scripts and how they split.
- The exact list of new components, and the frames' placement on the pages.
- The avatar colours' values, within the design system's contrast rules.

## Calls Claude made, to confirm

- Twelve scenes, their subjects, and the bright and dark extremes; the player's controls over the bright one.
- Several shots of each scene, about thirty pictures, so channels, Live, Search and the chapter strip have enough
  different videos and no picture repeats on a screen.
- The card tone measured from each picture, with a mode per focused picture replacing the six colour modes.
- The player's three menus in batch 1, since their buttons are on the control row.
- Linking a phone shown as a Settings row: the main spec puts casting in but gives it no screen, and any setting it
  does not name needs Andrian's approval in the mockups.
- Avatars as an initial on a colour.
- Three batches in this order, with the pictures shown first.
- The German long-label frame.
- Live shows viewers instead of views.
