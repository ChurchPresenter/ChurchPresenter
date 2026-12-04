---
paths:
  - "**/screenshots/**"
  - "**/*ScreenshotTest*.kt"
  - "**/ScreenshotSupport*.kt"
  - ".github/workflows/screenshots.yml"
---

# Screenshots

Loaded when you work on screenshot tests or their images. Record only after the UI is approved
(root `AGENT.md`).

```bash
./gradlew :composeApp:recordRoborazziJvm :shared-ui:recordRoborazziJvm --tests '*ScreenshotTest*'
./gradlew :composeApp:verifyRoborazziJvm :shared-ui:verifyRoborazziJvm --tests '*ScreenshotTest*'   # gate: fails past 0.1% of pixels
```

- **Committed, beside the module that shoots them** — `composeApp/screenshots/` for the app's tabs,
  dialogs and outputs, `<module>/screenshots/` for each module's own (`shared-ui`, `slides`, `media`).
  The harness (`ScreenshotSupport`, `captureComponent`, `bothThemes`) is `:shared-ui`'s test
  fixtures, used by all of them. They are what
  a reviewer opens and approves before a UI change merges. **Re-record and commit the images
  whenever a state you touched changed.**
- **Never move them, and never put them under `build/`** — not `SCREENSHOT_ROOT`,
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
