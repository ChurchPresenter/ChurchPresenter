# Agent Development Notes

What an agent cannot learn by reading the code: commands, rules, and where the details live. Keep it
short and plainly worded. No debugging narratives or past-bug write-ups: those belong in git commits and
in the tests that encode them. A rule may carry one sentence of *why*.

Details that only matter for some work live in `.claude/rules/` and load when you touch matching
files (see "Where the details live"). Every module has its own `AGENT.md` and `CLAUDE.md`: read the
module's file before changing it, and put module-specific notes there, not here. The modules are the
`include(...)` lines of `settings.gradle.kts`.

## Rules

### Translations
Only add strings to the default English `values/strings.xml` (in `:strings`). Do not add, update or
look up anything in a non-English `values-*/` folder, and do not translate unless the user explicitly
says "get translations" or "translate". Translations are managed separately; machine translations
cause quality problems.
- The **Translations** workflow fails a PR that adds an English key missing from any `values-*/`
  file (`config/translations/check_new_strings.py`). When a change adds strings, say so and that they
  need translating before merge; do not translate them yourself unless asked.

### ViewModels are never passed around
A ViewModel stays inside the composable that owns it. Do not pass one to another class, tab or
ViewModel, and do not let one escape (no `onViewModelReady` callbacks or getters). Expose data through
typed callbacks, state parameters or a `StateFlow` consumed internally.
- Allowed, and documented at the site: a rendering bridge whose lifecycle is tied to its ViewModel
  (`MediaPresenter`/`VideoPlayer` over `MediaViewModel`, `:media-engine`, `PresentationPlayer`,
  `LottieFrameStream`).
- Standing deviation, not a precedent: `MainDesktop.kt` and its wiring pass ViewModels top-down
  (`MainDesktopScope`, the `*Wiring.kt` files, `MainDesktopEffects.kt`, `RemoteCommandEffects.kt`,
  `PresenterWindows.kt`, `VirtualOutputs.kt`). The layout pieces under it take plain state, typed
  callback holders and slots, never the scope or a ViewModel.

### ViewModels read settings from the app's own value
A ViewModel that needs `AppSettings` takes a `State<AppSettings>` (the app's `rememberUpdatedState`) and
reads it when it needs it. It keeps no copy: a copy goes stale, and the setting then does nothing until a
restart. What must be done when a setting moves (reload, search again) goes in one `updateSettings(whole
value)` that diffs, and the follow effect is keyed on the whole `AppSettings`, never on a list of fields.
`BibleViewModel`, `SongsViewModel` and `PresentationViewModel` are the pattern.

### Unfinished features stay behind dev mode
A built but unapproved feature goes in the preview sidebar's **Dev mode only** box (`DevModeBox` in
`PreviewSidebar.kt`), or gates on dev mode where it has no button there: `AppRootState.devMode`,
`LiveOutputCallbacks.devMode`, `LocalShowControlDevMode` and `ActionKind.devOnly`,
`CompanionServer.devMode` (with `requireDevMode`), `ShortcutAction.devOnly`.
- Gate the behaviour, not only the button: a saved setting must not keep working when dev mode is off.
- Screenshots show production only; a screen with a dev-mode feature is shot with dev mode off. The
  feature gets screenshots when it leaves the box, which only the person running the work decides.
- Dev mode is `shouldShowDeveloperMenu`: a dev build, D pressed seven times, or `forceDevWindow`.

### Where UI comes from: the `:theme` module's foundations, then the `:composables` module, then Material 3, then your own
Every color, corner radius, type style, spacing, padding, gap, elevation and state alpha comes from
the `:theme` module, whatever the component's source:

| Need | Read |
|---|---|
| Color | `AppTheme.colors` |
| Corner radius | `AppTheme.shapes`; as a `Dp`, `AppRadius` |
| Type style | `AppTheme.typography` |
| Spacing, padding, gap (never a height or width) | `spacing00`, `01`, `02`, `04`, `06`, `08`, `10`, `12`, then steps of 4 to `spacing100` |
| Elevation | `AppTheme.elevation` |
| Hover, pressed, disabled | `StateAlpha` |

Never `MaterialTheme.colorScheme` or `MaterialTheme.typography` directly, and never a literal
(`8.dp`, `RoundedCornerShape(6.dp)`, `Color(0xFF…)`). A token the design needs and the theme lacks
is added to the `:theme` module (`theme/AGENT.md`).

For the components themselves, use the first of these that fits, and move down only when the one
above has nothing:
1. **The `:composables` module** (`composables/`, package `org.churchpresenter.hosanna.composables`):
   `StandardButton`, `IconButton`, `CircularButton`, `TextField`, `Dropdown`, `ComboBox`,
   `AlertDialog`, `Panel`, `ListRow`, `Tooltip`… (`composables/AGENT.md` has the folder table). If one
   is nearly right, the fix is an option or a slot on it (ask before changing the `:composables`
   module), not a copy beside it. A new public composable in the `:composables` module ships with
   its screenshot test (a `*ScreenshotTest*.kt` under `composables/src/test`, both themes).
2. **Material 3**, styled from `AppTheme` tokens: only for what the `:composables` module does not
   offer. Never Material 2, and never a Material component that the `:composables` module already
   wraps.
3. **Your own, last**: built on Compose foundation from `AppTheme` tokens. If more than one screen
   needs it, it belongs in the `:composables` module.

### New UI ships with screenshot tests
A PR that adds UI adds its screenshots: a new public composable in the `:composables` module is
named in that module's screenshot test, and a feature, output, integration or app module that gains
a composable (a tab, dialog, window, panel or menu) adds or re-records its own `*ScreenshotTest*.kt`
and committed `screenshots/*.png` in the same PR. The **Screenshot tests** workflow
(`config/screenshots/check_screenshot_tests.py`) fails a PR that does not. Tests are still written
after the UI is approved (see "Wait for UI approval"); a dev-mode-only feature gets none until it
leaves the box, and its PR is labeled `no-screenshots`.

### Icons and accessibility
- Icons are real assets (`painterResource()`), never text or emoji.
- Every control a mouse can press has a name a screen reader can say: an icon-only control gets a
  `contentDescription`, a toggle gets its role and state. `AccessibleNamesTest` and `KeyboardReachTest`
  enforce it.
- Every Tab stop shows focus. `raised()` draws the ring (`keyboardFocusRing`, in `:theme`); a control
  whose `clickable` comes before its surface, or whose surface clips, puts `keyboardFocusRing(shape)`
  first in its chain. A multi-line field takes `tabMovesFocus()`. `FocusRingVisibleTest` checks it.

### Logging
Diagnostics go through `Log.info`/`warn`/`error` (`:diagnostics`), never `println` or `System.err`
(`bash cleanup_check.sh` counts both). Keep debug logs until the fix is confirmed; ask before removing
if unsure.

### Wait for UI approval before writing tests
On a change that touches the UI, stop when it compiles and the existing suites pass, show what it
looks like, and wait. Write no new unit or screenshot tests and run no `recordRoborazziJvm` until the
person running the work says it is right ("looks good", "ship it", "add tests now"). Existing tests
must keep passing; a test your change invalidated is fixed or deleted as part of the change.

### Layers
Every module has a layer (`config/architecture/layers.properties`): foundation, engine, feature,
output, integration, app. `./gradlew checkModuleLayers` (a CI step) fails on a forbidden dependency. A
tab never depends on another tab or on the output: what it needs of the output is a port (`BibleOutput`,
`QAOutput`, …) in `:output-api`, implemented by `:live-output` and handed over by `:composeApp`. What two
features both need moves down a layer. The table is in `.claude/rules/build.md`.
- `config/architecture/allowed-edges.txt` is empty and stays empty. Ask before adding a line; an edge
  that seems to need one means something belongs a layer down.

### Live-safe output paths
Every output window, and every tab, settings page and window, composes on the AWT event thread, so a
blocking call there freezes the projector. A composable reads state only; loading happens in a
`Dispatchers.IO` coroutine that writes that state (`rememberFileExists` in `:shared-ui` is the
pattern).
- `BlockingCallOnEventThread` (`:detekt-rules`) fails detekt on a file, network, decode or sleep call in
  a `@Composable` function of any module.
- `config/architecture/live-safe-allowed.txt` lists the calls that stay, one line each with its reason.
  It only shrinks. Ask before adding a line; move the work off the thread instead.
- `EventThreadIoMonitor` (`:diagnostics`) catches what a source rule cannot see; `soakTest` fails on any.

### Detekt, coverage and POI
- Run `./gradlew :composeApp:detekt`, and the detekt task of every module you touched, as the last step
  of any change that touched Kotlin. Every finding is yours to fix.
- There are no detekt baselines. Fix findings in code (wrap the line, split the function, narrow the
  catch). Never create a baseline, add `baseline =` to a `detekt {}` block or run `detektBaseline`: it
  silently absorbs the findings you just introduced.
- Do not exclude code from coverage, widen an exclude pattern or lower a coverage floor on your own.
  If code seems untestable, say what cannot be tested and why, and let the person decide. The first
  move is to split the decision out of the display, device or network call, not to exclude it.
- Exactly one POI schema jar may be on the classpath: `poi-ooxml-full`, never `poi-ooxml-lite`.

## Commands

```bash
./gradlew :composeApp:run              # run the app
./gradlew compileKotlinJvm             # fast compile check
./gradlew :theme:test :theme:detekt    # a module's own suite and gate
./gradlew :composeApp:detekt           # CI's first gate; run it last
./gradlew :composeApp:check            # compile + all unit tests
bash cleanup_check.sh                  # repo code-quality report
bash test-changed.sh                   # only the suites your change touches (--dry-run prints the plan)
```

A failure that makes no sense (unresolved references to symbols that exist, unrelated suites failing, a
`NoClassDefFoundError` at runtime) is a stale build. `clean` does not clear it; `--rerun-tasks` does.

## Where the details live

Other files point at these section names, so they stay resolvable.

| Looking for | Read |
|---|---|
| "Build conventions", "Layers" (the table), "JaCoCo", the coverage-exclude rule, detekt thresholds and formatting, benchmarks, Presentation Engine tooling, running two instances | `.claude/rules/build.md` |
| "Tests", "The suite runs in parallel forks", "Writing tests" | `.claude/rules/tests.md` |
| "Screenshots" | `.claude/rules/screenshots.md` |
| "Windows startup archive" (`cp.app-cds`, `StartupArchive.kt`, `ArchiveTrust.kt`) | `.claude/rules/startup-archive.md` |
| Source layout, feature to source map | `FEATURES.md`, `DEVELOPMENT_GUIDE.md` |
| The Compose style rules (imports, string resources, Material 3) | `CODING_STANDARDS.md` |

Source lives under `composeApp/src/jvmMain/kotlin/org/churchpresenter/app/churchpresenter/`. `tabs/` is UI
only; `viewmodel/` holds state and logic; `remote/` applies what a remote client or Instance Link
primary asks for. New user-facing strings go in `strings/src/main/composeResources/values/strings.xml`.
