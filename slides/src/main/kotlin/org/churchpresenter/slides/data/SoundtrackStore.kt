package org.churchpresenter.slides.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.churchpresenter.core.models.io.writeTextAtomically
import org.churchpresenter.core.models.schedule.PictureSoundtrack
import java.io.File

/**
 * The soundtrack each picture folder last had (#1175), so opening the folder again brings its audio
 * back and Save preset has it to save.
 *
 * Kept in a file of its own beside the hidden pictures, for the same reason: it is a record of
 * content, not a setting. Read once; every write replaces the file whole. Call [set] off the event
 * thread.
 *
 * @param file where it is kept -- a parameter so a test can keep it in a temp directory.
 */
class SoundtrackStore(
    private val file: File = File(System.getProperty("user.home"), ".churchpresenter/picture_soundtracks.json"),
) {
    @Serializable
    private data class Stored(val folders: Map<String, PictureSoundtrack> = emptyMap())

    private val json = Json { ignoreUnknownKeys = true }
    private var stored: Stored = load()

    /** The soundtrack remembered for [folderPath], or null for none. */
    @Synchronized
    fun soundtrack(folderPath: String): PictureSoundtrack? = stored.folders[folderPath]

    /** Remembers [soundtrack] for [folderPath]; null or no tracks forgets it. */
    @Synchronized
    fun set(folderPath: String, soundtrack: PictureSoundtrack?) {
        val folders = if (soundtrack == null || soundtrack.tracks.isEmpty()) {
            stored.folders - folderPath
        } else {
            stored.folders + (folderPath to soundtrack)
        }
        if (folders == stored.folders) return
        stored = Stored(folders)
        save()
    }

    private fun load(): Stored = try {
        if (file.exists()) json.decodeFromString(Stored.serializer(), file.readText()) else Stored()
    } catch (_: Exception) {
        // A damaged file costs the remembered audio, never the folder.
        Stored()
    }

    private fun save() {
        try {
            file.parentFile?.mkdirs()
            file.writeTextAtomically(json.encodeToString(Stored.serializer(), stored))
        } catch (_: Exception) {
            // Not being able to remember a folder's audio is not worth interrupting a service for.
        }
    }
}
