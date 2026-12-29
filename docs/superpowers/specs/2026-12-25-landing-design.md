# Cathode's landing page

Brainstormed with Andrian on 2026-12-24 and 25, from six moodboards. Built on his word of 2026-12-25: "quando hai il
design implementalo e fai una PR per il sito".

One page at `andrianleah.github.io/cathode` that says what Cathode is and puts it on somebody's TV. The page is a room at
night, seen from the door: one TV is on, and what it shows lights the walls. Scrolling walks towards it, sits down, plays
a film in Cathode's player, turns the lights off, and comes back to a TV that waits for Cathode.

The mockups are in `design/landing/landing.figcraft` (pages Foundations, Components, Screens, States), at 1440 and 390
wide. What a drawing cannot show, the motion and the light, was tried in a working draft, which the page was then written
from; the draft is not in git.

## Why

- Andrian, before the first release: "prepara una landing page carina, guarda xtra-tv per ispirazione".
- People reach the repository or the release with no idea of what the app looks like. A TV app has to be seen on a TV.
- The install steps need one short address to type with a remote. This page is that address.

## Goals

1. In the first second it says: an app, for watching videos, on a TV.
2. Somebody who likes it knows which file to take and what to do with it, on the TV itself or from a computer.
3. It shows Cathode working. The player on the page is played with, by mouse, finger or keyboard.
4. It holds up on a phone, on a weak computer and in a TV's own browser, where the download happens.

## Not in scope

- Languages other than English. The words are kept so that they can be translated later (see "How it is built").
- A changelog, documentation, a blog, a contact form, a newsletter, visitor statistics.
- A video file. The film is drawn by the page.
- The first release itself, and its key (`RELEASING.md`).

## Anti-goals

- **A copy of his other landings.** Andrian on an earlier one: "una copia venuta male della landing del launcher".
- **A still page:** "molto statica".
- **The service named anywhere,** or anything that looks like its mark. A headline about ads. Invented numbers, quotes or
  awards. Real people, channels or brands on the TV.
- **Decoration:** glows behind things, gradients on text, glass cards, grids of tiles, emoji, numbered labels.
- **A page that needs a good computer** to be read or to give the download.

## Constraints

- **GitHub Pages, from this public repository.** Everything is a plain file under `/cathode/`, so every address is
  relative. Pages keeps files for ten minutes, so a changed file gets a new name.
- **About 2 MB a visit, no large video file.** The draft's whole walk, film included, takes 1.2 MB, 1.4 MB at most.
- **Nothing from other servers:** no fonts, scripts, statistics or cookies from elsewhere, so there is no consent banner.
- **The TV has a thin black border,** always. Andrian: "ricorda che la tv deve avere un minimo di bordo nero".
- **Only true things about Cathode,** and only its approved screens, exported from `design/cathode.figcraft`, never redrawn.
- **The names check** (`scripts/check-names.sh`) covers the page, its file names and its alternative texts.

## Approaches

**The idea.** Six boards were made: Switch on, Up close, Colour bars, Three blades, Press play, The room. Andrian chose
"The room — I design the landing from F, with E's playable player further down". The others are not used.

**How the room is drawn**

1. **Its light computed ahead, put together live by the visitor's graphics card (chosen).** A script models the room and
   renders how each part of the TV lights it. The page mixes those pictures with the colours on the TV, about 60 lines of
   shader and no library. It looks like a photograph, follows any picture on the TV, and the room weighs about 330 KB.
2. **A 3D scene with three.js.** Pages would serve it, but a scene lit in real time looks more like a game than a
   photograph, costs a phone far more, and brings a library of several hundred KB. Andrian asked about it, and on the
   answer: "nah va bene come proponi".
3. **A video of the room.** Heavy, and it cannot follow what the visitor puts on the TV.
4. **Still pictures only.** Light and safe, but nothing answers the hand. It is kept as what weak devices get.

**How the parts hold together**

1. **One room behind the whole page (chosen).** One canvas, one TV, one camera. Each part of the page is a place to stand.
2. **Separate sections,** each with its own picture. Simpler, but the second section would drop the idea of the first,
   and two TVs on one page would each need the graphics card.

**Which file the button gives**

1. **`cathode-armeabi-v7a.apk`, with the 64-bit one beside it (chosen).** It runs on every TV Cathode supports, so the big
   button is never wrong. The line under it sends a Shield Pro to the better file.
2. **Two equal buttons.** Asks a question many people cannot answer.
3. **Guess from the visitor's device.** Most visitors are not on the TV they will install it on.

## The page

The words are in English and final unless Andrian changes them. Sizes, colours and spacing are in the mockups.

### 1. At the door

- **Header:** the mark and "Cathode"; What it does, Play it, Install, Source. On a phone, only Install.
- **"Sit down. Press play."**, on two lines (Andrian, 2026-12-25). It was "The rest of the room can wait.", which had to be
  explained: it never said that there is something to watch.
- "Cathode is a free, open-source app for watching videos on your Android TV, with nothing but the remote."
- **Get Cathode** goes to Install. On a phone the header's Install does that job, and the large button is Sit down.
- **The TV** switches on as Cathode does, a point, a line, a picture, and shows Home. It then goes by itself through five
  invented videos, each colouring the room, until the visitor takes over.
- **Its remote,** bottom right: what is on, **Sit down** (to the player), previous, next, power. With the TV focused, left
  and right change what is on. Power off leaves the room in moonlight.

### 2. What it does

The camera steps closer. Four lines; the chosen one is large with its sentence under it, and the TV shows its screen.

| Line | Sentence | Screen |
|---|---|---|
| Pick up where you left off. | Home brings videos picked for you, and a red line on those you started says how far you got. | Home |
| A red dot means something new. | Your channels stand in one column. The ones with new videos have a dot. | Subscriptions |
| Type it, or say it. | Cathode has its own keyboard, laid out for a remote, and it takes your voice too. | Search |
| One sofa, many accounts. | Each one keeps its own settings. | Accounts |

It moves on every six seconds, a red wave filling meanwhile, until a line is chosen. Up and down move between the lines.

### 3. On the sofa

The TV fills the window and is Cathode's player, playing a silent film of 35 seconds about itself. On a phone the TV stays
at the top, the captions stand under it, and the controls are at the bottom.

| Chapter | Captions |
|---|---|
| The remote | Left. Right. OK. / The remote is all you need. |
| Beside the video | Comments stand beside it. / So do captions, quality and speed. Then: So does the live chat. / And the video never stops. |
| The skip button | Here comes the best part. Then, over a marked part with **Skip**: This is not it. / Viewers marked this part, so you can skip it. Then: There it is. / Cathode can also skip by itself. |
| Lights out | It speaks 15 languages. (said in seven of them, one after the other) Then: And black is black. / Pure black, for OLED screens. |

- **Every control works:** play and pause, previous and next chapter, the seek bar with its chapters and their pictures,
  comments, captions, Skip. They look and move as the app's do.
- **It is the app's lighter player** (Andrian, 2026-12-29; `2026-12-26-lighter-player-design.md` has its values): the title
  in the top corner, the times beside the bar, smaller buttons lower down, the app's black behind them. Where the app has
  the channel, left of play, the page has the chapter's name. While the bar is used the title and the buttons leave.
  Beside the comments the title gives its place to the captions, and on a small TV to "Up next". On a phone nothing
  covers the picture, there is no title, and the chapter's name stands over the bar.
- It starts when the visitor arrives, pauses when they leave, and stays paused if they paused it.
- **At the end:** "Up next", with Put it on your TV (to Install), Read the source code, and Watch this again.
  It stands where the bar's chapters do: at the end those show only while the bar is dragged.

### 4. The lights are out

The TV is off and the moon draws the window on the wall. **"And the rest."**

- It works without signing in.
- Once linked, your phone can cast and wake the TV.
- Captions, quality and speed change while it plays.
- Updates install when you say so.
- All of it is open source, for anyone to read or change. (a link to the repository)

### 5. Put it on your TV

Back at the door. The TV is off, on standby; pointing at a download, or focusing it, wakes it with Cathode's Home.

- **"Put it on your TV."** Free, for Android TV 8 or later.
- **Download APK** gives `releases/latest/download/cathode-armeabi-v7a.apk`.
- "NVIDIA Shield Pro, or another 64-bit TV? Take the 64-bit APK. If it doesn't install, take the first one." gives
  `cathode-arm64-v8a.apk` from the same place. The Shield of 2019 that isn't the Pro has a 32-bit Android.
- 1. "In a browser from the TV's app store, open andrianleah.github.io/cathode and download it." Android TV often comes
  without one. 2. "Open the file. Android asks once to let the browser install apps: allow it."
- "With a computer instead? Install it with adb." goes to the README's Installing.
- **Footer:** "Unofficial. Built on SmartTube's engine.", GPL-3.0, Source.

## The look

- **Colours and type are the app's:** black, red for what plays or is on, white for the focus and never red; Bricolage
  Grotesque for what is said loud, Google Sans Flex for the rest. Text on the wall takes a third of the TV's colour, so it
  belongs to the same light, and keeps at least 4.5 to 1 against what is behind it (3 to 1 for large text). The lowest in
  the mockups is 5.1.
- **Red light beams appear only in the mark.** The room is lit by the TV and the moon, by nothing else.
- **Nothing is smaller than 15 px.**
- **Motion** uses the app's spring, stiffness 380 and damping 0.8. The camera follows the scroll closely, with no waiting
  and no scroll taken over.

## Who gets what

| Visitor | What they get |
|---|---|
| A graphics card | The live room. If it falls behind, the room is drawn coarser, in three steps, and then as below. A screen that shows only 24 or 30 frames a second is not a slow card: it keeps the fine room |
| No graphics card, or saving data | Two still pictures of the room, tinted with the colour of what is on. The film and every control still work |
| Reduced motion | The camera jumps from place to place, the film waits for play, nothing moves on by itself |
| No scripts, or a browser from before autumn 2022 | Black page, all the words, Home and the player as pictures with the TV's border, the downloads |
| Keyboard or remote | Everything in reading order, a white focus ring. The arrow keys scroll the page unless a control that uses them has the focus, and past the last line of What it does they scroll it again |
| A screen reader | Headings for every part, the controls named, the film described in one sentence, no text that is only a picture |
| A TV's browser (960 × 540) | The whole page fits, and Install is two presses away from the top |

Measured on the finished page, on a desktop with an RX 7800 XT: 167 to 170 frames a second in every part, at 1440 × 900
with two pixels to a point and at 1920 × 950. The first walk down had two frames over 16.7 ms in a thousand, 69 ms at
worst. Without the card the draft gave 170 at the door and 23 while the film plays at 1440, 62 at a phone's size. A real
phone and a real TV have not been tried yet.

## How it is built

- **`site/`** holds the page: plain HTML, CSS and JavaScript modules, no library and no framework, one module for each
  thing: the room (`js/room/`), the TV, the player and its film (`js/player/`), the page's parts (`js/layout.js`), and
  `js/main.js`, which joins them.
- **All the words are in `index.html`,** the captions and the names the script needs too, so that a translation is
  another copy of one file.
- **Colours, radii and springs the app has** come from `design/tokens.json`, and a check compares them. The landing's own
  values (the ivory, the room's dark buttons) are in one place in its CSS.
- **Pictures** are made by a script from what the repository has: screens from `design/cathode.figcraft`, videos from
  `design/video-pictures/`. The scripts are in `design/landing/`, the room's (Blender) too; they write into
  `site/assets/`. Everything in the room is modelled by the script; nothing is downloaded.
- **`scripts/build-site.py`** copies `site/` to `build/site/` and puts everything but the page itself in a folder whose
  name carries its content, `assets-<hash>/`. So a visitor never gets an old script with a new page, and the modules find
  each other without being rewritten.
- **A picture for links shared in chats,** 1200 × 630, made from the first part, and the page's icon from the mark.

### Checks

- **`scripts/check-site.py`,** also run by `scripts/check.sh`: no address outside the page's own files except the links,
  every file it names exists and none is left over, the whole folder under 2 MB, and every value marked `token <name>`
  equal to that token. The names check already reads every file.
- **Browser tests** (`site/tests/`) use the page as a visitor would: each part, the player, the downloads, a finger, the
  keyboard, every row of "Who gets what", contrast, and the weight of a visit. They run in the page's own workflow when
  `site/` changes, since the app's checks need no browser.
- **By eye,** before the pull request: the built page beside the mockups, every state, at 1440 and 390.

### Going online

- A workflow, `.github/workflows/pages.yml`, builds, checks and tests the page on a pull request that changes it. On
  `main` it does the same and then puts it online, with GitHub's own actions.
- **The page goes online with the first release, not before,** since until then its downloads lead nowhere. So its pull
  request is merged then, Pages is turned on (source: GitHub Actions) and the repository's website address is set, each
  with Andrian's OK.
- After it is online: the two downloads are tried, and the page is opened on the Shield with Andrian's OK.

## Calls Claude made, to check while reading

- All the words, and the order of the parts.
- The page starts in English only.
- The button gives the 32-bit file, because it runs everywhere.
- The screens on the TV are the approved mockups, not photographs of the app running, which would show real channels.
- On a phone the large button at the top is Sit down, not Get Cathode: nobody installs a TV app on a phone, and Install is
  in the header.
- The page goes online with the first release.
- No visitor statistics.
