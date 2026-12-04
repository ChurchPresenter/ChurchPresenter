---
paths:
  - "build-logic/**"
  - "**/build.gradle.kts"
  - "settings.gradle.kts"
  - "gradle/**"
  - "config/**"
  - ".github/**"
---

# Build, layers, coverage and detekt

Loaded when you work on build files, configuration or CI. The always-on rules are in the root
`AGENT.md`; this holds the detail behind them.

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

### **Never exclude code from coverage without asking first**
An exclude does not make code tested; it makes the gate stop asking, and it is invisible in the
number afterwards. **Do not add a path to `extra["coverageExcludes"]`, widen an existing pattern, or
lower `extra["coverageFloors"]` on your own initiative.** Raise it, say what cannot be tested and
why, and let the person running the work decide.

If the answer is "this needs a display / a device / a network", the first move is the split under
**Tests** below — not an exclude. A carve-out that survives it is stated in the module's own
`AGENT.md`. When a module excludes anything, its headline percentage describes the included set
only — measure with the excludes removed before quoting it.

### detekt
**Run `./gradlew :composeApp:detekt` (and the detekt task of every module you touched) as the last
step of any change that touched Kotlin.** It is a job of its own in `.github/workflows/test.yml`, and it
fails on what the compiler only warns about (an unused import). Every finding it prints is yours to
fix.

### **There are no detekt baselines — never add one**
No module has a baseline file: every finding the size/length rules (`LongMethod`,
`LongParameterList`, `TooManyFunctions`, `LargeClass`, `MaxLineLength`, `TooGenericExceptionCaught`)
ever raised was fixed in code, and the build configures no `baseline =` anywhere.
- **Never create one, and never add `baseline =` to a `detekt {}` block.** A finding is fixed in
  code — wrap the line, split the function, narrow the catch — not recorded.
- **Never run `detektBaseline`** (or any task that writes a baseline) — it writes one from the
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

### Benchmarks and long runs
```bash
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

```
