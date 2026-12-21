package org.churchpresenter.profiles

import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.utils.bibleFilesIn
import java.io.File
import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.DirectoryIteratorException
import java.nio.file.Path
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.copyTo
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.name

/**
 * Handles all file system operations for the application.
 * Separated from UI to follow clean architecture principles.
 */
class FileManager {

    /**
     * Get list of song files (*.sps) from a directory
     */
    fun getSongFilesInDirectory(directory: String): List<String> {
        if (directory.isEmpty()) return emptyList()

        val dir = File(directory)
        if (!dir.exists() || !dir.isDirectory) return emptyList()

        return dir.listFiles { file ->
            file.extension.lowercase() == Constants.EXTENSION_SPS
        }?.map { it.name }?.sorted() ?: emptyList()
    }

    /**
     * Get list of songbook folders (subdirectories containing .song files) from a directory
     */
    fun getSongFoldersInDirectory(directory: String): List<Pair<String, Int>> {
        if (directory.isEmpty()) return emptyList()

        val rootDir = File(directory)
        if (!rootDir.exists() || !rootDir.isDirectory) return emptyList()

        val results = mutableListOf<Pair<String, Int>>()

        // Count .song files in the root directory itself
        val rootSongCount = listOrEmpty(rootDir) { file ->
            file.extension.lowercase() == Constants.EXTENSION_SONG
        }.size
        if (rootSongCount > 0) {
            results.add(Pair("/", rootSongCount))
        }

        collectSongFolders(rootDir, rootDir, results)
        return results.sortedBy { it.first }
    }

    private fun collectSongFolders(currentDir: File, rootDir: File, results: MutableList<Pair<String, Int>>) {
        val subdirs = listOrEmpty(currentDir) { file -> file.isDirectory }
        for (subdir in subdirs) {
            val songCount = listOrEmpty(subdir) { file ->
                file.extension.lowercase() == Constants.EXTENSION_SONG
            }.size
            if (songCount > 0) {
                val relativePath = subdir.toRelativeString(rootDir).replace('\\', '/')
                results.add(Pair(relativePath, songCount))
            }
            collectSongFolders(subdir, rootDir, results)
        }
    }

    /**
     * [dir]'s entries that pass [filter], or none when the folder cannot be read. A cloud folder
     * (OneDrive, iCloud) whose provider times out throws from the listing instead of returning null.
     */
    private fun listOrEmpty(dir: File, filter: (File) -> Boolean): List<File> = try {
        dir.listFiles(filter)?.toList().orEmpty()
    } catch (_: DirectoryIteratorException) {
        emptyList()
    } catch (_: UncheckedIOException) {
        emptyList()
    }

    /**
     * Get Bible files (*.spb) from a directory **and its subfolders**, as paths relative to
     * [directory] with `/` separators (e.g. `ENG/King James/kjv.spb`). See [bibleFilesIn]; the
     * returned string is what [BibleSettings.primaryBible] and the display-name map key on.
     */
    fun getBibleFilesInDirectory(directory: String): List<String> = bibleFilesIn(directory)

    /**
     * Show directory chooser dialog and return selected directory path
     */
    suspend fun chooseDirectory(currentDirectory: String = ""): String? {
        return FileChooser.platformInstance.chooseSingle(
            path = Path(currentDirectory),
            filters = emptyList(),
            title = "",
            selectDirectory = true,
        )?.absolutePathString()
    }

    /**
     * Show file chooser dialog for song files and return selected files
     */
    suspend fun chooseSongFiles(): List<Path>? {
        return FileChooser.platformInstance.chooseMultiple(
            path = null,
            filters = listOf(
                FileNameExtensionFilter(
                    "Song Files (*.${Constants.EXTENSION_SPS})",
                    Constants.EXTENSION_SPS,
                ),
            ),
            title = "",
            selectDirectory = false,
        )
    }

    /**
     * Show file chooser dialog for Bible files and return selected file
     */
    suspend fun chooseBibleFile(): Path? {
        return FileChooser.platformInstance.chooseSingle(
            path = null,
            filters = listOf(
                FileNameExtensionFilter(
                    "Bible Files (*.${Constants.EXTENSION_SPB})",
                    Constants.EXTENSION_SPB,
                ),
            ),
            title = "",
            selectDirectory = false,
        )
    }

    /**
     * Import (copy) files to target directory
     * Returns list of error messages if any
     */
    fun importFiles(sourceFiles: List<Path>, targetDirectory: String): List<String> {
        val errors = mutableListOf<String>()
        val targetDir = Path(targetDirectory)

        if (!targetDir.exists() || !targetDir.isDirectory()) {
            errors.add("Target directory does not exist: $targetDirectory")
            return errors
        }

        sourceFiles.forEach { sourceFile ->
            val targetFile = targetDir.resolve(sourceFile.name)
            try {
                sourceFile.copyTo(targetFile, overwrite = true)
            } catch (e: IOException) {
                errors.add("Error copying ${sourceFile.name}: ${e.message}")
            }
        }

        return errors
    }
}
