# `:theme` — Agent Notes

Rules, structure and commands for this module only. The repo-wide rules are in the root
`AGENT.md`.

## What it is

The app's look: the **twelve themes**, the semantic color roles, the typography and shape
scales, and the theme-mode plumbing. A real Gradle module of this build —
`include(":theme")`, `implementation(project(":theme"))` — in the package
`org.churchpresenter.theme`.

It held `org.churchpresenter.app.churchpresenter.ui.theme` until that was renamed. That package is
**still there in `:composeApp`** and holds `LanguageProvider`/`LocalLanguage` — so a rewrite that
moves `…ui.theme.*` by prefix breaks them. Key on the types this module owns: `ThemeMode`,
`ChurchPresenterTheme`, `AppThemeWrapper`, `ThemeManager`, `SemanticColors`, the
`MaterialTheme.semantic` extension and friends.

**Two tests reach into `Theme.kt` by reflection** — `Class.forName("org.churchpresenter.theme.ThemeKt")`
in `ThemeRenderTest` and `ThemeTest`, to read the private schemes by name. The compiler cannot see
that string, so a future package move has to update it by hand; both tests fail loudly with
`ClassNotFoundException` if it is missed.

## The one rule that matters

**A color literal belongs in this module or nowhere.** The module depends on Compose and on
nothing of the app's own, so nothing here can start reading a setting, a file or a ViewModel — that
is what keeps the palette a palette. A `Color(0xFF…)` anywhere else in the codebase is a finding
(see `DEVELOPMENT_GUIDE.md`'s zero-tolerance list).

Corollaries:

- **Anything `:composeApp` calls has to be public here.** `colorSchemeFor` was `internal` and is
  not any more.
- **`LanguageProvider` stays in `:composeApp`** — it is i18n, not theming, and it resolves layout
  direction from the app's own `Language` catalogue. `ui/theme/` in the app holds that and nothing
  else.

## Layout

`src/main/kotlin/org/churchpresenter/theme/`

| File | Owns |
|---|---|
| `Theme.kt` | Every theme, all its colors together: each of the twelve `ColorScheme`s (Light, Warm, Ocean, Rose, Slate, Sand light; Dark, Studio, Midnight, Forest, Mocha, Plum dark) with its own `SemanticColors` set right below it. Also `AppTypography`, the shape scale, `colorSchemeFor(mode, systemDark)`, `semanticColorsFor(mode, scheme)` and the `ChurchPresenterTheme` composable that also provides the scrollbar style |
| `ThemeManager.kt` | `ThemeMode` (the fixed palettes plus `SYSTEM` and `CUSTOM`), `ThemeManager`, `LocalThemeManager`/`ProvideThemeManager`/`rememberThemeManager`, and `themeFromSettings(saved)` |
| `ThemeCustomization.kt` | `ThemeCustomization` (accent, light/dark base, the optional background/text/secondary/selection/success/warning/error colours, UI font family, UI font scale, list-row spacing — the Margin), `LocalThemeCustomization`, `customColorScheme(custom)` — the HSL-generated palette behind `ThemeMode.CUSTOM` — `customSemanticColorsFor(custom)` `UI_FONT_SCALES` and `DEFAULT_ROW_SPACING` (Normal) |
| `AppShape.kt` | `AppShape(...)` — `CORNER_SCALE` of a written radius, × `ROUNDNESS`. Plain circular corners on purpose — a squircle was tried and drew animated screens about four times slower (see the constant's KDoc) |
| `UiScale.kt` | `ProvideUiScale` — the interface size and UI text size on `LocalDensity`, applied once per window; the Ctrl +/− steps and the screen's cap |
| `SemanticColors.kt` | `SemanticColors` — the named roles Material has no name for (success, warning, live, the content and section colors…) — `isDarkScheme`, and the `MaterialTheme.semantic` accessor. The values are each theme's, in `Theme.kt`; a new role gets a value in all twelve sets there |
| `AppTheme.kt` | `AppTheme` — the active theme as `:composables` draws with it: `colors` (`ThemeColors`), `typography` (`TypeScale`, in the theme's font), `elevation` (`Shadows`, light or dark by the scheme), `shapes` (`AppShapes`), `spacing` (`AppSpacing`) and `focusRingWidth`. It provides nothing; it reads what `ChurchPresenterTheme` set |
| `ThemeColors.kt` | `ThemeColors` — the scheme's Material roles and the semantic roles under the names components ask by (`live`, `star`, `onSurfaceFaint`, `song`, `verse`…), the output's fixed black and white (`screen`/`onScreen`), and `themeColorsFor(mode)` for tests |
| `TypeScale.kt` | `TypeScale` and `typeScale(family)` — the components' sizes and weights (display … overline), in whatever font the theme uses; `tabular()`, `asOverline()` |
| `AppShapes.kt` | `ROUNDNESS`, every radius (`AppRadius`) and every shape role (`AppShapes`/`DefaultAppShapes`) |
| `AppSpacing.kt` | `AppSpacing` — the gaps and paddings (`xxs` 2 … `xxl` 24), read as `AppTheme.spacing`. A size between two steps takes the nearer one |
| `Shadows.kt` | `ElevationLevel`, `Shadows` (`LightShadows`/`DarkShadows`) and `Modifier.elevationShadow` — the components' layered drop shadows |
| `StateAlpha.kt` | `StateAlpha` — how strongly hover, focus, press, drag and disabled show |
| `AppThemeWrapper.kt` | The one-call wrapper (`ProvideThemeManager` + `ChurchPresenterTheme`) used by app entry points, previews and screenshot tests |

**Every corner radius is defined in `AppShapes.kt`**, and `ROUNDNESS` there is the one setting for
how rounded the app is: 1 as designed, 0 square. Pills and circles stay round. Feature code names a
role (`AppTheme.shapes.card`, or `DefaultAppShapes.card` outside a composable); a canvas that draws
an outline reads the `AppRadius` value of the same name. `.top()` and `.bottom()` round one edge.
A radius the roles lack is added there, never written at the call site. The standing exception is
audience-facing output: those corners are part of what a church shows on its screens.

`ThemeMode.SYSTEM` is **not** a palette of its own — it resolves to Light or Dark, so anything
listing palettes (schedule-label presets, the theme switcher) skips it. `themeFromSettings` matches
against `ThemeMode.entries` rather than a hand-written `when`, so it cannot fall behind the enum:
keep it that way when adding a mode.

`ThemeMode.CUSTOM` is not a fixed palette either: `customColorScheme` generates it from the colours
in `LocalThemeCustomization`, which the app supplies from its settings — this module still reads
none. Anything listing *presets* skips it as it skips `SYSTEM`.

The generator's guarantees are what make an operator's five-minutes-before-service pick safe, and
`ThemeCustomizationTest` holds them across every 15° of hue, muted and saturated, on both bases:
- **Accent, secondary and background** keep only their hue and saturation; every lightness is fixed
  per role in `DarkTones`/`LightTones`, so the settings layers always step apart by the
  `ThemeSurfaceRampTest` margins. Background saturation is capped for the same reason.
- **Text** keeps its hue and is stepped lighter or darker until it clears 4.5:1 on every surface.
- **Selection, success, warning and error** are fills, used exactly as picked, with black or white
  on them — whichever reads. A button's label is picked the same way (light or dark of its hue), since
  a yellow or cyan accent is bright even at the fixed lightness.
- Unpicked error and status colours, and the tooltip pair, come from the Light or Dark preset.

`ChurchPresenterTheme` applies the customization's font family (through the typography) and its
interface size and font scale — through `ProvideUiScale`, on `LocalDensity`, so hard-coded `dp` and
`sp` sizes scale too — to
every theme. Each window starts from the display's density, so a dialog that opens its own window
without going through the theme wraps its body in `ProvideUiScale`; a second call in the same
window is a no-op, so nesting never scales twice. **Output windows never call it**: the audience's
screen does not follow the operator's interface or text size.

Adding a theme means: a `ColorScheme` in `Theme.kt`, an entry in `ThemeMode`, a branch in
`colorSchemeFor`, and whatever `SemanticColorsTest`/`ThemeSurfaceRampTest` assert about ramps and
contrast.

## Commands

```bash
./gradlew :theme:test                              # its suite (headless; includes Compose render tests)
./gradlew :theme:detekt                            # gate — no baseline, must be clean
./gradlew :theme:jacocoTestCoverageVerification    # the coverage floor
```

All three run in CI, gated on this directory or the shared build files changing.

## Gates

- **detekt**: the app's `config/detekt/detekt.yml`, **no baseline**, `src/main/kotlin` and
  `src/test/kotlin` both in scope. Must be clean.
- **Coverage**: `cp.test`'s default six counters at 85%, all of them — this module declares
  **no** `coverageFloors` and no `coverageExcludes`. Keep it that way; a new palette is data and is
  covered by the schema tests.
- Tests run with `java.awt.headless=true`; the Compose render tests use `compose.uiTest` and
  `compose.desktop.currentOs` as test-only dependencies.

## Dependencies

`compose.runtime`, `compose.foundation`, `compose.material3`, `compose.ui` — nothing else, ever.
Versions from `gradle/libs.versions.toml`.
