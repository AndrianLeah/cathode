# Cathode: an open-source video client designed for Android TV

Approved by Andrian on 2026-12-17 ("Approve it"), after brainstorming it with him the same day.

Cathode is a new, TV-first video app built on SmartTube's engine. SmartTube (yuliskov/SmartTube, MIT) already plays
videos well on TV, but every SmartTube fork's interface looks dated. Cathode keeps SmartTube's engine untouched and
draws everything the user sees itself.

## Why

- Andrian: "voglio tenere il core allineabile con il master facilmente, però allo stesso tempo voglio l'app leggera,
  performante ed esteticamente bella" (keep the core easy to align with upstream; the app light, fast and beautiful).
- Every SmartTube fork looks dated; SmartTube-Material is "un material di mille anni fa".
- How Andrian watches videos on the TV: he discovers videos from Home; he searches for something and watches it; he
  opens Subscriptions to see whether the channels he follows posted something new. He reads comments and live chat but
  never writes. He casts videos from his phone to the TV.

## Goals

1. **Every Android TV 8.0 and later** (minSdk 26), like Xtra TV, not only the Shield. The Shield (SHIELD TV 2019,
   Android 11, 2 GB RAM, draws apps at 1920 × 1080 and upscales to 4K) is the reference device.
2. **Structured like the service's own TV app, drawn in our Material 3 Expressive.** That app (December 2026) is the
   reference for where things are; the look is the Xtra TV family's Material 3 Expressive (Andrian: "l'estetica è ok ma
   preferirei continuare con la nostra versione material 3 expressive").
3. **Simpler and denser than the service's TV app.** Fewer buttons ("twitch ha decisamente una ui meno complessa"), more
   videos on screen (its Home shows two videos fully).
4. **Light.** One APK per ABI of about 15 MB (32-bit ARM) and 17 MB (64-bit ARM). J2V8 alone is 7.4 to 8.7 MB of that
   and is the floor; the rest is where size work goes.
5. **Plays what SmartTube plays,** because it is SmartTube's engine: MediaServiceCore, SABR streaming, J2V8.
6. **Aligning with upstream is mechanical:** move a pointer to a newer SmartTube commit, rebuild the engine, run the
   checks. No upstream file is ever edited.

## Not in the first version

- Shorts (Andrian: "niente shorts").
- The service's Music, Movies & TV, Gaming and Podcasts sections.
- Writing comments or live chat; both are read-only.
- Ask (the service's AI), shopping, Thanks and Join (channel memberships).
- Downloads.
- A phone or tablet interface.
- Most of SmartTube's settings: Cathode shows only the settings this document names, plus what the mockups add with
  Andrian's approval.

## Anti-goals (a failure even if it works)

- A busy or dated interface, or one so large that it shows little.
- Any edit to upstream SmartTube code, or a fork that drifts from it and lags behind its fixes for the service.
- Naming a video service: the code, the docs, the app's name, its labels and its icon name none, and Cathode uses no
  other app's logo, wordmark, typeface or red (Andrian, 2026-12-21). Only the engine's own package and class names,
  inside the bridge, carry one; its modules are published under neutral names.
- A crash or a stall caused by one of the engine's fallback paths (see Cronet under Engine).
- An always-running background process that makes the TV slower (see Casting).

## Constraints

- **Repository:** `AndrianLeah/cathode` on GitHub, a fork of `yuliskov/SmartTube`, local at `F:\Progetti\cathode`.
  `master` and the `yuliskov` remote (push disabled) are upstream's, kept to port from. `main` is Cathode's own history:
  an orphan branch whose first commit is this document. It becomes the default branch on GitHub.
- **Upstream toolchain** (the engine must be built with it): Gradle 7.5, AGP 7.4.2, JDK 17 (installed at
  `F:\Android\jdk-17`), SDK platform 34, build-tools 30.0.3, Groovy scripts.
- **Cathode toolchain:** Gradle 9.9.4, AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00, JDK 21, compileSdk 37.1,
  targetSdk 37, minSdk 26. Kotlin, Compose for TV, Hilt.
- **Method,** as for Xtra TV: this spec, then plans (`docs/superpowers/plans/`), each on a branch merged by pull
  request, with one review at the end (Andrian's rule for this project). Mockups go in FigCraft
  (`design/cathode.figcraft`, through Git LFS) and are approved by Andrian before any UI code. Nothing is pushed, merged
  or published without his OK.
- **Installs next to SmartTube.** Andrian keeps SmartTube on the Shield, so Cathode's package, content-provider
  authorities and account types must not clash with it. leanbackassistant (pulled in by the engine) declares a search
  provider with the authority `org.smarttube`; Cathode removes it or overrides it.
- **Devices:** daily work on the emulator `Cathode_API30` (Android 11 TV image). The Shield (192.168.1.142:5555) only
  with Andrian's OK in chat, and only when nobody is using the TV.
- **No app screenshots in the repository** except the README's WebP images. The reference captures of the service's TV
  app stay in `.superpowers/tv-reference/`, git-ignored.

## Approaches

Three ways of building it were weighed; Andrian picked the first ("Prebuilt engine block").

1. **Prebuilt engine block (chosen).** SmartTube is a git submodule pinned to an upstream commit. A script builds its
   engine (MediaServiceCore, SharedModules, the SABR ExoPlayer fork, `common`) with upstream's own toolchain into
   prebuilt libraries. Cathode is its own modern build and uses them through one bridge module. Aligning = move the
   pointer, rebuild, test. Accepted cost: the player is upstream's ExoPlayer 2.10.6 fork with SABR, not Media3.
2. **MediaServiceCore only, on Media3.** A cleaner player stack, but SABR (about 17,000 lines in the ExoPlayer fork) and
   every player fix upstream makes would have to be ported by hand. Turned down: alignment stops being mechanical.
3. **Restyle SmartTube in place** (its `smarttubetv` Leanback module, or a new module inside its build). Turned down:
   upstream moves fast (490 commits in six months, 122 touching `smarttubetv`), so merges conflict, and its 2023
   toolchain cannot use current Compose.

Also turned down earlier: forking one of SmartTube's forks (their interfaces get thrown away and they lag on the
service's changes), and writing our own layer for the service (keeping up with it is yuliskov's full-time job).

A throwaway spike (2026-12-17) proved approach 1: the engine published to a local Maven repository with upstream's
toolchain in 2.5 minutes, and a bare Compose app on the published engine played a video through SmartTube's
`PlaybackPresenter` with SABR on `Cathode_API30`, in a debug build and in a shrunk release build.

## Engine

### The engine block

- SmartTube is a git submodule of `main`, pinned to a commit of upstream `master`.
- A Gradle init script, run with upstream's toolchain, publishes `:common` and the 20 library modules it depends on to a
  Maven repository, without touching upstream files. The spike's script
  (`.superpowers/spike-engine/publish-engine.gradle`) is the starting point: group `cathode.engine`, one publication per
  Android library module, the `stbeta` flavour where a module has flavours.
- The block must carry upstream's forced versions. Upstream's root `build.gradle` forces them with
  `resolutionStrategy.force` (OkHttp 3.12.13, the Kotlin stdlib, coroutines 1.7.3, androidx core 1.9.0 and others), and
  the published POMs do not. In the spike, okhttp-brotli lifted OkHttp to 4.1.0 and playback crashed on API 30
  (OkHttp 4.1's own Android 11 bug, "Expected Android API level 21+"; later 4.x fixed it). Since 2026-12-21 a
  security floor in the version catalog replaces a pin that holds a library below an advisory's fix (OkHttp's).
- `common` declares its engine modules as runtime-only, so the bridge declares the ones it compiles against
  (`mediaserviceinterfaces`, `exoplayer-library-core` in the spike).
- Fixes the spike needed, all in Cathode's build: exclude `com.android.support` and `com.52inc` (slidableactivity, a
  phone gesture library, pulls the old support library); exclude `org.chromium.net` (Cronet's duplicate namespaces are
  refused by AGP 9) and pin the OkHttp data source; `tools:replace="android:label"` (leanbackassistant's manifest).
  leanbackassistant also drags Leanback 1.0.0 in.

### The bridge

- The only Cathode module that sees engine types. Everything above it sees Kotlin types and flows.
- It turns the engine's RxJava 2 services into coroutines and flows, and implements the engine's view interfaces (such
  as `BrowseView` and `PlaybackView`) for Compose screens, registering them with `ViewManager`.
- The player follows the seam the spike used: `PlaybackView` = PlayerEngine (43 methods, delegated to `common`'s
  `ExoPlayerController`) + PlayerUI (28 methods, what the screen shows, drawn by Cathode) + PlayerManager (9).
  Order matters: the controller exists before `setView` (the spike crashed otherwise).

### JavaScript

J2V8 stays (Andrian: "Keep J2V8"). MediaServiceCore runs the service's JavaScript challenges (nsig, signatures, the
PoToken fallback) with it; the WebView is used only for the anti-bot token and is missing or broken on some TV boxes.

### Cronet

SmartTube's `ErrorFixerController` rotates the data source on playback errors, and its rotation includes Cronet
(`Utils.skipCronet()` is true only for the `strtarmenia` flavour). Cathode ships without Cronet. Requirement: a rotation
must never pick Cronet, crash or stall; it must land on OkHttp or the default source. How is left to the builder, with
no upstream edit (for example: prove that `ExoMediaSourceFactory` falls back when `CronetManager.getEngine()` is null
with Cronet absent, or publish the engine with a flavour where `skipCronet()` is true if that flavour is otherwise
harmless, or ship Cronet with a manifest fix). Verified on a device by forcing the rotation.

### Shrinking

R8 on, with keep rules for every engine package and for what the engine reaches by reflection. The spike's list:
`com.liskovsoft.**`, `com.google.android.exoplayer2.**`, `com.eclipsesource.v8.**`, WorkManager and Room, Retrofit
(with the `Signature` attribute), Gson and its `TypeToken`, OkHttp, RxJava. A shrunk release build is what gets tested.

## The look

- **Design system:** Material 3 Expressive with Xtra TV's token schema and Cathode's own values: every token is in
  `docs/design-system.md`, whose "The look" has the rules, and `2026-12-21-design-system-design.md` says why. Pure
  black, for OLED, and nothing at rest has a container. What has the focus turns white with black text; a focused video
  card grows, its neighbours make room, and it takes a soft tone from its own picture. Red (#E11937) is what is
  happening (progress, LIVE, a new video) or a page's main action, a deep red (#93001F) is what is chosen or on, and
  neither is ever the focus. What is chosen is also squarer. Bricolage Grotesque for display and headlines, Google
  Sans Flex for the rest; a wave says how far you have watched (still, not moving); the main action is larger. Menus
  and panels are not slabs over the page: beside a video, the video steps aside (Andrian: "va bene A").
- **Light** (the beams) belongs to the icon, the splash and the opening only; screens are solid surfaces.
- **Brand:** the name Cathode comes from the cathode-ray tube that drew the picture on old TVs. The icon is three red
  beams on black that cross; the play triangle is where they cross, brighter where they overlap; the beams reach the
  tile's edges, as in Xtra TV's two-beam mark. The opening is those beams across the whole screen, as light, with the
  play where they cross and the name beside it: a still picture while Cathode starts, which Android shows at once; then
  the play opens onto the first page, once that has what it shows (since 2027-01-01; before, an old TV switching on,
  which moved while the app was still starting, and stuttered). Package `io.github.andrianleah.cathode`.

## Screens

Sizes are given at 1920 × 1080 (the Shield's drawing size); they scale with density. Each screen is drawn in
`design/cathode.figcraft` before its code. Andrian approved them all, in three batches, on 2026-12-21 and 2026-12-22
("Approve them", each time); where a drawing and this text differ, the approved drawing wins.

### Side rail

A column of icons on the left that opens into labels when it takes the focus, as in the service's TV app. From top: the
account's avatar (it opens Accounts), Search, Home, Subscriptions, Live, Library, Settings. While Accounts is open the
avatar is a rounded square in a thin deep red frame (Andrian: "Squarer, red frame"); signed out, an "add person" icon
stands in its place and opens Sign in. Open, the rail says the account's name beside the avatar, or "Sign in".

Live is the service's own Live page, popular live streams in rows like Home (the engine's live feed, `FEtopics_live`),
as its TV app has it (Andrian's choice).

### Home

- Rows, as in the service's TV app, each with a title ("Recommended", and so on, as the engine gives them).
- **Default density:** three cards per row plus the edge of a fourth; cards 496 px wide (about 70% of the TV app's),
  titles 15sp on up to two lines, then the channel, then views and age. The card with the focus is larger (584 px)
  and the ones after it move aside. On screen: the row you are on and the pictures of the next.
- **"Compact cards" setting:** four cards per row plus an edge; cards 380 px, titles 14sp. About two rows, since a card's
  text is three lines. The card with the focus is 460 px and its two nearest neighbours narrow, so the row keeps its
  width. It holds wherever videos stand in rows: Home, Live, Search, a channel's page, a playlist's, and Up next (since
  2026-12-26: Andrian first had it change Home only). The grids beside a column (Subscriptions, Library) always have
  these cards.
- No search bar at the top: search is the first item of the rail.
- Card badges as the engine gives them (duration, live, 4K, new).
- Shorts are hidden in every feed, not only on Home.
- **Signed out,** when the service sends an empty Home: a line that invites to sign in with its button, then popular
  live streams in rows from the engine's live feed, which works without an account (checked on the emulator), so
  Home is never empty (Andrian: "Live rows and sign-in"). The line stands over the first row, Up from it. An account
  whose sign-in the service no longer takes gets it too, over what Home shows then.

### Search

Its own keyboard, as in the service's TV app, not the system keyboard: a layout for the app's language (Latin with its
accented letters, Cyrillic), a key that switches layout, and a key that opens Android's keyboard for Japanese, Korean
and Chinese, which need an input method. A voice button using the system's speech recogniser, also opened by the
remote's microphone button; suggestions beside the keyboard while typing, with the results already under it; results in
the same cards as Home. What you search for is the page's headline, very large; there is no search box.

- **Typing and searching are not the same.** While you type, suggestions and results are asked without your account and
  written nowhere. Going down to those results keeps them, and writes the words into the past searches of this TV. A
  suggestion, your voice, or Enter on Android's keyboard is a search of your account's, as in the service's own app, and
  joins its search history.
- **Suggestions,** four at most: past searches that begin with your words, two at most, then the service's; with nothing
  typed, your last four. Each account has its own on this TV, and can take one off it.
- **Letters:** the keyboard opens on those of Cathode's language: Latin, Russian or Ukrainian. Digits, signs and the
  accents of eight languages take the letters' place. A real keyboard plugged into the TV types too, and
  its Enter searches.
- **Voice** is the TV's own recogniser, asked in Cathode's language. The words show as you say them; OK, or ten seconds with no new one, ends it. On a
  TV without one there is no voice key.
- **Channels and playlists** stand among the videos, where the service puts them. A channel is its picture, large and in
  a shape of its own, always the same: one of five of Material's (Andrian chose it over round pictures and over one
  shape for all: "B, una per canale"); small avatars stay round.
- Search stays as you left it, words, results and card, also when Android has stopped Cathode meanwhile.

### Subscriptions

- A column of channels on the left (All, then the channels with new videos, marked by a dot, then the others by name), the
  videos on the right. The dot goes once you have seen the channel's videos.
- Newest first, not the service's "Most relevant", with a heading where the last visit stopped ("Your last visit, 2
  days ago"). The service gives no dates, so the heading stands before the first video, streams aside, that was there
  last time. Coming back within half an hour is the same visit; with nothing new there is no heading.
- A list's videos are asked for once the focus has rested on it for 300 ms; until then the ones before stay. Left from the
  videos goes back to the list, Back too, then to Home.

### Player

- Title, channel, views and age at the top left when the controls show. A seek bar with the chapters as segments,
  what is loaded, the marked parts in colour (below) and the time on both sides.
- **Control row** (Andrian marked it on a screenshot of the service's TV app): on the left the channel's avatar,
  Description, Subscribe; in the centre previous, play/pause (larger), next; on the right like, dislike, comments, save
  (Watch later and playlists), then captions and settings (quality, speed, audio track). On a live stream the button
  for comments opens the live chat instead. Not there: Ask, shopping, Thanks, Join. Subscribe, like, dislike and save
  are there only for somebody signed in; each shows at once, OK on one that is on takes it back, and what does not reach
  the service goes back to what it was. The bookmark is filled while the video is in one of your playlists; new playlists
  are not made here. For a video without comments their button is dim.
- Down from the controls brings up "Up next": the controls step away and the videos that follow stand in one row over
  the video. Right or Left with the controls hidden seeks, with a strip of chapter thumbnails, the one you are in
  larger, and the time under the seek bar's handle. A video without chapters shows one picture of the moment, over the
  handle, 320 × 180: the service gives 160 × 90, and larger showed its pixels (Andrian: "tutte pixellate", then "A").
- Settings, captions and Save to do not open a menu over the video: the video steps aside and keeps playing, and the
  options stand on black beside it (Andrian: "va bene A").
- SponsorBlock: on by default, with SmartTube's default categories; each segment shows a skip button, or is skipped by
  itself if you chose so for its kind (see Settings). The seek bar colours them (Andrian chose three colours, by what the part is: promotion, intro or
  outro, not music), and seeking into one says its name.
- Player behaviour this document does not mention follows SmartTube's defaults.

### Side panels: comments, description, live chat

- One pattern for all three, the player's settings': the video steps aside to the left and keeps playing, and the text
  stands on black beside it, 360 dp wide, with no panel or cards behind it. Back returns to the button that opened it.
  Play and pause work meanwhile, and leave it open.
- **The next video waits while something is open beside this one,** settings and captions too, and starts when you close
  it. If you go to another video yourself, what was said of the one before closes; settings and captions stay.
- What has not come yet, did not come or is not there says so in the same place, with "Try again" where that may help.
- **Comments:** read-only, so there is no "Comment as" field and the focus starts on the first comment. The comment you
  are on is larger and whole, with its likes and its replies; the others show three lines at most. OK shows the
  replies in the comments' place, and Back returns to them. No count at the top: the engine does not give one. They are
  the service's top ones, twenty at a time; one longer than the pane scrolls to its end before the next. Opened again for
  the same video they are as you left them.
- **Description:** likes, views and date; the channel (opens the channel card); the description text, which Down scrolls.
  The service sends sentences: the figure or the date is found in them by the rules of Cathode's language and shows large,
  over Cathode's own word; where none can be told apart the sentence shows whole, small. Links and times in the text are
  only text.
- **Live chat** for live streams: read-only, scrolling as messages arrive. The engine has them in lots; they come in one by
  one, four a second at most, and when more are waiting the oldest are skipped. Left out, as in SmartTube: who is named
  after a website, and a message of custom pictures alone, which the engine does not give. It is asked for only while
  it shows; when the service does not answer, again after five seconds.

### Channel

- The channel card (from the player's avatar or the description): avatar, name, subscribers, Go to channel, Subscribe.
  It stands beside the video, as the side panels do. No handle: the engine does not give one. Go to channel closes the
  player; Back on the channel's page leads to where the video was opened from.
- The channel page: avatar, name and subscribers, Subscribe, then the service's rows in its order, without Shorts and
  posts: what is live, videos, past streams, playlists, other channels. A playlist opens a page of its own. No
  video plays in its background, as one does in the service's TV app: moving things cost the Shield CPU, as Xtra TV
  measured.

### Library

Watch history, Watch later, liked videos and playlists: a column of lists, with the videos of the one you are on in a
grid beside it, as in Subscriptions. A video opened from a playlist goes on with the next one of it. What you do in the
player (watch, like, subscribe) shows in the lists when you come back to them.

### Sign in and accounts

- Sign in with a code, the way the service does it on TVs (the engine's `SignInService`): a page with three steps, the
  code very large, and a QR code beside them that opens the address. The address is the one the service sends with the
  code, shown as it comes and written nowhere in Cathode. Signing in is optional: Home, Search and the player work
  without an account; Subscriptions and Library say what signing in would show there.
- Several accounts. Cathode opens straight into the last account used, with no "Who's watching" screen; the avatar at
  the top of the rail opens **Accounts**, a page with each account's avatar and name and a place to add one. The one
  you are on also shows its address, and "Remove" under it, which asks first and deletes only the sign-in on this TV.
- Changing account starts every page again: nothing of the one before shows afterwards.
- The sign-ins stay on the TV, in the app's private storage, where the engine keeps them. Android's backup, which would
  copy them to the owner's cloud, is off.
- Accounts take Material 3 Expressive's moving shapes (Andrian: "per la selezione dell'account usa anche le forme di
  M3E che si muovono no?"): a circle at rest, a rounded square for the one in use, and for the one you are on a
  nine-sided cookie that grows and turns as the focus arrives. After OK it keeps turning until Home shows.

### Settings

One page of eight rows, with what the one you are on does beside it (Compact cards shows a small Home).

What is set belongs to the account in use (Andrian: "settings belong to an account"), or to the TV with nobody signed
in. An account that has set nothing yet starts from what was in use as it came. Link a phone, Wake up for a cast and
Updates are always the TV's, whoever is signed in. In order:

- **Accounts** opens the page above.
- **Language** (see Languages).
- **Compact cards.**
- **Skip automatically** opens a page with a switch for each of the seven kinds of part that viewers mark: sponsors,
  self-promotion, reminders to subscribe, intros, outros, recaps, parts without music (Andrian: "automatic skipping
  should allow to set each kind", in "un sottomenu"). All are off at first; one that is off keeps its button. A part is
  skipped when the video plays into it from its start, once until the player is left: go back to it, or land in the
  middle of it, and it plays with its button. A part under 5 s is skipped too, but has no button and no colour. Parts that overlap, or follow within 3 s, are one jump. One that runs
  to the end ends the video. Nothing is skipped while you aim on the seek bar or the video is paused. "Skipped" and the
  kind stand for 3 s where the button would be.
- **Link a phone:** the code a phone enters once to cast from any network (see Casting). OK asks for one: three steps
  say where to enter it, and the row keeps the focus until the code is there. Then "Done" has it, for whoever has
  entered the code; the pane says so by itself when the phone comes. When no code comes it says so, with "Try again".
  Once a phone is linked the row says "Linked", and OK gives a code for another, with "Unlink all phones" beside "Done".
- **Wake up for a cast:** a switch, off at first (see Casting). With no phone linked the pane says to link one first,
  and OK goes to that row. Without Android's permission it says what to allow before it opens the TV's own settings, and
  "Not now" leaves it off. While it is on it says that a small notification stays. A TV that has no such setting is
  told so, and OK does nothing there.
- **Updates:** the version installed. Cathode looks for a newer one once a day, and OK looks at once; the pane says that
  it is looking, that Cathode is up to date, or that there was no answer. When one is ready, a question over the page
  says what changes and offers "Update now" and "Later". After "Update now" it shows how much has been downloaded, with
  "Cancel"; leads to the TV's settings when Android has to allow Cathode to install; and, when the update did not work,
  says that Cathode is as it was, with "Try again".
- **About:** the pane says the version, the licence and the projects Cathode is built on, with the credit that
  SponsorBlock's data asks for; `docs/technical.md` lists every project with its licence.

Anything else needs Andrian's approval in the mockups.

### Questions, waiting and errors

- A question stands on black at the page's left; the page fades into the scrim at its right. It is not a dialog box.
- While a page loads, only the loading indicator's shape moves: no grey boxes. Where only a line of text is on its way,
  a small one stands before words that say so.
- Offline and after an error, the page says so in a line, with one thing to do.
- An empty list says what goes there.

## Languages

As in Xtra TV (Andrian: "Many, like Xtra TV"; Xtra TV's `2026-12-15-languages-design.md`):

- 15 languages: English, Italian, Spanish, Portuguese (Brazil), French, German, Dutch, Polish, Turkish, Russian,
  Ukrainian, Japanese, Korean, Chinese (simplified), Chinese (traditional). English is the base (`values/`).
- The device's language by default; English when the device's is none of these. Settings → Language overrides it and
  applies at once, without a restart or a flash (Android's per-app language needs Android 13; the Shield has 11).
- A dubbed video is heard in Cathode's language too, until an audio track is chosen in the player.
- Not now: Arabic and other right-to-left languages; with such a device the app is in English, left to right.
- The service's own texts (titles, descriptions, comments, chat) come as it sends them. The engine asks for them in the
  app's language, and for the TV's region: that one decides what Home and Live offer, not their words, and English or
  Spanish name none (Claude's call).
- Claude translates; no native speaker checks the texts.

## Casting

- Casting from the phone (the service's "Link with TV code", the engine's Lounge service) is in: a phone linked once
  finds Cathode in its cast list.
- Upstream's DIAL server (Cathode appearing in any phone's cast list on the same network without a code; off by default
  upstream, `RemoteControlData`) is not in the first version: it adds a network server to the always-running service.
- **A phone is linked** when it connects, or when "Done" is pressed under its code: some phones only keep the TV, and
  connect with the first cast. "Unlink all phones" forgets them all, and each needs a new code.
- **This TV listens** while a code shows and, once a phone is linked, while Cathode is open. While the TV shows
  something else it listens only with "Wake up for a cast" on and allowed: the casting service runs only then.
- A cast wakes Cathode up when it is closed (Andrian: "Wake it up"). As SmartTube does it: a foreground service started
  at boot (`RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, a permanent notification) and, on Android 10
  and later, the "Display over other apps" permission (`SYSTEM_ALERT_WINDOW`, asked through
  `ACTION_MANAGE_OVERLAY_PERMISSION`), which the user grants once.
- That always-running service stays lean: no UI and no player loaded until a cast arrives. Its memory is measured on the
  Shield.
- Without the permission, or on TVs without that settings screen, casts work only while Cathode is open. Andrian accepts
  that ("va bene anche quando l'app è aperta").

## Releases

Two APKs per release, arm64-v8a and armeabi-v7a; the 32-bit one also runs on 64-bit TVs. Published on GitHub Releases of
`AndrianLeah/cathode`; an in-app updater offers new versions and picks the APK for the TV's ABI. Cathode never uses
SmartTube's update addresses.

## How the interface is built

- **Modules:** one per page, over shared core modules; `AGENTS.md` lists them and says how a page is added.
- **Navigation:** one activity. The rail stands beside a Navigation Compose host with typed routes. Each section keeps
  its place while you are in another. Back closes the rail, then leaves a section for Home; on Home it goes to the first
  card, then leaves the app. The player is a screen of its own over it.
- **Dependency injection:** Hilt. Features ask for `:core:model`'s interfaces, which `:app` binds to the bridge, and
  give the shell their entry through a set.
- **A page's data** lives in its `ViewModel` and stays for an hour; then it loads again when the page shows.

## Checks

- **Engine alignment:** a script moves the pointer, publishes the engine and builds Cathode; then a smoke check on the
  emulator: Home shows with the focus on a video, a video plays with SABR, a signed-in feed loads.
- **Minimum version:** an Android 8.0 TV emulator runs a shrunk release build (to be created; `Cathode_API30` is Android
  11).
- **On the Shield** (with Andrian's OK): playback, focus moving and rows scrolling without visible stutter, the casting
  service's memory, size of the installed app.

## Calls Claude made, to confirm

What the screens show (the rail's items, Subscriptions' order, the player's controls and side panels, Search's keyboard,
the channel page, Library's contents) was approved with the mockups. Still to confirm:

- Two APKs per release, GitHub Releases and an in-app updater.
- Cathode copies Xtra TV's design system as its starting point; the two apps do not share a library.
- Shorts hidden in every feed; SmartTube's default SponsorBlock categories; SmartTube's defaults for unmentioned player
  behaviour; signing in optional.
- No DIAL in the first version.

## Left to the builder

- Where the engine repository lives (built locally, in CI, or both) and how its version is named.
- How Cathode carries upstream's forced versions.
- Which way the Cronet requirement is met.
- The exact keep rules, and the checks that catch a missing one.
- The order of the plans, as long as each ends in something that runs.
