# `:macros` — Agent Notes

Rules, structure and commands for this module only. The repo-wide rules are in the root `AGENT.md`.

## What it is

Macros (`docs/SHOW_CONTROL.md`, Macros) as the operator sees them:
- `MacroStrip` (`MacroDeck.kt`): the Macros strip along the bottom of the main screen's middle
  section, a 48dp key per macro (`MacroStripKey`), what is running and Stop, and the macro waiting
  for Ask before running. Shown once Settings → System turns it on (`AppSettings.showMacrosDeck`, off by default).
- `MacroBuilderDialog`: the Macro Builder window — the macro list (dragged or Alt+↑/↓ to reorder,
  right-clicked to duplicate or delete; a macro's place is its deck order and its Run Macro slot,
  `MacroBuilderModel.move`), the picked macro's name, icon (`MacroIconPicker`), color and key (`MacroStripKey`), its steps (`MacroBuilderSteps`,
  `MacroStepEdits`) and the action library (`MacroActionGroup`). Edits live in `MacroBuilderModel`
  until Apply or OK.
- `MacroIcons`: every outlined Material icon the app ships, by name, read from the icon jars.

The macro itself — `Macro`, its key slot (`forKeySlot`) and the macros file — is `:settings`'; what
a step does and runs is `:show-control`'s; the step editors are `:schedule`'s (`RowActionFields`).

A real Gradle module of this build: `include(":macros")`, `implementation(project(":macros"))`. Its
only consumer is `:composeApp`. An integration-layer module: it takes `:composables` (the Macro Builder's
controls), `:shared-ui`, `:strings`, `:icons` (the right-click menu's icons), `:core-models`, `:settings`, `:theme`, `:show-control`,
`:schedule` and `:dialogs` (for `DialogFrame`).

**Package:** `org.churchpresenter.macros`.

## Rules

- **A step that drives what is still dev mode only is offered only in dev mode** -- Take, Cue on
  Preview, a prop, a message (`ActionKind.devOnly`, read through `LocalShowControlDevMode`); the
  app refuses to run one outside it.
- **The library lists only actions the app can run.** The rest of the design's library is kept as
  comments in `MacroActionGroup` (and in `Macro`, `MacroBuilderForm` for options and triggers), to
  add as `:show-control` grows.
- `internal` stops at the module edge. What `:composeApp` calls is public; nothing else is.
- `MacroIcons.allNames()` reads the icon jars: call it off the event thread.

## Commands

```bash
./gradlew :macros:test :macros:detekt
./gradlew :macros:jacocoTestCoverageVerification
./gradlew :macros:recordRoborazziJvm --tests '*ScreenshotTest*'   # images under macros/screenshots/
./gradlew :macros:verifyRoborazziJvm --tests '*ScreenshotTest*'
```
