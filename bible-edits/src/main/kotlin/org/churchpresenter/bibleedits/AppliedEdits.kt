package org.churchpresenter.bibleedits

import org.churchpresenter.bible.Bible
import org.churchpresenter.bible.VerseEdit
import java.text.Normalizer

/**
 * Whether [a] and [b] name the same Bible file. A name with accented letters (Й, Ї) can be spelled
 * two ways in Unicode, and macOS lists a folder in the decomposed one while Settings keeps the
 * composed one, so the two are compared in one form.
 */
fun sameBibleName(a: String, b: String): Boolean =
    a == b || Normalizer.normalize(a, Normalizer.Form.NFC) == Normalizer.normalize(b, Normalizer.Form.NFC)

/** What the saved history makes the verses of [bibleKey] read, as edits a loaded module takes. */
fun verseEditsFor(entries: List<EditEntry>, bibleKey: String): List<VerseEdit> =
    currentChanges(entries)
        .filterKeys { sameBibleName(it.bible, bibleKey) }
        .mapNotNull { (address, change) ->
            when {
                change.removed -> VerseEdit(address.book, address.chapter, address.verse, null)
                change.text != null -> VerseEdit(address.book, address.chapter, address.verse, change.text)
                else -> null
            }
        }

/** Lays the corrections saved in [store] for [bibleKey] over this loaded module. */
fun Bible.applySavedEdits(store: BibleEditsStore, bibleKey: String) {
    applyVerseEdits(verseEditsFor(store.load(), bibleKey))
}
