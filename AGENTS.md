# Cathode

- **The engine is never edited:** nothing under `engine/smarttube` changes (`git -C engine/smarttube status --porcelain`
  stays empty). To align with upstream, run `scripts/align-engine.sh <commit>`, read its result, then commit the new
  pointer.
- **Build the engine first:** `scripts/build-engine.sh` (SmartTube's Gradle 7.5 with JDK 17 at `F:/Android/jdk-17`)
  writes `engine/repo/`; Cathode's Gradle build (JDK 21) fails without it.
- **Only the bridge sees the engine:** `:core:engine` is the one module that compiles against engine types; its public
  API names none of them.
- **Tests first;** a Kotlin warning fails the build. The scripts' tests: `scripts/tests/run.sh`.
- **Every call links:** the engine was compiled against older libraries than some it gets, so
  `:app:checkReleaseLinkage` (in `scripts/check.sh`) fails when code on the release classpath calls a class, method or
  field that its resolved libraries lack. Fix the versions; only a call that can never run goes in
  `gradle/linkage-allowed.txt`, under a comment that says why.
- **Each piece of logic in one place:** shell helpers live in `scripts/lib.sh`, and `scripts/check.sh` is the one list
  of checks, run both locally and by CI.
- **Features in their own modules:** a feature module depends only on core modules, never on another feature, so a
  change to one feature touches only its module.
- **Devices:** the emulator `Cathode_API30` only, started on port 5580 (`emulator-5580`); `Cathode_API26` on 5582 for
  Android 8. Never `XtraTV_API30` or `ShieldLauncherTV`. The Shield (192.168.1.142:5555) only with Andrian's OK in chat.
- **No service names:** the code, the docs, the labels, the app's name and its icon name no video service; SmartTube
  appears only as the engine's source. Only the engine's own package and class names, inside `:core:engine`, carry
  one; its modules are published under neutral names (`scripts/check-names.sh` checks).
- **See also:** the design, `docs/superpowers/specs/2026-12-17-cathode-design.md`.
