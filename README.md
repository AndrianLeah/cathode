# Cathode

A YouTube client for Android TV, built on SmartTube's engine.

Unofficial. Not affiliated with YouTube.

## The engine

Cathode plays YouTube through the engine of [SmartTube](https://github.com/yuliskov/SmartTube) by Yuriy Liskov (MIT):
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
