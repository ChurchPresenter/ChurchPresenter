---
paths:
  - "**/src/test/**"
  - "**/src/jvmTest/**"
  - "**/src/testFixtures/**"
  - "test-changed.sh"
  - ".github/ci/**"
---

# Tests

Loaded when you work on tests. The rule about waiting for UI approval before writing tests is in the
root `AGENT.md`.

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

### Happy paths
`composeApp/src/jvmTest/.../happypath/` composes the real `MainDesktop` over a `PresenterManager` and reads the
output as the room would see it (`HappyPathHarness`). One suite per tab holds that tab's everyday flows; a
service that crosses tabs (build it from the tabs, run it from the schedule, change it mid-service) is
`ServiceRunHappyPathTest`. Drive the screen the way an operator does -- `selectTab`, `clickText`,
`clickTabControl`, `press`, `takeRowLive` -- and reach for `app.actions` only to set up what has no control
in the window (a deck file, say). Keep to the flows a church runs every week; a rare path belongs in the
tab's own suite. The song editor opens in a real dialog window, which cannot be composed headless, so it is
tested in `:songs` with its content in place of the window.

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
- **Never use `Thread.sleep` or `delay` as the wait.** Wait for the condition itself — a bounded poll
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
