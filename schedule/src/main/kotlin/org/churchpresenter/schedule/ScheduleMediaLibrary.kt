package org.churchpresenter.schedule

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.settings.utils.Constants
import java.io.File
import java.io.IOException

/**
 * Copying what a schedule plays into the app's own library: a video or song file into the Media
 * folder, a picture folder (or the single picture a row is for) into the Pictures folder. A schedule
 * built from a USB stick or the Downloads folder otherwise breaks the day that file is gone; once its
 * files are in the library, its rows point at the copies and keep working.
 *
 * What is already inside the library folder is left where it is, and so is a web address.
 */
internal object ScheduleMediaLibrary {

    /** One file or folder to copy, and where it goes. */
    data class Copy(val from: File, val to: File)

    /** The rows as they read once [copies] are made. */
    data class Plan(val items: List<ScheduleItem>, val copies: List<Copy>) {
        val isEmpty: Boolean get() = copies.isEmpty()
    }

    /**
     * What [items] need copied into [mediaDir] and [picturesDir], and the rows pointed at the copies.
     * A folder that is not set is skipped. A file of the same name already there is used when it is the
     * same size, and given a numbered name of its own when it is not.
     */
    fun plan(items: List<ScheduleItem>, mediaDir: File?, picturesDir: File?): Plan {
        val copies = mutableListOf<Copy>()
        val taken = mutableSetOf<String>()
        val planned = items.map { item ->
            when (item) {
                is ScheduleItem.MediaItem -> mediaDir?.let { planMedia(item, it, copies, taken) } ?: item
                is ScheduleItem.PictureItem -> picturesDir?.let { planPictures(item, it, copies, taken) } ?: item
                else -> item
            }
        }
        return Plan(planned, copies)
    }

    /** Makes [plan]'s copies, folders included; returns how many were made, or throws on the first that fails. */
    fun copy(plan: Plan): Int {
        plan.copies.forEach { (from, to) ->
            if (from.isDirectory) {
                from.walkTopDown().filter { it.isFile }.forEach { file ->
                    copyFile(file, File(to, file.relativeTo(from).path))
                }
            } else {
                copyFile(from, to)
            }
        }
        return plan.copies.size
    }

    /** [from] to [to], unless a file of the same size is already there. */
    private fun copyFile(from: File, to: File) {
        if (to.isFile && to.length() == from.length()) return
        to.parentFile?.mkdirs()
        from.copyTo(to, overwrite = true)
    }

    private fun planMedia(
        item: ScheduleItem.MediaItem,
        mediaDir: File,
        copies: MutableList<Copy>,
        taken: MutableSet<String>,
    ): ScheduleItem.MediaItem {
        if (item.mediaType != Constants.MEDIA_TYPE_LOCAL) return item
        val source = File(item.mediaUrl)
        if (!source.isFile || source.isInside(mediaDir)) return item
        val target = placeFor(source, mediaDir, copies, taken)
        val subtitle = File(item.subtitleUrl)
            .takeIf { item.subtitleUrl.isNotBlank() && it.isFile && !it.isInside(mediaDir) }
        val subtitleTarget = subtitle?.let { placeFor(it, mediaDir, copies, taken) }
        return item.copy(
            mediaUrl = target.absolutePath,
            subtitleUrl = subtitleTarget?.absolutePath ?: item.subtitleUrl,
        )
    }

    private fun planPictures(
        item: ScheduleItem.PictureItem,
        picturesDir: File,
        copies: MutableList<Copy>,
        taken: MutableSet<String>,
    ): ScheduleItem.PictureItem {
        val folder = File(item.folderPath)
        val targetFolder = File(picturesDir, folder.name)
        val image = File(item.imagePath)
        return when {
            !folder.isDirectory || folder.isInside(picturesDir) -> item
            // One picture: it alone goes into a folder of the same name in the library.
            item.imagePath.isNotBlank() -> if (!image.isFile) {
                item
            } else {
                item.copy(
                    folderPath = targetFolder.absolutePath,
                    imagePath = placeFor(image, targetFolder, copies, taken).absolutePath,
                )
            }
            else -> {
                if (taken.add(targetFolder.absolutePath)) copies += Copy(folder, targetFolder)
                item.copy(folderPath = targetFolder.absolutePath)
            }
        }
    }

    /** Where [source] lands in [dir]: its own name, or a numbered one beside a different file of that name. */
    private fun placeFor(source: File, dir: File, copies: MutableList<Copy>, taken: MutableSet<String>): File {
        var candidate = File(dir, source.name)
        var n = 2
        while (true) {
            val samePlanned = copies.any { it.to == candidate && it.from == source }
            if (samePlanned) return candidate
            val free = candidate.absolutePath !in taken && !candidate.exists()
            val sameFile = candidate.isFile && candidate.length() == source.length() && candidate.absolutePath !in taken
            if (sameFile) return candidate
            if (free) break
            candidate = File(dir, "${source.nameWithoutExtension} ($n).${source.extension}".removeSuffix("."))
            n++
        }
        taken += candidate.absolutePath
        copies += Copy(source, candidate)
        return candidate
    }

    private fun File.isInside(dir: File): Boolean {
        val self = canonicalFile.toPath()
        val root = dir.canonicalFile.toPath()
        return self.startsWith(root)
    }
}

/** How many files and folders the schedule plays from outside the Media and Pictures folders. */
suspend fun ScheduleViewModel.libraryCopiesPending(): Int = withContext(Dispatchers.IO) {
    ScheduleMediaLibrary.plan(scheduleItems.toList(), mediaFolder().asDir(), picturesFolder().asDir()).copies.size
}

/**
 * Copies what the schedule plays from outside the Media and Pictures folders into them, and points
 * its rows at the copies. Returns how many were copied; a copy that fails leaves the rows as they
 * were and is logged, since the schedule still works from where the files are.
 */
suspend fun ScheduleViewModel.copyMediaIntoLibrary(): Int {
    val before = scheduleItems.toList()
    val plan = withContext(Dispatchers.IO) {
        ScheduleMediaLibrary.plan(before, mediaFolder().asDir(), picturesFolder().asDir())
    }
    if (plan.isEmpty) return 0
    val copied = withContext(Dispatchers.IO) {
        try {
            ScheduleMediaLibrary.copy(plan)
        } catch (e: IOException) {
            Log.warn("Schedule", "Media not copied into the library: ${e.message ?: e}")
            null
        }
    } ?: return 0
    // Only rows still as they were: one edited while the files copied keeps the edit.
    plan.items.forEachIndexed { index, item ->
        val row = _scheduleItems.indexOfFirst { it.id == item.id }
        if (row >= 0 && _scheduleItems[row] == before.getOrNull(index)) _scheduleItems[row] = item
    }
    return copied
}

private fun String.asDir(): File? = takeIf { it.isNotBlank() }?.let(::File)
