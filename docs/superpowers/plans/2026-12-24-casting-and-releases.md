# Casting and Releases Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A phone casts to Cathode, also when Cathode is closed; and Cathode is published as signed releases that it finds
and installs by itself.

**Architecture:** Two pieces that do not know each other, each behind an interface of `:core:model`. Casting is the
engine's own listener, turned on and off by the bridge, kept alive by a small service of `:app`. Updates are a new
`:core:update`, ported from Xtra TV, over GitHub's releases, which a new workflow publishes from a tag. Settings gains
three rows, and a new `:feature:update` asks its question over any page.

**Tech Stack:** as plans 1 to 6. Nothing new ships: the updater uses the platform's `HttpURLConnection` and `org.json`.

**Spec:** `2026-12-17-cathode-design.md` ("Casting", "Releases", "Settings", "Questions, waiting and errors"),
`docs/design-system.md`, and the approved drawings 30, 31 and 32, which win over both. This is the last plan of the seven
listed in `2026-12-22-home-and-live.md`.

## Decisions

**What casting, waking and updates set belongs to the TV,** not to an account: the link is between a phone and this TV,
the permission is Android's for the app, and a cast can come before anybody has opened Cathode. (Andrian's "settings
belong to an account" holds for the other rows.)

**When this TV listens.** The engine listens while its own "device link" is on. The bridge alone turns that on and off:

| | Cathode in front | Cathode behind, or closed |
|---|---|---|
| no phone linked | only while a code shows | no |
| linked, "Wake up" off | yes | no |
| linked, "Wake up" on and allowed | yes | yes, by the service |

**When a phone counts as linked:** when one connects, which the engine writes in its own data, or when "Done" is pressed
under a code: some phones only store the TV and connect at the first cast. Back leaves things as they were.

**Waking**

- The service is Cathode's own (`CastingService`), of type `connectedDevice`: Android lets that one start at boot, and not
  the engine's `mediaPlayback`. The engine's service and receiver stay out of the manifest.
- The permission is "Display over other apps". Android 8 and 9 do not need it. A TV without that settings screen says so.
- The engine does not turn the screen on without an activity, so the player's does it for a cast, and only for a cast.
- The engine brings the player back 5 s after a cast has opened it. If you have left it by then it stays closed.

**Found in the trials on Android 11,** and in the second review:

- What a phone sends while nobody listens is lost. So the engine's 10 s before it listens are passed over (Cathode has
  waited 3 s by itself), and a network that comes ends the line's rest, which grows to half a minute without one.
- A cast may begin Cathode's task with the player. Android takes such a task for the player's for good, and from the pages
  opened in it no video would open: the player gives the task up to them (`relinquishTaskIdentity`).
- Pages opened over that player begin the task again, so that Back does not lead to it; over other pages they only go, and
  what was left is there again.
- With the player left, the phone's Pause, a place and subtitles do nothing; the engine would open the last video. Play
  brings it back.
- Android shows no notification of Cathode's from Android 13 on, since Cathode does not ask for that: Settings says that one
  shows only where it does.

**On the Shield** (2026-12-24, a script in the phone's place): a cast comes over the launcher, over the screen saver, and
while the Shield sleeps, which wakes the TV: 3.7 s to the picture with only the service running. Alone, as after a restart,
the service takes 96 MB and next to no processor time. After a video or the pages Cathode keeps 170 to 205 MB, for as long
as it waits. There Android's permission is on a list of all apps, not on a page of Cathode's own.

**Updates**

- **Looked for** as the pages show, once a day at most, and whenever OK is pressed on the row. Never by the service.
- **The question** comes by itself only over the pages, never over a video, and once no key has been pressed for 2 s: an OK
  meant for a card must not start an update. "Later" keeps it away for a day; the row in Settings ignores that. Android's
  own question is given up over a video, as after Home, and Cathode asks again over the pages.
- **The APK** is the first of the device's ABIs that the release has. Its SHA-256 is compared with the one GitHub gives;
  Android itself refuses another signature.
- **Versions** are `X.Y.Z`, code `X*10000 + Y*100 + Z`, as in Xtra TV. People read "1.0" for 1.0.0, and "1.0.1".

**Releases**

- A tag `vX.Y.Z` on `main` is a release; its message, lines of `- `, is what the question shows (six at most).
- Assets `cathode-arm64-v8a.apk` and `cathode-armeabi-v7a.apk`, so that `releases/latest/download/<name>` never changes.
- The key is a PKCS12 file, alias `cathode`, made and kept by Andrian; GitHub has it in two secrets. No assistant makes it,
  sees it or enters its password.

**Modules**

| Module | What it gains |
|---|---|
| `:core:model` | `Casting`, `Updates` |
| `:core:engine` | `EngineCasting` |
| `:core:update` | new: `GitHubUpdates` and its parts; it sees neither the engine nor a page |
| `:core:navigation` | `FeatureEntry.Over`, what a feature shows over every page |
| `:feature:settings` | the rows Link a phone, Wake up for a cast, Updates |
| `:feature:update` | new: the question |
| `:app` | `CastingService`, `CastingReceiver`; the bindings |
| `build-logic` | `CathodeRelease.kt`: version code and release key |

**Interfaces, for all tasks.** Tasks 1 and 2 each create theirs exactly so:

```kotlin
/** Casting from a phone to this TV. All of it is the TV's own, whoever is signed in. */
interface Casting {
    /** Whether a phone has been linked. */
    val linked: StateFlow<Boolean>

    /** Whether a cast is to open Cathode while the TV shows something else; what Android says of it is [permission]. */
    val wakes: StateFlow<Boolean>

    /** The code to enter on a phone, then that one has come. This TV listens meanwhile. Fails when no code comes. */
    fun link(): Flow<Linking>

    /** For whoever has entered the code, though the phone has not come yet. */
    fun setLinked()

    /** Every phone needs a new code from now on; [wakes] goes off. */
    suspend fun unlink()

    fun setWakes(on: Boolean)
    fun permission(): WakePermission

    /** Opens the TV's settings where the permission is given. */
    fun openSettings()
}

sealed interface Linking {
    /** Four groups of three digits, "482 917 306 554". */
    data class Code(val text: String) : Linking
    data object Linked : Linking
}

/** [Unavailable] on a TV that has no screen to give it on. */
enum class WakePermission { Granted, Missing, Unavailable }
```

```kotlin
/** Newer versions of Cathode, from its own releases. */
interface Updates {
    val state: StateFlow<UpdateState>

    /** Asks whether there is a newer one. Only when [asked] by hand does it count anew after "Later", or twice in a day. */
    suspend fun look(asked: Boolean)

    /** From an [UpdateState.Offer]: downloads it and hands it to Android, which asks too. */
    fun update()

    /** Leaves the offer, and a download under way. */
    fun later()

    /** Opens the TV's settings where Cathode is allowed to install; [update] goes on by itself once it is. */
    fun openSettings()
}

sealed interface UpdateState {
    data object Unknown : UpdateState
    data object Looking : UpdateState
    data object UpToDate : UpdateState
    data object NoAnswer : UpdateState

    sealed interface Offer : UpdateState { val version: NewVersion }
    data class Ready(override val version: NewVersion) : Offer
    data class Downloading(override val version: NewVersion, val bytes: Long, val total: Long) : Offer
    data class NotAllowed(override val version: NewVersion) : Offer
    data class Installing(override val version: NewVersion) : Offer
    data class Failed(override val version: NewVersion) : Offer
}

data class NewVersion(val name: String, val changes: List<String>)
```

## Global Constraints

- All of `AGENTS.md`. Above all: `engine/smarttube` is never edited; only `:core:engine` sees engine types; tests first; a
  Kotlin warning fails the build; `scripts/check.sh --quick` ends in `Quick checks: PASS` before every commit.
- No service is named in code, docs, labels or commits (`scripts/check-names.sh`). Our resources' names are not the
  engine's (`scripts/check-resources.py`).
- No code to enter, screen id, token or title of a video goes in a log: an error logs its class only.
- Commits are plain sentences that state the outcome, with no attribution of any kind.
- minSdk 26, targetSdk 37. armeabi-v7a stays under 16 MB.
- No download: Gradle runs `--offline`. Never an emulator and Gradle at once. Only this worktree's Gradle is ever stopped.
- **Nothing is tried on a real account:** `emulator-5580` stays signed in and is left alone; trials are on `emulator-5582`.
  The Shield only with Andrian's OK in chat. No push, tag, release or GitHub setting without it either.
- No page is drawn in code before Andrian has approved its drawing (Tasks 5 to 7 wait for Task 4).

## Review Focus

1. **Cathode left within 5 s of a cast that opened it:** the player does not come back. A cast that arrives while another
   video plays replaces it, in the same player (Task 1).
2. **The permission taken away later, in the TV's settings:** the service stops, the switch says so, and casts still work
   while Cathode is open (Tasks 1 and 5).
3. **The TV restarted without a network, or losing it for hours:** the service neither crashes nor spins, and a cast works
   again once the network is back (Task 1).
4. **A download cut short, a full disk, or Android's own question answered "Cancel":** the question says so, nothing is
   left in the cache, and the update can be tried again (Tasks 2 and 6).
5. **A release without an APK for this TV, a tag that is not a version, or notes of forty lines:** no offer, no offer, and
   six lines (Task 2).

---

### Task 1: Casting

**Files:**
- Create: `core/model/.../Casting.kt`, `core/engine/.../EngineCasting.kt`, `core/testing/.../FakeCasting.kt`,
  `app/.../casting/CastingService.kt`, `app/.../casting/CastingReceiver.kt`, `app/.../di/CastingModule.kt`, a one-colour
  notification icon from the Delta mark in `app/src/main/res/drawable/`
- Modify: `app/src/main/AndroidManifest.xml`, `CathodeApp.kt`, `PlaybackActivity.kt`, `EnginePlayback.kt`,
  `scripts/check-apk.sh` and its test
- Test: `core/engine/src/test/.../EngineCastingTest.kt`, `app/src/test/.../casting/CastingServiceTest.kt`,
  `CastingReceiverTest.kt`

**Interfaces:** Produces `Casting` above; `FakeCasting(linked, wakes, permission)` with a `links: MutableSharedFlow<Linking>`
and counters of what was asked. The words of the notification are in `:app`, in English and the 14 other languages.

**How the engine does it** (`common`, read-only copy in `F:/Progetti/cathode/common`): `RemoteController`, made with
`PlaybackPresenter.instance`, listens while `RemoteControlData.isRemoteListeningEnabled`, and hears every change of that
data; it starts 10 s after it is told (`mStartListeningInt`, private, starts it at once). A phone that connects shows as `RemoteControlData.isConnectedBefore`, told by its
`setOnChange` listeners, kept weakly. The code is `RemoteControlService.getPairingCodeObserve`; it can be null, and may come
with dashes. `resetDataObserve` forgets the phones. The engine's own `device link` is only "listen now" here: what is
linked and what wakes is kept by `EngineCasting`.

- [ ] **Step 1: tests of `EngineCasting`** over a fake of a small interface `CastingDoor` (the engine behind it): the table
  "When this TV listens", each cell and each change between them; a code read as "482 917 306 554" from "482-917-306-554";
  no code fails the flow; a phone that connects while a code shows gives `Linked` and sets `linked`; one already connected
  before the code does not; `setLinked`; Back (the flow cancelled) stops listening when nothing was linked; `unlink`
  forgets, stops and turns `wakes` off; all kept over a restart; the permission taken away stops listening behind.
- [ ] **Step 2: `EngineCasting`**, and `PlaybackPresenter` made only when it has to listen, never in the first 3 s.
- [ ] **Step 3: tests, then the service and the receiver:** it runs exactly while linked, waking and allowed; it starts at
  boot (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`), and when that becomes so; it stops when it no longer is; Android
  refusing to start it is not a crash. Its notification is silent, of the lowest importance, and opens Cathode.
  Permissions: `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`,
  `CHANGE_NETWORK_STATE` (that type needs one of a list), `SYSTEM_ALERT_WINDOW`.
- [ ] **Step 4: the player for a cast,** tests first: one player however many times the engine asks (`singleTop`); a player
  that opens without a video closes at once; one left within 5 s stays closed; the screen comes on for a cast
  (`setTurnScreenOn`, flags before API 27) and for nothing else.
- [ ] **Step 5: `check-apk.sh`** lets these permissions pass and refuses any that is not on a list of those Cathode has;
  its tests cover one more and one missing.
- [ ] **Step 6: `scripts/check.sh --quick`, commit.** Several commits are welcome, one for each step that stands alone.

### Task 2: Updates

**Files:**
- Create: `core/model/.../Updates.kt`, `core/testing/.../FakeUpdates.kt`, module `core/update/` with `Version.kt`,
  `GitHubReleases.kt`, `ApkDownloader.kt`, `UpdateInstaller.kt`, `UpdateInstallReceiver.kt`, `GitHubUpdates.kt` and their
  tests, `app/.../di/UpdateModule.kt`
- Modify: `settings.gradle.kts`, `app/build.gradle.kts`, `app/.../di/EngineModule.kt` (`AppVersion` says "1.0" for 1.0.0),
  `scripts/check-apk.sh` and its test (`REQUEST_INSTALL_PACKAGES`)
- Port from: `F:/Progetti/xtra-tv/core/update` and `feature/update/.../UpdateViewModel.kt` (same author, read-only)

**Interfaces:** Produces `Updates` above; `FakeUpdates(state)` that counts what was asked; `Version.parse(text): Version?`,
`Version.code: Int`, `Version.shown: String`.

- [ ] **Step 1: tests, then `Version`** (Xtra TV's cases, and `shown`: "1.0" for 1.0.0, "1.1", "1.0.1").
- [ ] **Step 2: tests, then `GitHubReleases`** of `https://api.github.com/repos/AndrianLeah/cathode/releases/latest`, with
  `User-Agent: Cathode/<version>`: 404 is "nothing published"; another code, no network or no JSON is no answer; the asset
  `cathode-<abi>.apk` of the first of the ABIs it is given that the release has; its size and `digest` (`sha256:…`, may be
  absent); at most six changes, from the lines that start with `- `; a draft, a pre-release or a tag that is no version is
  no offer.
- [ ] **Step 3: tests, then `ApkDownloader`:** progress every 256 KB; whole and with the right SHA-256, or deleted; what an
  earlier run left goes at the start.
- [ ] **Step 4: tests, then `UpdateInstaller`** (a `PackageInstaller` session) and its receiver, not exported.
- [ ] **Step 5: tests, then `GitHubUpdates`,** the one that keeps the state: each move between states of the interface; "Later"
  for 24 h; one look a day unless asked; no look while an offer is on its way; the permission given while in the TV's
  settings goes on by itself; cancelled in Android's question goes back to `Ready`.
- [ ] **Step 6: `scripts/check.sh --quick`, commit.**

### Task 3: The release build

**Files:**
- Create: `build-logic/convention/src/main/kotlin/CathodeRelease.kt` and its test, `.github/workflows/release.yml`,
  `RELEASING.md`
- Modify: `app/build.gradle.kts`, `.gitignore` (`signing.properties`, `*.jks`, `*.keystore`), `README.md` (installing),
  `.github/workflows/ci.yml` only if a step is shared
- Port from: `F:/Progetti/xtra-tv`: `.github/workflows/release.yml`, `XtraTvRelease.kt`, `RELEASING.md`

**Interfaces:** Produces `versionCodeOf(name: String): Int`, `releaseKey(providers, properties): ReleaseKey?`; the property
`cathode.version` (0.1.0 without it), the environment `CATHODE_KEYSTORE` and `CATHODE_STORE_PASSWORD`, the secrets
`RELEASE_KEYSTORE_BASE64` and `RELEASE_STORE_PASSWORD`.

- [ ] **Step 1: tests, then `CathodeRelease.kt`;** the version code is the same formula as `Version.code` of Task 2, and a
  test on each side has the same three examples: 0.1.0 is 100, 1.0.0 is 10000, 1.2.34 is 10234.
- [ ] **Step 2: signing** with the release key when there is one, else with the debug key and a warning that it is not for
  publishing.
- [ ] **Step 3: the workflow:** the tag is on `main`; the engine from `.github/actions/engine`; the whole
  `scripts/check.sh`, built with the key and the tag's version; both APKs renamed; notes from the tag's message; the job
  that publishes is the only one that can write. A tag that already has a release fails.
- [ ] **Step 4: `RELEASING.md`:** cutting a release; making the key and the secrets, as commands for Andrian to run, none
  with a password in it; what losing the key costs. README says how to install on a TV.
- [ ] **Step 5: `scripts/check.sh --quick`, then the whole `scripts/check.sh`, commit.**

### Task 4: The drawings

Eighteen drafts, approved by Andrian on 2026-12-24 ("Approve them"), in `.superpowers/casting/` (git-ignored): `01` to `07`
Link a phone, `08` to `10` Wake up for a cast, `11` to `14` Updates, `15` to `17` the question, `18` German. They win over
pictures 30 and 31 where these show older rows.

- [ ] Publish them into `design/cathode.figcraft` with `draw.py --publish`; the spec's "Settings" and "Casting" say what they
  settle; `docs/design-system.md` gains the small loading indicator (48 px container, 38 px shape) and the question that shows
  progress, with their tokens. `python3 scripts/check-tokens.py` passes. Commit.

### Task 5: The rows of Settings

**Files:** Modify `feature/settings/.../SettingsPage.kt`, `SettingsPanes.kt`, `SettingsFeature.kt`; create
`LinkPane.kt`; strings in 15 languages. Test: `SettingsPageTest`, `SettingsPictureTest` (01 to 14), `LanguagesTest`.
**Interfaces:** Consumes `Casting`, `Updates`, `FakeCasting`, `FakeUpdates`. The rows, in order: Accounts, Language, Compact
home, Skip automatically, Link a phone, Wake up for a cast, Updates, About.

| On | OK | Right | Back |
|---|---|---|---|
| Link a phone | asks for a code; the focus stays on the row until the code is there, then goes to "Done" | the same | from the pane to the row, which ends the asking |
| Done | `setLinked`, back to the row | | |
| Try again (03) | asks again | | the row |
| Unlink all phones (07) | `unlink`, back to the row | | |
| Wake up, nothing linked | goes to the row Link a phone | | Home |
| Wake up, off, permission missing | picture 30's pane: "Open the TV's settings", "Not now" | the same | the row |
| Wake up, off, permission given | turns on | | Home |
| Wake up, on | turns off | | Home |
| Wake up, unavailable (10) | nothing | | Home |
| Updates | `look(asked = true)` | | Home |

- [ ] Tests first for each cell, and: back from the TV's settings with the permission given turns the switch on, without it
  nothing changes; the permission taken away shows the switch off; leaving the row while a code is on its way asks for it no
  more; a code that comes when you have left the row takes no focus; Updates shows 11 to 14 for `Unknown`, `Looking`,
  `UpToDate`, `NoAnswer`; the row's value is "Version 1.0"; the eight rows fit the screen.
- [ ] "Install unknown apps" and "something else" keep together (no-break spaces). German says "Handy", as it does already, and
  "Von überall streamen". A title that would wrap in the pane in some language gets a shorter one (`TvRule.assertFits`).

### Task 6: The question

**Files:** Create module `feature/update/` (`UpdateFeature.kt`, `UpdateQuestion.kt`), strings in 15 languages; modify
`core/navigation/.../FeatureEntry.kt` (`@Composable fun Over() = Unit`: what stands over every page, the rail too),
`core/designsystem/.../Question.kt` (one answer or two, and progress under the title), `app/.../shell/Shell.kt`,
`MainActivity.kt` (looks as the pages show, `look(asked = false)`), `settings.gradle.kts`, `app/build.gradle.kts`,
`AGENTS.md` (the modules). Test: `UpdateQuestionTest`, `UpdatePictureTest` (32, 15 to 17), `ShellTest`.

- [ ] Tests first: `Ready` found by itself shows only when no key has been pressed for 2 s, and not at all while the player is
  in front; asked for in Settings it shows at once; the focus starts on "Update now" and goes back where it was; Back and
  "Later" are `later()`, "Cancel" too; `Downloading` shows the wave and "6 of 14 MB"; `NotAllowed` leads to the TV's settings;
  `Installing` keeps the last picture with no button that does nothing; `Failed` tries again; six lines of changes, and a line
  of 200 letters, fit; no page below gets a key meanwhile; a rail that is open stays open under it.

### Task 7: The languages read again

- [ ] Each of the 14 translations of Tasks 1, 5 and 6 read by somebody who did not write it, against the English and the rest
  of that language's `strings.xml`: the same word for the same thing everywhere, natural on a TV, short. Android's own names
  of its settings ("Display over other apps", "Install unknown apps") as Android says them in that language.

### Task 8: All of it together

- [ ] Merge `claude/updates`, `claude/settings-rows` into `claude/casting-and-releases`; bind the real `Casting` and `Updates`;
  the whole `scripts/check.sh`.
- [ ] On `emulator-5582` (Android 8, signed out): `scripts/smoke.sh`; a cast sent by a script that plays the phone (kept out of
  the repository), with Cathode open, behind and closed, after a restart, and left within 5 s; an update from a release served
  by this computer, through Android's own question.
- [ ] One review of the whole branch; then, with Andrian's OK, the Shield (a real phone, the service's memory, smoothness), the
  push and the pull request.
