# Crash reports, sent from a phone: the plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** after a crash the TV shows a QR code whose link carries the report, and a page of the site shows it on a phone or a computer, from where it is sent.

**Architecture:** `:core:report` writes down how Cathode ends, cleans it, and packs it into a link; `:core:model` has the interface the pages see
(`Reports`). `:feature:report` draws the page, which `:app` shows before the shell and Settings opens through a route. `site/report/` unpacks the link in
the browser. The words that make the link short are one file, which the app's build takes from the site.

**Tech Stack:** Kotlin, Compose for TV, Robolectric (`TvRule`); zxing 3.5.4; plain HTML, CSS and modules, Playwright; R8's `retrace` from the Android SDK.

**Spec:** `docs/superpowers/specs/2026-12-27-crash-reports-design.md`

## Global Constraints

- Tests first; a Kotlin warning fails the build; every text in 15 languages in the same change, none ending in an ellipsis.
- No service name anywhere; `engine/smarttube` is not edited; no resource name the engine has.
- Nothing of the account, the videos or what was searched for in a report, a log or a test's sample. No new permission.
- The link is `https://andrianleah.github.io/cathode/report/#<digits>`: at most **1,609 digits**, which with zxing's `QR_COMPACT` and level L is 89 modules
  (measured: 1,610 give 93, and without the hint they give 137).
- `site/` loads nothing from other sites. The report page weighs under 60 KB besides the fonts, any page under 2 MB.
- One heavy run at a time, two Gradle workers. The Shield only with Andrian's OK. GitHub Issues are turned on only with Andrian's yes.

## Review Focus

- Cathode crashes again on the report page, or before it: the next start goes on to Home, never round and round. (Task 4)
- A message with a title in it, in any language and any quotes, such as Compose's `Key "…" was already used`: none of it stays. (Task 1)
- A note half written, empty, or from another version, and a full disk: the start is as always, and nothing else crashes. (Task 1)
- The TV's clock is wrong until the network gives it the time: what Android says is matched to the last run by its process, never by the hour. (Task 3)
- A link that a chat app cut, or gave a full stop, a bracket or a `%23`: the report if it is whole, else "No report here". (Task 5)

### Task 1: What happened is written down, and cleaned

**Files:** new `core/report/` (plugin `cathode.android.library`; `settings.gradle.kts`): `Trace.kt`, `Sentences.kt`, `RunNotes.kt`, `Catcher.kt`, with a test each.
`app/.../CathodeApp.kt`, `app/.../shell/Shell.kt`, `app/.../PlaybackActivity.kt`.

**Interfaces, produced:**
- `class Trace(val lines: List<String>)`; `fun Throwable.trace(): Trace`: for each cause, the deepest first, its class with what `sentence` keeps, then `at <class>.<method>:<line>`.
- `internal fun sentence(message: String?): String?`: null, or one of the shapes on the list, with only what its shape takes.
- `class RunNotes(folder: File)`: `begin(pid: Int)`, `page(name: String, freeMb: Int)`, `memory(freeMb: Int)`, `left()`, `crashed(trace: Trace)`,
  `val before: LastRun?` (pid, page, since, free memory, whether on screen, trace), read once in `begin`. The folder is `noBackupFilesDir/report`.
- `class Catcher(notes: RunNotes)`: `fun install()`, around the handler there was, which always gets the error after.
- `class RunWatch(app: Application, notes: RunNotes)`: which activity shows, the free memory every 30 s and at `onTrimMemory`; `fun page(name: String)`.

- [ ] `SentencesTest`: a null reference, an index, a class cast and no memory keep their words. Dropped whole: `Key "<title>" was already used`, a title in « », “ ” and
  Japanese brackets, `For input string: "…"`, an address with a token, JSON, a path with a video's id, a message that begins as an allowed one and goes on.
- [ ] `TraceTest`: a cause inside a cause; an error without lines; one that is its own cause; a class name of ours and of the engine stay as they are.
- [ ] `RunNotesTest`: a second start reads what the first left; an empty, a cut and an unknown file give null; a folder that can't be written throws nothing.
- [ ] `CatcherTest`: the handler from before is called once, also when writing fails.
- [ ] They fail; then the code. The page's name is the route's class without `Route` (`Channel`), never its arguments; the player's is `Player`. `ShellTest`: opening a
  channel notes `Channel` and nothing of it.
- [ ] `Catcher` is installed in `CathodeApp.attachBaseContext`, before Hilt and the engine. Commit.

### Task 2: The report and its link

**Files:** `core/report/.../{ReportText,ReportLink}.kt`, `site/assets/report/words-1.txt`, `core/designsystem/.../component/QrCode.kt`, `site/tests/reports.json`. Tests: `ReportTextTest`,
`ReportLinkTest`, `QrCodeTest`.

**Interfaces, produced:**
- `class Facts(version, tv, android, bits, freeMb, totalMb, page, secondsIn, at, lastTime)`; `fun reportOf(facts: Facts, trace: Trace?): String`, exactly the spec's form.
- `fun linkOf(report: (kept: Int) -> String, lines: Int): String`: as many lines as fit 1,609 digits; what goes, goes from the middle, for one line `… <n> more lines`.
- `internal fun unpack(link: String): String?`, for the tests. Packed: the byte 1, then raw deflate with `words-1.txt` as its dictionary, read as one number.
- `QrCode(text: String, modifier: Modifier = Modifier, size: Dp = Size.qr, compact: Boolean = false)`.

- [ ] `ReportLinkTest`: each report of `reports.json` comes back whole; 200 long lines end within 1,609 digits, with the first lines and the last; without a trace it is one fact list.
- [ ] `QrCodeTest`: 1,609 digits are 89 modules of 8 in `Size.qrReport`; the sign-in code is as it was.
- [ ] They fail; then the code. `words-1.txt` comes into the app's resources from `site/assets/report` in `core/report/build.gradle.kts`, so there is no copy to keep equal. Commit.

### Task 3: How the last run ended

**Files:** `core/model/.../Reports.kt`, `core/report/.../{CrashLog,ExitReasons,AndroidReports}.kt`, `core/testing/.../FakeReports.kt`, `app/.../di/ReportModule.kt`. Tests: `CrashLogTest`,
`ExitReasonsTest`, `AndroidReportsTest`.

**Interfaces, produced:**
- In `:core:model`: `class Report(val link: String, val crashedAt: Instant?)` and
  `interface Reports { val waiting: Boolean; val last: StateFlow<Report?>; suspend fun toShow(): Report?; fun shown(report: Report); suspend fun now(): Report }`.
  `waiting` is known at once: the last run ended on screen, or left a trace. `toShow` takes a second at most.
- `internal fun nativeTrace(log: String, pid: Int): Trace?`: the signal, then `<library>+<function>:<offset>`, no folders and no abort message.
- `ExitReasons` (from Android 11): an error in native code, no answer (the main thread's lines), no memory.

- [ ] `CrashLogTest`, on two logs taken from the emulators: the right process of two; its folders and its abort message are gone; a log that stops half way.
- [ ] `ExitReasonsTest`: only the last run's process; stopped by a person or by an update is no crash.
- [ ] `AndroidReportsTest`: the same error in the same version isn't shown twice, in the next version it is; `shown` alone counts; on screen without an error gives nothing to
  show and "Last time: stopped on Home, no error found" in `now()`; `last` stays through starts that end well, until another crash; a reader that takes longer than a
  second gives nothing.
- [ ] They fail; then the code.
- [ ] **The proof the design asks for,** on `Cathode_API26` and `Cathode_API30` with a release build: `am crash`, and `kill -SEGV` as root; the next start has the right report,
  read by the app itself. If the app can't read Android's log there, that row of the spec's table changes, and Andrian hears of it. Commit.

### Task 4: On the TV

**Files:** new `feature/report/` (plugin `cathode.android.feature`): `ReportPage.kt`, `BeforeAll.kt`, `ReportFeature.kt`, 15 `strings.xml`; `core/navigation/.../Routes.kt` (`ReportRoute`);
`feature/settings/.../{SettingsPage,SettingsFeature}.kt` and its 15 `strings.xml`; `app/.../MainActivity.kt`. Tests: `ReportPageTest`, `BeforeAllTest`, `LanguagesTest`,
`ReportPictureTest`, `SettingsPageTest`.

**Interfaces, produced:**
- `@Composable internal fun ReportPage(report: Report, afterCrash: Boolean, onLeave: () -> Unit)`.
- `@Composable fun BeforeAll(reports: Reports, wanted: Boolean, app: @Composable () -> Unit)`: the page if there is a crash to show, then `app`; `app` at once if `!reports.waiting`.

- [ ] `ReportPageTest`: the drawing's words and places (the code's square `Rect(1016, 152, 1792, 928)`); the focus is on the button; Back does the same; `shown` is called once the code is drawn.
- [ ] `BeforeAllTest`: without a crash `app` is in the first frame; with one nothing of `app` is composed until "Continue"; when `toShow` gives nothing it goes on; not wanted
  (a cast, a channel, a script), `app` is there at once and the crash still waits; a note that the page began and never ended skips it the next time.
- [ ] `SettingsPageTest`: nine rows, "Report a problem" before About, the date of the last crash or no such line; it opens the page.
- [ ] They fail; then the code. `MainActivity` wants it only where it wants the opening, and never with `EXTRA_COMPACT`, so no script meets it. `LanguagesTest`: nothing is cut in the 15.
- [ ] The pictures beside drawings 26262, 26281, 26300 and 26395. Commit.

### Task 5: The page

**Files:** `site/report/index.html`, `site/assets/css/report.css`, `site/assets/js/report/{report,unpack,texts}.js`, `site/assets/report/texts.json`, `scripts/{check-site,build-site}.py` with
`check-site.test.sh`. Tests: `site/tests/{report,report-links,report-send,report-languages}.spec.mjs`.

**Interfaces:** consumes `reports.json` and `words-1.txt` (Task 2). `unpack(hash: string): Promise<{facts, lines} | null>`: digits, the version, then `DecompressionStream('deflate-raw')` over the
words as a stored block and the report after it. Only the keys of the spec, 80 letters each; only lines that look like one; at most 200.

- [ ] `report.spec`: each report of `reports.json` at 390 and 1440 as drawn; "Show all … lines" on the phone only; the keyboard reaches all of it, with the site's focus ring; contrast as on the page there is.
- [ ] `report-links.spec`: cut, `%23`, a full stop or a bracket after it, another version, 100,000 digits, markup in a fact, an unknown key; without `DecompressionStream` it says so.
- [ ] `report-send.spec`: the issue's address, title and text, with what was written first; over the length GitHub takes it copies and says to paste; Share is there only where it can;
  "Copied" goes back after a while; with "What is wrong?" empty the buttons lead to it; nothing is asked of the network but the site's own files.
- [ ] `report-languages.spec`: the browser's language of the 15, English for another; what is sent has English labels; nothing leaves its box.
- [ ] `check-site.test.sh`: each page's weight by itself, and a page nothing leads to is still read. They fail; then the code. Commit.

### Task 6: The lines of a release

**Files:** `.github/workflows/release.yml`, `scripts/read-report.sh`, `scripts/tests/{release,read-report}.test.sh`, `RELEASING.md`, `app/proguard-rules.pro` if the trial says so.

- [ ] `release.test.sh`: the release has `cathode-mapping.txt.gz` beside the two APKs; `GitHubReleasesTest`: the updater still takes its APK.
- [ ] `read-report.test.sh`: a report on a file or on stdin gets the names and lines of a small mapping; without a mapping of that version it says which is missing.
  Usage: `scripts/read-report.sh [--mapping <file>] [report]`.
- [ ] They fail; then the code.
- [ ] The trial: `-keepattributes SourceFile,LineNumberTable`, both APKs before and after. It stays if neither grows by 1 % and a crash's lines are the source's. The numbers go in the spec. Commit.

### Task 7: The whole of it

- [ ] `words-1.txt` made again from the crashes of Task 3, with a release build's names, and `reports.json` with it; then the words never change. The spec's sizes are measured again.
- [ ] `AGENTS.md` (modules, what a report may say, the site's second page), `docs/technical.md`, `README.md` where it says how to report.
- [ ] `scripts/check.sh`; on both emulators a crash is followed from the TV's code, read from a screenshot, to the page in a browser and the issue's form, which is not sent.
- [ ] One review of the whole branch by a fresh reviewer; what it finds is fixed.
- [ ] With Andrian: a phone reads the code from the sofa; on the Shield the time of a normal start, before and after, and `scripts/smoothness.sh --settings`.
- [ ] Pull request. GitHub Issues on, with Andrian's yes, before the release.
