package org.churchpresenter.calendar.sync

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.churchpresenter.core.models.io.writeTextAtomically
import java.io.File
import java.security.MessageDigest

/**
 * What this desktop remembers of its own pushes, beside `calendar.json`: one file per instance.
 *
 * Two computers may keep one calendar folder and sync it to an instance each. In a single file they
 * erased each other's memory on every round, so both pushed everything again every five minutes.
 *
 * The file is named by a hash of the instance id, which may have come from a join file and is not
 * to be trusted in a path. A memory older versions left in one shared `<name>.json` is still read.
 */
internal class SyncMemory<T>(
    private val folder: File,
    private val name: String,
    private val serializer: KSerializer<T>,
    private val instanceOf: (T) -> String,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
    private val legacyName = "$name.json"

    fun file(instanceId: String): File = File(folder, "$name-${shortHash(instanceId)}.json")

    /** The memory for [instanceId]; null when there is none, it cannot be read, or it is another instance's. */
    fun load(instanceId: String): T? {
        val file = file(instanceId).takeIf { it.isFile } ?: File(folder, legacyName).takeIf { it.isFile }
        return file
            ?.let { runCatching { json.decodeFromString(serializer, it.readText()) }.getOrNull() }
            ?.takeIf { instanceOf(it) == instanceId }
    }

    fun save(state: T) {
        folder.mkdirs()
        file(instanceOf(state)).writeTextAtomically(json.encodeToString(serializer, state))
    }

    private fun shortHash(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .take(HASH_BYTES)
            .joinToString("") { "%02x".format(it) }

    private companion object {
        const val HASH_BYTES = 8
    }
}
