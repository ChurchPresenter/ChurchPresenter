package org.churchpresenter.converter.viewmodel

import org.churchpresenter.converter.ui.ConvertState
import org.churchpresenter.converter.ui.anyConverted
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.converter.song.SongFormatConverter
import org.churchpresenter.converter.song.findFormatInputs
import java.io.File

/**
 * What one source format does for a [ConversionViewModel]: how it previews a set of files, and how it
 * converts them. Both run on the IO dispatcher, never on the event thread.
 *
 * @param P what the preview step produces (a list of rows, a song-book summary, extracted text).
 */
interface ConversionJob<P> {
    /** Reads [files] and describes what converting them into [destination] would do. */
    fun preview(files: List<File>, destination: File?): P

    /**
     * Prepares a run over [files] (names that need every file at once are worked out here) and returns the
     * function that converts one file into its OK/ERROR log lines.
     */
    fun converterFor(files: List<File>, destination: File?): (File) -> List<String>
}

/**
 * The state and the work behind one conversion panel: which files were chosen, where they go, the preview,
 * the progress and the log. The panel only draws this and forwards clicks, so a long read or a big folder
 * walk can never run on, or hold up, the window's event thread.
 *
 * @param scope owns every launched job; cancelling it (the panel leaving the screen) stops a run in flight.
 * @param job the format's preview and conversion.
 * @param io the dispatcher the file work runs on.
 * @param onConverted told once per run that converted at least one file.
 */
@Stable
class ConversionViewModel<P>(
    private val scope: CoroutineScope,
    private val job: ConversionJob<P>,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val onConverted: () -> Unit,
) {
    var files by mutableStateOf<List<File>>(emptyList())
        private set
    var summary by mutableStateOf("")
        private set
    var outputDir by mutableStateOf<File?>(null)
        private set
    var preview by mutableStateOf<P?>(null)
        private set
    var log by mutableStateOf<List<String>>(emptyList())
        private set
    var state by mutableStateOf(ConvertState.SELECT)
        private set
    var completed by mutableStateOf(0)
        private set
    var previewing by mutableStateOf(false)
        private set

    /** Takes [picked] as the input files, described by [label]; an empty pick changes nothing. */
    fun choose(picked: List<File>, label: String) {
        if (picked.isEmpty()) return
        files = picked
        summary = label
        clearResults()
    }

    /** Walks [dir] for [format]'s inputs on the IO dispatcher, then chooses what it found. */
    fun chooseFolder(dir: File, format: SongFormatConverter, label: (List<File>) -> String) {
        scope.launch {
            val picked = withContext(io) { findFormatInputs(dir, format) }
            choose(picked, label(picked))
        }
    }

    /** Walks [dir] with [find] on the IO dispatcher, then chooses what it found. */
    fun chooseFolder(dir: File, find: (File) -> List<File>, label: (List<File>) -> String) {
        scope.launch {
            val picked = withContext(io) { find(dir) }
            choose(picked, label(picked))
        }
    }

    /** Leaves the preview and returns to choosing, keeping the files. */
    fun backToSelect() {
        preview = null
        state = ConvertState.SELECT
    }

    /** Sets the folder converted files are written to. */
    fun chooseOutputDir(dir: File) {
        outputDir = dir
    }

    /** Forgets the chosen files and every result. */
    fun startOver() {
        files = emptyList()
        summary = ""
        clearResults()
    }

    /** Builds the preview off the event thread; a result that arrives after the files changed is dropped. */
    fun runPreview() {
        val chosen = files
        val destination = outputDir
        state = ConvertState.CONVERTING
        previewing = true
        scope.launch {
            val built = withContext(io) { job.preview(chosen, destination) }
            previewing = false
            if (files == chosen && state == ConvertState.CONVERTING) {
                preview = built
                state = ConvertState.PREVIEW
            }
        }
    }

    /** Converts every chosen file off the event thread, counting progress and collecting the log. */
    fun runConvert() {
        val chosen = files
        val destination = outputDir
        state = ConvertState.CONVERTING
        completed = 0
        scope.launch {
            val convertOne = withContext(io) { job.converterFor(chosen, destination) }
            val messages = mutableListOf<String>()
            for (file in chosen) {
                messages += withContext(io) { convertOne(file) }
                completed++
            }
            log = messages
            if (messages.anyConverted()) onConverted()
            state = ConvertState.DONE
        }
    }

    private fun clearResults() {
        preview = null
        log = emptyList()
        state = ConvertState.SELECT
        completed = 0
        previewing = false
    }
}
