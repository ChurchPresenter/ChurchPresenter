package org.churchpresenter.settings

import org.churchpresenter.settings.utils.Constants

/**
 * Editing the translation stack, with every profile carried along.
 *
 * A profile names the translations it shows by **position** in the stack
 * ([OutputProfile.bibleTranslations]) -- the primary, the secondary -- and that is what it keeps
 * showing whichever Bible is in that place: a confidence monitor set to the secondary shows the
 * secondary after a swap. Its looks go with the place or with the Bible, as the profile's own
 * [BibleSettings.looksFollowPosition] says (`BibleLooksByPosition.kt`).
 *
 * These are the only correct way to remove or reorder -- they update the stack and every profile in
 * the same step. [BibleSettings.removeTranslation] and [BibleSettings.moveTranslation] remain for
 * the stack alone; call them directly only where no profile can exist.
 */

/**
 * Removes the translation at [index]. Every selection stays on its places, and a place past the end
 * of the shorter stack is dropped from it; a profile left with none switches its scripture off.
 */
fun AppSettings.removeBibleTranslation(index: Int): AppSettings {
    val stack = bibleSettings.translationList()
    if (index !in stack.indices) return this
    val remaining = stack.size - 1
    return copy(bibleSettings = bibleSettings.removeTranslation(index))
        .withLooksKeptInPlace(stack)
        .remapOutputTranslations { position -> position.takeIf { it < remaining } }
}

/** Moves the translation at [index] by [offset]. Every selection stays on its places. */
fun AppSettings.moveBibleTranslation(index: Int, offset: Int): AppSettings {
    val stack = bibleSettings.translationList()
    val target = index + offset
    if (index !in stack.indices || target !in stack.indices) return this
    return copy(bibleSettings = bibleSettings.moveTranslation(index, offset)).withLooksKeptInPlace(stack)
}

/**
 * The Bible tab's Bibles list: shows [fileName] at place [position] of the stack.
 *
 * A Bible already elsewhere in the stack trades places with the one at [position], so primary and
 * secondary can be flipped from the list as well as by the swap button. One that is not in the
 * stack replaces the Bible at [position] ([replaceBibleTranslation], which keeps each place's
 * look), or joins the end when the stack has no such place yet. Every profile keeps the places it
 * shows, so each output switches to the new Bible with nothing else changing.
 */
fun AppSettings.showBibleTranslationAt(position: Int, fileName: String): AppSettings {
    val stack = bibleSettings.translationList()
    if (fileName.isBlank() || position < 0) return this
    val current = stack.indexOfFirst { it.fileName == fileName }
    return when {
        current == position -> this
        current >= 0 && position in stack.indices -> {
            val (first, second) = minOf(current, position) to maxOf(current, position)
            // Two moves make a swap: the later one up to the earlier place, then the earlier one
            // (now one further down) back to where the later one was.
            moveBibleTranslation(second, first - second).moveBibleTranslation(first + 1, second - first - 1)
        }
        current >= 0 -> this
        position in stack.indices -> replaceBibleTranslation(position, fileName)
        else -> copy(bibleSettings = bibleSettings.addTranslation(fileName))
    }
}

/** The Bible tab's swap button: the first two translations exchange places. */
fun AppSettings.swapBibleTranslations(): AppSettings = moveBibleTranslation(0, 1)

/**
 * First run: points the app at [directory] and puts the bundled [fileName] in the stack.
 *
 * Separate from its one caller in `main()` so it can be tested, and going through
 * [BibleSettings.addTranslation] rather than setting `primaryBible`: written straight to the legacy
 * field, the very first settings file the app ever saves is one whose stack is empty and whose
 * legacy pair is not — the drift `SettingsManager.repaired` now has to undo on every subsequent load.
 */
fun AppSettings.withBundledBible(directory: String, fileName: String): AppSettings =
    copy(bibleSettings = bibleSettings.copy(storageDirectory = directory).addTranslation(fileName))

/**
 * A bible just installed from the catalogue, presented if nothing else is.
 *
 * Deliberately not an unconditional add. The rule it replaces was "become the primary bible if there
 * isn't one", which — once the stack existed — could no longer be honoured: the legacy field it
 * tested is mirrored from the stack, so it was never empty and a downloaded module simply never
 * appeared anywhere. Restoring the intent means asking the stack instead. An unconditional add would
 * be a different rule altogether: browse the catalogue for an afternoon and every module you tried
 * is stacked on the output.
 */
fun AppSettings.withInstalledBible(fileName: String): AppSettings =
    if (bibleSettings.translationList().isEmpty()) {
        copy(bibleSettings = bibleSettings.addTranslation(fileName))
    } else {
        this
    }

/**
 * Moves the song language at position [index] of the display order by [offset] -- the Songs tab's
 * Languages menu.
 *
 * Every profile names the places it shows (`songLanguagePicks`), as it does in the Bible stack, so
 * nothing on a profile changes: an output showing the first place shows whichever language is first
 * now -- one language or several (#1029).
 */
fun AppSettings.moveSongLanguage(index: Int, offset: Int): AppSettings {
    val order = songSettings.languageDisplayOrder()
    val target = index + offset
    if (index !in order.indices || target !in order.indices) return this
    val moved = order.toMutableList().apply { add(target, removeAt(index)) }
    return copy(songSettings = songSettings.copy(languageOrder = moved))
}

/**
 * [moveSongLanguage] as the Songs tab offers it: the panel lists only the [available] languages the
 * selected song has, so [index] and [offset] count within those, and the move is made to the full
 * order -- past the slots this song does not have, which keep their places relative to each other.
 */
fun AppSettings.moveSongLanguageAmong(available: Int, index: Int, offset: Int): AppSettings {
    val order = songSettings.languageDisplayOrder()
    val shown = order.filter { it < available }
    val moving = shown.getOrNull(index) ?: return this
    val passing = shown.getOrNull(index + offset) ?: return this
    val from = order.indexOf(moving)
    return moveSongLanguage(from, order.indexOf(passing) - from)
}

/**
 * Rewrites every profile's stored positions through [newPositionOf]; null means that translation is
 * gone.
 */
internal fun AppSettings.remapOutputTranslations(newPositionOf: (Int) -> Int?): AppSettings =
    copy(
        projectionSettings = projectionSettings.copy(
            outputProfiles = projectionSettings.outputProfiles.map { it.remapped(newPositionOf) },
        ),
    )

private fun OutputProfile.remapped(newPositionOf: (Int) -> Int?): OutputProfile {
    // An empty selection means "all of them", which stays true whatever the stack does.
    if (bibleTranslations.isEmpty()) return this
    // Not sorted: the list is the profile's own drawing order (`BibleLook`), not a set.
    val remapped = bibleTranslations.mapNotNull(newPositionOf).distinct()
    if (remapped == bibleTranslations) return this
    return if (remapped.isEmpty()) {
        // Every translation this profile named has gone. Letting the selection fall empty would
        // read as "all of them" and put three languages on a screen deliberately narrowed to one,
        // so its scripture switches off instead: nothing shown rather than the wrong thing shown,
        // and one click to put back.
        copy(bibleMode = Constants.SONG_LANG_OFF, bibleTranslations = emptyList())
    } else {
        copy(bibleTranslations = remapped)
    }
}
