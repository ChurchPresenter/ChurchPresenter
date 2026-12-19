# `:schedule` — Agent Notes

Rules, structure and commands for this module only. The repo-wide rules are in the root `AGENT.md`.

## What it is

The **Schedule** tab: the running order in the side panel, with its rows, notes, timing, drag to
reorder, files dropped in from outside the app, the toolbar, and the calendar notices under Add
Files. `ScheduleViewModel` lives here, along with the `.cps` files it opens, saves and autosaves.

A real Gradle module of this build: `include(":schedule")`, `implementation(project(":schedule"))`.
`:composeApp` is its only consumer. Besides the tab it uses `ScheduleViewModel` (the menu, remote
commands, the calendar, Instance Link) and `LocalOpenCalendar`.

It takes `:shared-ui`, `:strings`, `:icons`, `:core-models`, `:settings`, `:theme`, `:calendar`,
`:diagnostics`, `:show-control` (a row's cue actions) and `:composables` (the step editors'
fields, switches and buttons), and nothing of `:composeApp`'s.

## Seams to the app

- **`planningCenterImport`**: a slot for the Planning Center import dialog, which the app supplies
  from `ScheduleSidebar`. The dialog stays in the app.
- **`followRemoteSchedule(items)`**: the app maps the primary's Instance Link broadcast to
  `ScheduleItem`s and logs the sync (`applyRemoteSchedule` in `remote/RemoteScheduleMapping.kt`).
  The DTO mapping tests stay in the app.
- **Cue actions** (`docs/SHOW_CONTROL.md`): each row's show-control actions live in `actions`, beside
  `notes` and `timing`, in the file (`ScheduleFileV2.actions`, left out when empty) and in undo. The
  row's Actions button opens `RowActionsDialog`; what its pickers offer comes from the app through
  `LocalActionChoices`. `presentItem` hands a row's actions to `onRowActions` after its content;
  the app runs them.
- **`LocalScheduleThumbnails`** (#1050): a row's picture in place of its type chip, when the
  options menu's Show thumbnails is on. The app provides `ScheduleRowThumbnails`: a picture's
  image, a deck's first slide, a local video's first frame. That keeps the picture decoder, the
  deck rasterizer and ffmpeg out of this module. The row loads it on `Dispatchers.IO`; the default
  has none, so every row keeps its chip.
- **`isOnAir`** (#1049): whether a row is still what the outputs show. With the options menu's
  Highlight live item on, the row last put live (`liveRowId`) wears a LIVE badge while it holds,
  and a "Left off" bar under it once it does not. The app answers it from `PresenterManager`
  (`scheduleRowOnAir` in `OnAirState.kt`): the same song, verse or range, picture, deck, clip,
  page, scene, preset or word. The default says no.
- **`warmCipherAfter`** (#1117): returns once the `.cps` key may be derived. The app passes the main
  window's first frame (`StartupArchiveRunner.awaitFirstFrameDrawn`), so PBKDF2 does not compete with
  startup; the default returns at once. A save, open or autosave restore that comes first derives the key
  itself (`ScheduleCipher.key` is a synchronized lazy), so nothing is wrong, only no faster.
  `warmCipher` is the derivation, which a test counts.
- **`ScheduleViewModel(autoSaveIntervalMs = …)`** is defaulted, so the app never passes it. Tests
  shorten it to drive the autosave loop.

## Layout

- **`ScheduleViewModel`** keeps its state, lifecycle and the few primitives every edit goes
  through (`addOrPush`, `pushUndoSnapshot`, `replaceSchedule`). Everything else is an extension on
  it, one file per concern: `…Add`, `…Edits`, `…Order`, `…Selection`, `…History`, `…Files`,
  `…AutoSave`.
  - Outside the module the extensions need an import (`import org.churchpresenter.schedule.addSong`).
- **`ScheduleTab`** composes the pieces: `ScheduleHeader`, `ScheduleRowList` (rows, drag state,
  drop overlays) and the footer. `ScheduleItemRow` draws one row, with its parts in
  `ScheduleItemRowParts.kt`. `ScheduleTabActions` and `tabActions` are in `ScheduleTabActions.kt`.
- **`ScheduleProgress`** is kept for the run only. `advanceProgress` is pure; the app calls
  `trackProgress` with what is on the outputs.

## Package

**`org.churchpresenter.schedule`**. The tab harness (`scheduleTab`, `ScheduleLabel`, the finders) is
in `src/testFixtures` and is `internal`. Only `seedEveryItemType` is public, because the app's
website export (`AppPreviewScheduleScreenshotTest`) seeds the panel with it.

## Rules

- `internal` stops at the module edge. What `:composeApp` calls is public; nothing else is.
- **Tests and screenshots live here.** The screenshot suite is `screenshot/ScheduleTabScreenshotTest`,
  and its images are under `schedule/screenshots/scheduleTab/`. The website's
  `previewApp/schedule_*` export is shot by the app, beside the other `previewApp` images.
- What needs the app stays there: `ScheduleSidebar`, `ScheduleActions`, the go-live tests
  (`ScheduleSongGoLiveTest`) and the remote mapping tests.

## Commands

```bash
./gradlew :schedule:test :schedule:detekt
./gradlew :schedule:jacocoTestCoverageVerification
./gradlew :schedule:recordRoborazziJvm --tests '*ScreenshotTest*'
./gradlew :schedule:verifyRoborazziJvm --tests '*ScreenshotTest*'
./gradlew :schedule:pitest                      # drag math and the file cipher only
```

**Mutation testing** covers only the pure logic (`ScheduleDragMath`, `ScheduleCipher`, against
`ScheduleDragMathTest`, `ScheduleDragMathPropertyTest` and `ScheduleFileTest`): the tab's UI tests
would run once per mutant. Score 88% (15 of 17 killed, 2026-10-08); `mutation-test.yml` runs it
weekly, advisory.
