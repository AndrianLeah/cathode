# Cathode

An open-source video client designed for Android TV.

## The engine

Cathode plays videos through the engine of [SmartTube](https://github.com/yuliskov/SmartTube) by Yuriy Liskov (MIT):
MediaServiceCore, its ExoPlayer fork with SABR streaming, and its `common` module. SmartTube is a submodule at
`engine/smarttube`, pinned to an upstream commit and never edited; Cathode draws everything you see.

## Building

You need JDK 17 and Android SDK platform 34 with build-tools 30.0.3 for the engine, and JDK 21 for Cathode.

```sh
git submodule update --init --recursive
scripts/build-engine.sh
./gradlew :app:assembleDebug
```

`scripts/build-engine.sh` builds the engine with SmartTube's own Gradle into `engine/repo/`; Cathode's build reads it
from there.

## Licence

Cathode is free software under the [GNU General Public License, version 3](LICENSE). SmartTube's engine keeps its own
MIT licence.

Additional permission under GNU GPL version 3 section 7: if you modify Cathode, or any covered work, by linking or
combining it with J2V8 (or a modified version of that library), containing parts covered by the terms of the Eclipse
Public License 1.0, the licensors of Cathode grant you additional permission to convey the resulting work.
Corresponding Source for a non-source form of such a combination shall include the source code for the parts of J2V8
used as well as that of the covered work.
