package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import org.churchpresenter.bible.Bible
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.server.LiveBibleText
import org.churchpresenter.sharedui.models.Presenting
import java.io.File
import java.io.IOException

private const val COPYRIGHT_HEADER = "##Copyright:"
private const val HEADER_LINES = 20

/**
 * Hands [publish] the verse on screen each time another one is shown, for the server's XML address.
 * A clear publishes nothing, so the last verse stays.
 */
internal suspend fun PresenterManager.publishVersesOnScreen(
    bibles: () -> Map<String, Bible>,
    bibleFolder: () -> String,
    publish: (List<LiveBibleText>) -> Unit,
) {
    snapshotFlow { versesOnScreen() }
        .filter { it.isNotEmpty() }
        .collectLatest { verses ->
            val loaded = bibles()
            val folder = bibleFolder()
            val texts = withContext(Dispatchers.IO) {
                verses.map { verse -> liveBibleText(verse, loaded[verse.translationFileName], folder) }
            }
            publish(texts)
        }
}

/** The verses the audience sees; none while the output is still moving to the chosen ones. */
internal fun PresenterManager.versesOnScreen(): List<SelectedVerse> {
    val displayed = displayedVerses.value
    val settled = bibleHold.value || displayed == selectedVerses.value
    return if (slideContent.value == Presenting.BIBLE && settled) {
        displayed.filter { it.verseText.isNotBlank() }
    } else {
        emptyList()
    }
}

private fun liveBibleText(verse: SelectedVerse, bible: Bible?, bibleFolder: String): LiveBibleText {
    val bookId = verse.bookId.takeIf { it > 0 } ?: bible?.getBookIdByName(verse.bookName)
    return LiveBibleText(
        verse = verse,
        bookAbbreviation = bookId?.let { bible?.getBookAbbreviation(it) }.orEmpty(),
        copyright = verse.translationFileName.takeIf { it.isNotBlank() }
            ?.let { bibleCopyright(File(bibleFolder, it)) }.orEmpty(),
    )
}

/** The `##Copyright:` line of a Bible file's header, or blank. */
internal fun bibleCopyright(file: File): String = try {
    file.useLines { lines ->
        lines.take(HEADER_LINES).firstOrNull { it.startsWith(COPYRIGHT_HEADER) }
    }?.removePrefix(COPYRIGHT_HEADER)?.trim().orEmpty()
} catch (_: IOException) {
    ""
}
