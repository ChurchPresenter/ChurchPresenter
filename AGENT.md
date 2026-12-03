# Agent Development Notes

Standards, structure, and commands only. Never add debugging narratives, past-bug write-ups, or
one-off error stories — those belong in git commits and in the tests that encode them. A rule may
carry one sentence of *why*; the story of how it was learned stays in git.

General style rules (imports, string resources, Material 3, type names, cleanup) live in
`CODING_STANDARDS.md`, which CLAUDE.md also loads. `DEVELOPMENT_GUIDE.md` (workflow, contributing,
verification greps), `FEATURES.md` (feature → source map) and `README.md` (onboarding) are read on
demand.

## Code Standards

### Translations — **NEVER** touch non-English locales
- **NEVER** add, update, or look up translations in `values-ru/`, `values-uk/`, `values-pl/`,
  `values-de/`, `values-be/`, `values-cs/`, `values-kk/`, or any other non-English locale file.
- **NEVER** translate strings unless the user **explicitly** says "get translations"/"translate".
- **ONLY** add new strings to the default English `values/strings.xml` (in `:strings`).
- Reason: translations are managed separately; machine translations cause quality issues.

### ViewModel ownership — never pass a ViewModel around
- **NEVER** pass a ViewModel into another class/tab/ViewModel, and **NEVER** let one leave the
  composable that owns it (no `onViewModelReady` callbacks, no getters, no external refs).
- Expose data via typed callbacks, state parameters, or a `StateFlow` consumed internally.
- Only acceptable exception: a rendering bridge whose panel lifecycle is tightly coupled to the
  ViewModel (`MediaPresenter`/`VideoPlayer` over `MediaViewModel`, all `:media-engine`'s, `PresentationPlayer`, `LottieFrameStream`) — document
  it explicitly at the site.
- Known standing deviation: `MainDesktop.kt` and its wiring pass ViewModels top-down —
  `MainDesktopScope`/`MainDesktopViewModels`, the `*Wiring.kt` files, `MainDesktopEffects.kt`,
  `RemoteCommandEffects.kt`, `PresenterWindows.kt` and `VirtualOutputs.kt`. The root screen's
  layout pieces (`MainDesktopPanels.kt`, `ScheduleSidebar.kt`, `MainTabArea.kt`,
  `PreviewSidebar.kt`, `MainDesktopKeys.kt`) take plain state, typed callback holders and slots
  built by that wiring — never the scope or a ViewModel. Not new precedent.

### Dev mode only — unfinished features stay behind it
- A user-facing feature that is built but not approved for production goes in the preview
  sidebar's **Dev mode only** box (`DevModeBox` in `PreviewSidebar.kt`), or gates on dev mode
  where it has no button there: `AppRootState.devMode` in the app, `LiveOutputCallbacks.devMode`
  on the main screen, `LocalShowControlDevMode` and `ActionKind.devOnly` in `:schedule` for the
  show-control steps, `CompanionServer.devMode` (with
  `requireDevMode`) on the remote API, `ShortcutAction.devOnly` for its keys.
- Gate the behaviour, not only the button: a saved setting must not keep working unseen when dev
  mode is off.
- **Screenshots show production only.** No screenshot suite shoots a dev-mode-only feature, and a
  shot of a screen that has one is taken with dev mode off. Its behaviour is covered by unit and
  UI tests instead; it gets screenshots when it leaves the box.
- Dev mode is the Developer menu's rule (`shouldShowDeveloperMenu`): a dev build, D pressed seven
  times, or `forceDevWindow`. A feature leaves the box only when the person running the work says it
  is ready for production.

### UI icons
- **NEVER** use text/emoji as icons (`Text("⏸")`). Use `painterResource()` with real icon assets.
- **Every control a mouse can press has a name** a screen reader can say: an icon-only control
  gets a `contentDescription` (its tooltip text is usually right); a toggle gets its role and state
  (`toggleable(role = …)`). `AccessibleNamesTest` walks every tab of the main window and fails on a
  clickable node with no name; `KeyboardReachTest` holds Go Live, Add to Schedule, Clear Display and
  Take reachable with Tab.
- **Every Tab stop shows that it has focus.** `raised()` draws the ring (`keyboardFocusRing`, in
  `:theme`); a control whose `clickable` comes before its surface, or whose surface clips
  (`sunken`, `dropdownField`), puts `keyboardFocusRing(shape)` first in its chain. Rings show only
  once Tab has been used in that window, and go away on a pointer press (`FocusVisibility`, provided
  by `ChurchPresenterTheme`). A multi-line field takes `tabMovesFocus()` so Tab cannot be trapped
  in it. `FocusRingVisibleTest` tabs round every tab of the main window and fails on a stop whose
  picture does not change, or one Tab cannot leave.

### Debugging and logging
- Diagnostics go through `Log.info`/`warn`/`error` (`:diagnostics`), never `println` or
  `System.err` — `bash cleanup_check.sh` counts both. A warning or error also lands in the crash
  report's breadcrumb trail.
- Keep debug logs until the fix is confirmed; ask before removing if unsure. Remove them once done.

### Commit authorship — **NEVER** add yourself
- **NEVER** add a `Co-Authored-By:` trailer for an agent, an assistant or a tool — no
  `Co-Authored-By: Claude`, no `Generated with Claude Code`, no bot byline of any kind.
- **NEVER** set yourself as the commit author or committer. Every commit is authored by the person
  running the work, and its message says what changed and why — nothing about who or what typed it.
- This applies to commit messages, merge commits, PR bodies and PR descriptions alike.

## Architecture

All source under `composeApp/src/jvmMain/kotlin/org/churchpresenter/app/churchpresenter/`:

| Package          | Owns                                                                |
|------------------|---------------------------------------------------------------------|
| `tabs/`          | UI only — one file per tab, no logic                                |
| `viewmodel/`     | State + business logic; owns its own ViewModel, never passed around |
| `remote/`        | What a remote client or an Instance Link primary asks for, applied to the live output, the schedule and statistics — the server itself is `:server` |
| `data/`          | File I/O, database, song parsing, Bible data — the play statistics are `:statistics` |
| `models/`        | Only what needs the app: `PresetItems` — `ShortcutAction` is `:shared-ui`, the Companion UI states `:companion-surface` |
| `composables/`   | UI components with app or feature ties (SceneCanvas, DeckLinkManager, etc.) — the shared ones are `:shared-ui`, the video player `:media` |
| `dialogs/`       | The Options dialog, the tool windows, the license and Share Your Story dialogs, the settings tabs — the other dialogs are `:dialogs` |
| `utils/`         | Stateless helpers (window icons, placement, etc.) — the shared ones (AutoFit, screen bounds) are `:shared-ui`, crash reporting is `:diagnostics`, the updater is `:updater` |
| `ui/theme/`      | The theme-customization settings — `Language` is `:shared-ui`, the theme itself is the `:theme` module |

```
main.kt → MainDesktop.kt → tabs/* + PresenterManager (:live-output)
                        ↘ CompanionServer (:server)
```
- `MainDesktop.kt` is the root composable; `Presenting` (in `:shared-ui`) is the live-content enum.
- New user-facing strings go in `strings/src/main/composeResources/values/strings.xml` — the
  `:strings` module.
- Per-feature source locations are listed in `FEATURES.md`.

## Modules

**Each module documents itself.** Every one of these directories holds its own `AGENT.md` — what it
is, what `:composeApp` uses from it, its layout, its commands, its gates and its rules — and a
`CLAUDE.md` that loads it. Read the module's own file before changing it, and **put
module-specific notes there, not here.**

| Module                 | Gradle                 | What it is                                                                        | Notes                                    |
|------------------------|------------------------|-----------------------------------------------------------------------------------|------------------------------------------|
| `converter/`           | `:converter`           | Song/Bible format converter, opened from the Help menu                            | [AGENT.md](converter/AGENT.md)           |
| `companion-satellite/` | `:companion-satellite` | Bitfocus Companion Satellite protocol client                                      | [AGENT.md](companion-satellite/AGENT.md) |
| `theme/`               | `:theme`               | The nine color schemes, semantic colors, type and shape scales                    | [AGENT.md](theme/AGENT.md)               |
| `composables/`         | `:composables`         | The new composables, drawn entirely from the app's active theme (`:theme`'s `AppTheme`) | [AGENT.md](composables/AGENT.md)         |
| `core-models/`         | `:core-models`         | The shared data models                                                            | [AGENT.md](core-models/AGENT.md)         |
| `bible-engine/`        | `:bible-engine`        | Bible Lookup Engine — speech-to-reference detection                               | [AGENT.md](bible-engine/AGENT.md)        |
| `lottieGenerator/`     | `:lottieGenerator`     | Animated lower-third generator, also a standalone app                             | [AGENT.md](lottieGenerator/AGENT.md)     |
| `crossword/`           | `:crossword`           | Crossword authoring tool + the encoded puzzles the app ships                      | [AGENT.md](crossword/AGENT.md)           |
| `presentation-engine/` | `:presentation-engine` | PPTX/PPT/Keynote/PDF parsing, timing and animation                                | [AGENT.md](presentation-engine/AGENT.md) |
| `songlibrary/`         | `:songlibrary`         | The Song Library Manager window, opened from the Help menu                        | [AGENT.md](songlibrary/AGENT.md)         |
| `settings/`            | `:settings`            | Everything the app persists: the settings classes, `SettingsManager`, `Constants` | [AGENT.md](settings/AGENT.md)            |
| `diagnostics/`         | `:diagnostics`         | Crash reporting: the crash log on disk and the Sentry bridge behind it            | [AGENT.md](diagnostics/AGENT.md)         |
| `atem/`                | `:atem`                | The Blackmagic ATEM protocol client — UDP, state, keyers, media-pool upload       | [AGENT.md](atem/AGENT.md)                |
| `ndi/`                 | `:ndi`                 | NDI in and out — runtime discovery, the send calls and the receive calls, behind one interface | [AGENT.md](ndi/AGENT.md)                 |
| `omt/`                 | `:omt`                 | OMT (Open Media Transport) in and out, over the libomt the app bundles, behind one interface | [AGENT.md](omt/AGENT.md)                 |
| `planning-center/`     | `:planning-center`     | The Planning Center Online client — OAuth, the Services REST calls, the callback, the import window | [AGENT.md](planning-center/AGENT.md)     |
| `bible-formats/`       | `:bible-formats`       | The `.spb` converters and the Bible download catalogues (eBible, Zefania, Beblia)  | [AGENT.md](bible-formats/AGENT.md)       |
| `song-chords/`         | `:song-chords`         | The chord grammar songs are written in — parsing, transposition, chord-sheet import | [AGENT.md](song-chords/AGENT.md)         |
| `bible/`               | `:bible`               | The Bible itself: a loaded `.spb` translation, its books, verses and search        | [AGENT.md](bible/AGENT.md)               |
| `bible-edits/`         | `:bible-edits`         | The Bible editor's corrections: the change model, `bible-edits.json`, laying them over a loaded Bible | [AGENT.md](bible-edits/AGENT.md)         |
| `bible-editor/`        | `:bible-editor`        | The Bible editor window (Developer menu): restore missing verses, fix typos, history | [AGENT.md](bible-editor/AGENT.md)        |
| `calendar/`            | `:calendar`            | The Calendar Manager — planned services on a month grid, each with a run of show   | [AGENT.md](calendar/AGENT.md)            |
| `calendar-core/`       | `:calendar-core`       | The Calendar Manager's model without its window: run of show, clocks, cues, reference parser, PDF export | [AGENT.md](calendar-core/AGENT.md)       |
| `strings/`             | `:strings`             | The app's user-facing strings, every locale, and the `Res` class generated from them | [AGENT.md](strings/AGENT.md)             |
| `icons/`               | `:icons`               | The UI drawables and the window-icon frames — not the installer icons               | [AGENT.md](icons/AGENT.md)               |
| `shared-ui/`           | `:shared-ui`           | The composables and helpers more than one feature uses — fields, pickers, buttons, text styling | [AGENT.md](shared-ui/AGENT.md)           |
| `slides-engine/`       | `:slides-engine`       | What the picture and presentation outputs draw: `PicturePresenter`, `PresentationPresenter`, `PictureDecoder` | [AGENT.md](slides-engine/AGENT.md)       |
| `slides/`              | `:slides`              | The Pictures and Presentation tabs: their viewmodels, presenters, picture decoding and recent files | [AGENT.md](slides/AGENT.md)              |
| `media-engine/`        | `:media-engine`        | The playback under the Media tab: the VLC and software players, VLC discovery, subtitles, `MediaPresenter`, `MediaViewModel` | [AGENT.md](media-engine/AGENT.md)        |
| `media/`               | `:media`               | The Media tab and the VLC playback under it: player, decoder, subtitles, stock media search | [AGENT.md](media/AGENT.md)               |
| `web-engine/`          | `:web-engine`          | The embedded Chromium (JCEF): its install, the embedded browser, `WebsitePresenter` | [AGENT.md](web-engine/AGENT.md)          |
| `web/`                 | `:web`                 | The Web tab                                                                       | [AGENT.md](web/AGENT.md)                 |
| `crossword-tab/`       | `:crossword-tab`       | The hidden Crossword tab and the decoder for the puzzles it plays                  | [AGENT.md](crossword-tab/AGENT.md)       |
| `qa/`                  | `:qa`                  | The Q&A tab and `QAManager`, the session behind it                                 | [AGENT.md](qa/AGENT.md)                  |
| `dictionary/`          | `:dictionary`          | The Strong's dictionary tab, its view model, and the Strong's and interlinear data   | [AGENT.md](dictionary/AGENT.md)          |
| `stt-engine/`          | `:stt-engine`          | `STTManager`, the caption server's socket.io client, without the tab                | [AGENT.md](stt-engine/AGENT.md)          |
| `stt/`                 | `:stt`                 | The STT tab                                                                         | [AGENT.md](stt/AGENT.md)                 |
| `announcements/`       | `:announcements`       | The Announcements tab and its timer                                                 | [AGENT.md](announcements/AGENT.md)       |
| `lower-third-engine/`  | `:lower-third-engine`  | What a lower third plays and uploads with: the render cache, `LowerThirdPresenter`, the ATEM sequencer, the bundled lottie fonts | [AGENT.md](lower-third-engine/AGENT.md)  |
| `lower-third/`         | `:lower-third`         | The Lower Third tab and the ATEM settings page                                      | [AGENT.md](lower-third/AGENT.md)         |
| `songs/`               | `:songs`               | The Songs tab, `SongsViewModel` and the song library on disk                        | [AGENT.md](songs/AGENT.md)               |
| `bible-tab/`           | `:bible-tab`           | The Bible tab, `BibleViewModel`, the cross references and the verse-sequence log     | [AGENT.md](bible-tab/AGENT.md)           |
| `schedule/`            | `:schedule`            | The Schedule tab, `ScheduleViewModel` and the `.schedule` files                      | [AGENT.md](schedule/AGENT.md)            |
| `canvas-engine/`       | `:canvas-engine`       | What a scene is drawn from: `SceneCanvas`, the renderer, `ScenePresenter`, and the capture sources (cameras, screen, browser, NDI/OMT in, DeckLink) | [AGENT.md](canvas-engine/AGENT.md)       |
| `canvas/`              | `:canvas`              | The Canvas tab: `SceneViewModel`, the scene editor and the source property editors | [AGENT.md](canvas/AGENT.md)              |
| `presenter/`           | `:presenter`           | What the song and Bible outputs draw: slides, looks, layouts, backgrounds, the Lottie bands and the style models | [AGENT.md](presenter/AGENT.md)           |
| `profiles/`            | `:profiles`            | The Profiles settings pages (looks, layout, backgrounds, previews), the song background panel and the settings row kit every settings page uses | [AGENT.md](profiles/AGENT.md)            |
| `server/`              | `:server`              | The companion server and Instance Link: the Ktor API, tunnel, SSL, ATEM bridge, calendar sync | [AGENT.md](server/AGENT.md)              |
| `companion-surface/`   | `:companion-surface`   | The Companion Surface tab and panels, and `CompanionSatelliteViewModel`             | [AGENT.md](companion-surface/AGENT.md)   |
| `obs/`                 | `:obs`                 | The OBS Studio integration — the obs-websocket client, scene mapping and its settings page | [AGENT.md](obs/AGENT.md)                 |
| `live-show/`           | `:live-show`           | The layer model — `Layer`, `Cue`, and `LiveShow`'s program and preview (see `docs/LAYER_MODEL.md`) | [AGENT.md](live-show/AGENT.md)           |
| `show-control/`        | `:show-control`        | The action vocabulary and `ActionRunner`, played through the app's `ShowHost` (see `docs/SHOW_CONTROL.md`) | [AGENT.md](show-control/AGENT.md)        |
| `control-in/`          | `:control-in`          | MIDI and OSC in and out: the codecs, the ports and the hub that maps what arrives to actions | [AGENT.md](control-in/AGENT.md)          |
| `detekt-rules/`        | `:detekt-rules`        | The build's own detekt rules: the live-safe check on every module's composables, run by every module's detekt | [AGENT.md](detekt-rules/AGENT.md)        |
| `output-api/`          | `:output-api`          | What each tab needs of the live output, as interfaces, and the frame a deck plays: declared against by the tabs, implemented by `:live-output` | [AGENT.md](output-api/AGENT.md)          |
| `output-guard/`        | `:output-guard`        | The output guard: a second process that keeps each output's last still under it and shows it if the app dies (dev mode only) | [AGENT.md](output-guard/AGENT.md)        |
| `live-output/`         | `:live-output`         | `PresenterManager` and what is on air, the output windows and stage monitor, and the off-screen outputs (NDI, OMT, Browser Source, DeckLink) on `ComposeScenePump` | [AGENT.md](live-output/AGENT.md)         |
| `helper/`              | `:helper`              | Wick, the helper lamp — tips, display setup, typed requests, the spotlight that rings controls | [AGENT.md](helper/AGENT.md)              |
| `statistics/`          | `:statistics`          | What was presented and when — the counters, the play log, the CCLI lookup and exports — and the statistics window over them | [AGENT.md](statistics/AGENT.md)          |
| `updater/`             | `:updater`             | The in-app updater: the GitHub release check, the installer download, the update window | [AGENT.md](updater/AGENT.md)             |
| `server-ui/`           | `:server-ui`           | The Server settings page, calendar sync's card and Instance Link's windows: the Compose face of `:server` | [AGENT.md](server-ui/AGENT.md)           |
| `app-settings/`        | `:app-settings`        | The System settings page, the setup wizard, auto-start and the `.sps` converter    | [AGENT.md](app-settings/AGENT.md)        |
| `telemetry/`           | `:telemetry`           | What the app reports about itself: the live-map ping, usage events, the contact form, the device report | [AGENT.md](telemetry/AGENT.md)           |
| `dialogs/`             | `:dialogs`             | The dialogs and small windows: About, Contact Us, keyboard shortcuts, Customize Theme, the remote and show-control dialogs | [AGENT.md](dialogs/AGENT.md)             |
| `macros/`              | `:macros`              | The Macros deck under the live preview, the Macro Builder window and the icons a macro's key shows | [AGENT.md](macros/AGENT.md)              |

Every one is a real Gradle module of this build and is committed directly (no git submodules, no
second wrapper): tested with `./gradlew :<module>:test` on the root wrapper, dependency versions
from `gradle/libs.versions.toml`, `group` and `version` from its convention plugin — don't re-declare
them.

### Build conventions live in `build-logic/`
What every module shares is written **once**, as precompiled convention plugins in the included
build `build-logic/` (`pluginManagement { includeBuild("build-logic") }`). A module's `plugins { }`
block names the ones it is, and its build file carries only its dependencies and what differs:

| Plugin | What it is |
|---|---|
| `cp.jvm-module` | The usual module: `cp.kotlin-jvm` + `cp.detekt` + `cp.test` |
| `cp.kotlin-jvm` | Kotlin/JVM, Java 21, the build's group and version (`cp.base`) |
| `cp.base` | The version and the okhttp/org.json security floors — on every module, the app included |
| `cp.detekt` | detekt on `config/detekt/detekt.yml`, detekt-formatting, `src/main` + `src/test` (+ `src/testFixtures` with fixtures) |
| `cp.test` | `useJUnitPlatform()`, the 10-minute timeout, `HungTestReporter`, JaCoCo and its floor |
| `cp.test-home` | A suite whose code reads `user.home`: its own `build/test-home`, headless |
| `cp.compose` | The Compose plugins; no `Res` class unless the module has `src/main/composeResources` |
| `cp.screenshots` | Roborazzi, writing to `<module>/screenshots/` |
| `cp.pitest` | Mutation testing, for the core-logic modules |
| `cp.app-*` | `:composeApp` only — `provenance` (BuildConfig), `benchmarks`, `coverage`, `signing`, `natives` |

The plugins compile against the third-party plugins but **only apply them by id**: the root
`build.gradle.kts` loads each once (`apply false`), and a second copy from `build-logic` would be a
second Kotlin Gradle plugin in another classloader. `:composeApp` applies its `cp.app-*` plugins
with `apply(plugin = …)` at the point in its script where their tasks have to be configured —
order matters there (a benchmark task's own forks and heap stick only when it is registered after
the app's Test settings). What the app's script shares with them (version, git provenance, signing,
the JDK) is `build-logic/src/main/kotlin/org/churchpresenter/buildlogic/AppBuild.kt`.

### Layers — what may depend on what
Every module has a layer (`config/architecture/layers.properties`), and `./gradlew checkModuleLayers`
— a CI step — fails on a dependency the table below forbids. It reads what main code and test
fixtures declare; a test's own classpath may reach anything.

| Layer | Modules | May depend on |
|---|---|---|
| foundation | theme, composables, strings, icons, diagnostics, core-models, settings, shared-ui, bible, song-chords, show-control, control-in | foundation |
| engine | protocols, file formats and rendering: bible-engine, bible-formats, presentation-engine, atem, ndi, omt, companion-satellite, live-show, lottieGenerator, presenter, output-api, output-guard, calendar-core, bible-edits, and the tabs' engines (slides-engine, media-engine, canvas-engine, lower-third-engine, web-engine, stt-engine) | foundation, engine |
| feature | a tab or a window with its view model | foundation, engine |
| output | live-output | foundation, engine |
| integration | server, server-ui, profiles, dialogs, macros, app-settings, telemetry | everything below, and integration |
| app | composeApp | everything |

So a tab never depends on another tab or on the output: what it needs of the output is a port
(`BibleOutput`, `QAOutput`, …) in `:output-api`, an engine both depend on, which `:live-output`
implements and `:composeApp` hands the tab. What two features both need goes down
a layer — into an engine module, or into `:shared-ui` or `:core-models` when it knows no feature.

**`config/architecture/allowed-edges.txt` is empty, and stays that way**: it is where a forbidden
edge would be recorded, the check fails on an entry that is no longer a forbidden edge, and nothing
writes the file. **Never add a line to it without asking** — an edge that seems to need one is a
sign that something belongs a layer down (DEVELOPMENT_GUIDE.md, "Adding a module"). A new module gets its layer in `layers.properties`; the check fails
on one that has none.

### Live-safe output paths — nothing blocks the event thread
Every output window composes on the AWT event thread, and the off-screen outputs are confined to it
(`docs/SHOW_CONTROL.md`, Output isolation), so a blocking call there freezes the projector for as
long as it takes — and every tab, settings page and window composes on that same thread. **A
composable reads state only; loading happens in a `Dispatchers.IO`
coroutine that writes that state** (`rememberFileExists` in `:shared-ui` is the pattern).
- **`BlockingCallOnEventThread`** (`:detekt-rules`, `live-safe:` in `config/detekt/detekt.yml`)
  fails detekt on a file, network, decode or sleep call in a `@Composable` function of any module's
  main code — in its body, a `remember`, or an effect that never leaves the thread. It reads names,
  not types.
- **`config/architecture/live-safe-allowed.txt`** holds the calls that stay, one line each with its
  reason. It only shrinks: a line whose call is gone fails detekt, a line whose file is gone fails
  `./gradlew checkLiveSafeAllowlist` (a CI step), and nothing writes it. **Never add a line without
  asking**; move the work off the thread instead.
- **`EventThreadIoMonitor`** (`:diagnostics`) watches the event thread through JFR for what a source
  rule cannot see — a file, socket or sleep behind a helper. `soakTest` fails on any; a debug build
  started with `-Dchurchpresenter.watchEventThreadIo=true` logs each place once (off by default: the
  recording costs a launch about 150 ms and 140 MB).
- `render-benchmark.yml` runs the render regression check on every pull request that touches an
  output module.

### POI is shared by four modules
`:presentation-engine`, `:converter`, `:statistics` and `:composeApp` all pull Apache POI, and
**exactly ONE POI schema jar may be on the classpath**: `poi-ooxml-full`, never `poi-ooxml-lite` —
the engine's `<p:timing>` parser needs classes the lite jar omits. `:statistics` takes only the core
jar (its XLS export is HSSF), so it brings no schema jar. The version lives in
`gradle/libs.versions.toml` (`apache-poi`) and nowhere else, and `:composeApp` excludes the lite
module graph-wide in a `configurations.configureEach` block.

### JaCoCo lives in `cp.test`
The JaCoCo wiring, `useJUnitPlatform()` and the six-counter floor (85% on all six) are written
**once**, in `build-logic`'s `cp.test`. A module's build file carries only what differs, set right
after its `plugins { }` block:
- `extra["coverageFloors"]` — a counter→minimum map **merged over** the defaults; name only the
  counters that need a different number. No module names one today: every module is on the
  shared 85%.
  Each is the measured value rounded down — a ratchet, raised as tests are added and deleted once
  the counter clears 85%. Each module's own `AGENT.md` says which, and why.
- `extra["coverageExcludes"]` — class-directory excludes, replacing the default
  `**/ComposableSingletons*` outright. **Read the rule below before adding one.**

**Do not re-declare `jacocoTestReport`/`jacocoTestCoverageVerification` in a module** — configuring
it there realizes the task before the `extra` above is set, and a second `violationRules` block adds
rules rather than replacing them. `:composeApp` (Kotlin Multiplatform) registers its own tasks, in
`cp.app-coverage`, and does not apply `cp.test`.

### **NEVER exclude code from coverage without asking first**
An exclude does not make code tested; it makes the gate stop asking, and it is invisible in the
number afterwards. **Do not add a path to `extra["coverageExcludes"]`, widen an existing pattern, or
lower `extra["coverageFloors"]` on your own initiative.** Raise it, say what cannot be tested and
why, and let the person running the work decide.

If the answer is "this needs a display / a device / a network", the first move is the split under
**Tests** below — not an exclude. A carve-out that survives it is stated in the module's own
`AGENT.md`. When a module excludes anything, its headline percentage describes the included set
only — measure with the excludes removed before quoting it.

## Commands

```bash
./gradlew :composeApp:run              # run the app
./gradlew compileKotlinJvm             # fast compile check
./gradlew :composeApp:detekt           # static analysis — CI's first gate, run it LAST before you stop
./gradlew :theme:test :theme:detekt    # a module's own suite and gate
# NEVER run :composeApp:detektBaseline — it writes a baseline that absorbs your own new findings
./gradlew :composeApp:check            # compile + all unit tests
./gradlew :composeApp:jacocoTestReport # coverage → build/reports/jacoco/jacocoTestReport/html/
bash cleanup_check.sh                  # repo code-quality report
./gradlew :composeApp:renderBenchmark  # off-screen render times per content type, 1080p and 4K — see composeApp/benchmarks/
./gradlew :composeApp:renderBenchmark -PrecordRenderBaseline    # re-record the reference-Mac baseline, composeApp/benchmarks/
./gradlew :composeApp:renderBenchmark -PrecordCiRenderBaseline  # write composeApp/benchmarks/ci/ (CI's own: record via render-benchmark.yml, not locally)
./gradlew :composeApp:renderBenchmark -PcheckRenderRegression   # fail on a row slower than the CI baseline (render-benchmark.yml's gate)
./gradlew :composeApp:soakTest -PsoakMinutes=10  # a scripted service on one output; fails on a leak or stall (CI: 240, weekly on main; a failure files a soak-failure issue)
./gradlew :composeApp:monkeyTest -PmonkeySeed=1 -PmonkeySteps=1500  # random presses, typing and keys on the main window; fails on any exception (CI: weekly on main, monkey.yml; a failure files a monkey-failure issue)
./gradlew :composeApp:gpuBenchmark        # on-screen output windows on the GPU — needs a display; -PrecordGpuBaseline → composeApp/benchmarks/gpu/
./gradlew :composeApp:startupBenchmark    # 5 launches: time to first frame, idle memory; -PcheckBudgets against composeApp/benchmarks/budgets.md
./gradlew :composeApp:isolationBenchmark  # an output window's frame gaps under injected UI stalls — see docs/SHOW_CONTROL.md

./gradlew :song-chords:pitest          # mutation score (also :live-show, :core-models, :schedule); weekly in mutation-test.yml

bash test-changed.sh                   # ONLY the suites your change touches — seconds, not minutes
bash test-changed.sh --dry-run         # print the selection and the gradle command, run nothing

# Screenshots → <module>/screenshots/<section>/ (COMMITTED; one folder per test class)
./gradlew :composeApp:recordRoborazziJvm :shared-ui:recordRoborazziJvm --tests '*ScreenshotTest*'
./gradlew :composeApp:verifyRoborazziJvm :shared-ui:verifyRoborazziJvm --tests '*ScreenshotTest*'   # gate: fails past 0.1% of pixels
```

A failure that makes no sense — unresolved references to symbols that exist, unrelated suites
failing, a `NoClassDefFoundError` at runtime — is a stale build. `clean` does not clear it;
`--rerun-tasks` does.

### detekt
**Run `./gradlew :composeApp:detekt` (and the detekt task of every module you touched) as the last
step of any change that touched Kotlin.** It is a job of its own in `.github/workflows/test.yml`, and it
fails on what the compiler only warns about (an unused import). Every finding it prints is yours to
fix.

### **There are no detekt baselines — NEVER add one**
No module has a baseline file: every finding the size/length rules (`LongMethod`,
`LongParameterList`, `TooManyFunctions`, `LargeClass`, `MaxLineLength`, `TooGenericExceptionCaught`)
ever raised was fixed in code, and the build configures no `baseline =` anywhere.
- **Never create one, and never add `baseline =` to a `detekt {}` block.** A finding is fixed in
  code — wrap the line, split the function, narrow the catch — not recorded.
- **NEVER run `detektBaseline`** (or any task that writes a baseline) — it writes one from the
  current tree and silently absorbs every finding you just introduced.
- In tests, suppress at the declaration (`@Suppress`) only for what genuinely cannot be wrapped.

Thresholds are deliberately not detekt's defaults: `LongMethod` 100, `LargeClass` 1000, and
`LongParameterList` with `ignoreDefaultParameters: true` so the `*TestSupport.kt` DSL helpers are
not flagged.

**Formatting is detekt-formatting (ktlint)**, added to every module once by `cp.detekt`. The
rules that are on are clean and auto-correctable — `./gradlew detekt --auto-correct` fixes what it
finds. Deliberately **off**, each for rewriting a large share of the tree: `Indentation`,
`ArgumentListWrapping`, `Wrapping`, `ImportOrdering`, `MultiLineIfElse`, `NoMultipleSpaces`,
`ParameterListWrapping`, `AnnotationOnSeparateLine`, the two `TrailingComma*` rules, `Filename`, and
`MaximumLineLength` (detekt's own `MaxLineLength` is in force). The measured counts are in the
`formatting:` block of `config/detekt/detekt.yml`; turn one on only together with its whole fix.

### Screenshots
- **Committed, beside the module that shoots them** — `composeApp/screenshots/` for the app's tabs,
  dialogs and outputs, `<module>/screenshots/` for each module's own (`shared-ui`, `slides`, `media`).
  The harness (`ScreenshotSupport`, `captureComponent`, `bothThemes`) is `:shared-ui`'s test
  fixtures, used by all of them. They are what
  a reviewer opens and approves before a UI change merges. **Re-record and commit the images
  whenever a state you touched changed.**
- **NEVER move them, and NEVER put them under `build/`** — not `SCREENSHOT_ROOT`,
  `roborazzi.outputDir`, the workflow's `image-directory-path`, nor `.gitignore`. Under `build/` they
  are wiped by `clean` and no reviewer can open them. `ScreenshotInvariantsTest` enforces this. If
  you think it should move, **ask first**.
- **Verify locally, not in CI.** The committed set is a macOS recording; CI renders on Linux, where
  almost every file differs, so CI records and posts an advisory `reg-actions` comparison only.
  **Record on ONE platform per branch** and never re-record the whole suite out of habit — across
  platforms it rewrites nearly every file for no visual change. **macOS is the canonical
  platform**: record and verify there; CI's Linux comparison is advisory and never re-recorded into
  the tree.
- `verifyRoborazziJvm` fails past `ScreenshotSupport.CHANGE_THRESHOLD` (0.1% of pixels) and writes a
  reference|diff|new image to `<module>/build/outputs/roborazzi/<name>_compare.png`. **Open it
  before calling anything churn** — a whole suite failing is usually a re-record nobody did.
- There is **no known churn**: a clean `main` verifies with zero failures on macOS, so any failure is
  a real difference. When a value from outside the composition leaks into a picture (a clock, the
  host's devices, installed fonts — see `PinnedFaces`/`LocalFontPreviewFace`), the remedy is always
  the same: take it as a parameter or a composition local and let the test pin it — never widen the
  threshold.
- **Text is drawn in pinned fonts.** The system font differs between macOS versions, so every
  capture is taken inside `PinnedFonts` (`:shared-ui`'s test fixtures), which answers the system
  font's name with bundled Inter and JetBrains Mono. A new suite wraps its `setContent` body in it;
  `captureTo` fails a capture that is not inside it.
- Every state is shot in **both themes, one image each** — `<name>_light.png` and `<name>_dark.png`
  — through `bothThemes` or `captureComponent`, which also write under `SCREENSHOT_ROOT` (a capture
  written elsewhere is never compared). One folder per test class. **Name the class
  `…ScreenshotTest`** or CI never renders it.
- An open popup is its own compose root: pass `rootIndex = 1`. Byte-identical captures mean a state
  was never reached (`md5 -q <module>/screenshots/<section>/*.png | sort | uniq -d`).
- Shoot a shared composable in its own suite via `captureComponent` — in `:shared-ui` when the
  composable lives there, so its pictures sit with its code; a tab's own `private` composables stay
  private and are covered through the tab.
- `<module>/screenshots/.parts` (scratch renders) is git-ignored and cleaned in a `finally`;
  never commit it.
- The `reg_actions` branch holds the PR-comment images; retention is `retention-days` in
  `screenshots.yml`, and `cleanup.yml` squashes the branch monthly. It is not the
  comparison baseline.

### Windows startup archive (`cp.app-cds`, `StartupArchive.kt`)
The Windows app builds its own class-data-sharing archive on the user's PC; the build ships no archive.
- **Why not at build time.** JDK 21 stats every jar an archive was dumped from at its dump-time absolute
  path (existence, size, time in UTC seconds) before it compares classpaths, so a relocated copy is refused
  (`Required classpath entry does not exist`, `timestamp has changed`). The installer cannot reproduce those
  files: each package task writes fresh jar copies, the MSI stores times as DOS local time in 2-second steps
  and reads them back in the installing PC's time zone. An archive dumped from the INSTALLED jars at their
  installed paths maps (any install folder).
- **What the build ships.** `cp.app-cds` puts the JDK's `java.exe` into the runtime image (jlink's
  `--strip-native-commands` removes it; `-Xshare:dump` needs it) and `composeApp/cds/app.classlist` into
  `app/resources` (the dump's `-XX:SharedClassListFile`). `verifyStartupArchiveInputs` fails the package if
  either is missing or `java.exe` does not start as the runtime's own version.
- **How the JVM finds the archive.** The launcher config names one literal path,
  `-XX:SharedArchiveFile=C:\ProgramData\ChurchPresenter\startup\app-<version>.jsa`. The jpackage config expands
  `$APPDIR` and `$ROOTDIR` only (no `%LOCALAPPDATA%`), `Program Files` is not writable at run time, and the JVM
  ignores a named file that is not there (`-Xshare:auto`). So there is no per-user fallback folder; if
  ProgramData cannot be written the app does nothing and the report says `failed (archive folder not writable)`.
  `ChurchPresenter` itself is shared with the web engine's cache and keeps ProgramData's default access rules,
  so the archive has a folder of its own, `startup`.
- **Who may be trusted with that folder (`ArchiveTrust.kt`).** The JVM maps whatever file is at the named path
  before any app code runs, so a folder or file another user made or can write to hands them code in the next
  launch. The app makes `startup` itself, closed to others (`icacls`: SYSTEM and Administrators full, this user
  modify, Users read and run, no inherited rules), and before it reports `ready` or dumps it reads the access
  rules of the folder and every file in it through JNA (SIDs, never account names, which are localized): the
  owner must be this user, Administrators, SYSTEM or TrustedInstaller; no one else may hold a right to add,
  delete or re-own (even "create files only", which would let a file be planted); the folder must be a plain
  folder, not a junction. Otherwise: no dump, and `failed (archive folder not trusted)`. **What the check
  cannot do:** stop the JVM mapping a file that is already there (the launcher's option is fixed and read
  before our code), so a hostile pre-made folder is reported, not neutralized; delete it as an administrator
  and the app makes it anew. A second Windows user of the same install therefore sees `failed (archive folder
  not trusted)` for the first user's folder, builds nothing, and still benefits from the first user's archive
  (the JVM maps it: the jars are the same) — the first user to start the app owns the folder. Files an earlier
  build left directly in `ChurchPresenter` are removed at start-up.
- **When.** `StartupArchiveRunner` (after the single-instance lock) cleans up, reports the state, waits for the
  main window's first frame and a minute of uptime, then starts one dump if the state is `absent`.
  States, in the report header's `startup archive:` line: `absent`, `building`, `ready`, `failed (reason)`.
  Ready means the archive exists and its stamp equals the fingerprint of the classpath's jar paths, sizes and
  times plus the JVM version; a different install of the same version rebuilds once. A dump that failed leaves a
  marker for that fingerprint in `~/.churchpresenter` and is not retried. A lock file (pid and time) keeps a
  second dump out and goes stale when its pid is dead or after 30 minutes.
- **How.** A batch file (`~/.churchpresenter/startup-archive-<version>.cmd`) runs `java -Xshare:dump` at
  below-normal priority into `app-<version>.jsa.tmp`, and only on success copies the stamp and renames the
  archive; on failure it deletes the temporary files and writes the marker. The JVM writes its archive
  read-only, so the script force-deletes a stale archive (another install of the same version) before the
  move and force-deletes the temporary file on failure. It is a process of its own, so
  closing the app does not stop it. Start-up deletes other versions' archives, stamps, locks, temporary files
  and markers.
- **C2 delay (Windows launcher).** The launcher also carries `-XX:Tier4InvocationThreshold=50000`,
  `-XX:Tier4MinInvocationThreshold=6000`, `-XX:Tier4CompileThreshold=150000` and
  `-XX:Tier4BackEdgeThreshold=400000` (HotSpot's defaults ×10), in the same `os.name` gate in
  `composeApp/build.gradle.kts`, so C2's compiler threads stay off the startup path on a small machine.
  They appear in the report header's `jvm options`.
- **Store (MSIX) installs** do nothing: a write to ProgramData from a packaged app is not verified, and the
  report says so. **Not off Windows**, and not when the launcher named no archive (an IDE or Gradle run).
- **Refresh the class list** after a large change to what the app loads before its first window: run a
  packaged build with `-Xshare:off -XX:DumpLoadedClassList=app.classlist`, close the main window, replace
  `composeApp/cds/app.classlist`.

### Other commands
Presentation Engine tooling (from that module's root):
```bash
./gradlew dumpTiming  -Pfile=/path/deck.pptx [-Pout=/dir]   # parse audit + PNG renders
./gradlew dumpKeynote -Pfile=/path/deck.key                 # IWA object-graph probe
./gradlew makeSampleDeck -Pout=/path/sample.pptx
```

Run two instances on one machine (Instance Link testing):
```bash
JAVA_TOOL_OPTIONS="-Dchurchpresenter.singleInstancePort=47633 -Duser.home=$HOME/cp-follower"
```

## Tests

### **NEVER write tests or re-record screenshots before the UI is approved**
On a change that touches the UI, **stop when it compiles and the existing suites still pass, show
what it looks like, and wait.** No new unit tests, no new screenshot tests, no
`recordRoborazziJvm` until the person running the work has said it is right ("looks good", "ship
it", "add tests now"). Tests written against the first version get thrown away. Existing tests must
keep passing, and a test your change invalidated is fixed or deleted as part of the change.

`composeApp/src/jvmTest/` — run with `./gradlew :composeApp:check`. CI (`.github/workflows/test.yml`)
runs these on every push, plus each module's suite when the change touched that module or one it
depends on — worked out from `./gradlew moduleGraph` by `.github/ci/affected_modules.py`, so a new
`projects.*` dependency needs no CI edit. The jobs run side by side: `app`, `detekt`, the three-run
check, and `modules`, whose suites `.github/ci/plan_ci.py` packs into up to eight runners by their measured
minutes; each runner runs its suites one at a time. **A new module with tests is one row in `plan_ci.py`'s `MODULES`** — until then CI warns
that it never runs. `test` is the required check: it gathers the results and fails unless every job
passed.

### The suite runs in parallel forks
`jvmTest` runs on up to 4 parallel JVMs (`-PtestForks=N` to override). Breaking these produces
failures that only appear under load:
- **Never bind a fixed port directly.** Go through `testPort(39_xxx)` (`TestPorts.kt`), and store
  the `testPort` value if the port is reused for the client URL.
- **`user.home` is per fork** (`PerForkTestHome` points each at `build/test-home/worker-N`).
- **Some classes cannot run beside anything**: `jvmTestSerial` (`maxParallelForks = 1`) holds those
  listed in `serialTestClasses` (`composeApp/build.gradle.kts`). `jvmTest` excludes them and is
  `finalizedBy` it. Passing `--tests` stands the exclusion down and runs the named class in `jvmTest`.
- **A hung fork is killed with a diagnosis.** `HungTestReporter` (`:diagnostics` test fixtures,
  on every module's test runtime from `cp.test`) dumps every thread and halts the fork
  (exit 93) once a test runs past its threshold (5 min, 150s in CI); the dump also goes to
  `<module>/build/test-results/<task>/hung-test-dump.txt`. Tighten it with `-PhangThresholdMs=30000`.
  Off-screen Compose scenes (`LowerThirdOffscreenRenderer`, `ComposeScenePump`) confine themselves
  to the event queue to avoid a snapshot-observer lock inversion — keep any new one that way.

The tests are **JUnit 4** on junit-vintage; `useJUnitPlatform()` exists for `PerForkTestHome`. Keep
writing `kotlin.test` annotations. The `capabilitiesResolution` block in
`composeApp/build.gradle.kts` pins `kotlin-test` to its JUnit 4 flavour — removing it silently stops
every `@BeforeClass`.

**`-PfastTest`** turns off JaCoCo instrumentation for the inner loop; `check` keeps it on.

### Writing tests
- **Unreachable code is a refactor, not a dead end.** Pull each decision out of the call that needs
  a display/device/network and test it directly; shrink the unreachable call to one step taken as a
  **single** function parameter (JaCoCo scores every lambda as a method, so more parameters can score
  worse). `SwingFileChooser.openWith`/`saveWith`/`showOwned` is the worked example. Measure before and
  after.
- **No ad-hoc mutable `internal var` seams on singletons**, restored by hand per test. The one
  permitted seam is the recent-files singletons (`RecentPictureFolders`, `RecentMediaFiles`,
  `RecentPresentationFiles`), and only through `RecentFilesSwap` (`:shared-ui`'s test fixtures) —
  never assign their fields directly.
  A fourth such seam needs asking first. A *defaulted constructor parameter* is fine.
- **Prefer `internal` over reflection** to reach non-public code (`jvmTest` is a friend of
  `jvmMain`). Reflection is the fallback for what genuinely cannot be widened, and only to READ
  private state in an assertion, never to WRITE it.
- **NEVER use `Thread.sleep` or `delay` as the wait.** Wait for the condition itself — a bounded poll
  on observable state, or a callback/flag/`Job` the code under test exposes. The timeout exists only
  to fail the test. For "must NOT happen", find the signal that the deciding code path finished (a
  token it bumps, the job it ran) and assert after it.
- **No unit test may cost more than ~1s of wall clock.** No retry/backoff delays, idle windows,
  timeouts as the success path, or warm-up pauses. When the production delay is the cost, make it an
  injectable defaulted parameter; if that is impossible, don't write the test and note the gap in the
  class doc. Check with the `time=` attributes in `composeApp/build/test-results/jvmTest/TEST-*.xml`.
- **Three costs that look like waiting and are not:** a `CompanionServer` stopped with its default
  one-second grace (tests construct it with `shutdownGraceMs = 0`); Swing's `doClick()`, which
  sleeps 68 ms per press (use `doClick(0)`); and a long `mainClock.advanceTimeBy` while something
  animates, which composes and draws every frame on the way (jump with `ignoreFrameDuration = true`
  when nothing between here and the deadline matters).
- **A route that answers before it finishes leaves a coroutine behind — track it and join it before
  teardown.** `POST /api/atem/still|clip` transfers after responding; route every test in such a suite
  through `AtemBridge.trackUpload`/`cancelUpload` (which joins).
- **No flaky tests.** A new or changed test must pass three consecutive
  `./gradlew :composeApp:jvmTest --tests '<pattern>' --rerun-tasks` runs. CI enforces it on every
  pull request: `test.yml` reruns each test class the change added or edited three times
  (`.github/ci/changed_tests.py` says which). Never fix a flake with a
  wider timeout, a retry or a looser assertion; if it cannot be made deterministic, delete it and note
  the gap. (`NoSuchFileException: .../in-progress-results-*.bin` is Gradle losing its scratch file —
  re-run.)
- **`mockk`/`spyk` are a last resort.** Prefer a real fixture, a plain fake or widening to `internal`.
  A mock is justified only when the object genuinely cannot be built or driven (e.g. an animated
  `Deck` for `PresenterManager.presentationShowSlide`). Even then **assert the real outcome**, not
  only `verify { … }`. First use of `mockk` on a final class costs ~1s of instrumentation.
- **Isolate `user.home` before constructing a ViewModel.** `CrashReporter`, `InstanceLinkLogger` and
  `TrainingDataLogger` resolve their path once per JVM — touch them before any swap.
- **Isolate `os.name` the same way**: call `TestSingletons.latchSkikoHostOs()` before any swap
  (`withOsName` does), or skiko's JVM-wide lazy breaks every later Compose test with
  `NoClassDefFoundError: … org.jetbrains.skia.Surface`.
- Tests run headless (`java.awt.headless=true`); anything reaching `GraphicsEnvironment` throws.
  `BibleBookAbbreviations.resolveBookId` does so indirectly — stub it.
- Assert invariants over exact pixel values — font metrics differ across the three target platforms.
- **Keep every file a test touches inside a folder it owns and deletes.** In the modules that run
  `pitest`, the mutants are real code: a weakened path guard really does write outside the folder
  under test, so a sibling of a shared temp directory outlives the run and fails the next one.
- **Build paths from real temp directories, not POSIX literals** — `/tmp/x` does not exist on
  Windows and a stored `absolutePathString()` gains a drive letter.
