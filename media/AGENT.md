# `:media` — Agent Notes

Rules, structure and commands for this module only. The repo-wide rules are in the root `AGENT.md`.

## What it is

The **Media** tab: the tab itself, the media settings tab, the recent media files and the
Pexels/Pixabay stock search. The playback under it -- `MediaViewModel`, the VLC players
(`VideoPlayer`, `SoftwareVideoPlayer`, the shared frame buffer and the VLC availability checks), the
`EmbeddedVideoDecoder` a presentation's video layers play through, `MediaPresenter`, the subtitle
overlay and parser -- is `:media-engine`'s, in this module's packages, which this module takes with
`api`. A real Gradle module of this build — `include(":media")`,
`implementation(project(":media"))`. Its consumers are `:composeApp` and `:profiles` (the stock
browser).

It takes `:media-engine`, `:shared-ui`, `:strings`, `:icons`, `:core-models`, `:settings`, `:theme`
and `:diagnostics`, plus the Ktor client — and nothing of `:composeApp`'s.

## What stays outside

- **Who plays what where** — the output windows, the stage monitor and `PresentationPlayer`
  (`:live-output`), the live preview and scenes use
  `VideoPlayer`/`EmbeddedVideoDecoder`/`MediaPresenter` from `:media-engine`.
- **The remote-control side** — `MediaRemoteWiring` and the media routes, which reach the server.
- **The preview-output picker** — it reads the app's outputs; the tab draws it through its
  `previewOutputPicker` slot, which the app supplies.
- **JavaFX start-up** (`JavaFxInit.kt`) — it serves the website view, not media.

## The one interface

**`MediaOutput`** (`:output-api`, in this package) is everything the tab needs from the live output: presenting mode, whether the
presenter window is up, and the calls that put media on screen or clear it. `:live-output`'s
`PresenterMediaOutput` implements it by passing every call to `PresenterManager` (reached as
`presenterManager.mediaOutput`); the tab takes it, never the manager. Tests use `FakeMediaOutput`.
A new need from the output is a new member here, not a reference to the app.

## How the pieces fit

- **`MediaViewModel` is split by concern.** It owns loading and play/pause; seeking and the
  position are `position`, repeats `looping`, volume `audio`, subtitles `subtitles`, and a cue's
  pending playback `cue`. The view model's own properties (`currentPosition`, `isLooping`, …) read
  through to them, so a caller reads `vm.currentPosition` and acts with `vm.position.seekTo(…)`.
- **The players are thin shells.** `VideoPlayer` and `SoftwareVideoPlayer` only open VLC and draw;
  everything they do with the player is `EmbeddedPlayback`/`SoftwarePlayback`, with the effects
  both share in `PlaybackSync`. Those take a plain `MediaPlayer`, so a test drives them with a mock.
- **The library is `.library`.** `MediaLibraryViewModel` owns the clips and categories and saves them to
  `~/.churchpresenter/media_library.json`; `MediaImport` holds the files waiting in the import window.
  `MediaTab(libraryLayout = false)` still draws the source bar it replaced, which only its tests use.
  Tests take a saved library from `LibraryFixture`, whose stills are cached so no ffmpeg runs. They share
  one `user.home`, so this module's tests do not run in parallel forks.
- **Opening VLC is one step a test can replace.** `openSoftwareVlc` (`SoftwareVideo` and
  `EmbeddedVideoDecoder` take it as a parameter) and `FileChooser` (the tab takes it as
  `fileChooser`) are the only calls that need a real device; keep any new one the same shape.

## Package

**`org.churchpresenter.media`**, with `.tabs`, `.library`, `.viewmodel`, `.presenter`, `.composables`, `.data`,
`.dialogs`, `.subtitles` and `.utils` — the same split the code had in the app.

## Rules

- `internal` stops at the module edge: what `:composeApp` calls is public, everything else is not.
- **Tests and screenshots live here.** Unit tests beside the code in `src/test/kotlin`; the
  `…ScreenshotTest` suites in `.screenshot` with their committed images in `screenshots/<section>/`.
  Shared test helpers come from `:shared-ui`'s test fixtures, never a local copy.
- **`user.home` is the module's own** (`build/test-home`): the recent media files write under it.
- The tab takes `vlcAvailable`/`vlcArchMismatch`/`vlcLoadFailed` and `LocalMediaVlcPlayers` so a
  test never depends on whether the machine running it has VLC installed.

## Commands

```bash
./gradlew :media:test :media:detekt
./gradlew :media:jacocoTestCoverageVerification
./gradlew :media:verifyRoborazziJvm --tests '*ScreenshotTest*'
```
