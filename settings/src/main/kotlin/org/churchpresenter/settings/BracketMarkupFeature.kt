package org.churchpresenter.settings

/**
 * Whether the outputs draw a module's `[`...`]` words in italics, taking the brackets out. The app
 * keeps it in step with `BibleSettings.italicBrackets`; off, every verse shows its brackets as written.
 */
object BracketMarkupFeature {
    @Volatile
    var italic: Boolean = false
}
