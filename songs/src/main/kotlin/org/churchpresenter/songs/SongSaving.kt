package org.churchpresenter.songs

import org.churchpresenter.diagnostics.Log
import org.churchpresenter.sharedui.filechooser.FileChooser
import java.io.IOException
import kotlin.io.path.absolutePathString

internal const val SONG_SAVE_LOG_TAG = "Songs"

/** The platform's folder chooser, titled [title]; null when it was cancelled. */
suspend fun chooseFolderNatively(title: String): String? =
    FileChooser.platformInstance.chooseSingle(null, emptyList(), title, selectDirectory = true)?.absolutePathString()

/** [save], with an I/O failure logged rather than swallowed, and any failure reported as false. */
internal inline fun savingSong(save: () -> Boolean): Boolean = try {
    save()
} catch (e: IOException) {
    Log.warn(SONG_SAVE_LOG_TAG, "Song not saved: ${e.message ?: e}")
    false
} catch (e: SecurityException) {
    Log.warn(SONG_SAVE_LOG_TAG, "Song not saved: ${e.message ?: e}")
    false
} catch (_: Exception) {
    false
}
