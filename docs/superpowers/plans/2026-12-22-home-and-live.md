# Home and Live Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cathode opens on its real interface: the side rail, Home and Live with the engine's rows, drawn as approved,
and a video plays from them.

**Architecture:** Small modules that depend only downwards: features on core modules, and only `:app` on the engine's
bridge, whose work reaches features through plain Kotlin interfaces. The shell knows features only as a set Hilt
collects, so a new page is a new module. The design tokens are generated into Kotlin from `design/tokens.json`. Every
screen is rendered in a unit test at 1920 × 1080 and set beside its drawing.

**Tech Stack:** Kotlin, Compose (`material3` 1.5.0 with its Expressive parts, `foundation`), Hilt 2.61 with KSP 2.3.15,
Navigation Compose 2.10.2, Coil 3.7.0, Palette 1.1.0, Robolectric 4.18.1.

**Spec:** `2026-12-17-cathode-design.md` ("The look"; "Side rail", "Home", "Questions, waiting and errors"),
`docs/design-system.md`, and the approved drawings, which win over both. The drawings are git-ignored, in
`.superpowers/mockups/` of the main checkout (`F:/Progetti/cathode`); their numbers are written here.

## The plans the interface is split into

Each ends in an app that runs on the emulator and does more than the one before.

| | Plan | At its end you can |
|---|---|---|
| 1 | **Home and Live** (this one) | browse Home and Live from the rail and play a video in today's bare player |
| 2 | **The player** | watch with Cathode's own controls: seeking with chapters, Up next, live, quality, captions, skipping a segment |
| 3 | **Your account** | sign in, switch account, and see Subscriptions, Library and your own Home |
| 4 | **Search and channels** | search by typing or by voice, and open a channel's page |
| 5 | **Beside the video** | read comments, the description and the live chat, save a video, open the channel card |
| 6 | **Settings** | change the settings, among them Compact home and the 15 languages |
| 7 | **Casting and releases** | cast from a phone, and install and update Cathode from its releases |

The rail shows only pages that exist, so it has Home and Live now and gains the others with their plans. Home's line
that invites to sign in comes with plan 3, and its place above the rows is not kept empty until then.

## Decisions

**Modules**

| Module | Holds | Depends on |
|---|---|---|
| `:core:model` | plain Kotlin: videos, rows, and the interfaces features use (`Feeds`, `VideoOpener`, `Connection`) | |
| `:core:engine` | the bridge; implements `Feeds` and `VideoOpener` | `:core:model` |
| `:core:designsystem` | generated tokens, theme, fonts, icons, components | `:core:model` |
| `:core:navigation` | what a feature gives the shell (`FeatureEntry`), and the routes that other features open | |
| `:core:feed` | a page of video rows: loading, errors, more videos, focus and scrolling | `:core:model`, `:core:designsystem` |
| `:core:testing` | tests only: a TV-sized test screen, the drawings' sample videos, saving a picture | `:core:model` |
| `:feature:home`, `:feature:live` | one page each | core modules but `:core:engine` |
| `:app` | the shell, the opening, the wiring, the player's activity until plan 2 | everything |

- **The bridge has no Hilt:** `:app` binds it, and is the only module that may depend on it. The build checks this.
- **Navigation** is Navigation Compose with `@Serializable` routes; each section keeps its place when you leave it. The
  rail stands outside the `NavHost`. The player stays an activity, because the engine opens it itself.
- **`androidx.compose.material3`, not `tv-material`:** the Expressive shapes, the wavy progress and the loading
  indicator exist only there; the focus is Cathode's own drawing anyway.
- **AppCompat stays at 1.2.0,** the version the engine brings. Coil asks for a newer `appcompat-resources`, which lacks
  a class the engine's Material library extends. Tried on 2026-12-22: with both artifacts held, the linkage check and
  the release build pass (arm64 17.0 MB, armeabi-v7a 15.6 MB, 0.2 MB more than today), and every library this plan
  names is already in Gradle's cache on this computer.
- **The fonts keep only their weight axis.** The drawings use one optical size for every text (14 for Bricolage
  Grotesque, 18 for Google Sans Flex), so it is fixed there: 0.14 MB in the APK. Tried in a Robolectric render: "You're
  offline" is 468 × 88 px, 467 wide in the drawing.
- **One focus, one spring.** Where a page and a row stand is a pure function of which card has the focus; the scroll and
  the growing card run on the same spring towards it, and nothing is measured again while they move.

## Global Constraints

- Never edit anything under `engine/smarttube`. Never name the service in any file, commit or pull request
  (`scripts/check-names.sh`).
- minSdk 26, targetSdk 37, compileSdk 37.1. APKs of about 15 to 17 MB. A Kotlin warning fails the build.
- `scripts/check.sh` ends in `Checks: PASS` before every commit from Task 1 on; every new module's tests run in it.
- Units: drawings are 1920 × 1080 at density 2, so **px = dp × 2 = sp × 2**. Every number here is px; a box whose width
  comes from its text may differ from the drawing's by 2.
- No colour, size, radius, type style or spring is written by hand outside `:core:designsystem`. A new value goes first
  in `docs/design-system.md`, then FigCraft and `design/tokens.json`, in the same commit.
- Every text a person reads is a string resource, in English, its name prefixed by its module (`feed_offline_title`).
- White is the focus, #93001F what is chosen, #E11937 what is happening or a page's main action. Nothing at rest has a
  container.
- Devices: only `Cathode_API30` (emulator-5580) and `Cathode_API26` (emulator-5582). The Shield only with Andrian's OK in
  chat. No push, merge, download or GitHub setting change without it either.
- Commits are plain sentences that state the outcome, with no attribution of any kind.
- Compose tests use the `v2` rule (`androidx.compose.ui.test.junit4.v2.createComposeRule`); the older one is deprecated.

## Review Focus

1. **The same title or video twice.** Real Home sends "Snow and more" in two rows, and a video in several: each row and
   card keeps its own place and focus, and nothing crashes. (Tasks 2 and 6)
2. **A held key.** Holding Right for 20 cards never loses the focus. Holding Left stops on the first card; only a new
   press opens the rail. (Tasks 6 and 8)
3. **Rows that arrive under you.** Home comes in eight parts within a second: the card you are on stays where it is, and
   nothing takes the focus from an open rail. (Tasks 6 and 8)
4. **Titles from anywhere.** Emoji, Korean, Arabic, one word of 200 letters, no title at all: a card's lines keep their
   height and the row under it does not move. (Task 5)
5. **The network going, and time passing.** Offline after Home has loaded, the rows stay and more videos load once it is
   back; a page last loaded over an hour ago loads again when you return to it. (Task 7)

---

### Task 1: The modules, their rules and the libraries

**Files:**
- Create: `core/model/build.gradle.kts`, `core/designsystem/build.gradle.kts`, `core/navigation/build.gradle.kts`, each
  with `AndroidManifest.xml` where Android needs it
- Create in `build-logic/convention/src/main/kotlin/`: `JvmLibraryConventionPlugin.kt`, `HiltConventionPlugin.kt`,
  `AndroidFeatureConventionPlugin.kt`, `ModuleRules.kt`
- Modify: `AndroidLibraryConventionPlugin.kt`, `AndroidComposeConventionPlugin.kt`, `EngineConventionPlugin.kt`,
  `build-logic/convention/build.gradle.kts`, `gradle/libs.versions.toml`, `settings.gradle.kts`, `app/build.gradle.kts`,
  `CathodeApp.kt`, `scripts/check.sh`
- Test: `build-logic/convention/src/test/kotlin/ModuleRulesTest.kt`

**Interfaces:**
- Produces the plugins `cathode.jvm.library`, `cathode.hilt` and `cathode.android.feature`: library, Compose and Hilt,
  `:core:model`, `:core:designsystem`, `:core:navigation` and `:core:feed`, the view-model and lifecycle Compose
  libraries, and `:core:testing` for tests. `:core:feed` and `:core:testing` come in Tasks 6 and 3; the first feature
  in Task 9.
- Produces `internal fun forbiddenDependencies(module: String, dependencies: Set<String>): List<String>`, checked for
  every module after evaluation, as Xtra TV's `enforceModuleRules` does.

- [ ] **Step 1: Write the failing test**

  ```kotlin
  @Test fun `modules depend only downwards, and only the app sees the engine`() {
      fun check(module: String, vararg on: String) = forbiddenDependencies(module, on.toSet())
      assertEquals(emptyList(), check(":app", ":core:engine", ":feature:home", ":core:feed"))
      assertEquals(emptyList(), check(":feature:home", ":core:feed", ":core:model"))
      assertEquals(listOf(":feature:live"), check(":feature:home", ":feature:live"))
      assertEquals(listOf(":core:engine"), check(":feature:home", ":core:engine"))
      assertEquals(listOf(":core:engine"), check(":core:feed", ":core:engine", ":core:model"))
      assertEquals(listOf(":app"), check(":core:model", ":app"))
  }
  ```

- [ ] **Step 2: Run it:** `./gradlew :build-logic:convention:test` → FAIL, `forbiddenDependencies` is unresolved.
- [ ] **Step 3: Implement the rule and the plugins.** The Hilt plugin adds `kotlin-metadata-jvm` at Kotlin's version to
  `ksp`, or Hilt cannot read Kotlin 2.5's metadata. The Compose plugin adds `material3`; the library plugin adds
  `isIncludeAndroidResources`, Robolectric and `androidx.test:core` 1.7.0, named because Compose's test library asks for
  an older one.
- [ ] **Step 4: Add the libraries.** `:core:designsystem` takes material3, Coil (`coil-compose`, `coil-network-okhttp`)
  and Palette; `:core:navigation` Navigation Compose; `:app` Hilt and all three modules, with `@HiltAndroidApp` on
  `CathodeApp`. Hold `androidx.appcompat:appcompat` and `:appcompat-resources` at 1.2.0 beside `CATHODE_EXCLUSIONS`, with
  the reason in a comment.
- [ ] **Step 5: `scripts/check.sh` runs every module's tests:** `testDebugUnitTest` and `:core:model:test` in place of the
  two modules it names.
- [ ] **Step 6: Run** `scripts/check.sh` → `Checks: PASS`, with `gradle/linkage-allowed.txt` unchanged.
- [ ] **Step 7: Commit:** `git commit -m "Cathode is split into modules, and the build refuses a dependency that points the wrong way"`

### Task 2: The engine's rows behind plain interfaces

**Files:**
- Create: `core/model/src/main/kotlin/io/github/andrianleah/cathode/core/model/{Video,Feeds,VideoOpener,Connection}.kt`
- Create in `core/engine/…/core/engine/`: `EngineFeeds.kt`, `VideoMapping.kt`, `EngineOpener.kt`
- Delete: `HomeFeed.kt`, `Feed.kt`, `HomeFeedTest.kt` (its cases move to the new tests)
- Modify: `Fakes.kt`, `SmokeRun.kt`, `MainActivity.kt` (only to keep compiling, until Task 9)
- Test: `core/engine/…/{VideoMappingTest,EngineFeedsTest}.kt`, `core/model/…/VideoRowTest.kt`

**Interfaces:**
- Produces, in `:core:model`:

  ```kotlin
  data class Video(
      val id: String, val title: String, val channel: String,
      val details: String,          // "2.3M views · 4 months ago", "3.4K watching"
      val badge: Badge?, val watched: Float?,   // 0 < watched ≤ 1; null when none is known
      val pictureUrl: String?,
  )
  sealed interface Badge { data object Live : Badge; data class Text(val text: String) : Badge }

  data class VideoRow(val title: String, val videos: List<Video>, val next: NextPage? = null)
  data class VideoPage(val videos: List<Video>, val next: NextPage?)
  fun interface NextPage { suspend fun load(): VideoPage }
  operator fun VideoRow.plus(page: VideoPage): VideoRow   // leaves out videos the row already has

  interface Feeds { fun home(): Flow<List<VideoRow>>; fun live(): Flow<List<VideoRow>> }
  fun interface VideoOpener { fun open(video: Video) }
  interface Connection { val online: Flow<Boolean> }      // the present state first, then each change
  ```
- Each emission of a feed is the whole page so far, as `HomeFeed.rows()` does today; an empty page is one empty list; an
  engine error ends the flow.
- Produces, in `:core:engine`: `class EngineFeeds() : Feeds`, `class EngineOpener(context: Context) : VideoOpener`.

What the engine really sends (read on `Cathode_API30`, signed out, 2026-12-22) decides the mapping:

- `secondTitle` is "channel • views • age"; `author` is null or "name • @handle". The channel is the author's name when it
  is one of `secondTitle`'s parts, else the first part. The other parts, joined with " · ", are the details. Today's code
  shows `author`, which is wrong.
- `badgeText` is the length, "LIVE", "Upcoming" or "12 episodes"; `percentWatched` is −1 when unknown and 0 on some live
  streams; `cardImageUrl` is 16:9, 640 × 360 or 480 × 270.
- Rows start with 5 or 6 videos and have more pages. Some rows hold only Shorts or tiles without a video.

- [ ] **Step 1: Write the failing tests.** `item(...)` in `Fakes.kt` takes the getters above.

  ```kotlin
  @Test fun `a video's second title is its channel, then its details`() {
      val video = item("a", second = "Polar Notes • 2.3M views • 4 months ago", badge = "30:10", percent = 55).toVideo()!!
      assertEquals("Polar Notes", video.channel)
      assertEquals("2.3M views · 4 months ago", video.details)
      assertEquals(Badge.Text("30:10"), video.badge)
      assertEquals(0.55f, video.watched)
  }
  @Test fun `a series names its channel after the episode`() {
      val video = item("a", second = "The roof goes on • Slow Timber", author = "Slow Timber • @slowtimber").toVideo()!!
      assertEquals("Slow Timber" to "The roof goes on", video.channel to video.details)
  }
  @Test fun `a live stream says so and shows no progress`() {
      val video = item("a", second = "Harbour Cam", badge = "LIVE", live = true, percent = 0).toVideo()!!
      assertEquals(Triple(Badge.Live, "", null), Triple(video.badge, video.details, video.watched))
  }
  @Test fun `marks of text direction are dropped`() =
      assertEquals("Polar Notes", item("a", second = "\u2068Polar Notes\u2069 • 1 view").toVideo()!!.channel)
  @Test fun `a video with no texts still maps`() =
      assertEquals(Video("a", "", "", "", null, null, null), item("a", title = null, second = null, picture = null).toVideo())
  ```
  In `EngineFeedsTest`: the old cases for Shorts, items without an id, emptied groups, parts and errors, for `home()` and
  `live()`; two groups of the same title stay two rows; `next.load()` returns the engine's next group mapped, with its own
  `next`; `next` is null when the group has no next page key, and `load()` returns an empty page with no `next` when the
  engine completes without one. In `VideoRowTest`: `row(a, b) + page(b, c)` holds a, b, c and the page's `next`.

- [ ] **Step 2: Run them:** `./gradlew :core:model:test :core:engine:testDebugUnitTest` → FAIL to compile.
- [ ] **Step 3: Implement** `internal fun MediaItem.toVideo(): Video?` (null for Shorts, other types and a blank id),
  `internal fun MediaGroup.toRow(content: ContentService): VideoRow?`, and the two classes, reusing `HomeFeed`'s flow. Lists
  are read off the main thread; `EngineOpener` calls `EnginePlayback.open` with the application context, as the engine
  starts the activity in a new task itself.
- [ ] **Step 4: The smoke run reads `Feeds`:** when Home is empty it checks `live()`, in place of the Music section.
- [ ] **Step 5: Run the tests** → PASS; `scripts/check.sh` → `Checks: PASS`; then `scripts/smoke.sh` with the debug APK on
  `emulator-5580` → `PASS home`, the two playback steps, `DONE`.
- [ ] **Step 6: Commit:** `git commit -m "The bridge gives rows whose channel, details, badge and progress are right, and loads more of each"`

### Task 3: Tokens, type, icons, and the picture check

**Files:**
- Create: `build-logic/convention/src/main/kotlin/{TokensToKotlin,DesignTokensConventionPlugin}.kt`
- Create in `core/designsystem/src/main/`: `kotlin/…/core/designsystem/theme/{CathodeTheme,TextStyles}.kt`,
  `res/font/{bricolage_grotesque,google_sans_flex}.ttf`, `res/drawable/icon_*.xml`
- Create: `design/fonts/trim.py`, `design/fonts/OFL-*.txt`, `core/testing/…/core/testing/{TvRule,Samples}.kt`,
  `scripts/compare-pictures.py`, `scripts/check-values.sh`, `scripts/tests/check-values.test.sh`
- Modify: `docs/design-system.md`, `design/cathode.figcraft`, `design/tokens.json`, `scripts/check.sh`, `app/…/Opening.kt`
- Test: `build-logic/…/TokensToKotlinTest.kt`, `core/designsystem/…/theme/ThemeTest.kt`

**Interfaces:**
- Produces, generated into `core.designsystem.token` at build time: `SysColor`, `CathodeColor`, `Light` (`Color`); `Type`
  (`TextStyle`, `titleMedium` and `titleMediumEmphasized`); `Corner`, `Space`, `Size` (`Dp`); `Springs`
  (`fun <T> defaultSpatial(): SpringSpec<T>`); `Motion` (ms, `Int`); `Opacity` (0 to 1). A name is the variable's path in
  camelCase: `cathode.size.card/width-focused` → `Size.cardWidthFocused`.
- Produces `@Composable fun CathodeTheme(content: @Composable () -> Unit)`: `MaterialTheme` with these colours, shapes and
  type and `MotionScheme.expressive()`.
- Produces, in `:core:testing`: `class TvRule : TestRule` with `show(content)`, `press(vararg keys: Key)`,
  `bounds(tag: String): Rect` (px in the screen, after any scaling) and `savePicture(name: String)`, which writes
  `build/pictures/<name>.png`; `object Samples { val home: List<VideoRow>; val live: List<VideoRow> }`, the videos of
  drawings 01 and 25 with `design/video-pictures/*.webp` as pictures.
- Robolectric: `sdk=30`, `qualifiers=w960dp-h540dp-land-television-xhdpi`, `graphicsMode=NATIVE`, a plain `Application`,
  keyboard input mode from the first frame.

- [ ] **Step 1: Write the failing generator test** over a small export:

  ```kotlin
  val kotlin = tokensToKotlin(export, packageName = "p")
  assertContains(kotlin, "val primary: Color = Color(0xFFE11937)")
  assertContains(kotlin, "val scrim: Color = Color(0xE0000000)")
  assertContains(kotlin, "val secondary: Color get() = inverseSurface")          // an alias never depends on order
  assertContains(kotlin, "val cardWidthFocused: Dp = 292.dp")                    // 584 px
  assertContains(kotlin, "val step1: Dp = 2.dp")
  assertContains(kotlin, "fun <T> defaultSpatial(): SpringSpec<T> = spring(0.8f, 380f)")
  assertContains(kotlin, "val openingLine: Int = 185")
  assertContains(kotlin, "val disabled: Float = 0.38f")
  assertFailsWith<IllegalArgumentException> { tokensToKotlin("""{"cathode_new": {}}""", "p") }   // names cathode_new
  ```
  The unit comes from the collection, never from the export's `$type`, which calls a spring's damping a dimension in px.
  `cathode_font`, `md_ref_palette` and `cathode_color_card-tone` are known and make no code.

- [ ] **Step 2: Run it** → FAIL. **Step 3: Implement** `internal fun tokensToKotlin(json: String, packageName: String): String`
  (JSON read with Gradle's own `groovy.json.JsonSlurper`) and the plugin `cathode.design.tokens`, which adds the generated
  folder to each variant's Kotlin sources. **Step 4: Run it** → PASS.
- [ ] **Step 5: The document says what the drawings do.** In `docs/design-system.md`: code names are `Space.pageStart`;
  the fonts keep only the weight axis, with the optical size fixed at 14 and 18; a new token `cathode.size.rail/fade`,
  320, "how far the open rail's black fades into the scrim", bound in FigCraft to the Rail's Fade layer; and
  `cathode.space.player-side` is also a row's last card from the right edge. Export again; `python3 scripts/check-tokens.py`
  → `Tokens: OK`.
- [ ] **Step 6: Fonts and icons.** `design/fonts/trim.py <fonts folder> <output folder>` (fontTools; the sources are in
  `%LOCALAPPDATA%/Craft Fonts`) fixes wdth 100, opsz 14 or 18, slnt 0 and ROND 100, saves, then subsets to U+0020–017F,
  Ș ș Ț ț ẞ and general punctuation, keeping the name table with its licence. The icons are exported from FigCraft as SVG,
  each to a 24 dp vector drawable: the rail's seven (`person_add`, `search`, `home`, `subscriptions`, `live_tv`,
  `video_library`, `settings`) outlined and `_filled`, `wifi_off` and `error` outlined.
- [ ] **Step 7: Write the failing theme test,** then `textStyle(...)` and `CathodeTheme`: "You're offline" in
  `Type.displaySmallEmphasized` is 466 to 470 px wide and 88 tall; "Cathode picks up where you left off when the
  connection is back." in `Type.bodyMedium` 850 to 857 wide and 40 tall. Line heights are exact
  (`LineHeightStyle` centred, `Trim.None`, `Mode.Fixed`, no font padding).
- [ ] **Step 8: `scripts/compare-pictures.py <pictures> <mockups> <output>`** writes, for each picture named as a drawing,
  the two side by side at full size, and prints `<name>: <mean difference>, <share of pixels over 16> %`. It needs Pillow
  and the drawings, so it is run by hand, never by CI.
- [ ] **Step 9: `scripts/check-values.sh`, test first:** it fails on a `.dp` or `.sp` number, `Color(0x…)` or a named
  `Color` constant in any `src/main/kotlin` but `:core:designsystem`'s, naming file and line. Exceptions, each with its
  reason in the script: `PlaybackActivity.kt` until plan 2, and the icon's art in `Opening.kt`, whose times and light
  colour now come from `Motion` and `Light`. Run it from `scripts/check.sh`.
- [ ] **Step 10: Run** `scripts/check.sh` → PASS. **Commit:**
  `git commit -m "The design system reaches Compose: tokens from FigCraft's export, both typefaces, the icons, and pictures to set beside the drawings"`

### Task 4: Titles, badges, progress, messages

**Files:**
- Create in `core/designsystem/…/component/`: `RowTitle.kt`, `BadgePill.kt`, `Progress.kt`, `Loading.kt`,
  `ActionButton.kt`, `Message.kt`
- Test: `core/designsystem/…/component/{MessageTest,ProgressTest,RowTitleTest}.kt`

**Interfaces:**
- Produces:

  ```kotlin
  @Composable fun RowTitle(text: String, active: Boolean, modifier: Modifier = Modifier)
  @Composable fun BadgePill(badge: Badge, modifier: Modifier = Modifier)
  @Composable fun WatchedBar(watched: Float, modifier: Modifier = Modifier)
  @Composable fun WatchedWave(watched: Float, modifier: Modifier = Modifier)
  @Composable fun Loading(modifier: Modifier = Modifier)
  @Composable fun ActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier)
  enum class MessageKind { Offline, Error }
  @Composable fun Message(kind: MessageKind, title: String, body: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier)
  ```

- [ ] **Step 1: Write the failing tests,** on a full page with the texts of drawings 33 to 35:
  - Message: the shape is a 320 square at (840, 220); the title's box 588 to 676 down, the body's 692 to 732, the button
    904 to 1096 across and 780 to 860 down. The column is centred at x 1000, halfway between `page-start` and
    `player-side` from the right edge. The button has the focus as soon as it shows, and OK runs `onAction` once.
  - Loading: the indicator's 96 box is centred at (1000, 540).
  - RowTitle: its slot is 80 tall in both states; at rest the text is 56 tall and sits at the slot's bottom.
  - WatchedBar at 0.35 of 496: red 0 to 174, a gap of 8, then the track. WatchedWave is 20 tall, does not move, and is
    flat below 0.10 and from 0.95.
- [ ] **Step 2: Run them** → FAIL to compile. **Step 3: Implement,** as `docs/design-system.md` "Focus" and "Components"
  describe each. The shapes are `MaterialShapes.Cookie9Sided` and `Sunny`, the wave `LinearWavyProgressIndicator` with
  `waveSpeed` 0, the row title two texts that cross-fade while they scale, so nothing is measured during the change.
- [ ] **Step 4: Run them** → PASS. **Step 5: Compare** pictures 33, 34 and 35 with their drawings. Known and accepted:
  Material's nine-sided shape is a little rounder than the drawn one, and the rail is not there yet.
- [ ] **Step 6: Commit:** `git commit -m "Row titles, badges, watched bars and the waiting, offline and error messages look as drawn"`

### Task 5: The video card and its tone

**Files:**
- Create in `core/designsystem/…/`: `component/VideoCard.kt`, `picture/{CardPicture,CardTone}.kt`
- Test: `core/designsystem/…/component/VideoCardTest.kt`, `core/designsystem/…/picture/CardToneTest.kt`

**Interfaces:**
- Consumes: `Video`, `Badge`, Task 4's components.
- Produces:

  ```kotlin
  @Composable fun VideoCard(video: Video, focus: () -> Float, onOpen: () -> Unit, modifier: Modifier = Modifier)
  // 12 % of it over SysColor.surfaceContainerLow, channel by channel in sRGB (Compose's lerp mixes in Oklab)
  fun cardTone(picture: Color): Color
  suspend fun dominantColor(picture: Bitmap): Color?   // Palette's defaults, off the main thread
  ```
  `focus` runs from 0 (at rest) to 1 and is read only while drawing. The card's own size never changes: 496 wide and
  `cardHeight(hasWave: Boolean): Dp` tall: 573 with the wave and 545 without, room for a title on two lines.

Down a focused card: the picture 329, 20, the wave 20 and 8 more when the video has progress, the title's lines of 44, 8,
the channel 40, the details 40, 20 of tone. At rest: the picture 279, 20, the title's lines of 44, 8, the channel 32, the
details 32. The tone reaches 12 px past the picture above and at both sides; the focused text starts 20 px in.

- [ ] **Step 1: Write the failing tests:**

  ```kotlin
  @Test fun `the tone is the drawings' rule`() {
      assertEquals(Color(0xFF2E2712), cardTone(Color(0xFFF8C010)))
      assertEquals(Color(0xFF132029), cardTone(Color(0xFF1888D0)))
      assertEquals(Color(0xFF181117), cardTone(Color(0xFF400838)))
  }
  @Test fun `a picture's colour is the one measured for the drawings`() = runTest { /* sourdough, cabin-roof, synth-studio
      from design/video-pictures, decoded 584 wide, equal their "picture" in tones.json */ }
  ```
  In `VideoCardTest`, with the card at (712, 152): the picture is 712..1208 × 152..431 at `focus` 0 and
  712..1296 × 152..481 at 1; the tone 700..1308 × 140..725 for a title on two lines with progress; the badge ends 12 px
  from the picture's edges at rest and 20 at 1; the card's layout size is the same at 0, 0.5 and 1. For each title of
  Review Focus 4 the size and the channel's distance under a two-line title do not change, and a blank one leaves no gap.
  The card is one button to accessibility, read as title, channel, details, badge.

- [ ] **Step 2: Run them** → FAIL to compile. **Step 3: Implement.** Pictures are decoded once at 584 × 329 and cropped to
  16:9, over `SysColor.surfaceContainerHighest` until they load; a failed one leaves that. The tone is measured from a
  small software copy when a card first takes the focus, kept per picture address, and starts as
  `SysColor.surfaceContainer`; it changes on `Springs.defaultEffects`. Both sets of text are laid out once and cross-faded.
- [ ] **Step 4: Run them** → PASS; `scripts/check.sh` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "A video card grows and takes its picture's tone without being measured again"`

### Task 6: Rows that scroll with the focus

**Files:**
- Create: `core/feed/build.gradle.kts`, and in `core/feed/…/core/feed/`: `RowsGeometry.kt`, `RowsState.kt`,
  `FocusScroller.kt`, `VideoRows.kt`
- Test: `core/feed/…/{RowsGeometryTest,VideoRowsTest,HomePictureTest}.kt`

**Interfaces:**
- Consumes: `VideoCard`, `cardHeight`, `RowTitle`, `VideoRow`, `TvRule`, `Samples`.
- Produces:

  ```kotlin
  internal fun rowScroll(focused: Int, count: Int): Float           // px
  internal fun rowHeight(hasWave: Boolean): Float                   // 689 px with a wave, 661 without
  internal fun pageScroll(focused: Int, heights: List<Float>): Float

  @Stable class RowsState { val activeRow: Int; fun activeCard(row: Int): Int; val atStart: Boolean; fun toStart() }
  @Composable fun rememberRowsState(): RowsState                    // saved with the page
  @Composable fun VideoRows(rows: List<VideoRow>, state: RowsState, onOpen: (Video) -> Unit, onNearEnd: (row: Int) -> Unit, modifier: Modifier = Modifier)
  ```
- What a card looks like follows `RowsState`, not the focus itself, so the card you left keeps its look while the rail is
  open. Rows and cards are known by their place, which never changes since lists only grow. Whether a row leaves room for
  the wave is decided once, by the videos it starts with.

- [ ] **Step 1: Write the failing geometry test.** A slot is 536 (496 + 40), the focused card adds 88, and the last card
  ends at 1824:

  ```kotlin
  assertEquals(listOf(0f, 0f, 536f, 1072f, 1080f), (0..4).map { rowScroll(it, count = 5) })
  assertEquals(listOf(0f, 0f, 536f, 1072f, 1608f), (0..4).map { rowScroll(it, count = 15) })
  assertEquals(0f, rowScroll(1, count = 2))
  assertEquals(1350f, pageScroll(2, listOf(689f, 661f, 661f)))
  ```

- [ ] **Step 2: Write the failing focus tests,** on `Samples.home` and on made-up rows:
  - The first card takes the focus when rows show. After Right: its picture is at 176..672, the focused one at
    712..1296 × 152..481, the next from 1336, the second row's cards from y 841 (813 when the first row has no progress).
  - From the third card on, the focused picture is at x 712, until the row's end; nothing shows left of x 164.
  - Down enters the next row on the card it last had, or its first; Left and Right never leave the row.
  - 20 Rights with the clock stopped, then released: card 21 has the focus and is whole on screen; at no press is the
    focus nowhere.
  - Two rows with one title and a video in both: each keeps its own card, and a row longer by a page keeps its focus.
  - Rows added below and videos added after the focus move nothing.
  - `onNearEnd(row)` comes when the focus is within four cards of the row's end, and again after a page that added too few.
  - `toStart()` from row 6, card 5 ends with the focus on the first card of the first row, at its place.
  - After `StateRestorationTester` restores the page, the same card has the focus; with fewer rows than before, the last.

- [ ] **Step 3: Run them** → FAIL to compile. **Step 4: Implement** a `LazyColumn` of `LazyRow`s of constant slots:
  - `LocalBringIntoViewSpec` answers 0, as Lanternfish's home row found necessary: the lists would re-aim at a card that is
    still moving. `FocusScroller`, one `Animatable` on `Springs.defaultSpatial` that keeps its speed when it is sent
    elsewhere, moves both axes to the geometry's values.
  - The cards after the focused one move right by 88 × the focus of those before them, in `graphicsLayer`.
- [ ] **Step 5: Run them** → PASS. **Step 6: Compare** pictures 01, 25 and 41 with their drawings, the rail's strip aside.
- [ ] **Step 7: Commit:** `git commit -m "Rows of videos move with the focus, on one spring, as drawn"`

### Task 7: Loading, errors and more videos

**Files:**
- Create in `core/feed/…/core/feed/`: `FeedLoader.kt`, `FeedPage.kt`; `core/feed/src/main/res/values/strings.xml`
- Test: `core/feed/…/{FeedLoaderTest,FeedPageTest}.kt`

**Interfaces:**
- Consumes: `VideoRow`, `NextPage`, `Connection`, `VideoRows`, `Message`, `Loading`.
- Produces:

  ```kotlin
  sealed interface FeedState {
      data object Loading : FeedState
      data class Rows(val rows: List<VideoRow>) : FeedState
      data object Offline : FeedState
      data object Error : FeedState
  }
  class FeedLoader(source: () -> Flow<List<VideoRow>>, connection: Connection, scope: CoroutineScope, now: () -> Long) {
      val state: StateFlow<FeedState>
      fun reload(); fun loadMore(row: Int); fun onShown()
  }
  @Composable fun FeedPage(feed: FeedLoader, onOpen: (Video) -> Unit, state: RowsState = rememberRowsState())
  ```

- [ ] **Step 1: Write the failing loader tests** (`runTest`, a fake source, connection and clock):
  - `Loading` until the first rows, then `Rows` with each part.
  - An error or an empty feed before any row: `Offline` when there is no connection, else `Error`. After rows, an error
    keeps them.
  - `Offline` loads again by itself when the connection returns; `Error` waits for `reload()`.
  - `loadMore` adds the page to that row; a second call while it loads does nothing; a failed one leaves the row as it was
    and the next call tries again. A part of Home that arrives after a row has grown keeps what the row gained.
  - `onShown()` over an hour after the last load loads again from `Loading`; earlier it does nothing.
  - A reload drops what an older load still sends.
- [ ] **Step 2: Write the failing page tests:** while loading, the focus is on the page and nothing shows it, and OK does
  nothing; when rows come it goes to the first card if the page had it, and stays where it is if not; the offline and
  error texts are the drawings': "You're offline", "Cathode picks up where you left off when the connection is back.";
  "Something went wrong", "Try again in a moment. If it keeps happening, restart Cathode."; both "Try again", which calls
  `reload()`.
- [ ] **Step 3: Run them** → FAIL to compile. **Step 4: Implement.** `onShown()` is called on every `ON_START`.
- [ ] **Step 5: Run them** → PASS; `scripts/check.sh` → PASS.
- [ ] **Step 6: Commit:** `git commit -m "A page of videos waits, fails and recovers in plain words, and loads more as you go"`

### Task 8: The side rail and the shell

**Files:**
- Create: `core/designsystem/…/component/Rail.kt`, `core/navigation/…/core/navigation/{FeatureEntry,Routes}.kt`,
  `app/…/shell/{Shell,RailState}.kt`
- Test: `core/designsystem/…/component/RailTest.kt`, `app/src/test/…/shell/ShellTest.kt`

**Interfaces:**
- Produces:

  ```kotlin
  // :core:designsystem
  data class RailItem(val label: String, @DrawableRes val icon: Int, @DrawableRes val iconFilled: Int)
  @Composable fun Rail(items: List<RailItem>, selected: Int, open: Boolean, onSelect: (Int) -> Unit, modifier: Modifier = Modifier)

  // :core:navigation
  @Serializable data object HomeRoute
  data class RailEntry(val route: Any, @StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val iconFilled: Int, val order: Int)
  interface FeatureEntry { val railEntry: RailEntry? get() = null; fun NavGraphBuilder.register(navController: NavController) }

  // :app
  @Composable fun Shell(features: Set<FeatureEntry>)
  ```
  `order` is the item's place in the drawings, from the top: Search 1, Home 2, Subscriptions 3, Live 4, Library 5,
  Settings 6. Shown items stand one under the other with no holes.

- [ ] **Step 1: Write the failing rail tests,** with the seven items of drawing 38:
  - Items are 96 tall at x 24, 8 apart, the first at y 48; icons are 48, centred at x 80.
  - Collapsed, the chosen one's icon is filled on a #93001F pill, 112 × 64.
  - Open, labels start at x 128; the pill with the focus is white, 96 tall, 24 to 249 across for "Home"; the chosen one
    without the focus stays deep red. Black runs to x 512, then fades over 320 (full, 60 % halfway, none) into the scrim,
    which covers the page.
  - The longest German label fits the 512 on one line (drawing 40).
- [ ] **Step 2: Write the failing shell tests,** with two made-up features of a few focusable boxes:
  - A new press of Left with nothing to the left opens the rail, on the chosen section; a repeated one does not.
  - No other move of the focus enters the closed rail: its items cannot take it.
  - Right or Back closes it, and the focus returns to the item it left. OK on another section shows that page with the
    focus in it; OK on the same one only closes.
  - A page that asks for the focus while the rail is open does not get it until the rail closes.
  - A section you come back to has its focus and scroll as you left them.
  - Back on another section goes Home; Back on Home reaches the page, then leaves the app.
- [ ] **Step 3: Run them** → FAIL to compile. **Step 4: Implement.** The shell handles a Left nobody used: it tries
  `moveFocus(Left)`, and opens the rail when that fails, so pages know nothing of the rail. The rail opens on
  `Springs.defaultSpatial`, the scrim on `Springs.defaultEffects`; sections cross-fade on the latter, saved and restored
  by the navigation controller.
- [ ] **Step 5: Run them** → PASS. **Step 6: Compare** pictures 02, 40 and 42, with `Samples.home` under the rail. Known:
  "Sign in" stands where the drawings have the account.
- [ ] **Step 7: Commit:** `git commit -m "The side rail opens over the page and gives the focus back where it was"`

### Task 9: Home and Live, for real

**Files:**
- Create: `feature/home/` and `feature/live/`, each with `build.gradle.kts`, `…/{HomeFeature,HomePage,HomeViewModel}.kt` or
  their Live twins, `res/values/strings.xml`
- Create: `app/…/di/{EngineModule,AndroidConnection}.kt`
- Modify: `MainActivity.kt`, `CathodeApp.kt`, `SmokeRun.kt`, `TestVideos.kt` (only what the smoke run plays stays),
  `settings.gradle.kts`, `scripts/smoke.sh`
- Test: `feature/home/…/{HomeViewModelTest,HomePageTest}.kt`, `feature/live/…/LivePageTest.kt`,
  `app/src/test/…/di/AndroidConnectionTest.kt`

**Interfaces:**
- Consumes: `Feeds`, `VideoOpener`, `Connection`, `FeedLoader`, `FeedPage`, `RowsState`, `FeatureEntry`, `Shell`.
- Produces: `HomeFeature` and `LiveFeature`, each `@Provides @IntoSet FeatureEntry` in its own module; `LiveRoute` stays in
  `:feature:live`, since nothing else opens it.

- [ ] **Step 1: Write the failing tests:**
  - `HomeViewModel`: Home's rows when there are some; when Home ends without any, the live feed's instead, never an empty
    page in between; an error of Home's is not hidden by the live rows.
  - `HomePage`: OK on a card opens that video once. Back from another card goes to the first one; Back there is left to
    the shell. `LivePage`: Back is always left to the shell.
  - `AndroidConnection`: its first value is the present state; it follows the default network going and coming back.
- [ ] **Step 2: Run them** → FAIL to compile. **Step 3: Implement** the two features and the bindings.
- [ ] **Step 4: `MainActivity` shows `Shell` under `Opening`,** with its three extras kept for the smoke run; the
  temporary start screen goes. The opening still runs over the live screen, which has the focus from the first frame.
- [ ] **Step 5: `scripts/smoke.sh` first checks the screen:** it starts Cathode with no extras and waits up to 60 s for a
  focused video card (`uiautomator dump`), then prints `PASS screen` or `FAIL screen`; then the run it has today.
- [ ] **Step 6: Run** `scripts/check.sh` → PASS. Then build the shrunk x86 APK (`-Pcathode.abis=x86`) and run
  `scripts/smoke.sh` with it on `emulator-5580` → `PASS screen`, `PASS home`, the two playback steps, `DONE`.
- [ ] **Step 7: Commit:** `git commit -m "Cathode opens on Home and Live, with real rows, and plays what you pick"`

### Task 10: On the devices, and what the documents say

**Files:**
- Modify: `AGENTS.md`, `docs/design-system.md`, `docs/superpowers/specs/2026-12-17-cathode-design.md`, `README.md`

- [ ] **Step 1: On `emulator-5580`, with the shrunk APK,** by remote keys and screenshots: Home, Live, the rail open over
  each, a row's end after more pages, a video and Back to the same card, offline (`svc wifi disable`, `svc data disable`)
  and back. Set each beside its drawing, real videos aside, and fix what differs.
- [ ] **Step 2: On `emulator-5582` (Android 8),** `scripts/smoke.sh` and the same look at Home and the rail.
- [ ] **Step 3: Smoothness.** `dumpsys gfxinfo` over 20 cards right and 10 rows down, after
  `cmd package compile -m speed-profile -f`. The emulator only shows a regression; the number that counts is the Shield's,
  so ask Andrian for a run there: under 5 % janky frames, and no frame over 100 ms.
- [ ] **Step 4: The documents.** `AGENTS.md`: the modules in one line each, that a new page is a new `:feature:` module
  bound with `@IntoSet`, how to render and compare a picture. The design: the module layout, navigation and dependency
  injection leave "Left to the builder" and point here. `docs/design-system.md`: its tokens are in code now.
- [ ] **Step 5: Run** `scripts/check.sh` → `Checks: PASS`; `git -C engine/smarttube status --porcelain` → empty.
- [ ] **Step 6: Commit:** `git commit -m "The documents say how the interface is built and how a page is added"`
- [ ] **Step 7: One review of the whole branch** by a model at least as strong as the author's, its findings fixed. Then
  show Andrian pictures of the running app beside the drawings, and ask before pushing.
