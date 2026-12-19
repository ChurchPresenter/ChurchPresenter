# `:slides` — Agent Notes

Rules, structure and commands for this module only. The repo-wide rules are in the root `AGENT.md`.

## What it is

The **Pictures** and **Presentation** tabs: the tabs themselves, their viewmodels, the hidden-slide
store and the recent folders and files. The presenters that draw a picture or a deck on an output
and picture decoding (HEIC included) are `:slides-engine`'s, in this module's packages, which this
module takes with `api`. A real Gradle module of this build — `include(":slides")`,
`implementation(project(":slides"))`. Its consumer is `:composeApp`.

It takes `:shared-ui`, `:strings`, `:icons`, `:core-models`, `:settings`, `:theme`, `:diagnostics`
and `:presentation-engine` (as `api`: a caller passes `Deck`s) — and nothing of `:composeApp`'s.

## What stays outside

- **`PresentationPlayer`** (`:live-output`) — the animated-deck runtime. `PresenterManager` owns
  it, and it drives VLC (`EmbeddedVideoDecoder`) and the Lottie stream. It produces the
  [`PresentationFrame`] (`:output-api`) that `:slides-engine`'s presenter draws.
- **The remote-control side** — `PresentationRoutes`, `PresentationRemoteRoutes`,
  `PresentationStore`, `PictureLibrary` and `PresentationRemoteDialog`, which reach the server and the
  tunnel. The tab draws the dialog through its `remoteDialog` slot; the app supplies it.
- **VLC** — the tab's `vlcAvailable`/`vlcArchMismatch`/`vlcLoadFailed` are passed in by the app.

## The one interface

**`SlidesOutput`** (`:output-api`, in this package, with the `PresentationFrame` it hands over) is everything the tabs need from the live output: presenting mode, screen locks,
the live deck frame, and the calls that put a picture or a slide on screen — split into
`LiveOutput`, `PictureOutput` and `DeckOutput` so none outgrows detekt's function limit.
`:live-output`'s `PresenterSlidesOutput` implements it by passing every call to `PresenterManager`
(reached as `presenterManager.slidesOutput`); the tabs and viewmodels take it, never the manager.
Tests use `FakeSlidesOutput`, which records what it was told. A new need from the output is a new
member here, not a reference to the app.

## Package

**`org.churchpresenter.slides`**, with `.tabs`, `.viewmodel`, `.presenter`, `.data` and `.utils` — the
same split the code had in the app.

## Rules

- `internal` stops at the module edge: what `:composeApp` calls is public, everything else is not.
- **Tests and screenshots live here.** Unit tests beside the code in `src/test/kotlin`; the
  `…ScreenshotTest` suites in `.screenshot` with their committed images in `screenshots/<section>/`.
  Shared test helpers come from `:shared-ui`'s test fixtures, never a local copy.
- **`user.home` is the module's own** (`build/test-home`): the recent files, hidden items and slide
  cache all write under it.
- The viewmodels switch to `Dispatchers.Main`, which on the desktop is `kotlinx-coroutines-swing` —
  without it every load dies in the background and a test only sees it time out.

## Coverage floor

None: all six counters are at the shared 85%, so `build.gradle.kts` names no `coverageFloors`.
Complexity has the least headroom (about 85.1%). What stays uncovered is unreachable: the copy of
`SlideLoader`'s render that the `inline` `CrashReporter.trace` compiles for a transaction Sentry
failed to start (`SlideLoaderTest` drives the other two copies, with reporting off and on),
Compose's per-value change checks, the native file pickers, and the Java-only `DefaultImpls`
bridges of the interfaces' default arguments. The folder watcher is driven through a
`FolderWatchSource` fake (`PictureFolderWatcherTest`), never by waiting on the platform's polling.
The picture grid's shift-drag reorder is tested (`PicturesShiftDragTest`): a key held with
`performKeyInput` rides on the mouse events after it. Never add a floor back without asking.

## Commands

```bash
./gradlew :slides:test :slides:detekt
./gradlew :slides:jacocoTestCoverageVerification
./gradlew :slides:verifyRoborazziJvm --tests '*ScreenshotTest*'
```
