<p align="center">
  <a href="https://andrianleah.github.io/cathode/"><img src="docs/images/social-preview.webp" alt="A dark living room, lit by Cathode's Home on the TV."></a>
</p>

<h1 align="center">Cathode</h1>

<p align="center"><strong>An open-source video client designed for Android TV.</strong><br>Free, and made for the remote in your hand.</p>

<p align="center">
  <a href="https://github.com/AndrianLeah/cathode/releases/latest/download/cathode-armeabi-v7a.apk"><strong>Download the APK</strong></a> ·
  <a href="https://andrianleah.github.io/cathode/">Try its player in your browser</a> ·
  <a href="#installing">How to install it</a>
</p>

## Find something to watch

- **Pick up where you left off.** Home brings videos picked for you, and a red line on those you started says how far
  you got.
- **See who has something new.** Your channels stand in one column, and the ones with new videos have a red dot.
- **Type it, or say it.** Search has its own keyboard, laid out for a remote, and it takes your voice too.
- **Everything you kept.** Your history, Watch later, the videos you liked and your playlists are in Library.

<img src="site/assets/screens/subscriptions.webp" alt="Subscriptions: a column of channels, three of them with a red dot, beside their latest videos" width="49%"> <img src="site/assets/screens/search.webp" alt="Search: the letters c, a, b on Cathode's own keyboard, with suggestions beside it and videos under it" width="49%">

## The video keeps playing

![The player: a beach under its title, a wavy red line for the time gone by, and the controls in one row](site/assets/screens/player.webp)

- **Read beside it.** Comments, the description and the live chat open next to the video, never over it.
- **Skip what isn't the video.** Viewers mark sponsors, intros and reminders to subscribe. One press goes past them, or
  Cathode does it by itself, for the kinds you choose.
- **Find the right moment.** Going forward or back shows the video's chapters, each with its picture.
- **Set it your way.** Quality, speed, captions and audio track are a press away. So are like, save and subscribe.

<img src="site/assets/screens/player-comments.webp" alt="Comments: the video, smaller, goes on beside what people wrote" width="49%"> <img src="site/assets/screens/player-seeking.webp" alt="Going through a video: its chapters in a row, each with a picture, over the northern lights" width="49%">

## At home on your TV

- **One sofa, many accounts.** Scan a code with your phone to sign in. Each account keeps its own settings.
- **Cast from your phone.** Link it once with a code. A cast can also start Cathode while the TV shows something else, if
  you allow it.
- **Black is black.** Every page stands on pure black, for OLED screens.
- **15 languages.** Cathode follows your TV's, or the one you choose.

## Installing

For Android TV 8 or later. Each [release](https://github.com/AndrianLeah/cathode/releases/latest) has two APKs:
`cathode-arm64-v8a.apk` for 64-bit TVs, such as the NVIDIA Shield Pro, and `cathode-armeabi-v7a.apk` for 32-bit ones,
which also runs on the others.

- **On the TV:** download the APK with a browser or a file manager and open it. Android asks once to let that app
  install: allow it under "Install unknown apps".
- **From a computer:** turn on network debugging in the TV's developer options, then `adb connect <TV's address>` and
  `adb install cathode-armeabi-v7a.apk`, or the name of the APK you downloaded.

Cathode then finds newer releases by itself and installs them when you say so.

## When something goes wrong

If Cathode closes unexpectedly, the next time you open it, it shows a code. Scan it with your phone: you read the whole
report there, then open an issue with it here, share it or copy it. For any other problem there is "Report a problem" in
Settings.

A report says which TV and version you have, what kind of page was open and where in the code it happened. It has nothing
of your account, what you watch or what you search for, and nothing leaves the TV until you send it.

## More for your TV

Made by the same person, free and open source too:

- **[Lanternfish Launcher](https://github.com/AndrianLeah/lanternfish-launcher)** is a home screen you fill yourself,
  where the app you're on lights up in its own colour and shape.
- **[Xtra TV](https://github.com/AndrianLeah/xtra-tv)** is a Twitch app made for the remote, with the chat beside the
  video or over it.

## How it is made

Cathode is unofficial. It draws everything you see, and plays videos through the engine of
[SmartTube](https://github.com/yuliskov/SmartTube) by Yuriy Liskov. The [technical readme](docs/technical.md) has the
engine, how to build Cathode, and every project it is built on; the [design files](design) hold every screen.

[GPL-3.0](LICENSE) or later, with [one additional permission](docs/technical.md#licence). Copyright (C) 2026 Andrian Leah
