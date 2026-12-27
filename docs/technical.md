# Cathode, the technical side

How Cathode plays videos, how to build it, and what it is built on. What it does and how to install it are in the
[README](../README.md); how a version is published and a crash report read is in [RELEASING.md](../RELEASING.md), the
look in [design-system.md](design-system.md), and the rules for working on the code in [AGENTS.md](../AGENTS.md).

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

## What it is built on

| Project | By | Licence |
|---|---|---|
| [SmartTube](https://github.com/yuliskov/SmartTube), MediaServiceCore and SharedModules: the engine | Yuriy Liskov | MIT |
| ExoPlayer 2.10.6, with SmartTube's and Amazon's changes | The Android Open Source Project | Apache 2.0 |
| [J2V8](https://github.com/eclipsesource/J2V8) | EclipseSource | EPL 1.0 |
| [SponsorBlock](https://sponsor.ajay.app)'s data: which parts of a video to skip | Ajay Ramachandran and its contributors | CC BY-NC-SA 4.0 |
| [Google Sans Flex](https://github.com/googlefonts/googlesans-flex) | The Google Sans Flex Project Authors | OFL 1.1 |
| [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) | The Bricolage Grotesque Project Authors | OFL 1.1 |
| [Material Symbols](https://github.com/google/material-design-icons) | Google | Apache 2.0 |
| AndroidX, Jetpack Compose and Material Components | The Android Open Source Project, Google | Apache 2.0 |
| Kotlin, its coroutines and serialization, Compose Multiplatform's libraries | JetBrains | Apache 2.0 |
| [Hilt and Dagger](https://dagger.dev), Guava, Gson, Accompanist, Cronet for OkHttp | Google | Apache 2.0 |
| Cronet's interface | The Chromium Authors | BSD 3-Clause |
| [Coil](https://coil-kt.github.io/coil/) | Coil Contributors | Apache 2.0 |
| [Glide](https://github.com/bumptech/glide) | Google and its contributors | BSD, MIT and Apache 2.0 |
| [OkHttp](https://square.github.io/okhttp/), Okio, Retrofit | Square | Apache 2.0 |
| [ZXing](https://github.com/zxing/zxing) | ZXing authors | Apache 2.0 |
| [Protocol Buffers](https://protobuf.dev) | Google | BSD 3-Clause |
| [RxJava](https://github.com/ReactiveX/RxJava) and RxAndroid | RxJava Contributors | Apache 2.0 |
| Reactive Streams | Reactive Streams SIG | CC0 |
| [Json-path](https://github.com/json-path/JsonPath) and json-smart | their contributors | Apache 2.0 |
| [nanojson](https://github.com/mmastrac/nanojson) | its authors | MIT or Apache 2.0 |
| [regex](https://github.com/florianingerl/com.florianingerl.util.regex), from OpenJDK's | Oracle, Florian Ingerl | GPL 2 with the Classpath exception |
| [dnsjava](https://github.com/dnsjava/dnsjava) | Brian Wellington and its contributors | BSD 2-Clause |
| [Brotli](https://github.com/google/brotli)'s decoder, SLF4J | The Brotli Authors, QOS.ch | MIT |
| [ASM](https://asm.ow2.io) | INRIA, France Telecom | BSD 3-Clause |
| Commons IO | The Apache Software Foundation | Apache 2.0 |
| DiskLruCache, ProcessPhoenix | Jake Wharton | Apache 2.0 |
| NetCipher | The Guardian Project | Apache 2.0 |
| OkHttp Profiler | LocaleBro | Apache 2.0 |

The photos in the screens' invented videos are listed, each with its source, in
[design/video-pictures](../design/video-pictures/README.md).

## Licence

Copyright (C) 2026 Andrian Leah

Cathode is free software: you can redistribute it and/or modify it under the terms of the
[GNU General Public License](../LICENSE) as published by the Free Software Foundation, either version 3 of the License, or
(at your option) any later version. It comes without any warranty. SmartTube's engine keeps its own MIT licence.

Additional permission under GNU GPL version 3 section 7: if you modify Cathode, or any covered work, by linking or
combining it with J2V8 (or a modified version of that library), containing parts covered by the terms of the Eclipse
Public License 1.0, the licensors of Cathode grant you additional permission to convey the resulting work.
Corresponding Source for a non-source form of such a combination shall include the source code for the parts of J2V8
used as well as that of the covered work.
