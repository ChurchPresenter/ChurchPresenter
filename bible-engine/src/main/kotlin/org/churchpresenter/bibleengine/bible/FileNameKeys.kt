package org.churchpresenter.bibleengine.bible

import java.text.Normalizer

/**
 * A bible's file name or relative path as it is compared: `/` separators and composed (NFC) Unicode.
 *
 * The same name reaches the engine in two Unicode forms: macOS may list "Й" as a letter plus a
 * combining mark (the JetBrains Runtime passes that through) while a stored setting holds it as one
 * character, so an exact comparison silently drops the bible.
 */
internal fun fileNameKey(name: String): String =
    Normalizer.normalize(name.replace('\\', '/'), Normalizer.Form.NFC)
