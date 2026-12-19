package org.churchpresenter.slides.viewmodel

import kotlinx.coroutines.launch
import org.churchpresenter.sharedui.utils.isSystemArtifact
import java.io.File

/** What a folder holds: its pictures by name, or null for a folder that cannot be read. */
internal class FolderListing(val pictures: List<File>?)

/**
 * The pictures in [folder], or null when it is not a folder at all. Reads the disk, so call it off the
 * event thread.
 */
internal fun listPictures(folder: File): FolderListing? {
    if (!folder.isDirectory) return null
    val listed = folder.listFiles { file ->
        file.isFile && file.extension.lowercase() in PICTURE_EXTENSIONS && !isSystemArtifact(file.name)
    }
    return FolderListing(listed?.sortedBy { it.name })
}

/** Puts [listing] into the state and starts the thumbnails; a folder that is not there changes nothing. */
internal fun PicturesParts.applyListing(listing: FolderListing?) {
    if (listing == null) return
    state.folderUnreadable.value = listing.pictures == null
    val imageFiles = listing.pictures.orEmpty()

    // Add only files not already present so a re-entrant/repeated load stays idempotent — a
    // duplicate path in the images would crash the LazyVerticalGrid keyed by absolutePath.
    synchronized(state.imagesLock) {
        imageFiles.forEach { state.addUniqueLocked(it) }
    }

    // Load thumbnails in background
    scope.launch {
        thumbnails.reportThumbnailFailures(
            imageFiles.mapNotNull { file -> thumbnails.decodeThumbnail(file) },
        )
    }
}
