# Beside the Video Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** While a video plays you read its comments, its description or its live chat, save it to a playlist, and open the
card of its channel, all beside it.

**Architecture:** The stage and its pane exist since plan 2, with Settings and Captions; five more panes join them. The
engine already asks the service for all that is known of a video as it opens, and tells only its own controllers: the
bridge listens there and gives it to the player as `About`, which carries the comments and the chat to read. Your playlists
and the wait at a video's end are the bridge's too. "Go to channel" is the app's: it closes the player and opens the page.

**Tech Stack:** as plans 1 to 4. Nothing new ships.

**Spec:** `2026-12-17-cathode-design.md` ("Side panels", "Channel", "The player"), `docs/design-system.md`, and the approved
drawings 11, 12, 17 and 19 to 22, which win over both. This is plan 5 of the seven listed in `2026-12-22-home-and-live.md`.

## Decisions

**What the drawings do not show.** Nine drafts are for Andrian to approve with this plan (`.superpowers/beside/`, git-ignored,
made of approved components); they go into `design/cathode.figcraft` in Task 1:

| Draft | What it settles |
|---|---|
| 01 The replies | "24 replies" in place of "Comments"; first the comment you opened, in grey, then the replies, the focus on the first |
| 02 A long comment | it goes on under the pane's end; Down scrolls it to its end, and only then goes to the next |
| 03 On their way | the title stays, the moving shape under it; the same for the replies and for your playlists |
| 04 They did not come | why, in a line under the title, and "Try again"; the same for the replies and for your playlists |
| 05 Further down a description | the title stays and the text goes under it; numbers and channel come back at the top |
| 06 Nobody has written yet | one line; the same where a video has no comments yet, or you no playlists |
| 07 Controls | a video that is in one of your playlists has a filled bookmark on deep red; without comments their button is dim |
| 08 Controls, nobody signed in | the channel, Description, comments, captions and settings: Subscribe, like, dislike and Save need an account |
| 09 A channel you don't follow | its picture in the shape the channel has everywhere else, and Subscribe in red; signed out only "Go to channel" |

**What the remote does**

| On | OK | Up, Down | Back |
|---|---|---|---|
| the channel's picture, Description, comments or chat, Save | opens it beside the video | the seek bar, Up next, as for the other buttons | the video |
| a comment | its replies, if it has any | the one before or after; a long one scrolls first | the controls |
| a reply | | the same | the comments, on the one you opened |
| a description's channel | its card | Down: the text | the controls |
| a description's text | | scrolls; Up at its top: the channel | the controls |
| the live chat | | | the controls |
| a playlist | puts the video in it, or takes it out | the one before or after | the controls |
| Go to channel | closes the player and opens the channel's page | | the controls or the description, where you came from |

- Back on the controls, the focus is on the button that opened the pane. Play and pause work from every pane, and leave it open.
- **The next video waits while a pane is open,** Settings and Captions included, and starts when you close it, as in
  SmartTube. If you go to another video yourself, with the remote's Next, the pane closes: what it said was of the one before.
  Settings and Captions stay.
- Opened again for the same video, the comments are as you left them. The live chat starts from its latest messages.
- After "Go to channel", Back leads to the page the video was opened from.

**Comments** are the service's top ones, twenty at a time; the next twenty are asked for five before the end. The figures
("1.2K", "24 replies", "3 months ago") are the service's words. An author the service does not name has a picture and no
name. **The live chat** arrives in lots every few seconds; the messages of a lot come in one by one until the next, four a
second at most, and when more are waiting than that, the oldest are skipped. Authors named after a website are left out, as
in SmartTube. Custom emoji are pictures, which the engine does not give: a message of these alone is left out.

**A description's numbers.** The service sends sentences ("23M views", "Published on Nov 10, 2014"). The figure or the date is
found in it by the rules of the TV's language and shown large, over Cathode's own word (likes, views or watching, published
or started). Where none can be told apart the sentence shows whole, small. Links and times in the text are only text.

**Saving** shows at once and goes back if the service does not take it, as a like does. New playlists are not made here.

**Modules**

| Module | What it gains |
|---|---|
| `:core:model` | `About`, `Figure`, `Comment`, `Replies`, `ChatMessage`, `Page`, `Pages`, `PlaylistChoice`; three calls of `Player` |
| `:core:engine` | `EngineEar`, `AboutMapping`, `Figures`, `EngineComments`, `EngineChat`, `Saves`, `HeldEnd` |
| `:core:designsystem` | `AvatarButton`; a check on `Option`; six icons |
| `:core:feed` | `HeldKey` and `Turns`, now for the panes too |
| `:core:navigation` | `ChannelCall`, from the player to the shell |
| `:feature:player` | five panes, and which of them is open |
| `:app` | from the player to a channel's page |

## Global Constraints

- All of `AGENTS.md`. Above all: `engine/smarttube` is never edited; only `:core:engine` sees engine types; tests first; a
  Kotlin warning fails the build; `scripts/check.sh --quick` ends in `Checks: PASS` before every commit, the whole
  `scripts/check.sh` before a push.
- No service is named in code, docs, labels or commits (`scripts/check-names.sh`).
- **What people write goes in no log,** comment, chat or description, nor who wrote it, nor the name of a playlist. Errors log
  their class only.
- **Nothing is tried on Andrian's real account until they say so** (2026-12-23): no saving, no Subscribe, no like, no video
  played signed in. `emulator-5582` is signed out and is for trials; `emulator-5580` stays signed in and is left alone.
- Sizes, colours and springs come from the tokens; px in the drawings = dp × 2 = sp × 2. The pane is 360 dp wide.
- Smoothness: at most 3 % of frames over 16.7 ms and none over 50 ms, on the Shield. A step in a pane lays out no text that
  was laid out before: it moves layers.
- Devices: `emulator-5580` and `emulator-5582`; the Shield only with Andrian's OK. Never an emulator and Gradle at once.
- No download: Gradle runs `--offline`. Of the running Gradle processes, only those of this worktree are ever stopped.

## Review Focus

1. **The video changes or ends while you read:** what was asked for the one before never shows under the new one, and after the
   end closing the pane starts exactly one video, also when you had sought back meanwhile (Tasks 4 and 5).
2. **Odd comments:** ten thousand letters, only emoji, right to left, no author, no likes, empty. Each can be read to its end
   and left with Up and Down (Tasks 3 and 8).
3. **Keys faster than the network:** Back while the replies are on their way, OK twice, Down past the last comment that has
   come: nothing opens late, and the focus is never lost (Task 8).
4. **A chat of thousands an hour, left open for hours:** what is kept stays bounded, nothing stutters, and closing the pane
   stops the asking (Tasks 3 and 9).
5. **A playlist pressed twice quickly, or without a network:** in the end it shows what the service has (Task 4).

---

### Task 1: The drawings and six icons

**Files:**
- Modify: `design/cathode.figcraft` (FigCraft only), `docs/design-system.md`
- Create: `core/designsystem/src/main/res/drawable/symbol_{comment,forum,bookmark,bookmark_filled,check,chevron_right}.xml`

- [ ] **Step 1:** `docs/design-system.md`, under "Components": what a `Pane` says in place of its content (words in body-medium,
  `on-surface-variant`, a small button `step/8` under them); the channel card's picture is a `Channel picture` at `avatar/page`;
  the bookmark's two looks; a `Comment` with the focus has no last line.
- [ ] **Step 2:** `python .superpowers/beside/draw.py --publish`, from the main checkout with `CATHODE_WT` set to this worktree:
  the drafts join the States page under "Beside the video, in other moments".
- [ ] **Step 3:** `python .superpowers/search/icons.py comment forum bookmark bookmark_filled check chevron_right`, likewise.
- [ ] **Step 4:** `python3 scripts/check-tokens.py` → OK; `scripts/check.sh --quick` → `Checks: PASS`.
- [ ] **Step 5: Commit:** `git commit -m "The design has the last screens beside the video"`

### Task 2: What is known of a video, from the engine

**Files:**
- Create: `core/model/…/About.kt`, `core/engine/…/{EngineEar,AboutMapping,Figures}.kt`
- Modify: `core/model/…/Player.kt`, `core/engine/…/{EnginePlayback,Shown}.kt`, `core/testing/…/PlayerSamples.kt`
- Test: `EngineEarTest.kt`, `AboutMappingTest.kt`, `FiguresTest.kt`, `ShownTest.kt`

**Interfaces:**
- Produces:

  ```kotlin
  /** What the service says of a video beyond its card; what it does not say is null. */
  data class About(
      val channel: Channel?, val likes: String?, val views: Figure?, val published: Figure?, val description: String,
      val comments: Pages<Comment>?,          // null: turned off
      val chat: Flow<ChatMessage>?,           // only of a stream that is live, or about to be
  )
  /** A sentence of the service, and what in it is the figure; null when that cannot be told apart. */
  data class Figure(val text: String, val value: String?)
  fun interface Pages<out T> { suspend fun load(): Page<T> }
  data class Page<out T>(val items: List<T>, val next: Pages<T>?)
  data class Comment(val id: String, val author: String, val pictureUrl: String?, val age: String, val text: String,
      val likes: String, val replies: Replies?)
  data class Replies(val count: String, val pages: Pages<Comment>)
  data class ChatMessage(val id: String, val author: String, val pictureUrl: String?, val text: String)
  // PlayerState gains: val about: About? = null
  ```
- `internal fun MediaItemMetadata.toAbout(comments: (key: String) -> Pages<Comment>, chat: (key: String) -> Flow<ChatMessage>): About`
- `internal fun countIn(text: String, locale: Locale): Figure`, `internal fun dateIn(text: String, locale: Locale): Figure`
- `internal class EngineEar(private val hear: (MediaItemMetadata) -> Unit) : BasePlayerController()`, with `fun joinTo(presenter: PlaybackPresenter)`

- [ ] **Step 1: Write the failing tests:**
  - `FiguresTest`: `countIn("23M views", US).value == "23M"`, `"636 watching"` → `"636"`, `"1,204 views"` → `"1,204"`,
    `("452 Mln di visualizzazioni", ITALY)` → `"452 Mln"`, `("4.5億 回視聴", JAPAN)` → `"4.5億"`, `"No views"` → `null`.
    `dateIn("Published on Nov 10, 2014", US).value == "Nov 10, 2014"`, `"Started streaming on Jan 13, 2026"` →
    `"Jan 13, 2026"`, `("Pubblicato il 10 nov 2014", ITALY)` → `"10 nov 2014"`, `"Premieres in 2 hours"` → `null`.
  - `AboutMappingTest`: all of it; nothing of it (each null, the description empty); no comments key → `comments` null; a chat
    key on a stream that is over → `chat` null and its comments; a channel without an id → null.
  - `EngineEarTest`: joined to the engine's own presenter it hears `onMetadata` once, and joined twice still once. This is the
    test that says so when the engine's list of listeners has changed its name.
  - `ShownTest`: `about` is that of the video that plays; what comes for the one before is dropped; `onNewVideo` empties it.
- [ ] **Step 2: Run them:** `./gradlew :core:engine:testDebugUnitTest --offline` → FAIL to compile.
- [ ] **Step 3: Implement.** The presenter tells only the controllers in its private list `mEventListeners`: the ear adds
  itself there by reflection, once, and gives what it hears to the player screen that has the `Turn`; the release build
  keeps the engine whole and unrenamed (`proguard-rules.pro`). A count's abbreviations are those of ICU's
  `CompactDecimalFormat` for the language, and `K`, `M`, `B`; a date is what ICU's medium format parses at some place of the text.
- [ ] **Step 4: Run them** → PASS; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The player knows what the service says of its video"`

### Task 3: Comments and the live chat, from the engine

**Files:**
- Create: `core/engine/…/{EngineComments,EngineChat}.kt`; Test: `EngineCommentsTest.kt`, `EngineChatTest.kt`

**Interfaces:**
- Consumes: `Pages`, `Page`, `Comment`, `ChatMessage` (Task 2).
- Produces: `internal class EngineComments(service: () -> CommentsService, io) { fun of(key: String): Pages<Comment> }`,
  `internal class EngineChat(service: () -> LiveChatService, io) { fun of(key: String): Flow<ChatMessage> }`

- [ ] **Step 1: Write the failing tests,** with what was seen on 2026-12-23 (made-up words):
  - A page of twenty with a next key; the last has none. The first reply of a page has only nulls: left out. `isEmpty` →
    `replies` null; otherwise the count is the service's, its non-breaking spaces made plain.
  - No author → `author == ""`; no likes → `likes == ""`; a blank text → left out; the same id twice → once.
  - An engine that answers with nothing → `load()` fails; cancelled, it asks no more.
  - The chat: messages without an id or with a blank text are left out, one that comes again too; authors with `.com` or `. xyz`,
    in any case, are left out; cancelling the collection disposes the engine's; what it says is never logged.
- [ ] **Step 2: Run them** → FAIL. **Step 3: Implement. Step 4: Run them** → PASS; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The comments and the live chat, from the engine"`

### Task 4: Your playlists, and the end that waits

**Files:**
- Create: `core/engine/…/{Saves,HeldEnd}.kt`; Modify: `core/model/…/Player.kt`,
  `core/engine/…/{EnginePlayback,EngineScreen,Shown}.kt`, `core/testing/…/FakePlayer.kt`
- Test: `SavesTest.kt`, `HeldEndTest.kt`, `EngineScreenTest.kt`

**Interfaces:**
- Consumes: `Wish`.
- Produces, in `Player`:

  ```kotlin
  /** Your playlists, Watch later first, again at each change; it fails when they cannot be read. Only with [PlayerState.yours]. */
  fun playlists(): Flow<List<PlaylistChoice>>
  /** Shows at once in [playlists]; what the service does not take goes back. */
  fun setSaved(playlist: PlaylistChoice, saved: Boolean)
  /** Says whether something is read beside the video: until it is not, the video that follows waits. */
  fun reading(beside: Boolean)
  // PlayerState gains: val saved: Boolean = false — the video is in one of your playlists
  data class PlaylistChoice(val id: String, val title: String, val has: Boolean)
  ```
- `internal class HeldEnd(private val engine: PlayerEventListener, private val ended: () -> Boolean) : PlayerEventListener by engine`,
  with `var held: Boolean`: `ExoPlayerController` gets it in place of the presenter.

- [ ] **Step 1: Write the failing tests:**
  - `SavesTest`: the list as the service gives it; one toggled shows at once and asks once; toggled twice before the answer, the
    service hears of the last word only; a failure goes back; Watch later makes `Kind.WatchLater` outdated, another
    `Kind.Playlist`; another video's answers change nothing; `saved` follows the toggles.
  - `EngineScreenTest`: the engine's button `action_playlist_add`, on or off, is `saved`; with nobody signed in it is not.
  - `HeldEndTest`: held, the end does not reach the engine; let go while the video is still at its end, it does, once; let go
    after a seek back or on another video, it does not; not held, it goes through at once.
- [ ] **Step 2: Run them** → FAIL. **Step 3: Implement. Step 4: Run them** → PASS; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "A video goes in your playlists, and the next one waits while you read"`

### Task 5: The controls, and which pane is open

**Files:**
- Create: `core/designsystem/…/component/AvatarButton.kt`, `feature/player/…/PaneParts.kt` (`Pane`, moved from `Panes.kt`; `Says`; `PaneLoading`)
- Modify: `feature/player/…/{Controls,PlayerScreen,PlayerScreenState,Panes}.kt`, its strings, `PlayerSamples.kt`
- Test: `ControlsTest.kt`, `PlayerScreenStateTest.kt`, `PlayerScreenTest.kt`, `AvatarButtonTest.kt`

**Interfaces:**
- Consumes: `PlayerState.about`, `.saved`, `Player.reading` (Tasks 2 and 4).
- Produces: `Showing.{Comments, Chat, Description, Save, Channel}`, `val Showing.isBeside: Boolean`;
  `PlayerScreenState.open(pane: Showing)` in place of `openSettings()` and `openCaptions()`; `Places.of(pane: Showing): FocusRequester`;
  `@Composable fun AvatarButton(name: String, pictureUrl: String?, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true)`;
  `@Composable fun Says(words: String, action: String? = null, onAction: () -> Unit = {}, entry: FocusRequester)`.

- [ ] **Step 1: Write the failing tests:**
  - The buttons of drawings 11 and 12 and of drafts 07 and 08, in their order; before `about` is known the picture shows the
    channel's initial, and it, Description and comments cannot be pressed; `chat` puts "Live chat" in place of "Comments".
  - Each opens its pane, `reading(true)` is said once, and Back gives the focus back to it and says `reading(false)`.
  - The channel's card opened from the description goes back to the description, opened from the picture to the controls.
  - Another video while a pane of the last one is open → the video alone; Settings and Captions stay, as now.
  - Pause and play with the remote's keys leave a pane open; the video's end does too.
  - Signed out while Save is open → the controls.
- [ ] **Step 2: Run them:** `./gradlew :feature:player:testDebugUnitTest :core:designsystem:testDebugUnitTest --offline` → FAIL.
- [ ] **Step 3: Implement.** The panes show their title and nothing else yet. **Step 4: Run them** → PASS, the pictures beside
  drawings 11, 12 and drafts 07, 08 (`scripts/compare-pictures.py`), looked at; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The player's controls open what stands beside the video"`

### Task 6: Save to, and the channel's card

**Files:**
- Create: `feature/player/…/{SavePane,ChannelPane}.kt`, `core/navigation/…/ChannelCall.kt`
- Modify: `core/designsystem/…/component/Option.kt`, `PlayerScreen.kt`, `app/…/{PlaybackActivity,MainActivity}.kt`, `app/…/shell/Shell.kt`
- Test: `SavePaneTest.kt`, `ChannelPaneTest.kt`, `OptionTest.kt`, `app/…/ChannelCallTest.kt`

**Interfaces:**
- Consumes: `Player.playlists`, `setSaved` (Task 4); `Says`, `PaneLoading` (Task 5); `ChannelPicture`, `ChannelRoute`.
- Produces: `PlayerScreen(player, onLeave, onChannel: (Channel) -> Unit, video)`;
  `OptionColumn(options, chosen: Set<Int>, onChoose, modifier)` with a check on the chosen ones, beside the one for a single choice;
  `class ChannelCall { val waiting: StateFlow<Channel?>; fun call(channel: Channel); fun take(): Channel? }`, a singleton as `SearchKey` is.

- [ ] **Step 1: Write the failing tests:**
  - Save: loading, then the playlists with the focus on the first; OK checks and unchecks, and the focus stays; they fail → draft
    04's line and "Try again", which asks again; none → "No playlists yet."; thirty of them scroll under the fade.
  - The card: drawing 22 and draft 09, the focus on "Go to channel"; Subscribe as in the controls; without `yours` no
    Subscribe; without subscribers no line for them; the picture's shape is that of the channel's page.
  - "Go to channel" closes the player and the shell opens that channel's page, once; when it is already the page underneath,
    no second one is added; the same after Android has stopped the main screen; Back leads where the video was opened.
- [ ] **Step 2: Run them** → FAIL. **Step 3: Implement.** The player's activity starts `MainActivity` with the channel in the
  intent (`CLEAR_TOP`, `SINGLE_TOP`) and finishes. **Step 4: Run them** → PASS, pictures looked at; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "Save to a playlist, and the channel's card, beside the video"`

### Task 7: The description

**Files:**
- Create: `feature/player/…/{DescriptionPane,Reading}.kt`; Test: `DescriptionPaneTest.kt`, `ReadingTest.kt`
- Modify: `core/feed/…/ByRemote.kt` (`HeldKey` becomes public), `core/designsystem/…/component/Remote.kt` (`saysAll` too)

**Interfaces:**
- Consumes: `About`, `Figure`; `PlayerScreenState.open(Showing.Channel)`.
- Produces: `@Stable internal class Reading`: how far a text taller than its room is scrolled. `fun step(down: Boolean): Boolean`
  moves it by three lines (a held key ten times a second, as `HeldKey`) and is false at that end; `val offset: Float` is read
  only by layers. The comments use it too (Task 8).

- [ ] **Step 1: Write the failing tests:**
  - Drawing 20: three numbers with "likes", "views", "published"; live, "watching" and "started"; what is not known is left out; a
    `Figure` without a value shows its text whole in body-medium; numbers too wide for one line wrap.
  - The focus is on the channel; OK opens its card. Down goes to the text and scrolls it; at its end it stays; Up at its top gives
    the focus back to the channel. A text that fits does not take the focus. No description → the numbers and the channel.
  - Draft 05: scrolled, it fades under the title; read aloud, the text is one node.
  - Five thousand letters: opening the pane lays the text out once, not on the main thread's first frame, and a step not at all.
- [ ] **Step 2: Run them** → FAIL. **Step 3: Implement. Step 4: Run them** → PASS, pictures looked at; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The description, beside the video"`

### Task 8: The comments and their replies

**Files:**
- Create: `feature/player/…/{CommentsPane,CommentCard,CommentsState,PagesLoader}.kt`
- Modify: `PlayerScreen.kt`, `PlayerScreenState.kt`, `PlayerSamples.kt` (drawing 19's comments), `core/feed/…/ByRemote.kt`
  (`Turns`, `rememberTurns` and what shows an item in its turn become public)
- Test: `PagesLoaderTest.kt`, `CommentsStateTest.kt`, `CommentsPaneTest.kt`

**Interfaces:**
- Consumes: `Pages`, `Comment`, `Reading`, `Says`, `PaneLoading`; `Turns` of `:core:feed`.
- Produces: `internal class PagesLoader<T>(first: Pages<T>, scope: CoroutineScope, private val id: (T) -> Any)` with `val state: StateFlow<Listed<T>>`
  (`Loading`, `Failed`, `Items(items, more: Boolean)`), `fun reload()`, `fun more()`;
  `internal class CommentsState(about: About, scope)`, kept as long as the video plays: `current`, `thread: Comment?`,
  `fun openReplies(): Boolean`, `fun back(): Boolean`, `fun step(down: Boolean)`.

- [ ] **Step 1: Write the failing tests:**
  - The loader: what it has twice shows once; `more()` twice asks once; a page that fails leaves what is there and is asked for
    again at the next step; a first page that fails is `Failed`; none at all is `Items` of nothing; up to five empty pages
    in a row are passed over.
  - Drawing 19: the first comment whole with likes and replies, the others in three lines at most and without; the comment you are
    on is at the top, those before it out of sight, and at the end of the list the last one still is.
  - A comment taller than the pane scrolls to its end before Down leaves it, and from below Up comes to its end first.
  - OK opens the replies: draft 01; the comment you opened cannot take the focus; a comment without replies does nothing; Back
    returns to the same comment, also while they are on their way, and what then arrives opens nothing.
  - Down at the last comment that has come stays there, and goes on once more are there. Closed and opened again: the same comment.
  - An empty author, no likes, right-to-left text, ten thousand letters: drawn, and read aloud as one node (`saysAll`).
  - With twenty comments there, a step composes at most one more and lays out no text twice.
- [ ] **Step 2: Run them** → FAIL. **Step 3: Implement.** Each comment's two looks are laid out when it is made, a few with each
  frame and off the main thread's first one; a step swaps them and moves the column's layer on the spring of `Cursor`.
- [ ] **Step 4: Run them** → PASS, pictures beside drawing 19 and drafts 01 to 04, looked at; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The comments and their replies, beside the video"`

### Task 9: The live chat

**Files:**
- Create: `feature/player/…/{ChatPane,ChatState}.kt`; Modify: `PlayerSamples.kt` (drawing 21's messages)
- Test: `ChatStateTest.kt`, `ChatPaneTest.kt`

**Interfaces:**
- Consumes: `About.chat`, `ChatMessage`, `Says`, `PaneLoading`.
- Produces: `internal class ChatState(chat: Flow<ChatMessage>)` with `val messages: List<ChatMessage>` and `suspend fun follow()`.

- [ ] **Step 1: Write the failing tests** (virtual time):
  - The first lot shows at once, its last ten or so. Eight messages in a later lot come 250 ms apart; with forty waiting, only the
    newest eight still come. Never more than fifty are kept.
  - Drawing 21: the newest at the bottom, the oldest fading under the title; a new one moves the others up on one layer; each
    message is composed and laid out once. Loading for eight seconds, then draft 06's line; a message later replaces it.
  - The pane closes → the collection ends; it opens again → from the latest. Up, Down, Left, Right and OK do nothing, Back leaves.
  - Read aloud, the pane is one node with the last message only.
- [ ] **Step 2: Run them** → FAIL. **Step 3: Implement. Step 4: Run them** → PASS, pictures looked at; `scripts/check.sh --quick` → PASS.
- [ ] **Step 5: Commit:** `git commit -m "The live chat, beside the video"`

### Task 10: On the devices, and what the documents say

**Files:**
- Modify: `scripts/{smoke.sh,smoothness.sh,smoothness.py}` and their tests, `app/…/{SmokeRun,MainActivity}.kt`,
  `core/engine/…/EnginePlayback.kt`, `core/designsystem/…/component/DrawnAhead.kt`, `app/src/main/baseline-prof.txt`,
  `AGENTS.md`, the spec, `docs/design-system.md`

- [ ] **Step 1: The scripts.** What `MainActivity.EXTRA_VIDEO_ID` opens, which only scripts do, plays in the engine's incognito: it
  joins no history. `smoke.sh` gains `PASS beside` (a first page of comments, the replies to one, a description), counts
  only. `smoothness.sh --player` also opens the comments, goes down eight and back, into the replies and out, and scrolls the
  description; `--chat <video id>`, of a stream that is live, measures thirty seconds of its chat.
- [ ] **Step 2: On `emulator-5582`, signed out, with the shrunk APK,** beside the drawings: all of the remote's table; a video with
  thousands of comments, one with its comments off, a very long description, a busy chat and a quiet one; the network cut
  and back in each pane; the end of a video while reading; Go to channel and Back; the odd comments of Review Focus 2.
  **Not tried, and listed so in the report, until Andrian says otherwise:** saving to a playlist, the filled bookmark, Subscribe on
  the card, and that a script's video stays out of the history of who is signed in.
- [ ] **Step 3: The documents.** `AGENTS.md`: the panes, `EngineEar` and its test, that what people write goes in no log, `--chat`. The
  spec: what "Decisions" adds. `docs/design-system.md`: what is in code now.
- [ ] **Step 4: One review of the whole branch** by a model at least as strong as the author's; its findings fixed.
- [ ] **Step 5: Ask Andrian for a run on the Shield,** saying that it plays two videos there while their account is signed in, that
  they should stay out of its history, and that this was only read in the engine's code: `smoothness.sh --player` and
  `--chat` under the limits. Then back to sleep.
- [ ] **Step 6:** `scripts/check.sh` → PASS. Commit: `git commit -m "The documents say how the panes beside the video work"`. Show
  Andrian the running app, and ask before pushing.
