package org.churchpresenter.schedule

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.churchpresenter.core.models.schedule.RowTiming
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.Log
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.showcontrol.Action
import java.io.File
import java.io.IOException
import java.nio.file.Path
import java.time.LocalDate
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText

/** Saves to the current file if known, otherwise prompts like Save As. */
suspend fun ScheduleViewModel.saveSchedule(
    dialogTitle: String = "Save Schedule As",
    fileFilterDescription: String = "Church Presenter Schedule (*.cps)",
) {
    val existing = currentFilePath
    if (existing != null) {
        // A schedule saved by hand keeps its files: they are copied into the library first.
        copyMediaIntoLibrary()
        val file = File(existing)
        // Encoded here, where the rows are read; written off the event thread (a share can be slow).
        val text = encodedSchedule()
        withContext(Dispatchers.IO) {
            file.writeText(text)
            clearAutoSave()
        }
        CrashReporter.breadcrumb("Schedule saved (${file.name})", category = "schedule")
    } else {
        saveScheduleAs(dialogTitle, fileFilterDescription)
    }
}

/**
 * The name a new schedule is offered under: the date first, so a folder of services sorts into
 * the order they were held. [today] is a parameter only so a test does not have to move the
 * clock.
 */
internal fun ScheduleViewModel.suggestedScheduleFileName(today: LocalDate = LocalDate.now()): String =
    "$today-schedule.${Constants.EXTENSION_CPS}"

/**
 * Where Open and Save As start: the Schedules folder from System settings while it is there, or
 * null for the chooser's own start, the home folder.
 */
internal fun ScheduleViewModel.scheduleDialogStart(): Path? =
    scheduleFolder().takeIf { it.isNotBlank() }?.let(::Path)?.takeIf { it.isDirectory() }

/** Always opens a save-file dialog and serializes the schedule to a .cps file. */
suspend fun ScheduleViewModel.saveScheduleAs(
    dialogTitle: String = "Save Schedule As",
    fileFilterDescription: String = "Church Presenter Schedule (*.cps)",
) {
    val start = withContext(Dispatchers.IO) { scheduleDialogStart() }
    val file = FileChooser.platformInstance.save(
        location = start,
        suggestedName = suggestedScheduleFileName(),
        filters = listOf(FileNameExtensionFilter(fileFilterDescription, Constants.EXTENSION_CPS)),
        title = dialogTitle,
    )
    if (file != null) {
        copyMediaIntoLibrary()
        val text = encodedSchedule()
        withContext(Dispatchers.IO) {
            file.writeText(text)
            clearAutoSave()
        }
        currentFilePath = file.absolutePathString()
        CrashReporter.breadcrumb("Schedule saved as (${file.fileName})", category = "schedule")
    }
}

/** Opens an open-file dialog and loads a schedule from a .cps file. */
suspend fun ScheduleViewModel.loadSchedule(
    dialogTitle: String = "Open Schedule",
    fileFilterDescription: String = "Church Presenter Schedule (*.cps)",
) {
    if (_isFollowingRemote.value) return
    val start = withContext(Dispatchers.IO) { scheduleDialogStart() }
    val file = FileChooser.platformInstance.chooseSingle(
        path = start,
        filters = listOf(FileNameExtensionFilter(fileFilterDescription, Constants.EXTENSION_CPS)),
        title = dialogTitle,
        selectDirectory = false,
    )
    if (file == null || !file.exists()) return
    openScheduleFile(file)
}

/**
 * Loads the schedule saved at [file] in place of this one -- read off the event thread. False when it
 * cannot be read or is not a schedule; the tab then says so, as it does for one picked by hand.
 */
suspend fun ScheduleViewModel.openScheduleFile(file: Path): Boolean {
    if (_isFollowingRemote.value) return false
    return try {
        val raw = withContext(Dispatchers.IO) { file.readText() }
        val jsonText = try { ScheduleCipher.decrypt(raw) } catch (_: Exception) { raw }
        val decoded = decodeSchedule(jsonText)
        replaceSchedule(decoded, filePath = file.absolutePathString())
        CrashReporter.breadcrumb(
            "Schedule opened (${file.fileName}, ${decoded.items.size} items)",
            category = "schedule",
        )
        true
    } catch (e: CancellationException) {
        // The file dialog this runs behind is cancellable; abandoning it is not a fault.
        throw e
    } catch (e: IOException) {
        Log.warn("Schedule", "Could not read ${file.fileName}: ${e.message}")
        openFailure = ScheduleOpenFailure(file.fileName.toString(), unreadable = true)
        false
    } catch (e: IllegalArgumentException) {
        // Not a schedule: serialization errors are this type. The operator picked the file,
        // so they are the one to tell -- a web page saved under a schedule's name is not a
        // fault in the app (CHURCH-PRESENTER-DESKTOP-9N).
        Log.warn("Schedule", "${file.fileName} is not a schedule: ${e.message?.take(OPEN_FAILURE_DETAIL)}")
        openFailure = ScheduleOpenFailure(file.fileName.toString(), unreadable = false)
        false
    }
}

/** The schedule as it is written to disk: the rows, their notes and their timing. */
internal fun ScheduleViewModel.scheduleFileDocument(): ScheduleFileV2 =
    ScheduleFileV2(
        items = _scheduleItems.toList(),
        notes = _notes.toMap(),
        timing = _timing.toMap(),
        actions = _actions.toMap(),
    )

/** Try new format (v2 with notes and timing), fall back to legacy plain array. */
internal fun ScheduleViewModel.decodeSchedule(jsonText: String): DecodedSchedule =
    try {
        val schedFile = json.decodeFromString(ScheduleFileV2.serializer(), jsonText)
        DecodedSchedule(schedFile.items, schedFile.notes, schedFile.timing, schedFile.actions)
    } catch (_: Exception) {
        DecodedSchedule(json.decodeFromString(ListSerializer(ScheduleItem.serializer()), jsonText))
    }

/** Clears the schedule and forgets the current file path. */
fun ScheduleViewModel.newSchedule() {
    if (_isFollowingRemote.value) return
    replaceSchedule(DecodedSchedule(emptyList()), filePath = null)
}

/** The schedule serialized and encrypted, as a `.cps` file and the autosave both hold it. */
internal fun ScheduleViewModel.encodedSchedule(): String =
    ScheduleCipher.encrypt(json.encodeToString(ScheduleFileV2.serializer(), scheduleFileDocument()))

internal data class DecodedSchedule(
    val items: List<ScheduleItem>,
    val notes: Map<String, String> = emptyMap(),
    val timing: Map<String, RowTiming> = emptyMap(),
    val actions: Map<String, List<Action>> = emptyMap(),
)

@Serializable
internal data class ScheduleFileV2(
    val version: Int = 2,
    val items: List<ScheduleItem>,
    val notes: Map<String, String> = emptyMap(),
    /** How each row runs on its own -- start, length, repeats, end -- keyed by row id. See [RowTiming]. */
    val timing: Map<String, RowTiming> = emptyMap(),
    /**
     * What each row does when it goes live, keyed by row id. Left out of the file when no row has
     * any, so a schedule without actions still opens in a build from before them.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val actions: Map<String, List<Action>> = emptyMap(),
)

/** How much of a decoder's message goes into the log -- the start says what it choked on. */
private const val OPEN_FAILURE_DETAIL = 200

/** A schedule file Open could not use: [fileName], and whether it could not be read at all. */
data class ScheduleOpenFailure(val fileName: String, val unreadable: Boolean)
