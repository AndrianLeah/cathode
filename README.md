# Cathode

An open-source video client designed for Android TV.

## The engine

Cathode plays videos through the engine of [SmartTube](https://github.com/yuliskov/SmartTube) by Yuriy Liskov (MIT):
MediaServiceCore, its ExoPlayer fork with SABR streaming, and its `common` module. SmartTube is a submodule at
`engine/smarttube`, pinned to an upstream commit and never edited; Cathode draws everything you see.

## Building

You need JDK 17 and Android SDK platform 34 with build-tools 30.0.3 for the engine, and JDK 21 for Cathode. The scripts
read `ENGINE_JAVA_HOME` for the JDK 17 (default `F:/Android/jdk-17`) and `ANDROID_HOME` for the SDK (default
`F:/Android/Sdk`); Cathode's Gradle uses `JAVA_HOME`.

```sh
git submodule update --init --recursive
scripts/build-engine.sh
./gradlew :app:assembleDebug
```

`scripts/build-engine.sh` builds the engine with SmartTube's own Gradle into `engine/repo/`; Cathode's build reads it
from there. Before a pull request, `scripts/check.sh` runs every check CI runs: the script tests, the unit tests, the
linkage check (code on the release classpath calling a class, method or field that its resolved libraries lack), the
release build, the APK checks, and the checks on names and resources.

## Licence

Cathode is free software under the [GNU General Public License, version 3](LICENSE). SmartTube's engine keeps its own
MIT licence.

Additional permission under GNU GPL version 3 section 7: if you modify Cathode, or any covered work, by linking or
combining it with J2V8 (or a modified version of that library), containing parts covered by the terms of the Eclipse
Public License 1.0, the licensors of Cathode grant you additional permission to convey the resulting work.
Corresponding Source for a non-source form of such a combination shall include the source code for the parts of J2V8
used as well as that of the covered work.
