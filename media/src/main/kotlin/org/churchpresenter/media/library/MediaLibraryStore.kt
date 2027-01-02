package org.churchpresenter.media.library

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.churchpresenter.core.models.io.LatestWriteQueue
import org.churchpresenter.core.models.io.writeTextAtomically
import org.churchpresenter.diagnostics.Log
import java.io.File
import java.io.IOException

internal class MediaLibraryStore(
    private val file: File = File(System.getProperty("user.home"), ".churchpresenter/media_library.json"),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** The saved library, or null when there is none yet. Reads the disk: call it off the UI thread. */
    fun load(): LibraryDocument? {
        LatestWriteQueue.shared.flush(file)
        if (!file.isFile) return null
        return try {
            json.decodeFromString<LibraryDocument>(file.readText())
        } catch (e: IOException) {
            setAside(e)
        } catch (e: SerializationException) {
            setAside(e)
        }
    }

    // A library that cannot be read is kept beside the new one, never written over.
    private fun setAside(cause: Exception): LibraryDocument? {
        Log.warn("media", "Could not read the media library: ${cause.message}")
        val name = "${file.nameWithoutExtension}-unreadable-${System.currentTimeMillis()}.json"
        file.renameTo(File(file.parentFile, name))
        return null
    }

    fun save(document: LibraryDocument) = LatestWriteQueue.shared.submit(file) {
        try {
            file.writeTextAtomically(json.encodeToString(document))
        } catch (e: IOException) {
            Log.warn("media", "Could not save the media library: ${e.message}")
        }
    }
}
