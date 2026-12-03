package org.churchpresenter.app.churchpresenter.remote

import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings

/*
 * What the Bible show-control actions do to the stack of translations: the saved order the Bible
 * tab presents, first on top. A translation keeps its own look wherever it moves; one new to the
 * stack starts from the defaults, as one added in Settings does.
 */

/** The stack set to [fileNames], in that order; an empty list leaves it as it is. */
internal fun BibleSettings.orderedAs(fileNames: List<String>): BibleSettings {
    if (fileNames.isEmpty()) return this
    val current = translationList()
    return withTranslations(
        fileNames.map { name ->
            current.firstOrNull { it.fileName == name } ?: BibleTranslationSettings(fileName = name)
        },
    )
}

/** The stack turned a place: the second on top and the first at the bottom, or back the other way. */
internal fun BibleSettings.cycled(forward: Boolean): BibleSettings {
    val stack = translationList()
    if (stack.size < 2) return this
    return withTranslations(if (forward) stack.drop(1) + stack.first() else listOf(stack.last()) + stack.dropLast(1))
}

/** The stack with its top two swapped. */
internal fun BibleSettings.topTwoSwapped(): BibleSettings {
    val stack = translationList()
    if (stack.size < 2) return this
    return withTranslations(listOf(stack[1], stack[0]) + stack.drop(2))
}
