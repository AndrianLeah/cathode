# Cathode

- **The engine is never edited:** nothing under `engine/smarttube` changes (`git -C engine/smarttube status --porcelain`
  stays empty). To align with upstream, run `scripts/align-engine.sh <commit>`, read its result, then commit the new
  pointer.
- **Build the engine first:** `scripts/build-engine.sh` (SmartTube's Gradle 7.5 with JDK 17 at `F:/Android/jdk-17`)
  writes `engine/repo/`; Cathode's Gradle build (JDK 21) fails without it.
- **Only the bridge sees the engine:** `:core:engine` is the one module that compiles against engine types; its public
  API names none of them.
- **A permission `:core:engine`'s manifest removes** (`tools:node="remove"`) is removed from every library's manifest,
  ours too: ask for it in the app's own, as casting does.
- **Tests first;** a Kotlin warning fails the build. The scripts' tests: `scripts/tests/run.sh`.
- **Every call links:** the engine was compiled against older libraries than some it gets, so
  `:app:checkReleaseLinkage` (in `scripts/check.sh`) fails when code on the release classpath calls a class, method or
  field that its resolved libraries lack. Fix the versions; only a call that can never run goes in
  `gradle/linkage-allowed.txt`, under a comment that says why.
- **Each piece of logic in one place:** shell helpers live in `scripts/lib.sh`, and `scripts/check.sh` is the one list
  of checks, run both locally and by CI.
- **A list never goes through a here-string** (`<<<`): one of about 64 KB, as the list of the repository's files is,
  stops Git Bash for good. `lines_into` of `scripts/lib.sh` reads it into an array.
- **Between commits `scripts/check.sh --quick`** (the tests and every check but the release build's); the whole
  `scripts/check.sh` before a push.
- **Modules:**
  - `:app`: the one activity, the shell (the rail and the page beside it), Hilt's bindings, the smoke run, and the
    service that keeps Cathode running while a cast is to open it (`CastingService`).
  - `:feature:home`, `:feature:live`, `:feature:subscriptions`, `:feature:library`, `:feature:account` (Sign in and
    Accounts), `:feature:search` (its keyboard, voice, results), `:feature:channel` (a channel's page and a playlist's),
    `:feature:settings` (what each account sets, casting from a phone, updates and About): the pages, one module each, on
    core modules only, never on another feature.
  - `:feature:update`: the question about a newer version. It has no page: it stands over whichever shows.
  - `:feature:report`: what a phone reads after a crash, a code with the report in it. It stands before the whole app
    (`BeforeAll`, in `:app`'s activity) at the start after one, and is a page that Settings leads to.
  - `:feature:player`: the player's screen, over any `Player` of `:core:model`, with what stands beside the video: a
    `Pane` for each `Showing` that is beside it. It has no `FeatureEntry`: no page navigates to it, the engine opens it
    in `:app`'s `PlaybackActivity`.
  - `:core:feed`: cards in rows (`FeedPage`), or in a grid beside the column of an account's lists (`ListsPage`): how
    they load, wait, fail and move with the focus. A page that needs somebody signed in stands in `WithAccount`.
  - `:core:navigation`: what a feature gives the shell (`FeatureEntry`) and the routes features share. A page that
    covers the rail too says so with `TakeFullScreen`. From the player, another activity, the shell is asked for the page
    of a channel with a `ChannelCall`; a page that leads to Accounts, as Settings does, asks with an `AccountsCall`.
    What a feature has to ask over every page, the rail too, is its `FeatureEntry.Over`, in `StandsOver`: nothing below
    gets a key or the focus meanwhile, and what had the focus has it again after. What comes by itself waits for a `Quiet`
    moment, two seconds after the last key and never under the player; a page that is read or spoken to without a key says
    `Undisturbed`.
  - `:core:designsystem`: tokens, generated from `design/tokens.json`, and components.
  - `:core:model`: the types and interfaces all of them speak, without Android. What stands in a row is a `Card`: a
    `Video`, a `Channel` or a `Playlist`; `NavController.open(card)` of `:core:navigation` leads to each.
  - `:core:engine`: the bridge.
  - `:core:report`: how the last run ended, made into a report and packed into a link; it sees neither the engine nor a
    page. `Catcher` is there before anything else of the app, so it needs nothing that can fail.
  - `:core:update`: newer versions of Cathode from its own GitHub releases; it sees neither the engine nor a page.
  - `:core:testing`: the remote, the screen and the sample videos of the tests.
- **A new page** is a new `:feature:` module (plugin `cathode.android.feature`) with a Hilt module that gives its
  `FeatureEntry` `@IntoSet`; the rail and the navigation take it from there. `:app` only names it in its dependencies.
- **Cathode's language is not always the TV's:** `WithLanguage` stands around all that shows, so texts and numbers come from
  `stringResource`, `LocalResources` and `LocalConfiguration`, never from a context's own resources, which speak the TV's.
- **A text is written fifteen times:** in English and in the 14 other languages (`values-*/strings.xml`), in the same
  change. `TranslationsTest` finds what is missing, said in two ways, or in quotes that are not the language's; a page's
  `LanguagesTest` finds, with `TvRule.assertFits`, what is cut where it stands. A longer word gives way to a shorter one,
  never to an ellipsis.
- **What is set belongs to the account in use** (`KeptSettings` behind `Settings` of `:core:model`): it is known at once,
  and another account's is in place before anybody hears of the account.
- **A layer never reads a `derivedStateOf`** (a `graphicsLayer` block): why is in `RowsState.look`.
- **A layer never divides by its own size:** its block may be read before what it draws is measured, when `size` is 0, as for
  a card a row makes out of another (issue 25), and a TV with Android 9 closes the app for a scale that is no number. Divide
  by the size it is laid out at (`Modifier.growing`). `scripts/check-layers.sh` looks for it; a test shows it with
  `TvRule.showMadeOutOf`, on Android 9 alone.
- **What can take the focus never stands around what can:** Compose would spend Back on moving the focus out to it, and
  the page would not hear of it. A group (`focusGroup`) may. Tests press Back with `TvRule.back()`, the remote's own key.
- **Of two that use Back, the one that came last has it,** also when it is on a page under the other: what stands over the
  pages takes it before all of them with `BackBeforeAll`, as a `Question` and the open rail do, not with a `BackHandler`.
- **No stutter on the Shield:** `scripts/smoothness.sh <apk>` moves through a page, with `--settings` through the
  settings, with `--player` over a video that plays and what is beside it, with `--lists` through an account's channels,
  with `--search` through Search and a channel's page or with `--chat <video id>` before the live chat of a stream, any of
  them with compact cards after `--compact`, and says how long each frame took; run it for every change to what these
  draw. A page keeps to it by drawing again only what a step changes (each card has its own `CardLook`), by
  composing nothing that does not show yet, and by being few nodes to an accessibility service: the Shield has one on for
  the remote's keys, and Android goes through every node many times a second. Over a video, where nothing moves until a
  key is pressed, what the first key brings is made ahead, out of sight (`Fading`'s `ahead`), and drawn once, too faint
  to be seen.
- **The scripts change nothing that is set:** they find things by their English words, so they start Cathode with
  `launch_cathode` (`scripts/lib.sh`), which has it speak English until it closes, its cards compact or not
  (`KeptSettings.tryOut`). So started it never looks for a newer version by itself: its question would get their keys.
- **Each kind of drawing once as the app starts:** the first time an app draws a kind of shape, picture or word Android
  gets a program for it ready, for up to 0.16 s, and what it keeps from one start to the next is little. So `DrawnAhead`
  draws one of each under the black, and opens the fonts of other alphabets; a page that draws what it does not have yet
  adds it there.
- **The opening moves only over a page that is there:** while Cathode starts it is a still picture, the same in the window
  Android shows, in the app's own window until the opening has drawn itself (black there flashes between the two, as
  while the report of a crash is looked for) and in the opening's first frames; what moves while the app starts stutters.
  It comes whenever Android has shown that window, so also over pages Android makes again in a new process
  (`showsOpening`). It leaves once the first page says that it shows, which is also how Android hears that Cathode has
  started: every page does as soon as it is there (`page<Route>`), and one that loads what it shows, as a feed or an
  account's lists, once it has it (`ReportDrawnWhen`); and once the frames are drawn in time (`UnderOpening`). What only
  comes as it moves is drawn once before, unseen, and nothing in it is a vector that changes. All of it that is drawn,
  here and on the landing page's TV, is written by `design/opening/light.py`: change a picture or a number there.
- **What fades is `faded`**, never a layer's own `alpha`: for that Android draws it on a picture apart first, at each
  frame. For the same reason a page (`page<Route>` of `:core:navigation`, never `composable`) comes out of the black, and
  does not fade into the one before.
- **What is many comes little by little:** a list that fills the screen, or a row of cards, composes a few with each frame
  (`Turns`); a held key goes through rows ten a second (`HeldKey`), and what it runs past gets neither tone nor larger
  words (`passedBy`); a row it runs past asks for no more cards, while one it runs along does, as a grid does, or it would
  end under the key; pictures are read one at a time, into the app's own memory (`pictureLoader`).
- **The letters of what comes are found before it is drawn:** for one that has not shown yet Android reads the font's file,
  and the page waits. So `WordsAhead` measures the cards' words on another thread, as soon as the videos are known.
- **A list keeps as much ready behind as ahead** (`ROWS_READY`): why is there. In a test it makes nothing ahead, unless
  the test asks for it with `TvRule.makeAhead()`.
- **One shape, one node:** with an accessibility service on, Compose goes through the whole page again whenever a layer
  that clips gets another `Shape`, so one that changes as it moves is one object (`GrowingCorners`); and what takes the
  focus is a single node that says it all (`saysAll`). What does not show, or is run past, is not read (`readAloud`), nor
  is a page of cards while it moves (`readAloudAtRest`): there Compose would do so in each frame that scrolls. With a
  screen reader on it is (`rememberScreenReader`).
- **What changes with each step is read as far in as it can be:** what reads it is made again with everything in it, as a
  row was with all its cards, or the whole app as the rail opened. A test counts it (`TvRule.composed`). Nor is a text or
  an icon read from the app's file in a frame that moves (`CountedResources`): the TV may have to wait for the disk.
- **A step waits for no other program:** Compose has Android's window manager bring into view what takes the focus, and the
  app stands still until it answers. The shell does without (`showsTheFocus`), so a page shows by itself what has the
  focus; `am trace-ipc` lists such calls on an emulator.
- **No large `Path` that changes from frame to frame:** Android paints one on the processor, as many pixels as it covers,
  and sends them to the graphics each time; on the Shield that cost up to 0.1 s. Draw rectangles, round ones and lines
  (`RoundCorners` in the player's `Stage`); a path is for what is small, or stays as it is.
- **Installing takes the profile along** (`install_apk` in `scripts/lib.sh`): `app/src/main/baseline-prof.txt` says what
  Android compiles as it installs the app. After a plain `adb install` all of it is interpreted, and stutters.
- **Our resources' names are ours alone:** `scripts/check-resources.py` fails on one the engine has too, since the
  engine's could show in its place; one that is there to replace the engine's says so (`tools:override`).
- **Pictures:** a page's test draws it with the drawing's own videos (`HomePictureTest`) into the module's
  `build/pictures/`; `scripts/compare-pictures.py` sets those beside the drawings, exported from
  `design/cathode.figcraft`, for you to look at.
- **Devices:** the emulator `Cathode_API30` only, started on port 5580 (`emulator-5580`); `Cathode_API26` on 5582 for
  Android 8. Never `XtraTV_API30` or `ShieldLauncherTV`. The Shield (192.168.1.142:5555) only with Andrian's OK in chat.
- **A real account stays on its device:** no code, token, name, address or title of a video of one goes in a log, a commit
  or a message; a failed sign-in logs the error's class only, since the engine's text has the code in it. Who signs in
  types it themself. Tests use `maya@example.com`, `service.example/activate` and `KVQ-TMB-RWX`.
- **What people write goes in no log:** no comment, message of a chat or description, nor who wrote it, nor the name of a
  playlist. An error there logs its class only, and the smoke run says only how much there is.
- **A report says nothing of whoever watches:** an error's own message can hold a title, an address or a token, so only its
  class and its lines go in, with the few sentences Android writes about code alone (`Sentences.kt`, each in its exact
  shape). A page goes in by its kind (`Channel`), never by which one. A new fact is one the site's page knows as well.
- **Nor does it name the video service,** which some of the engine's classes do: `ReportText.kt` writes "theservice" there,
  and `scripts/read-report.sh` puts the name back before it looks for the line.
- **What a released app wrote is read for good:** a report's link holds the number of the word list it was packed with. A
  list in `site/assets/report/`, which is also the app's assets, never changes once released; a better one is a new file
  with the next number, and the site keeps both.
- **What a script plays joins no history:** `EnginePlayback.open(context, videoId)` keeps it, and what plays after it until
  the player is left, out of the history of who is signed in. So the scripts close the app at their end.
- **Not every service of the engine is used as it is:** some keep what is searched for, go on asking after they are left,
  or say nothing when the service refuses. Then the bridge makes the engine's own requests itself (`EngineSearchDoor`,
  `EngineChatDoor`, `EngineSaves`, `PhoneLine`), tested over `EngineWire`, from which nothing leaves the computer.
- **A cast is the engine's work, and when it listens is Cathode's:** `EngineCasting` says when, `PhoneLine` holds the line
  to the phones, and SmartTube's own controller does what they ask. It would open the player's screen several times for
  one cast, also after you have left it: `PlayerGate` lets it only for a video just asked for, and `PlaybackActivity`
  closes at once without one. So every video is opened over `EnginePlayback.presenter`, whose ear has joined. When
  `PhoneLineTest` or `EngineCastingDoorTest` fails after an alignment, the engine keeps something private elsewhere.
- **Every permission is on the list of `scripts/check-apk.sh`,** which refuses an APK with one more or one less: a
  library may bring its own.
- **What the engine knows of a video beyond its card comes by `EngineEar`,** which joins the engine's own listeners, kept
  in a private field: when `EngineEarTest` fails after an alignment, look there first.
- **What the engine says never shows:** its Android toasts are stopped by one value of ours in the place of its own
  (`engine_messages.xml` in `:core:engine`, `EngineMessagesTest`). What whoever watches needs to know, such as that the
  TV is offline, Cathode finds out and says itself (`Notices` in the player).
- **What is searched for goes in no log,** typed or said, nor what is found. While typing it is asked without the account
  (`Search.results(quiet = true)`); a search that is not quiet joins the account's history, so tests on a device are made
  signed out.
- **No service names:** the code, the docs, the labels, the app's name and its icon name no video service; SmartTube
  appears only as the engine's source. Only the engine's own package and class names, inside `:core:engine`, carry
  one; its modules are published under neutral names (`scripts/check-names.sh` checks).
- **The site is `site/`,** plain files with nothing to compile: `scripts/build-site.py` copies it for GitHub Pages,
  `scripts/check-site.py` checks it, `npm test` in `site/tests/` uses it in Chrome, and a push to `main` that changes it
  puts it online. A value the app has too carries `token <name>` beside it, which the check compares with
  `design/tokens.json`; what its pages share is in `base.css`. The landing page has all its words in `index.html` and its
  pictures from `design/landing/`.
- **The page a report's code leads to is `site/report/`,** its words in fifteen languages in `js/report/texts.js`. It sends
  nothing by itself, and trusts no link: it shows only facts it knows and lines that look like lines, as text.
  `site/tests/reports.json` holds the examples that app and page are both tested with. `404.html` brings a link whose `#`
  was written as `%23` back to it.
- **See also:** the design, `docs/superpowers/specs/2026-12-17-cathode-design.md`.
