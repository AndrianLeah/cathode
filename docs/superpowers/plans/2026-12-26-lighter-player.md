# A lighter player, and compact cards everywhere: the plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** the player's title and controls cover less of the video, and one setting makes the cards compact on every page of rows.

**Architecture:** the card size becomes a composition local that both activities give and `VideoRows` reads, so no page passes
it on. The player's seek bar moves between two slots of one width in a component of the design system; the scrims' curves and
reaches, the title's type and the buttons' sizes change where they are defined, in the tokens and in the components.

**Tech Stack:** Kotlin, Compose for TV, Robolectric tests (`TvRule`), FigCraft for the design file.

**Spec:** `docs/superpowers/specs/2026-12-26-lighter-player-design.md`

## Global Constraints

- Tests first; a Kotlin warning fails the build; every text in 15 languages in the same change, none ending in an ellipsis.
- No service name anywhere; `engine/smarttube` is not edited.
- What was set stays set: the stored key stays `"compact home"`.
- The buttons, their order and the keys do not change. The stage, with its seek bar and the times under it, does not change.
- One heavy run at a time, two Gradle workers. The Shield only with Andrian's OK.

## Review Focus

- A video under an hour whose length is not known yet, then is: the bar takes its width once, and stands still from then on. (Task 3)
- A live stream shorter than an hour, whose times are narrower than the LIVE badge: the badge does not lie on the bar. (Task 3)
- The pill with a marked part's name at the start and at the end of the bar: it stays on the screen, whole. (Task 3)
- The setting changed in Settings while Search and a channel's page wait under it: they come back on the card that was left. (Task 1)
- A long title, a right-to-left channel name: one line, cut by the screen's margin as before. (existing tests)

### Task 1: The card size reaches every row

**Files:** `core/designsystem/.../component/FeedCard.kt`, `core/feed/.../{FeedPage,VideoRows}.kt`, `feature/home/.../{HomePage,HomeViewModel}.kt`,
`feature/player/.../UpNext.kt`, new `app/.../AsSet.kt`, `app/.../{MainActivity,PlaybackActivity}.kt`. Tests: `FeedPageTest`, `HomePageTest`,
`UpNextTest`, new `app/.../AsSetTest.kt`.

**Interfaces, produced:** `val LocalCardSize: ProvidableCompositionLocal<CardSize>` (`compositionLocalOf`, `Default`);
`VideoRows(size: CardSize = LocalCardSize.current)`; `FeedPage` without `size`; `HomeViewModel` without `settings`;
`@Composable internal fun AsSet(language: AppLanguage, settings: Settings, content: @Composable () -> Unit)`: theme, language and card size.

- [ ] `FeedPageTest`: under `LocalCardSize provides Compact` the first card at rest is 380 wide, and the size changing keeps the focus on its card.
- [ ] `UpNextTest`: with Compact cards the tops still show at 1032; open, the first picture stands at `Rect(96, 601, 556, 860)` and "Up next" at 497.
- [ ] `AsSetTest`: what is inside has Compact from its first composition when it is set, and follows a change.
- [ ] They fail; then the code; then `HomePageTest` moves from the settings to the local, and all pass.

### Task 2: "Compact cards"

**Files:** `core/model/.../Settings.kt`, `core/testing/.../FakeSettings.kt`, `app/.../di/KeptSettings.kt`, `feature/settings/...` and its 15 `strings.xml`,
`scripts/{smoke.sh,smoothness.sh,smoothness.py}` with their tests, `AGENTS.md`, and the words that name it in comments and tests.

**Interfaces, produced:** `Settings.compactCards: StateFlow<Boolean>`, `setCompactCards(on: Boolean)`, `KeptSettings.tryOut(language, compactCards)`;
`scripts/smoothness.sh [--shield-ok] [--compact] [--settings | --player | --lists | --search | --chat <video id>] <apk>`.

- [ ] `KeptSettingsTest`: what an earlier version kept under `"compact home"` is read as `compactCards`.
- [ ] `SettingsPageTest` and `smoothness.test.sh` ask for the new words and for `--compact --search`; they fail; then the code.
- [ ] `TranslationsTest` and `LanguagesTest` pass with the 15 texts.

### Task 3: The seek bar between its times

**Files:** `core/designsystem/.../component/SeekTimes.kt`, `feature/player/.../{Controls,Seeking}.kt`. Tests: `SeekBarTest`, `ControlsTest`, `SeekingTest`.

**Interfaces, produced:**
- `@Composable fun rememberBarInset(longestMs: () -> Long, live: Boolean): Dp`: the slot, plus `Space.step8`. Composed again only when the longest
  time gets another digit.
- `@Composable fun BarBetweenTimes(inset: Dp, positionMs: () -> Long, durationMs: Long, handle: Boolean, live: Boolean, modifier: Modifier, part: String?, bar: @Composable () -> Unit)`:
  as tall as the bar; the pill hangs `Space.step1` under it, outside its bounds.
- `SeekTimes(positionMs, durationMs, live, modifier)`: the stage's, without a handle.

- [ ] `SeekBarTest`: the times' middles are the bar's; the bar is as wide on both sides, whatever digits the position has, and with the handle; the
  pill stands under the handle and never leaves the row; LIVE in a short stream leaves the bar its `step/8`.
- [ ] `SeekingTest`: the picture of the moment stops at the bar's own ends. `ControlsTest`: the bar's left and right are the same in the controls and in seeking.
- [ ] They fail; then the code.

### Task 4: Smaller buttons, less black, a smaller title

**Files:** `design/tokens.json`, `docs/design-system.md`, `core/designsystem/.../component/{VideoScrim,PlayButton,IconButton}.kt`,
`feature/player/.../{Controls,Seeking,PlayerScreen}.kt`. Tests: `PlayerButtonsTest`, a new `VideoScrimTest`, `ControlsTest`, `UpNextTest`, `CaptionTest`.

Values: the spec's table and curves. `scrim/top` 280, `scrim/controls` 440, `scrim/seeking` 600, `scrim/up-next` 930, new `scrim/up-next-compact` 800,
`button/play` 112; `icon/transport` and `IconButtonSize` go. The bar's bottom stands `Space.step3` over the controls, and 100 from the screen's bottom in seeking.

- [ ] `ControlsTest`, the drawing's places: title at (96, 48), 64 tall; bar's top 828, both times' middle 856; previous `(800, 912, 880, 992)`, play
  `(904, 896, 1016, 1008)`, next `(1040, 912, 1120, 992)`. Seeking's bar stays at 924 and its pill's middle at 1008.
- [ ] `VideoScrimTest`: over white, the grey at each stop of the two curves.
- [ ] They fail; then tokens, components, screen.

### Task 5: The design file, and how it compares

- [ ] `design/cathode.figcraft`: the components (Play button, Icon button, Transport, Seek bar, Player controls, Video scrim), the player's frames, Settings'
  row, and new frames "Search — compact cards" and "Player — up next, compact cards"; `design/tokens.json` exported from it; `docs/design-system.md` and the
  2026-12-17 design name the setting and the frames as they are now.
- [ ] `scripts/check.sh`, then the emulator: each screen beside its drawing (`scripts/compare-pictures.py`), `scripts/smoke.sh`, `scripts/smoothness.sh` for faults only.
- [ ] One review of the whole branch by a fresh reviewer; what it finds is fixed.
