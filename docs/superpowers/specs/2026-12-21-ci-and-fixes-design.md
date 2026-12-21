# CI and Plan 1's loose ends

2026-12-21. Andrian chose this work ("CI and fixes") after giving the brand and the mockups to another account, and
approved this design the same day, with Dependabot limited to security fixes. He leaves the technical choices to
Claude ("per le scelte tecniche devi scegliere te"): every choice below that he did not state is Claude's.

## Why

Nothing checks a pull request today: the repository has no CI, so a change that breaks the build, a test, the size
limits or the app's contents is found only when someone builds it by hand. And Plan 1's review left eleven minor
findings for later. Both need no design, and checks on every pull request also cover the other account's work.

## Goals

- Every pull request and every push to `main` is checked on GitHub: SmartTube's engine is built, the unit tests run,
  the shrunk release APKs for arm64-v8a and armeabi-v7a are built, and `check-apk.sh` checks their contents and size.
- Dependabot opens pull requests for security fixes only, grouped so they don't pile up (Andrian: "solo per le
  security patches… sennò spamma troppo").
- The eleven loose ends are closed, each with a check that fails without its fix where one can be written.
- Nothing Cathode writes names a video service, and a check keeps it so (Andrian, 2026-12-21): only the engine's own
  package and class names, inside the bridge, may carry one; its modules are published under neutral names.

## Non-goals

- No smoke runs in CI: they need an emulator, and the service treats a datacenter address differently from a home one.
  They stay local, through `smoke.sh` and `align-engine.sh`.
- No release workflow, signing or updater: that is the releases plan.
- No screen changes beyond the player's status words.

## Anti-goals

- A CI slow or flaky enough that a red run gets ignored.
- Anything under `engine/smarttube` edited.

## Approaches (for the CI's engine)

- **Build the engine in CI with `build-engine.sh`, cached by the submodule's commit and the build files' hash.**
  Chosen: one way of building it, locally and in CI; about three minutes when the pin moves, seconds otherwise.
- Publish the built engine as a release asset or a package and download it in CI. Faster, but a second source of
  truth and a manual step after every alignment.
- Commit `engine/repo`. Tens of megabytes of binaries in Git on every alignment.

## The CI

One workflow, `.github/workflows/ci.yml`, on pull requests and pushes to `main`, one job on `ubuntu-latest`:

1. Check out with submodules (recursive, shallow).
2. JDK 17 (the engine) and JDK 21 (Cathode) with `actions/setup-java`; Android SDK packages for both builds
   (platform 34 and build-tools 30.0.3 for the engine, platform 37.1 for Cathode) with `android-actions/setup-android`;
   Gradle caching with `gradle/actions/setup-gradle`.
3. Restore `engine/repo` from the cache; on a miss, run `build-engine.sh` with `ENGINE_JAVA_HOME` set to the JDK 17.
4. `./gradlew` the unit tests (`:core:engine` and `build-logic`) and `:app:assembleRelease`.
5. `check-apk.sh` on both release APKs, and `check-names.sh`, which fails when a tracked file outside
   `engine/smarttube` names a video service anywhere but in the engine's own package and class names, inside the bridge.

`build-engine.sh` and `check-apk.sh` must work on Linux as well as Git Bash on Windows (today they call `gradlew.bat`
and look for `aapt2` without thinking of Linux). The size limits live in one place: `check-apk.sh` reads the APK's ABI
from its file name (arm64-v8a 17.5 MB, armeabi-v7a 16 MB, x86 17.5 MB), so CI, `align-engine.sh` and people use the same
numbers.

Dependabot: `.github/dependabot.yml` for Gradle and GitHub Actions with version updates turned off
(`open-pull-requests-limit: 0`) and all security updates of an ecosystem in one group, so at most one Dependabot pull
request per ecosystem is open at a time and a new advisory updates it instead of opening another. Andrian asked for one
a month; GitHub cannot hold security fixes to a date (they come when an advisory is published), so grouping is how the
noise stays down, and most months bring none. The engine's forced versions (the others in `engine-rules.txt`) move
with upstream, except where a security floor in the version catalog raises a library past an advisory (OkHttp 4.12,
Gson, Guava, protobuf, Okio and json-smart since 2026-12-21; upstream's OkHttp 3.12 pin is then dropped). The SmartTube
submodule is not watched: moving the pin is a deliberate alignment with a smoke run.

## The loose ends

1. **The player is not released when the screen is destroyed while the engine is blocked** (only picture-in-picture
   blocks it, and Cathode has none yet). `onDestroy` releases it whatever the block says.
2. **`check-apk.sh` checks a list of names**, so a component upstream adds later passes. It fails instead on any
   activity, service, receiver or provider from the engine's packages (`com.liskovsoft…`, `arte.programar…`) and on any
   provider authority outside Cathode's application id, and keeps the permission checks.
3. **Manifest attributes.** The engine's `android.hardware.usb.host` feature becomes not required. `largeHeap` is
   carried over from SmartTube: the engine's buffer sizes and out-of-memory fixes assume it. `usesCleartextTraffic` is
   not: everything Cathode plays and reads goes over HTTPS, and Plan 1's smoke runs pass without it.
4. **`smoke.sh` can stop without a FAIL line** when a command in a pipeline fails. A trap prints the failing line as
   FAIL, so every run ends in DONE or FAIL.
5. **`align-engine.sh` after a FAIL** says how to go back to the previous pin, and checks the x86 APK against its
   size limit.
6. **Gradle searches jitpack and the engine repository for every dependency.** Each gets a content filter: the engine
   repository only `cathode.engine`, jitpack only the groups the engine's POMs reach there.
7. **Cronet becomes Default, not OkHttp** in `DataSourceGuard`. The error fixer rotates Cronet → Default → OkHttp; with
   Cronet mapped to OkHttp it never reaches Default, and its out-of-memory fix (leave OkHttp) does nothing. Mapping to
   Default is what upstream's own build without Cronet does. The Shield is unchanged: SmartTube starts it on OkHttp.
8. **"Playing" shows for an upcoming live stream or premiere.** The bridge reports a new status, Upcoming, when the
   engine's video is upcoming.
9. **The README does not mention `ENGINE_JAVA_HOME`.** It does.
10. **`-dontwarn **` would hide a newly missing class after an alignment.** It is replaced by the list of classes R8
    reports missing today (AGP writes them to `missing_rules.txt`), so a new one fails the release build.
11. **Opening a video from inside the player would stack a second player screen**, because the engine's view stack
    never learns which screen is in front. Cathode's player screen registers itself with the engine's `ViewManager`
    the way SmartTube's screens do, so a second video opens in the screen already showing. The smoke run checks it:
    after the playback step it opens a second video and expects it to play in the same screen.

## Andrian's OK, at the end

Two GitHub settings, as on Xtra TV, asked once the CI is green: a ruleset on `main` (changes only through pull
requests, CI required), and Dependabot alerts and security updates turned on.

## Left to the builder

- The cache key's exact files, the job's step names, and whether the build-logic tests run as their own Gradle call.
- The second test video for check 11 (a long-lived, freely licensed upload).
- How check 11 counts player screens.
- Which of the loose ends get a unit test and which a script or device check, as long as each has one that fails
  without its fix.
