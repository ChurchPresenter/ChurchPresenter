# Coding Standards

Style rules for ChurchPresenter's Kotlin and Compose code. Formatting and unused imports are enforced
by detekt (`./gradlew :composeApp:detekt`); the rules below are the ones it cannot see.

## Imports
- Import every class explicitly. No wildcard imports and no fully qualified names in signatures or
  bodies (`item: ScheduleItem`, not `item: org.churchpresenter.core.models.schedule.ScheduleItem`).
- Remove imports a change leaves unused.

## User-facing text
- Every user-facing string is a resource in `:strings`, never a literal in a composable:

  ```kotlin
  import org.churchpresenter.strings.generated.resources.Res
  import org.churchpresenter.strings.generated.resources.bible_tab

  Text(stringResource(Res.string.bible_tab))
  ```
- Keys, file names and other non-user-facing strings are constants (`Constants` in `:settings`).
- Only the default English file is edited; see "Translations" in `AGENT.md`.

## Compose
- The app's look comes from `:theme` through `:composables`; see `composables/AGENT.md` before adding or
  restyling a control. Do not mix Material 2 and Material 3 imports.
- Import Compose types (`Dp`, `Modifier`, …) instead of fully qualifying them.

## Code hygiene
- Delete commented-out code and unused functions and classes rather than leaving them.
- Extract repeated UI into a shared composable, and shared logic into a utility, instead of copying.
- Document public APIs with KDoc: what it does, its parameters, and what a callback means.
