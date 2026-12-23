# Search and Channels Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** You search by typing on Cathode's own keyboard or by voice, and open a channel's page or a playlist from what
is found.

**Architecture:** A row can hold channels and playlists beside videos: `:core:model` gains the `Card` they share, and the
loader and the rows of `:core:feed` take any of them. The bridge gains `Search` and `Channels` over the engine's services.
Two new modules draw them: `:feature:search`, with the keyboard, and `:feature:channel`, a channel's page and a
playlist's. Which page a card opens is said once, in `:core:navigation`.

**Tech Stack:** as plans 1 to 3; Android's `SpeechRecognizer` for voice. Nothing new ships: `com.squareup.retrofit2:retrofit`
2.5.0, which the engine already brings, is named `compileOnly` in `:core:engine`.

**Spec:** `2026-12-17-cathode-design.md` ("Search", "Details pages", "Languages", "Questions, waiting and errors"),
`docs/design-system.md`, and the approved drawings 05 to 08, 23, 45 and 46, which win over both. This is plan 4 of the seven
listed in `2026-12-22-home-and-live.md`.

## Decisions

**What the drawings do not show.** Thirteen drafts are for Andrian to approve with this plan (`.superpowers/search/`,
git-ignored, all made of approved components and icons); they go into `design/cathode.figcraft` in Task 1:

| Draft | What it settles |
|---|---|
| 01 Just opened | "Search" in grey after the caret; your last four searches where suggestions come; the focus on `g`, in the middle |
| 02 A past search | with the focus on it, a `backspace` button at its right takes it off the list |
| 03, 04 Digits and signs, accents | the same keys with other signs; the key that brought them says `abc` |
| 05 On their way | the headline stays, the moving shape under it |
| 06 A channel and a playlist | a channel is its picture, large and in a shape of its own (one of five of Material's), with its words in the middle; a playlist is a card whose badge counts its videos |
| 07 Nothing found | "Change the words" goes back to the keyboard |
| 08 to 10 Voice | the words as you say them; "Didn't catch that"; the microphone not allowed |
| 11 Not subscribed | the channel's page with the focus on Subscribe |
| 12 Further down it | its playlists, and other channels |
| 13 A playlist | its name, whose it is and how many videos, then the videos in one row |

Nobody signed in: the channel's page has no Subscribe, as in the player. A channel without videos says "No videos yet" and
"What this channel posts shows up here." under its name. While Android's keyboard is open it covers the lower half of the
screen, and only the headline shows over it.

**What the remote does**

| On | OK | Left | Right | Up, Down | Back |
|---|---|---|---|---|---|
| a key | types it | the key before, then the rail | the next key, then the suggestion on its line | the keys over or under it; from the last line, the results | Home |
| a suggestion | searches for it | the last key of its line | on a past search, its button | the next one; from the last, the results | Home |
| that button | removes the search from this TV | the search | | | Home |
| a result | opens it | the one before, then the rail | the next one | the next row; from the first, the keyboard | the keyboard |
| Listening | takes what it has heard so far | | | | the keyboard |
| a card of a channel or a playlist | opens it | the one before, then the rail | the next one | the next row; from the first, Subscribe | the page you came from |
| Subscribe | subscribes, or no longer | the rail | | the first row | the page you came from |

- `backspace` erases one letter, and ten a second while OK is held. A real keyboard plugged into the TV types too.
- Search stays as you left it, words, results and card, also when Android has stopped Cathode meanwhile.

**Typing and searching are not the same.** The engine writes every search into the past ones, and one made with your
account goes into its search history on the service: "c", "ca", "cab" would fill both. So:

- *While you type,* suggestions come 150 ms after the last key and results 500 ms after it, asked **without your account** and
  written nowhere. The results before stay until the new ones are there.
- *A search you mean* is one from a suggestion, by voice or with Enter on Android's keyboard. It is made **with your account**,
  as in the service's own app: what you have watched is marked, and the account's search history has it.
- *Going down to the results of what you typed* keeps those results, so nothing changes under you, and writes the words into
  the past searches of this TV only.

**Suggestions,** four at most: first the past searches that begin with your words, two at most, then the service's. Removing
one removes it from this TV; the account's own history is managed on the service.

**What is found.** Shorts are left out, as everywhere. The service mixes channels and playlists among the videos of the first
row, and Cathode leaves them where they are. The first row has no title: the headline is.

**A channel's page** shows the service's rows in its order (live now, videos, past streams, the channel's own, playlists,
other channels), without Shorts, posts and the row of its tabs. Its name, picture and subscribers come along with the card
that opened it, so they are there at once; whether you subscribe comes about a second later, and the button with it. In
this part a channel is reached from a search and from another channel; from the player it comes with plan 5.

**A playlist opens its own page,** not its first video, so you can choose where to begin; the player then goes on with the next.

**Letters.** The keyboard opens on the letters of the TV's language: Latin, Russian, or Ukrainian (`і ї є ґ` in place of
`ы э ъ ё`); the globe goes round the three. The accents are the 33 letters Italian, Spanish, Portuguese, French, German,
Dutch, Polish and Turkish use most; `æ œ ı î û` are not there, and the service finds words without them.

**Voice** is the TV's own recogniser, which hears what you say as it does for every app. Android asks once for the
microphone. Without a recogniser there is no voice key, and the space bar takes its room. The remote's microphone button
belongs to the TV's assistant: Cathode listens at once when Android gives it the search key, but whether the Shield's
button ever does is known only on the Shield (Task 9).

**Modules**

| Module | What it gains |
|---|---|
| `:core:model` | `Card`, `Channel`, `Playlist`, `CardRow`; `Search`, `Channels` |
| `:core:engine` | `EngineSearch`, `EngineChannels`, `QuietSearch`; `Wish`, taken out of `Opinions` |
| `:core:designsystem` | cards of channels and playlists; tokens `cathode.size.avatar/card`, `avatar/card-focused` |
| `:core:feed` | rows and loaders of any `Card`; a row without a title; what stands over the rows from the start |
| `:core:navigation` | `SearchRoute`, `ChannelRoute`, `PlaylistRoute`, `open(card)`, `SearchKey` |
| `:feature:search`, `:feature:channel` | new |

## Global Constraints

- All of `AGENTS.md`. Above all: `engine/smarttube` is never edited; only `:core:engine` sees engine types; tests first; a
  Kotlin warning fails the build; `scripts/check.sh --quick` ends in `Checks: PASS` before every commit, the whole
  `scripts/check.sh` before a push.
- No service is named in code, docs, labels or commits (`scripts/check-names.sh`).
- **What anybody searches for goes in no log,** nor does a real account's name, address or video. Errors log their class only.
- **Nothing is tried on Andrian's real account until they say so** (2026-12-23): no search, typed or meant, no Subscribe, no like, no
  signing out, no second account. Searches are tried on `emulator-5582`, signed out. `emulator-5580` stays signed in.
- Sizes, colours and springs come from the tokens; px in the drawings = dp × 2 = sp × 2.
- Smoothness: at most 3 % of frames over 16.7 ms and none over 50 ms, on the Shield.
- Devices: `emulator-5580` and `emulator-5582`; the Shield only with Andrian's OK. Never an emulator and Gradle at once.
- No download: Gradle runs `--offline`. Of the running Gradle processes, only those of this worktree are ever stopped.

## Review Focus

1. **You type faster than the network answers:** what an older word brings never replaces what a newer one did, and a held
   `backspace` asks once, at its end (Task 6).
2. **Odd words:** quotes, a backslash, a line break from Android's keyboard, an emoji, 200 letters, spaces alone. Nothing
   breaks, an emoji goes in one step, and spaces alone search for nothing (Tasks 3 and 6).
3. **You open a result and come back,** also after Android has stopped Cathode: the same words, results and card (Task 7).
4. **The account changes, or its sign-in no longer works:** past searches are those of who is signed in now, and a search is
   made once more as anybody, never shown as "Nothing found" (Tasks 3 and 7).
5. **A channel that has nothing to show, or is gone:** its page says so under its name and never waits for ever; from channel
   to channel to channel, Back goes one at a time (Tasks 4 and 5).

---

### Task 1: The drawings and two sizes

**Files:**
- Modify: `design/cathode.figcraft` (FigCraft only), `design/tokens.json`, `docs/design-system.md`

- [ ] **Step 1:** `docs/design-system.md`: the tokens `cathode.size.avatar/card` 256 and `cathode.size.avatar/card-focused` 304;
  under "Components" the `Channel card` (`State=Rest, Focused`), a playlist's card as a `Video card`, the `Query` with
  nothing typed, a past `Suggestion`'s button, the Ukrainian letters, signs and accents of the `Keyboard`.
- [ ] **Step 2:** `python .superpowers/search/draw.py --publish`, from the main checkout with `CATHODE_WT` set to this worktree:
  the drafts join the States page under "Search and channels, in other moments". The new tokens go into the file with
  `sync.py`, and from there into `design/tokens.json`.
- [ ] **Step 3:** `python3 scripts/check-tokens.py` → OK; `scripts/check.sh --quick` → `Checks: PASS`.
- [ ] **Step 4: Commit:** `git commit -m "The design has the last screens of Search and channels"`

### Task 2: Rows of more than videos

**Files:**
- Modify: `core/model/…/{Video,Feeds,Lists,Player}.kt`, all of `core/feed/…` that names `VideoRow`, `EngineFeeds.kt`,
  `VideoMapping.kt`, `core/testing/…`, and the features that read `VideoRow.videos`
- Create: `core/model/…/Card.kt`
- Test: `CardRowTest.kt` (was `VideoRowTest.kt`), `FeedLoaderTest.kt`, `VideoRowsTest.kt`, `FeedPageTest.kt`

**Interfaces:**
- Produces:

  ```kotlin
  /** What a row can hold. No two of one kind have the same [id]. */
  sealed interface Card { val id: String; val title: String; val pictureUrl: String? }
  // Video implements it.
  /** A channel; [title] is its name, [subscribers] in the service's words ("1.26M subscribers"), or empty. */
  data class Channel(override val id: String, override val title: String, val subscribers: String, override val pictureUrl: String?) : Card
  /** A playlist; [by] is whose it is, [count] in the service's words ("17 videos"), or null. */
  data class Playlist(override val id: String, override val title: String, val by: String, val count: String?, override val pictureUrl: String?) : Card

  data class CardRow<out T : Card>(val title: String, val cards: List<T>, val next: NextPage<T>? = null)
  typealias VideoRow = CardRow<Video>
  fun interface NextPage<out T : Card> { suspend fun load(): CardPage<T> }
  data class CardPage<out T : Card>(val cards: List<T>, val next: NextPage<T>?)

  // :core:feed
  class FeedLoader<T : Card>(source: () -> Flow<List<CardRow<T>>>, connection: Connection, scope: CoroutineScope, now: () -> Long)
  fun <T : Card> FeedPage(feed: FeedLoader<T>, onOpen: (T) -> Unit, modifier, state: RowsState, above: Above?, empty: EmptyText?)
  /** [takesFocus]: something in it does. [always]: it is there before the rows, and when there are none. */
  class Above(val height: Dp, val takesFocus: Boolean = true, val always: Boolean = false, val content: @Composable (focus: Modifier) -> Unit)
  // RowsState gains fun scrolledAway(): Float, in px: how far what stands over the first row has gone with it.
  ```

- [ ] **Step 1: Write the failing tests:**
  - `plus` leaves out a card that the row has, and keeps a channel and a video of the same id apart.
  - A row with an empty title is lower by the title and its gap: the cards of the first stand at the page's top, those of
    the next one `row-gap` under it.
  - With `Above(takesFocus = false)`, Up on the first row is not used, so the page can hear it.
  - With `Above(always = true)`, it shows while the page loads, offline, after an error and empty, and what is said then
    stands in the room under it; as the rows come it does not move, and the focus on it stays there.
  - `FeedPage` with `empty` says it; without, it says that the page could not be read, as today.
- [ ] **Step 2: Run them:** `./gradlew :core:model:test :core:feed:testDebugUnitTest --offline` → FAIL to compile.
- [ ] **Step 3: Implement;** `videos` becomes `cards` everywhere. No page changes its look: the existing tests and pictures stay
  as they are, but for the names.
- [ ] **Step 4: Run them** → PASS; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "A row can hold channels and playlists too"`

### Task 3: Search, from the engine

**Files:**
- Create: `core/model/…/Search.kt`, `core/engine/…/{EngineSearch,CardMapping,Asking}.kt`,
  `core/engine/src/main/java/…/QuietSearch.java`, `core/testing/…/FakeSearch.kt`
- Modify: `EngineFeeds.kt` (its `asked` moves to `Asking.kt`), `core/engine/build.gradle.kts`, `gradle/libs.versions.toml`,
  `app/…/di/EngineModule.kt`
- Test: `EngineSearchTest.kt`, `CardMappingTest.kt`

**Interfaces:**
- Consumes: `Card`, `CardRow` (Task 2).
- Produces:

  ```kotlin
  interface Search {
      /** What [words] may go on to be, the likeliest first. */
      suspend fun suggestions(words: String): List<String>
      /** What is found; like a page of [Feeds]. [quiet]: asked without the account, and written nowhere. */
      fun results(words: String, quiet: Boolean): Flow<List<CardRow<Card>>>
      /** The searches made on this TV by who is signed in, the last one first. */
      suspend fun past(): List<String>
      suspend fun keep(words: String)
      suspend fun forget(words: String)
  }
  internal fun MediaItem.toCard(page: Channel? = null): Card?   // page: the channel whose page the item is on
  ```
- `QuietSearch` is Java, since the engine's search classes are `internal` to Kotlin: `results(words)`, `suggestions(words)`,
  `past()`, `keep(words)`, `forget(words)`.

- [ ] **Step 1: Write the failing tests,** with the kinds of item seen on 2026-12-23 (made-up names):
  - A found item has no type. With a video id it is a `Video`; with only a channel id `UC…` a `Channel`, its subscribers the
    last part of its second title and never the `@handle`; with `VL…` a `Playlist`, its badge the count. A Short, a post and
    an item with neither are none.
  - The first row's title is dropped, whatever its language; rows left empty go; the first is read on for up to three pages
    when it holds only Shorts.
  - `quiet` calls neither the engine's own search nor its past ones; not quiet calls the engine's search once.
  - With made-up account headers in the engine, the requests of a quiet search and of its suggestions carry none of them, and
    that of a search you mean carries them all.
  - Suggestions are the service's alone: with none, the list is empty, though the engine would give its past ones instead.
  - The words sent have no backslash, no control character and no space at either end; without a letter or sign left,
    nothing is asked and the page is one empty list.
  - The sign-in no longer accepted: asked once more as anybody (the tests of `asked`, now on `Asking`).
  - A failure logs its class, never the words.
- [ ] **Step 2: Run them:** `./gradlew :core:engine:testDebugUnitTest --offline` → FAIL to compile. **Step 3: Implement.** The quiet
  search is the engine's own request (`SearchApi`, `SearchApiHelper`, `SearchSectionMediaGroup`) through
  `RetrofitHelper.get(call, false)`, which leaves the account out; so is that for suggestions. **Step 4: Run them** → PASS; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The engine's search, with typing kept out of the history"`

### Task 4: A channel, from the engine

**Files:**
- Create: `core/model/…/Channels.kt`, `core/engine/…/{EngineChannels,Wish}.kt`, `core/testing/…/FakeChannels.kt`
- Modify: `Opinions.kt`, `CardMapping.kt`, `VideoMapping.kt`, `app/…/di/EngineModule.kt`
- Test: `EngineChannelsTest.kt`, `WishTest.kt`, `CardMappingTest.kt`, `OpinionsTest.kt` (unchanged)

**Interfaces:**
- Produces:

  ```kotlin
  interface Channels {
      /** The rows of [channel]'s page; like a page of [Feeds]. */
      fun rows(channel: Channel): Flow<List<CardRow<Card>>>
      /** Whether whoever is signed in subscribes to it: null with nobody signed in, and until it is known. */
      fun subscribed(channel: Channel): Flow<Boolean?>
      fun setSubscribed(channel: Channel, subscribed: Boolean)
  }
  /** One thing you can change: it shows at once, the service hears the last word only, and what it refuses goes back. */
  internal class Wish<T>(known: T, scope: CoroutineScope, show: (T) -> Unit, ask: suspend (from: T, to: T) -> Unit)
  ```

- [ ] **Step 1: Write the failing tests:**
  - Of a channel's rows, those of Shorts and posts go, and so does the one of its tabs, whose items are the channel itself.
  - A video's second title there often has no channel ("371K views • 1 month ago", live "99 watching"): then the page's name
    is the channel's, and all of it the details. With one more part than usual (two, live one) the first is the channel
    ("Quiet Hours • 177K views • 7 days ago"). A part that begins with `@` never shows.
  - `subscribed` asks for the metadata of the page's first video whose channel it is, once; without such a video it stays null.
    Nothing is asked with nobody signed in.
  - `setSubscribed` shows at once, asks the engine with the channel's id, tells `outdated` that the channels are old, and goes
    back when refused; asked for twice while the first is on its way, only the last counts (`WishTest`, from `OpinionsTest`).
- [ ] **Step 2: Run them** → FAIL to compile. **Step 3: Implement. Step 4: Run them** → PASS; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The engine's channel pages, and subscribing from them"`

### Task 5: The cards, and the pages of a channel and of a playlist

**Files:**
- Modify: `core/designsystem/…/component/{VideoCard,WordsAhead,DrawnAhead}.kt`, `core/feed/…/VideoRows.kt`,
  `core/navigation/{build.gradle.kts,…/Routes.kt}`, `settings.gradle.kts`, `app/build.gradle.kts`
- Create: `core/navigation/…/Open.kt`, `feature/channel/` (`ChannelFeature.kt`, `ChannelPage.kt`, `ChannelViewModel.kt`,
  `PlaylistPage.kt`, `PlaylistViewModel.kt`, `Headers.kt`, `strings.xml`)
- Test: `VideoCardTest.kt`, `OpenTest.kt`, `ChannelPageTest.kt`, `PlaylistPageTest.kt`, `ChannelPictureTest.kt`

**Interfaces:**
- Consumes: `Above(always)`, `FeedPage(empty)`, `Channels`, `Lists.videos(VideoList(id, Kind.Playlist))`.
- Produces:

  ```kotlin
  fun FeedCard(card: Card, focus: () -> Float, onOpen: () -> Unit, modifier, size: CardSize, …)  // as VideoCard, for any card
  @Serializable data class ChannelRoute(val id: String, val name: String, val subscribers: String, val pictureUrl: String?)
  @Serializable data class PlaylistRoute(val id: String, val title: String, val by: String, val count: String?)
  /** Opens [card]: a video in the player, a channel or a playlist on its own page, in the section you are in. */
  fun NavController.open(card: Card, videos: VideoOpener)
  ```

- [ ] **Step 1: Write the failing tests:**
  - *The channel's card,* as drafts 06 and 12: the picture in the channel's own shape, 128 dp in the middle of where a video has its own, 152 dp with
    the focus; name and subscribers in the middle; the tone from its picture; it says "Blue Door, 412K subscribers" as one
    node. *A playlist's:* the count in the badge, whose it is, "Playlist".
  - `open` navigates once, however quick a second OK is, and the rail keeps its section.
  - *The channel's page:* name, picture and subscribers at once and while the rows load; the focus goes to the first card; the
    button comes when `subscribed` is known and moves nothing; Up goes to it, OK turns it, Down goes back; without it Up does
    nothing. A name too long for its line ends in "…". Offline, error and empty stand under the header.
  - *The playlist's page,* as draft 13; OK on a card plays the video at its place in the list, so the player goes on from there.
  - Channel → channel → channel, then Back three times: each page with the card it was left on.
- [ ] **Step 2: Run them:** `./gradlew :core:designsystem:testDebugUnitTest :core:navigation:testDebugUnitTest
  :feature:channel:testDebugUnitTest --offline` → FAIL to compile. **Step 3: Implement.** `VideoCard`, `FeedCard` and what
  `WordsAhead` reads share one description of a card's words, so a new kind is added in one place. `DrawnAhead` gains a
  channel's card at rest, halfway and with the focus. **Step 4: Run them** → PASS.
- [ ] **Step 5: Compare** the pictures with drawing 23 and drafts 11 to 13; `scripts/check.sh --quick` → PASS.
- [ ] **Step 6: Commit:** `git commit -m "A channel and a playlist have their own pages"`

### Task 6: Typing

**Files:**
- Create: `feature/search/` (`SearchFeature.kt`, `SearchModel.kt`, `Suggest.kt`, `Layouts.kt`, `Key.kt`,
  `Keyboard.kt`, `KeyboardState.kt`, `Query.kt`, `SuggestionList.kt`, `strings.xml`), the symbols `mic`, `language`, `keyboard`
  and `backspace` exported from their `Icon/<name>` sets
- Modify: `core/navigation/…/Routes.kt` (`SearchRoute`, which the search key opens too), `settings.gradle.kts`, `app/build.gradle.kts`
- Test: `SearchModelTest.kt`, `SuggestTest.kt`, `LayoutsTest.kt`, `KeyboardTest.kt`, `QueryTest.kt`

**Interfaces:**
- Consumes: `Search` (Task 3).
- Produces:

  ```kotlin
  data class Suggestion(val text: String, val past: Boolean)
  internal fun suggest(words: String, past: List<String>, service: List<String>): List<Suggestion>
  internal enum class Letters { Latin, Russian, Ukrainian }                     // Letters.of(language: String)
  internal enum class Signs { Letters, Digits, Accents }
  internal class SearchModel(search: Search, connection: Connection, saved: SavedStateHandle) : ViewModel {
      val words: StateFlow<String>
      val suggestions: StateFlow<List<Suggestion>>
      /** The results of the last words that brought any; null before the first. */
      val found: StateFlow<Found?>                                              // Found(words: String, feed: FeedLoader<Card>)
      fun type(text: String); fun erase(); fun forget(past: Suggestion)
  }
  ```

- [ ] **Step 1: Write the failing tests:**
  - *The model,* with a virtual clock: nothing is asked before 150 and 500 ms; ten letters in a row ask once each; an answer to
    older words is dropped; results stay until newer ones have a row; an error or no network while typing leaves the page as
    it is; `erase` takes a whole emoji or accented letter; past 200 letters nothing more is typed.
  - *`suggest`:* with no words, the last four past ones; else at most two past ones that begin with the words, whatever their
    capitals, then the service's, without doubles, four in all.
  - *The layouts:* each has 33 signs, the accents and digits as drafts 03 and 04; `ru` opens Russian, `uk` Ukrainian, all others
    Latin; the globe goes round and leaves digits and accents; Cyrillic has no accents key.
  - *The keyboard:* the table of "What the remote does", key by key, the space bar being under four or five others; Up from the
    space bar goes back to the key you came from; a held arrow stops at the edge; a held OK repeats on `backspace` alone;
    the letters of a real keyboard type. Each key is one node that says its sign, or what it does.
  - *The headline:* display-large emphasized, then medium, then small, then its start fades; with nothing typed, the caret and
    "Search" in grey; the caret does not blink.
- [ ] **Step 2: Run them:** `./gradlew :feature:search:testDebugUnitTest --offline` → FAIL to compile. **Step 3: Implement. Step 4:
  Run them** → PASS; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "Cathode's own keyboard, with suggestions beside it"`

### Task 7: The results, and coming back to them

**Files:**
- Create: `feature/search/…/SearchPage.kt`; Modify: `SearchModel.kt`, `SearchFeature.kt`
- Test: `SearchPageTest.kt`, `SearchModelTest.kt`, `SearchPictureTest.kt`

**Interfaces:**
- Consumes: `NavController.open` (Task 5), `VideoRows(resting)`, `RowsState.scrolledAway`, `Above(takesFocus = false)`.
- Produces: `SearchModel.stage: StateFlow<Stage>` (`Typing`, `Results`), `fun choose(words: String)`, `fun toResults()`,
  `fun toKeyboard()`.

- [ ] **Step 1: Write the failing tests:**
  - While typing the rows rest 200 dp lower, with neither title nor focus; Down brings them up as the keyboard goes, on the card
    you were on, with the caret gone. The headline stays, then goes away with the first row.
  - `choose` puts the words in the headline, searches with `quiet = false`, and shows draft 05 until the first row is there.
    `toResults` with the typed words' results asks for nothing and calls `keep`; without them it searches as `choose` does.
  - Nothing found is draft 07; offline and error are the pages of today under the headline; OK on each, Up and Back lead to the
    keyboard, with the words and the caret.
  - A result opened and left: the same words, rows and card. After `SavedStateHandle` is all that is left: the words and the
    stage, and the results asked for again, quietly.
  - The account changed: the past searches are read again.
- [ ] **Step 2: Run them** → FAIL. **Step 3: Implement;** the rail's item is `SearchRoute`, `order = 1`. **Step 4: Run them** → PASS.
- [ ] **Step 5: Compare** with drawings 05 to 07, 45, 46 and drafts 01 to 07; `scripts/check.sh --quick` → PASS.
- [ ] **Step 6: Commit:** `git commit -m "Search shows what it finds, and keeps your place"`

### Task 8: Voice, and Android's keyboard

**Files:**
- Create: `feature/search/…/{Ear,AndroidEar,Listening,TypedByAndroid}.kt`, `feature/search/src/main/AndroidManifest.xml`,
  `core/navigation/…/SearchKey.kt`
- Modify: `SearchModel.kt`, `SearchPage.kt`, `Keyboard.kt`, `app/…/MainActivity.kt`, `app/…/shell/Shell.kt`, `DrawnAhead.kt`
- Test: `ListeningTest.kt`, `AndroidEarTest.kt`, `SearchKeyTest.kt`, `SearchPictureTest.kt`

**Interfaces:**
- Produces:

  ```kotlin
  internal interface Ear {
      /** Whether this TV has a recogniser. */
      val isThere: Boolean
      /** Ends after [Heard.All], or fails with a [Deaf]. Leaving it lets the microphone go. */
      fun listen(): Flow<Heard>
  }
  internal sealed interface Heard { data class Level(val share: Float); data class SoFar(val words: String); data class All(val words: String) }
  internal class Deaf(val why: Why) : Exception() { enum class Why { NotUnderstood, NotAllowed, Offline, Broken } }
  /** The search key, from the activity that hears it to the page that then listens. */
  @Singleton class SearchKey { val pressed: StateFlow<Boolean>; fun press(); fun taken() }
  ```

- [ ] **Step 1: Write the failing tests:**
  - The voice key asks Android for the microphone the first time only, then listens as drawing 08; the shape behind swells with
    the voice, in its layer alone; words show as they come (draft 08); all of them are a `choose`.
  - OK takes what is heard so far; Back, the rail and leaving Cathode let the microphone go. Silence, or a recogniser that
    never answers, ends after 10 s in draft 09. No network is the offline page; not allowed is draft 10, whose button opens
    Cathode's page in Android's settings, and coming back allowed listens at once.
  - No recogniser: no voice key, and a wider space bar.
  - Android's keyboard opens on the headline with the words in it; Enter searches, Back returns to Cathode's with what was typed.
  - The search key opens Search from any page and listens; over a video it does nothing here.
  - Nothing heard is logged.
- [ ] **Step 2: Run them** → FAIL to compile. **Step 3: Implement.** The manifest has `RECORD_AUDIO`, the microphone as a feature not
  required, and a query for `android.speech.RecognitionService`, without which Android 11 hides it. **Step 4: Run them** → PASS.
- [ ] **Step 5: Compare** with drawing 08 and drafts 08 to 10; `scripts/check.sh --quick` → PASS.
- [ ] **Step 6: Commit:** `git commit -m "Search by voice, or with Android's keyboard"`

### Task 9: On the devices, and what the documents say

**Files:**
- Modify: `scripts/{smoke.sh,smoothness.sh,smoothness.py}` and their tests, `app/…/SmokeRun.kt`,
  `app/src/main/baseline-prof.txt`, `AGENTS.md`, the spec, `docs/design-system.md`

- [ ] **Step 1: The scripts.** `smoke.sh` gains `PASS search` (a quiet search for the first test video, and the page of a channel
  among what it finds), with counts only, or `SKIP search` when somebody is signed in. `smoothness.sh --search` opens Search from the rail, holds an arrow across the
  keys, types three letters, goes down to the results and through them, back up, then into a channel and down its page; the
  search it leaves among the past ones is removed at its end.
- [ ] **Step 2: On `emulator-5582`, signed out, with the shrunk APK,** beside the drawings: all of the remote's table; the odd
  words of Review Focus 2; suggestions and results with the network cut and back; Cathode stopped by Android and opened
  again; a channel with everything, one with nothing, a playlist that goes on by itself; the microphone refused, then
  allowed; Android's keyboard.
  **Not tried, and listed so in the report, until Andrian says otherwise:** typing while signed in, with the account's search
  history then looked at on their phone; a search you mean while signed in; Subscribe on a channel's page.
- [ ] **Step 3: The documents.** `AGENTS.md`: the two modules, `Card`, `--search`, and that what is searched for goes in no log. The
  spec: what "Decisions" adds. `docs/design-system.md`: what is in code now.
- [ ] **Step 4: One review of the whole branch** by a model at least as strong as the author's; its findings fixed.
- [ ] **Step 5: Ask Andrian for a run on the Shield,** saying whether somebody is signed in there, since it types a search:
  `smoothness.sh --search` under its limits; voice from the key on the screen,
  spoken by Andrian; what the remote's microphone button does. Then back to sleep.
- [ ] **Step 6:** `scripts/check.sh` → PASS. Commit: `git commit -m "The documents say how Search and channels work"`. Show Andrian
  the running app, and ask before pushing.
