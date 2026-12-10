package org.churchpresenter.sharedui.utils

import org.churchpresenter.bible.MAX_BIBLE_SCAN_DEPTH
import org.churchpresenter.settings.utils.Constants
import java.io.File

/**
 * The Bible files (*.spb) in [directory] **and its subfolders**, as paths relative to [directory]
 * with `/` separators (e.g. `ENG/King James/kjv.spb`), sorted.
 *
 * Bible collections ship as nested folders, one per language and often one per translation under
 * that, so a flat listing finds only what sits at the top level. Relative rather than bare names
 * because a collection can carry two files of the same name in different folders, and the returned
 * string is the identity everything else keys on (the stack's file names, the display-name map, the
 * engine's file list). Callers resolve with `File(directory, value)`.
 *
 * Walks the disk: call it off the event thread. Empty for a blank, missing or non-folder path.
 */
fun bibleFilesIn(directory: String): List<String> {
    if (directory.isEmpty()) return emptyList()
    val dir = File(directory)
    if (!dir.exists() || !dir.isDirectory) return emptyList()
    // Bounded depth so a symlink cycle or a stray deep tree can't hang the scan.
    return dir.walkTopDown().maxDepth(MAX_BIBLE_SCAN_DEPTH)
        .filter { it.isFile && it.extension.lowercase() == Constants.EXTENSION_SPB && !isSystemArtifact(it.name) }
        .map { it.toRelativeString(dir).replace('\\', '/') }
        .sorted()
        .toList()
}
