package org.churchpresenter.signage.hub

import kotlinx.serialization.SerializationException
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.signage.core.SignageJson
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * The paired screens' [file], which other computers may share and write. Blocking, and used by one
 * caller at a time: run it on `Dispatchers.IO`.
 */
internal class RegistryStore(private val file: Path) {
    /**
     * [file] as it was last read or written here, to tell another computer's write from ours. Its
     * content, not its time: a network share keeps times only to a second or two.
     */
    private var seen: String? = null

    /** What [file] holds, when it can be read and is not what was last read or written here. */
    fun changedElsewhere(): RegistryFile? {
        val text = textOf()?.takeIf { it != seen } ?: return null
        val stored = decode(text) ?: return null
        seen = text
        return stored
    }

    /** True when [file] can be read but not understood; a copy of it is kept beside it. */
    fun setAsideDamaged(): Boolean {
        val text = textOf() ?: return false
        if (decode(text) != null) return false
        try {
            Files.copy(file, file.resolveSibling("${file.fileName}.damaged"), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            Log.warn(TAG, "Could not keep a copy of the damaged file: ${e.message}")
            return false
        }
        return true
    }

    private fun decode(text: String): RegistryFile? = try {
        SignageJson.decodeFromString(RegistryFile.serializer(), text)
    } catch (e: SerializationException) {
        Log.warn(TAG, "Paired screens file is damaged: ${e.message}")
        null
    }

    /** Writes [snapshot] beside [file] under a name no other computer uses, and moves it into place. */
    fun write(snapshot: RegistryFile) {
        val next = file.resolveSibling("${file.fileName}.${UUID.randomUUID()}.next")
        try {
            Files.createDirectories(file.parent)
            Files.writeString(next, SignageJson.encodeToString(RegistryFile.serializer(), snapshot))
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            seen = textOf()
        } catch (e: IOException) {
            Log.error(TAG, "Could not save the paired screens: ${e.message}")
            next.toFile().delete()
        }
    }

    private fun textOf(): String? = try {
        if (Files.exists(file)) Files.readString(file) else null
    } catch (e: IOException) {
        Log.warn(TAG, "Could not read the paired screens: ${e.message}")
        null
    }

    private companion object {
        const val TAG = "Signage"
    }
}
