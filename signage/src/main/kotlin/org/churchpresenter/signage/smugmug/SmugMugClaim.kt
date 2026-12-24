package org.churchpresenter.signage.smugmug

import org.churchpresenter.diagnostics.Log
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime
import java.util.UUID
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * One computer's turn at picking a slideshow's photos: a file beside the slideshow's folder that
 * only one computer sharing it can create. Its holder touches it as the pick goes on, so one left by
 * a computer that stopped goes stale and is taken over. Blocking.
 */
internal class SmugMugClaim private constructor(
    private val file: Path,
    private val owner: String,
    private val now: () -> Long,
) {
    /** Says the pick is still going. */
    fun keepAlive() {
        try {
            Files.setLastModifiedTime(file, FileTime.fromMillis(now()))
        } catch (e: IOException) {
            Log.warn(TAG, "Could not keep a slideshow's claim: ${e.message}")
        }
    }

    /** Gives the turn up; a claim another computer has since taken over is left to it. */
    fun release() {
        try {
            if (Files.exists(file) && file.readText() == owner) Files.delete(file)
        } catch (e: IOException) {
            Log.warn(TAG, "Could not release a slideshow's claim: ${e.message}")
        }
    }

    companion object {
        /** How long a claim nobody has touched still holds. */
        const val STALE_MS = 15 * 60_000L

        private const val TAG = "Signage"

        /**
         * The turn for the slideshow in [dir]; null while another computer has it. A folder that
         * cannot be written gives the turn anyway, so the pick runs and reports why it failed.
         */
        fun take(dir: Path, now: () -> Long): SmugMugClaim? {
            val claim = SmugMugClaim(dir.resolveSibling(".${dir.name}.picking"), UUID.randomUUID().toString(), now)
            return try {
                Files.createDirectories(claim.file.parent)
                claim.takeIf { it.create() || it.takeOverStale() }
            } catch (e: IOException) {
                Log.warn(TAG, "Could not claim a slideshow's pick: ${e.message}")
                claim
            }
        }
    }

    private fun create(): Boolean = try {
        Files.createFile(file)
        file.writeText(owner)
        keepAlive()
        true
    } catch (_: FileAlreadyExistsException) {
        false
    }

    /** Takes the turn from a claim nobody has touched for [STALE_MS]. */
    private fun takeOverStale(): Boolean {
        if (now() - Files.getLastModifiedTime(file).toMillis() <= STALE_MS) return false
        Files.deleteIfExists(file)
        return create()
    }
}
