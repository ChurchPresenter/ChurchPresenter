package org.churchpresenter.settings

/*
 * The stack edits the show-control actions make -- a macro, Companion, a remote -- besides the Bible
 * tab's own move, swap and removal in `TranslationStackEdits.kt`. Each ends in the same step as those,
 * so every profile's looks and selections go with their places.
 */

/**
 * The stack turned a place: the second translation on top and the first at the bottom when
 * [forward], the last on top and the rest down a place otherwise. Every selection stays on its
 * place and the looks go as in [moveBibleTranslation]; fewer than two translations change nothing.
 */
fun AppSettings.cycleBibleTranslations(forward: Boolean): AppSettings {
    val size = bibleSettings.translationList().size
    if (size < 2) return this
    return if (forward) moveBibleTranslation(0, size - 1) else moveBibleTranslation(size - 1, -(size - 1))
}

/**
 * The stack set to [fileNames], in that order; an empty list leaves it as it is.
 *
 * A translation already in the stack keeps its own look, one new to it starts from the defaults as
 * one added in Settings does, and one left out of the list is dropped. The looks then follow their
 * places as in [moveBibleTranslation], and a place past the end of a shorter stack is dropped from
 * every profile, as in [removeBibleTranslation].
 */
fun AppSettings.orderBibleTranslations(fileNames: List<String>): AppSettings {
    if (fileNames.isEmpty()) return this
    val stack = bibleSettings.translationList()
    val ordered = bibleSettings.withTranslations(
        fileNames.map { name ->
            stack.firstOrNull { it.fileName == name } ?: BibleTranslationSettings(fileName = name)
        },
    )
    val remaining = ordered.translationList().size
    return copy(bibleSettings = ordered)
        .withLooksKeptInPlace(stack)
        .remapOutputTranslations { position -> position.takeIf { it < remaining } }
}
