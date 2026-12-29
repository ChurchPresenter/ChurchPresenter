package org.churchpresenter.converter.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.converter.song.EasyWorshipConverter
import org.churchpresenter.converter.song.EasyWorshipSong
import org.churchpresenter.converter.song.SongFormatConverters
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import org.churchpresenter.hosanna.composables.selection.CheckboxControl
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import java.io.File

/** ChurchPresenter's song library folder when the converter runs inside the app; blank standalone. */
val LocalSongLibraryDirectory = compositionLocalOf { "" }

/** ChurchPresenter's Bibles folder, where the Bible converter writes by default; blank standalone. */
val LocalBibleLibraryDirectory = compositionLocalOf { "" }

/** The song book an EasyWorship import is written into, inside the song library. */
private const val EASYWORSHIP_SONG_BOOK = "EasyWorship"

/** The songs of [all] whose title or author holds [query], by their index in [all]. */
internal fun filterSongs(all: List<EasyWorshipSong>, query: String): List<Int> {
    val q = query.trim()
    return all.indices.filter { q.isEmpty() || all[it].title.contains(q, true) || all[it].author.contains(q, true) }
}

/**
 * EasyWorship: open a library, tick the songs wanted -- or all of them -- and import them into a song
 * book of their own. The library is read once, off the event thread; the list shown is the songs as
 * the converter will write them, titled and credited as EasyWorship had them.
 */
@Composable
internal fun EasyWorshipPanel(source: SongSource, onConverted: (sourceId: String) -> Unit) {
    val pickers = LocalConverterPickers.current
    val library = LocalSongLibraryDirectory.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf<File?>(null) }
    var songs by remember { mutableStateOf<List<EasyWorshipSong>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var query by remember { mutableStateOf("") }
    var outputDir by remember(library) {
        mutableStateOf(library.takeIf { it.isNotBlank() }?.let { File(it, EASYWORSHIP_SONG_BOOK) })
    }
    var log by remember { mutableStateOf<List<String>>(emptyList()) }
    var done by remember { mutableStateOf<String?>(null) }

    fun open(file: File?) {
        file ?: return
        input = file; songs = null; error = null; log = emptyList(); done = null; loading = true
        scope.launch {
            val read = withContext(Dispatchers.IO) { runCatching { EasyWorshipConverter.parse(file) } }
            loading = false
            read.onSuccess { found ->
                songs = found
                selected = found.indices.toSet()
                if (found.isEmpty()) error = Strings.ewNoSongs(file.name)
            }.onFailure { error = it.message ?: it.toString() }
        }
    }

    fun import() {
        val all = songs ?: return
        val destination = outputDir ?: return
        val chosen = all.indices.filter { it in selected }.map { all[it] }
        loading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { EasyWorshipConverter.write(chosen, destination) }
            loading = false
            log = result.outputFiles.map { "OK: ${it.name}" } + result.errors.map { "ERROR: $it" }
            done = Strings.ewImported(result.outputFiles.size, destination.absolutePath)
            if (result.outputFiles.isNotEmpty()) onConverted(source.id)
        }
    }

    val all = songs.orEmpty()
    val shown = remember(all, query) { filterSongs(all, query) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                StepHeader(index = 1, complete = songs != null, label = Strings.ewStepLibrary)
                FileDropZone(input?.absolutePath ?: Strings.ewLibraryHint, source.accepts) {
                    StandardButton(
                        text = Strings.ewChooseFile,
                        onClick = {
                            open(pickers.sourceFiles(source, SongFormatConverters.byId(source.id)).firstOrNull())
                        },
                        icon = rememberVectorPainter(Icons.Default.FileOpen),
                    )
                    StandardButton(
                        text = Strings.ewChooseFolder,
                        onClick = { open(pickers.directory()) },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                        icon = rememberVectorPainter(Icons.Default.Folder),
                    )
                }
                if (loading && songs == null) ConversionProgressRow(Strings.ewLoading, null)
                error?.let { Text(it, color = AppTheme.colors.error, style = AppTheme.typography.caption) }
            }
        }
        if (all.isNotEmpty()) {
            // The output folder comes before the list: the list can be long, and the folder is easy
            // to miss below it.
            item {
                Column {
                    StepHeader(index = 2, complete = outputDir != null, label = Strings.ewStepDestination)
                    DestinationRow(
                        path = outputDir?.absolutePath ?: Strings.chooseOutputFolder,
                        chosen = outputDir != null,
                        warning = null,
                        onBrowse = { pickers.directory()?.let { outputDir = it } },
                    )
                }
            }
            item {
                StepHeader(index = 3, complete = selected.isNotEmpty(), label = Strings.ewStepPick)
                PickerBar(
                    query = query,
                    onQuery = { query = it },
                    count = Strings.ewSelectedCount(selected.size, all.size),
                    onAll = { selected = selected + shown },
                    onNone = { selected = selected - shown.toSet() },
                )
            }
            items(shown, key = { it }) { index ->
                SongRow(all[index], index in selected) { on ->
                    selected = if (on) selected + index else selected - index
                }
            }
            item {
                StandardButton(
                    text = Strings.ewImport(selected.size),
                    onClick = { import() },
                    enabled = selected.isNotEmpty() && outputDir != null && !loading,
                )
            }
        }
        done?.let { message ->
            item { Text(message, style = AppTheme.typography.subtitle, color = AppTheme.colors.primary) }
            items(log.filter { it.startsWith("ERROR") }) { LogLine(it) }
        }
    }
}

@Composable
private fun PickerBar(query: String, onQuery: (String) -> Unit, count: String, onAll: () -> Unit, onNone: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextField(
            value = query,
            onValueChange = onQuery,
            placeholder = Strings.ewSearch,
            leadingIcon = rememberVectorPainter(Icons.Default.Search),
            modifier = Modifier.weight(1f),
        )
        StandardButton(
            text = Strings.ewSelectAll,
            onClick = onAll,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        StandardButton(
            text = Strings.ewSelectNone,
            onClick = onNone,
            hierarchy = ButtonHierarchy.Secondary,
            intent = ButtonIntent.Neutral,
        )
        Text(count, style = AppTheme.typography.label, color = AppTheme.colors.onSurfaceVariant)
    }
}

@Composable
private fun SongRow(song: EasyWorshipSong, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) { onChecked(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CheckboxControl(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(song.title.ifBlank { "—" }, style = AppTheme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = listOf(song.author, song.ccli.takeIf { it.isNotBlank() }?.let { "CCLI $it" }.orEmpty())
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (detail.isNotEmpty()) {
                Text(
                    detail,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            "${song.sections.size}",
            style = AppTheme.typography.captionSmall,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}
