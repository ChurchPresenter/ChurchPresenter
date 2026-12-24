package org.churchpresenter.bibletab

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.utils.folderStamps
import org.churchpresenter.sharedui.utils.pollForChanges
import java.io.File

/**
 * Reads the Bibles again when one of the configured modules changes, appears or goes, as another
 * computer sharing the folder may make it. A linked instance's copies are not watched.
 */
internal fun BibleViewModel.watchModules() {
    moduleWatch?.cancel()
    moduleWatch = null
    val folder = appSettings.bibleSettings.storageDirectory
    val names = appSettings.bibleSettings.translationList().map { it.fileName }.filter { it.isNotEmpty() }.toSet()
    if (remoteModeActive || folder.isEmpty() || names.isEmpty()) return
    moduleWatch = viewModelScope.launch(Dispatchers.IO) {
        // Always: unlike the other folders, nothing else watches this one.
        pollForChanges(read = { folderStamps(File(folder), recursive = false) { it in names } }, enabled = { true }) {
            viewModelScope.launch { loadBibles() }
        }
    }
}
