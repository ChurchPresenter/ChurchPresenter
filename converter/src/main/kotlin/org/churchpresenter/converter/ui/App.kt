package org.churchpresenter.converter.ui

import org.churchpresenter.hosanna.composables.surface.Panel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import org.churchpresenter.theme.DefaultAppShapes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.converter.bible.EasyWorshipBible
import org.churchpresenter.converter.song.findFormatInputs
import org.churchpresenter.converter.song.inputSize
import org.churchpresenter.converter.song.matchesFormat
import org.churchpresenter.converter.song.outputNamesFor
import org.churchpresenter.converter.song.SongFormatConverter
import org.churchpresenter.converter.song.SongPreviewInfo
import org.churchpresenter.converter.song.SpsToSongConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.filechooser.FileFilter
import javax.swing.filechooser.FileNameExtensionFilter
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing20

internal val ButtonShape = DefaultAppShapes.chip

/** Cards and forms stop widening past this — on a wide window a full-bleed row reads as empty band. */
internal val CONTENT_MAX_WIDTH = 820.dp

/**
 * Which tab the converter opens on.
 *
 * Named because callers outside this module choose one: the setup wizard's song step sends the user
 * straight to [SONGS], and landing them on Bibles instead reads as the button having missed.
 */
object ConverterTab {
    const val BIBLES = 0
    const val SONGS = 1
    const val DUPLICATES = 2
    const val RENAME = 3
    const val ALIAS = 4
}

@Composable
fun App(
    initialTab: Int = ConverterTab.BIBLES,
    /** A [SongSources] id for the Songs tab to open on; a hidden or unknown one opens the default. */
    initialSongSource: String? = null,
    onConverted: (sourceId: String) -> Unit = {},
    /** ChurchPresenter's song library folder, where an import offers to put its song book; blank standalone. */
    songsDirectory: String = "",
    /** ChurchPresenter's Bibles folder, where the Bible converter writes by default; blank standalone. */
    biblesDirectory: String = "",
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    val tabs = listOf(Strings.tabBibles, Strings.tabSongs, Strings.tabDuplicates, Strings.tabRename, Strings.tabAlias)
    LaunchedEffect(Unit) { FileChooserWarmUp.app.run() }

    Panel(
        modifier = Modifier.fillMaxSize(),
        color = AppTheme.colors.background,
        contentColor = AppTheme.colors.onBackground,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ConverterTabRow(tabs, selectedTab) { selectedTab = it }

            when (selectedTab) {
                0 -> CompositionLocalProvider(LocalBibleLibraryDirectory provides biblesDirectory) {
                    BibleConverterTab(onConverted)
                }
                1 -> CompositionLocalProvider(LocalSongLibraryDirectory provides songsDirectory) {
                    SongsTab(onConverted, initialSongSource)
                }
                2 -> DuplicateFinderTab()
                3 -> BulkRenameTab()
                4 -> SongAliasTab()
            }
        }
    }
}

enum class ConvertState { SELECT, PREVIEW, CONVERTING, DONE }

const val BIBLE_CONVERSION = "bible"

internal fun List<String>.anyConverted(): Boolean = any { it.startsWith("OK:") }

// =============================================================================
// Shared UI components
// =============================================================================

data class PreviewItem(
    val inputName: String,
    val inputPath: String,
    val outputName: String,
    val outputPath: String,
    val details: String,
    val willOverwrite: Boolean
)

data class SpsPreviewData(
    val songbookName: String,
    val songCount: Int,
    val outputFolder: String,
    val folderExists: Boolean,
    val sampleTitles: List<String>,
    val error: String? = null
)

@Composable
internal fun PreviewRow(item: PreviewItem) {
    Panel(
        shape = AppTheme.shapes.l,
        modifier = Modifier.fillMaxWidth().padding(vertical = spacing04),
        color = AppTheme.colors.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(spacing10)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.InsertDriveFile, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(item.inputName, style = AppTheme.typography.body)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(14.dp), tint = AppTheme.colors.primary)
                Spacer(Modifier.width(8.dp))
                Text(item.outputName, style = AppTheme.typography.body, color = AppTheme.colors.primary)
            }
            if (item.details.isNotBlank()) {
                Text(item.details, style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant, modifier = Modifier.padding(
                        start = spacing20, top = spacing02,
                    ))
            }
            if (item.willOverwrite) {
                Text(Strings.outputOverwrite, style = AppTheme.typography.caption,
                    color = AppTheme.colors.error, modifier = Modifier.padding(start = spacing20, top = spacing02))
            }
            Text(item.outputPath,
                style = AppTheme.typography.caption.copy(fontFamily = AppTheme.typography.code.fontFamily),
                color = AppTheme.colors.onSurfaceVariant, modifier = Modifier.padding(
                    start = spacing20, top = spacing02,
                ))
        }
    }
}

@Composable
internal fun LogLine(msg: String) {
    val color = if (msg.startsWith("ERROR")) AppTheme.colors.error else AppTheme.colors.onSurface
    Text(msg, style = AppTheme.typography.caption, color = color)
}

// =============================================================================
// Preview builders
// =============================================================================

/** Words the converter layer's structured preview data, which carries no strings of its own. */
private fun describePreview(info: SongPreviewInfo): String {
    val parts = mutableListOf<String>()
    if (info.title.isNotBlank()) parts.add("\"${info.title}\"")
    if (info.sectionCount > 0) parts.add(Strings.sectionCount(info.sectionCount))
    if (info.songCount > 0) parts.add(Strings.songCount(info.songCount))
    if (info.verseOrder.isNotEmpty()) parts.add(Strings.verseOrderPrefix(info.verseOrder.joinToString(", ")))
    return parts.joinToString(" | ")
}

internal fun buildFormatPreview(
    format: SongFormatConverter,
    files: List<File>,
    outputDir: File?
): List<PreviewItem> {
    return files.zip(format.outputNamesFor(files, outputDir)) { file, outputName ->
        val outDir = outputDir ?: file.parentFile
        val outFile = File(outDir, outputName)
        val details = try {
            describePreview(format.describe(file))
        } catch (e: Exception) {
            Strings.parseError(e.message.orEmpty())
        }
        PreviewItem(file.name, file.absolutePath, outFile.name, outFile.absolutePath, details, outFile.exists())
    }
}

internal fun buildSpsPreview(spsFile: File, outputDir: File): SpsPreviewData {
    return try {
        val result = SpsToSongConverter.parse(spsFile)
        val folderName = SpsToSongConverter.getTargetFolderName(spsFile)
        val targetFolder = File(outputDir, folderName)
        val titles = result.songs.map { "${it.number.padStart(4, '0')} - ${it.title}" }
        SpsPreviewData(result.songbookName, result.songs.size, targetFolder.absolutePath, targetFolder.exists(), titles)
    } catch (e: Exception) {
        SpsPreviewData("", 0, "", false, emptyList(), error = e.message)
    }
}

internal fun buildBiblePreview(files: List<File>, outputDir: File?): List<PreviewItem> {
    return files.map { file ->
        val outDir = outputDir ?: file.parentFile
        val outFile = File(outDir, file.nameWithoutExtension + ".spb")
        val details = try {
            val bible = EasyWorshipBible.parseAny(file)
            val parts = mutableListOf<String>()
            parts.add("\"${bible.name}\"")
            parts.add("${bible.books.size} book(s)")
            val totalVerses = bible.books.sumOf { b -> b.chapters.sumOf { c -> c.verses.size } }
            parts.add("$totalVerses verses")
            if (bible.language != null) parts.add("lang: ${bible.language}")
            parts.joinToString(" | ")
        } catch (e: Exception) { "Parse error: ${e.message}" }
        PreviewItem(file.name, file.absolutePath, outFile.name, outFile.absolutePath, details, outFile.exists())
    }
}

// =============================================================================
// File pickers
// =============================================================================

private val defaultDir: File = File(System.getProperty("user.home"), "Downloads")

/** File-chooser filter label: the product name and its extension, both untranslated by nature. */
private fun pickerLabel(source: SongSource): String = "${source.name} (${source.ext})"

/**
 * Whether the person approved the chooser [show] opened.
 *
 * The Windows look and feel's file pane can throw a NullPointerException from inside the dialog's
 * own event loop -- it repaints the list selection on a focus change and finds no cell there
 * (CHURCH-PRESENTER-DESKTOP-9R). That takes the dialog down with it; the pick is treated as
 * cancelled, so the button can simply be pressed again instead of the converter crashing.
 */
@Suppress("TooGenericExceptionCaught")
internal fun approved(show: () -> Int): Boolean = try {
    show() == JFileChooser.APPROVE_OPTION
} catch (_: NullPointerException) {
    false
}

/**
 * Builds the run's [JFileChooser] off the event thread, once a run, on Windows.
 *
 * The first chooser a run builds asks the Windows shell for the places bar's folders and icons, and
 * on a slow disk or a busy shell that takes seconds -- on the event thread, before the dialog even
 * opens. The chooser built here is the one every pick reuses ([obtainChooser]), so a pick made
 * while it is still building waits for it instead of building a second one beside it.
 */
internal class FileChooserWarmUp(
    private val os: String = System.getProperty("os.name").orEmpty(),
    private val build: () -> Unit = { obtainChooser() },
) {
    @Volatile private var done = false

    /** Warms the chooser if this is Windows and it has not been warmed yet. */
    suspend fun run() {
        if (done || !os.startsWith("Windows")) return
        done = true
        withContext(Dispatchers.IO) { build() }
    }

    companion object {
        /** The run's own warm-up, shared by every converter window it opens. */
        val app = FileChooserWarmUp()
    }
}

/** Where the tabs get the files and folders a person picks; the system file choosers in the app. */
interface ConverterPickers {
    fun files(description: String, vararg extensions: String, multiSelection: Boolean): List<File>
    fun directory(): File?
    fun sourceFiles(source: SongSource, format: SongFormatConverter): List<File>
}

internal object SwingPickers : ConverterPickers {
    override fun files(description: String, vararg extensions: String, multiSelection: Boolean): List<File> =
        pickFiles(description, *extensions, multiSelection = multiSelection)

    override fun directory(): File? = pickDirectory()

    override fun sourceFiles(source: SongSource, format: SongFormatConverter): List<File> =
        pickSourceFiles(source, format)
}

/** The pickers the converter's tabs use; a test or a demo recording provides its own. */
val LocalConverterPickers = staticCompositionLocalOf<ConverterPickers> { SwingPickers }

/**
 * The one [JFileChooser] every pick reuses, set back to a plain single-file chooser each time.
 *
 * Building a chooser on Windows installs its look and asks the shell for its folders, which took
 * seconds on the event thread on every pick (CHURCH-PRESENTER-DESKTOP-GN, -K1) -- the warm-up only
 * saved the first. Kept, the second pick costs nothing to build, and opens where the last one left.
 */
private var sharedChooser: JFileChooser? = null
private val chooserLock = Any()

/** The shared chooser, built once: by the warm-up if it got there first, else by the first pick. */
internal fun obtainChooser(): JFileChooser = synchronized(chooserLock) {
    sharedChooser ?: JFileChooser(defaultDir).also { sharedChooser = it }
}

private fun freshChooser(): JFileChooser {
    val chooser = obtainChooser()
    chooser.resetChoosableFileFilters()
    chooser.isAcceptAllFileFilterUsed = true
    chooser.fileSelectionMode = JFileChooser.FILES_ONLY
    chooser.isMultiSelectionEnabled = false
    chooser.selectedFiles = emptyArray()
    chooser.selectedFile = null
    return chooser
}

internal fun pickFiles(description: String, vararg extensions: String, multiSelection: Boolean): List<File> {
    val chooser = freshChooser().apply {
        fileFilter = FileNameExtensionFilter(description, *extensions)
        isMultiSelectionEnabled = multiSelection
        dialogTitle = Strings.selectDialog(description)
    }
    return if (approved { chooser.showOpenDialog(null) }) {
        if (multiSelection) chooser.selectedFiles.toList() else listOfNotNull(chooser.selectedFile)
    } else emptyList()
}

internal fun pickDirectory(): File? {
    val chooser = freshChooser().apply {
        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        dialogTitle = Strings.selectFolder
    }
    return if (approved { chooser.showOpenDialog(null) }) chooser.selectedFile else null
}

/** The Bibles under [dir] the converter reads: Zefania XML and EasyWorship `.ewb`. */
internal fun findXmlFilesRecursive(dir: File): List<File> =
    (findFilesRecursive(dir, "xml") + findFilesRecursive(dir, EasyWorshipBible.EXTENSION)).sortedBy { it.absolutePath }

private fun findFilesRecursive(dir: File, extension: String): List<File> =
    dir.walkTopDown()
        .filter { it.isFile && it.extension.equals(extension, ignoreCase = true) }
        .sortedBy { it.absolutePath }
        .toList()

/**
 * The file picker for one song format.
 *
 * Formats whose files usually carry no extension — OpenSong writes a bare name — get a filter that
 * accepts those too, because an extension filter hides every one of their songs and the panel then
 * looks like it works while converting nothing.
 *
 * One known gap: a `.key` saved as a **package directory** rather than a zip is entered by this
 * chooser rather than selected, because the filter accepts every directory so the tree stays
 * navigable. Keynote writes the zip form by default, and "select folder" takes either — see
 * [findFormatInputs] — so the remedy is to point at the enclosing folder. Making bundles
 * selectable here means a non-traversable `FileSystemView`, which would change the chooser for
 * every format on this screen.
 */
internal fun pickSourceFiles(source: SongSource, format: SongFormatConverter): List<File> {
    val label = pickerLabel(source)
    val chooser = freshChooser().apply {
        fileFilter = object : FileFilter() {
            override fun accept(file: File): Boolean = file.isDirectory || matchesFormat(file, format)
            override fun getDescription(): String = label
        }
        isMultiSelectionEnabled = format.allowsMultipleFiles
        dialogTitle = Strings.selectDialog(label)
    }
    return if (approved { chooser.showOpenDialog(null) }) {
        if (format.allowsMultipleFiles) chooser.selectedFiles.toList() else listOfNotNull(chooser.selectedFile)
    } else emptyList()
}

/** How many of the chosen files the "source files" card lists before it stops. */
internal const val FILE_LIST_LIMIT = 200

/**
 * The rows the "source files" card lists for [files], each with its size.
 *
 * Reads the disk — a Keynote package is walked to sum its contents — so it runs off the event
 * thread; [rememberSelectedEntries] is the composable side.
 */
internal fun selectedEntries(files: List<File>): List<SelectedEntry> =
    files.take(FILE_LIST_LIMIT).map { SelectedEntry(it.name, formatFileSize(inputSize(it))) }

/**
 * [selectedEntries] for the files just chosen, worked out on [Dispatchers.IO].
 *
 * Until the sizes are in, each row shows its name alone — the names need no disk access.
 */
@Composable
internal fun rememberSelectedEntries(files: List<File>): List<SelectedEntry> =
    produceState(files.take(FILE_LIST_LIMIT).map { SelectedEntry(it.name, "") }, files) {
        value = withContext(Dispatchers.IO) { selectedEntries(files) }
    }.value

internal fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format(Locale.ROOT, "%d KB", bytes / 1024)
    else -> String.format(Locale.ROOT, "%d B", bytes)
}

// =============================================================================
// Diff engine
// =============================================================================

enum class DiffType { SAME, ADD, DEL }

data class SideBySideRow(
    val leftNum: Int? = null,
    val leftText: String? = null,
    val leftType: DiffType = DiffType.SAME,
    val rightNum: Int? = null,
    val rightText: String? = null,
    val rightType: DiffType = DiffType.SAME
)

/** LCS-based side-by-side diff with aligned matching lines. */
internal fun computeSideBySide(leftLines: List<String>, rightLines: List<String>): List<SideBySideRow> {
    val n = leftLines.size
    val m = rightLines.size

    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in 1..n) {
        for (j in 1..m) {
            dp[i][j] = if (leftLines[i - 1] == rightLines[j - 1]) dp[i - 1][j - 1] + 1
            else maxOf(dp[i - 1][j], dp[i][j - 1])
        }
    }

    // Backtrack to get edit operations
    data class Op(val type: DiffType, val text: String, val li: Int, val ri: Int)
    val ops = mutableListOf<Op>()
    var i = n; var j = m
    while (i > 0 || j > 0) {
        when {
            i > 0 && j > 0 && leftLines[i - 1] == rightLines[j - 1] -> {
                ops.add(Op(DiffType.SAME, leftLines[i - 1], i, j)); i--; j--
            }
            j > 0 && (i == 0 || dp[i][j - 1] >= dp[i - 1][j]) -> {
                ops.add(Op(DiffType.ADD, rightLines[j - 1], 0, j)); j--
            }
            else -> {
                ops.add(Op(DiffType.DEL, leftLines[i - 1], i, 0)); i--
            }
        }
    }
    ops.reverse()

    // Convert to side-by-side rows, pairing adjacent DEL+ADD as modifications
    val rows = mutableListOf<SideBySideRow>()
    var idx = 0
    while (idx < ops.size) {
        val op = ops[idx]
        when (op.type) {
            DiffType.SAME -> {
                rows.add(SideBySideRow(op.li, op.text, DiffType.SAME, op.ri, op.text, DiffType.SAME))
                idx++
            }
            DiffType.DEL -> {
                // Collect consecutive DELs and ADDs to pair them
                val dels = mutableListOf<Op>()
                while (idx < ops.size && ops[idx].type == DiffType.DEL) { dels.add(ops[idx]); idx++ }
                val adds = mutableListOf<Op>()
                while (idx < ops.size && ops[idx].type == DiffType.ADD) { adds.add(ops[idx]); idx++ }
                val maxLen = maxOf(dels.size, adds.size)
                for (k in 0 until maxLen) {
                    val d = dels.getOrNull(k)
                    val a = adds.getOrNull(k)
                    rows.add(SideBySideRow(
                        leftNum = d?.li, leftText = d?.text, leftType = if (d != null) DiffType.DEL else DiffType.SAME,
                        rightNum = a?.ri, rightText = a?.text,
                            rightType = if (a != null) DiffType.ADD else DiffType.SAME
                    ))
                }
            }
            DiffType.ADD -> {
                rows.add(SideBySideRow(rightNum = op.ri, rightText = op.text, rightType = DiffType.ADD))
                idx++
            }
        }
    }
    return rows
}
