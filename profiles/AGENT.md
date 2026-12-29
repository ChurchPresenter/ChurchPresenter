# `:profiles` — Agent Notes

Rules, structure and commands for this module only. The repo-wide rules are in the root `AGENT.md`.

## What it is

The Profiles settings pages and what they are built from:
- `ProfilesSettingsTab` and its editor: the section list, every page (General, Bible, Songs,
  Background, Captions, Subtitles, Q&A, Dictionary, Stage Monitor, Outputs), the preview column,
  the Adjust handles and the merge card;
- the Background tab (`BackgroundSettingsTab`, its pickers, the quick-background rail) with
  `BackgroundSettingsViewModel`, which only that tab owns;
- the song background panel and the local stock library (`SongBackgroundPanel`, `LocalLibraryDialog`)
  and the bundled stock backgrounds they offer, in `src/main/composeResources/files/backgrounds`;
- the settings card kit the app's own pages use (`SettingsCard`, `SettingsCardBadge`,
  `LocalApplySettings`, `LocalSettingsDevMode`);
- the settings row kit every settings page uses (`SettingsGroup`, `SettingsRowControls`, `RowOption`,
  `SettingsDetail`), and the small pickers beside it (`PreviewOutputPicker`, `SliderNumberField`) —
  the generic pieces the output's own settings also draw (`TvScreenBox`, `ScanningRow`,
  `HintTooltip`, `MetronomeDot`, `previewOutputSize`) are `:shared-ui`'s;
- `FileManager`, which the Bible page lists translations with.

A real Gradle module of this build: `include(":profiles")`, `implementation(project(":profiles"))`. Its
consumers are `:composeApp`, `:app-settings`, `:dialogs`, `:server-ui` and `:telemetry` — not
`:live-output`, which is a layer below it (see the root AGENT.md, "Layers"). The app keeps the settings pages that need app
services — Projection, Server, System, Companion — and the Options dialog that hosts every page.

It takes `:shared-ui`, `:strings`, `:icons`, `:core-models`, `:settings`, `:theme`,
`:presenter`, `:canvas-engine`, `:media`, `:media-engine`, `:slides-engine`, `:bible`, `:bible-tab`,
`:lottieGenerator`, `:atem`, `:dictionary` and `:qa`, and nothing of `:composeApp`'s.

## Seams to the app

- **`LocalDevelopmentBuild`**: whether this is a development build, which decides whether the
  preview-output picker lists the dev windows `Main.kt` opens. The app provides it from its
  `BuildConfig` at the root of its composition; unprovided, it answers as an unpackaged run does,
  which is what every test is.

## Package

**`org.churchpresenter.profiles`**; the screenshot suites are in
`org.churchpresenter.profiles.screenshot`. The module's own `Res` (the bundled backgrounds) is
`org.churchpresenter.profiles.generated.resources`, internal.

## Test fixtures

`src/testFixtures` holds the colour-field helpers (`ColorPickerFieldTestSupport`, which types into them), the Lottie folder
helpers (`LottieFolderTestSupport`) and the settings control locators (`SettingsTabControlLocators`),
which `:composeApp`'s dialog and settings suites use too (`testFixtures(project(":profiles"))`).

## Rules

- `internal` stops at the module edge. What `:composeApp` calls is public; nothing else is.
- **Tests and screenshots live here.** The screenshot suites are `screenshot/ProfilesTabScreenshotTest`,
  `BackgroundSettingsTabScreenshotTest`, `BackgroundMediaDialogsScreenshotTest`,
  `SongBackgroundPanelScreenshotTest` and `LottieBandScreenshotTest`; their images are under
  `profiles/screenshots/`.

## Test timeout

`:profiles:test` has a 25-minute watchdog where every other module has `cp.test`'s 10. The screenshots job
records this module's whole screenshot suite in that one task, and on CI's Linux runners it takes from about
7 to over 10 minutes. A task that times out is not cached, so it would fail every run that has to execute it.
A hung test is still ended much sooner by `HungTestReporter`. If the suite is split or made faster, take
the override out of `build.gradle.kts` rather than raising it again.

## Coverage floor

The shared 85% on all six counters; no `coverageFloors` entry. Complexity clears it narrowly: what is
left uncovered is the stock photo, local library and Lottie generator dialogs (real windows), the
camera and DeckLink format pickers (real hardware), and Compose's per-value change checks. New code
here comes with its tests.

## Commands

```bash
./gradlew :profiles:test :profiles:detekt
./gradlew :profiles:jacocoTestCoverageVerification
./gradlew :profiles:recordRoborazziJvm --tests '*ScreenshotTest*'
./gradlew :profiles:verifyRoborazziJvm --tests '*ScreenshotTest*'
```
