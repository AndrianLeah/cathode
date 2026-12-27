# Crash reports, sent from a phone

2026-12-27. On a Fire TV with Android 9 Cathode closes at random, and nobody can say why: what Android knows of it needs
a computer and a cable. Andrian asked for a way to send a crash log or open an issue, and that the sending happen on a
phone, since writing on a TV is hard. Of the ways below Andrian chose the QR code to a page of our own ("sì, vai col QR
e fammi i mockup"), had the page made for computers too ("anche da desktop si vedrà quel link"), and approved the
drawings the same day. What is not in those words is Claude's call. Andrian approved this document the same day.

## Goals

- After a crash, whoever has a phone sends what we need in a minute, without a computer, and with no account but the one
  of the place they send it to.
- What arrives says which version, which TV, which page, how much memory was left, and where in the code it happened.
- Nothing leaves the TV by itself. Whoever sends reads all of it first.
- A report never has anything of the account, the videos or what was searched for.

## Non-goals

- No server of ours, no crash service, no count of crashes.
- Not the whole log: it doesn't fit in a code. Sending it over the home network may come later, as a second way.
- This finds the Fire TV's crash; it doesn't mend it.

## On the TV

Drawn in `design/cathode.figcraft`, on Screens, under "Crash reports".

- **After a crash** the next start shows "Cathode closed unexpectedly" and the code in place of Home, which has not
  begun to load: a Home that crashes can't take the code away. "Continue", or Back, goes on to the app as at any start.
  It never comes over a video: a start for a cast or for a channel leaves it for the next one.
- **Once for each kind:** the same error in the same place, in the same version, isn't shown by itself again. The place is
  where it stopped and the four that had called it, since all that native code gives up on stops in the same one. It
  counts as shown when the code is on the screen, or when the page is left.
- **Settings, "Report a problem",** a row before About: the last crash whenever you want it, or, without one, a report
  with the version and the TV, for any other problem. The last crash is kept until another takes its place or the
  version changes: a crash of an old one would stand for whatever is wrong in the new.
- **The code** is at most 89 modules a side, 8 pixels each on the 1920 of a drawing. A longer error loses lines from its
  middle, and says how many.
- The texts are in the 15 languages, the report in English.

## What counts as a crash

| How it ended | Android 8 to 10 | Android 11 and later |
|---|---|---|
| An error in Kotlin or Java | Cathode writes it down as it closes | the same |
| An error in native code | from Android's own crash log, until the TV restarts | the same, or Android's list of how apps ended |
| It stopped answering | not known | Android's list |
| Closed for lack of memory, while on screen | not certain: a TV unplugged looks the same | Android's list, on the TVs that say it there |

What is certain shows by itself. What isn't is only in the report of Settings, as one more fact: "Last time: stopped on
Home, no error found". For this Cathode writes in a small file which page shows, since when and how much memory is free:
at each page, every half minute, and when Android says that memory is short. It says there too when it leaves the
screen. So a normal start reads one small file, and looks for more only when the last run ended on screen.

## The report

    Cathode 0.3.0
    TV: Amazon AFTKA, Android 9, 32-bit
    Memory: 214 MB free of 1.9 GB
    Page: Home, 13 s after the start
    When: 27 Dec 2026, 08:16

    java.lang.IllegalStateException
    at androidx.compose.foundation.lazy.LazyListMeasureKt.measureLazyList:214
    …

- **What an error says of itself is dropped,** because it can hold a title or an address: only its class and its lines
  stay. Kept are the sentences that Android writes about code alone, each on a list with its exact shape: a null
  reference, an index out of bounds, a class that isn't another, no memory left. Anything else in them is replaced by
  "…".
- A page is named by its kind ("Channel"), never by which one. A native error keeps its signal and its libraries' names,
  without their folders. No serial number and no identifier of the TV.
- **The engine's classes lose the video service's name,** which some carry and an issue would make public: it reads
  "theservice", and the script that gives the lines back gives the name back too.
- **In the link** the report follows the `#`, which a browser sends to no server: a version, then the text packed with a
  list of words that app and page share, written in digits, which a QR code holds best. The list is of what the shrunk
  app really runs, seen on Android 8 with its pages and its player: 20 lines of a crash take 57 modules a side instead
  of 81, and of 160 real places it could stop at, up to 230 lines deep, 96 % fit whole. A list that was released never
  changes; a better one is a new version, and the page keeps both.

**The lines need a key.** Checked on a release build: what makes the APK small also replaces the names of the files and
the numbers of the lines, and nobody keeps the file that turns them back (81 MB, 6 packed). From now on the release
workflow adds it to the GitHub release, and `scripts/read-report.sh` gives a report its lines again. The updater looks
for its APK by name, so it isn't disturbed. For 0.2.0 it has to be made again from the tag; the APK says which file is
the right one.

## The page

`site/report/`, online at `/cathode/report/`; drawn in `design/landing/landing.figcraft` for 390 and 1440 pixels.

- **Open a GitHub issue:** opens the form with a title and the report filled in; whoever sends presses the last button
  there. When the address would be too long for GitHub, the report is copied instead, and the form says to paste it.
- **Share** gives the text to any app of the phone, and isn't there where the browser can't. **Copy** always is.
- **"What were you doing?"** goes first in what is sent, and can stay empty. Without a crash it is "What is wrong?":
  while it is empty the buttons lead back to it.
- **In the 15 languages too,** the browser's own or English (Claude's proposal: the TV has just spoken yours). What is
  sent keeps its English labels.
- **It trusts no link:** anybody can write one, so it shows only the facts it knows, short, and lines that look like
  lines, always as text. It loads nothing from other sites and keeps nothing.
- A link cut on its way, or one of a later version, gets "No report here"; a browser too old to unpack it is told so in
  the same place, and so is a visitor whose connection didn't bring all of the page.
- The site is 1.96 MB of the 2 it may weigh. That limit is for what one page loads, so `check-site.py` will count each
  page by itself; this one stays under 65 KB besides the fonts, a third of that as it travels.

## Approaches

**How a report leaves the TV.**

1. **A code with the report inside it, to a page of ours** (chosen by Andrian). No server, works from anywhere, nothing
   goes without a person. It holds only what fits, and whoever closes the page sends nothing.
2. **The TV gives the phone a page over the home network.** The whole log fits, but both must be on the same network,
   and the TV has to listen on it. It can be added later.
3. **A crash service that gets everything by itself.** We'd hear of every crash, also from who never writes, but Cathode
   would send data to a third party, which an app without tracking shouldn't.

**How the page unpacks it.** What browsers have for it (`DecompressionStream`, chosen; tried in Node with the shared
words), or a script of ours, which older browsers could run too but which is ours to keep right.

**How the lines stay readable.** The key kept with each release (chosen), or real names and numbers left in the APK:
easier to read at once, but what was merged into other code would still need the key. The plan tried the second as well
(2026-12-27): asked to keep the names of the files and the numbers of the lines, R8 makes the same APKs, byte for byte,
since the lines it numbers anew are what it keeps. Only a build it doesn't shrink would have the source's.

## Left to the builder

- Modules: `:core:report` writes, reads, cleans and packs, and sees neither the engine nor a page; `:feature:report` is
  the screen, shown by `:app` before the shell and by Settings through a route.
- `QrCode` takes its size. The page's words, styles and script are its own files, on the site's tokens and fonts.
- If a report can't be read within a second, or the screen itself fails once, the start goes on to Home.

## Checks

- **First of all,** a real phone reads the drawn code from the sofa (Andrian), and the app reads Android's crash log
  from inside, on Android 8 and 11: so far that was only tried from a shell.
- Tests first: what is dropped, with titles, addresses, tokens and searches hidden in errors of every shape; app and
  page against the same examples; the longest report still in 89 modules; shown once, never over a video, and Home not
  begun.
- A crash is made from outside (`am crash`, a signal), so nothing in the app can be used to crash it.
- How long an address GitHub takes: its sign-in page refused one of 8,300 characters, and the form isn't tried yet.
- The 15 languages on the TV and on the page; the page at both widths, with the keyboard, and with links that are cut,
  wrong or hostile.
- On the Shield, with Andrian's OK: a normal start takes as long as before.

## Before it goes out

GitHub Issues are off in the repository. The main button needs them, so they are turned on, with Andrian's yes, before
the release that has this.
