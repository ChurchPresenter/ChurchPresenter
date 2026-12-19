package org.churchpresenter.converter.ui

import org.churchpresenter.converter.viewmodel.ConversionJob
import org.churchpresenter.converter.viewmodel.ConversionViewModel
import org.churchpresenter.hosanna.composables.surface.Panel
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Transform
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.churchpresenter.converter.song.DocumentTextExtractor
import org.churchpresenter.converter.song.MarkdownToSongConverter
import org.churchpresenter.converter.song.outputNamesFor
import org.churchpresenter.converter.song.ParsedSong
import org.churchpresenter.converter.song.DocumentFormat
import org.churchpresenter.converter.song.SoftProjectorFormat
import org.churchpresenter.converter.song.SongFormatConverter
import org.churchpresenter.converter.song.SongFormatConverters
import org.churchpresenter.converter.song.SpsToSongConverter
import java.io.File
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.field.SearchField
import org.churchpresenter.hosanna.composables.chip.FilterChip
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.theme.spacing20
import org.churchpresenter.theme.spacing28

// =============================================================================
// Songs Tab — "convert from" rail plus a stepped conversion panel
// =============================================================================

@Composable
fun SongsTab(onConverted: (sourceId: String) -> Unit = {}, initialSourceId: String? = null) {
    var query by remember { mutableStateOf("") }
    var selectedId by remember {
        mutableStateOf(initialSourceId?.takeIf { id -> SongSources.visible.any { it.id == id } } ?: SongSources.default.id)
    }
    val source = SongSources.byId(selectedId)

    Row(modifier = Modifier.fillMaxSize()) {
        SourceRail(
            query = query,
            onQueryChange = { query = it },
            selectedId = selectedId,
            onSelect = { selectedId = it },
            modifier = Modifier.width(274.dp).fillMaxHeight()
        )
        VerticalDivider()
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            SourceHeader(source)
            when (source.id) {
                SongSources.SOFTPROJECTOR -> SoftProjectorPanel(onConverted)
                SongSources.DOCUMENTS -> DocumentsPanel(source, onConverted)
                SongSources.EASYWORSHIP -> EasyWorshipPanel(source, onConverted)
                else -> BatchFilePanel(source, SongFormatConverters.byId(source.id), onConverted)
            }
        }
    }
}

/** The searchable "Convert from" list of every format people migrate from. */
@Composable
private fun SourceRail(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val matches = SongSources.matching(query)
    Column(modifier = modifier.background(AppTheme.colors.surfaceContainerLow)) {
        Column(modifier = Modifier.padding(start = spacing12, end = spacing12, top = spacing10, bottom = spacing08)) {
            Text(
                Strings.convertFrom.uppercase(),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = Strings.searchFormats,
                clearContentDescription = Strings.clear,
                modifier = Modifier.fillMaxWidth(),
                compact = true,
            )
        }
        if (matches.isEmpty()) {
            Text(
                Strings.noFormatMatches(query),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = spacing12, vertical = spacing28),
                textAlign = TextAlign.Center
            )
            return@Column
        }
        val railState = rememberLazyListState()
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = railState,
                modifier = Modifier.fillMaxSize().padding(start = spacing08, end = spacing08, bottom = spacing12)
            ) {
                for (group in SourceGroup.entries) {
                    val items = matches.filter { it.group == group }
                    if (items.isEmpty()) continue
                    item(key = "group_${group.name}") { RailGroupLabel(SongSources.groupLabel(group)) }
                    items(items.size, key = { items[it].id }) { index ->
                        val entry = items[index]
                        SourceRailRow(entry, entry.id == selectedId) { onSelect(entry.id) }
                        Spacer(Modifier.height(2.dp))
                    }
                    item(key = "gap_${group.name}") { Spacer(Modifier.height(10.dp)) }
                }
                item(key = "request_format") {
                    Spacer(Modifier.height(2.dp))
                    RequestFormatNote()
                }
            }
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                adapter = rememberScrollbarAdapter(railState)
            )
        }
    }
}

/** Identity strip above the conversion steps: which format, and what it turns into. */
@Composable
private fun SourceHeader(source: SongSource) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = spacing16, end = spacing16, top = spacing16, bottom = spacing12,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing12)
        ) {
            SourceInitialsTile(source.initials, selected = true, size = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing08)
                ) {
                    Text(
                        source.name,
                        style = AppTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                    )
                    ExtensionBadge(source.ext)
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(14.dp),
                        tint = AppTheme.colors.onSurfaceVariant
                    )
                    ExtensionBadge(".song", emphasized = true)
                }
                Text(
                    source.description,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing02)
                )
            }
        }
        HorizontalDivider()
    }
}

/**
 * Steps 1–2 plus the action bar for any format that converts a list of input files into one
 * `.song` file each — SongBeamer and Free Worship today.
 */
@Composable
private fun BatchFilePanel(
    source: SongSource,
    format: SongFormatConverter,
    onConverted: (sourceId: String) -> Unit,
) {
    val pickers = LocalConverterPickers.current
    val scope = rememberCoroutineScope()
    val model = remember(source.id) { ConversionViewModel(scope, BatchFileJob(format)) { onConverted(source.id) } }
    val files = model.files
    val outputDir = model.outputDir
    val state = model.state
    val log = model.log
    val previewItems = model.preview.orEmpty()
    val summary = model.summary

    fun choose(picked: List<File>, label: String) = model.choose(picked, label)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing16, end = spacing16, top = spacing16, bottom = spacing20),
        verticalArrangement = Arrangement.spacedBy(spacing12)
    ) {
        item {
            Column {
                StepHeader(
                    index = 1,
                    complete = files.isNotEmpty(),
                    label = Strings.stepSourceFiles,
                    hint = if (files.isEmpty()) source.ext else ""
                )
                if (files.isEmpty()) {
                    FileDropZone(Strings.dropFilesHere(source.ext), source.accepts) {
                        StandardButton(
                            text = Strings.selectFiles,
                            icon = rememberVectorPainter(Icons.Default.FileOpen),
                            onClick = {
                            val picked = pickers.sourceFiles(source, format)
                            choose(picked, Strings.filesSelected(picked.size))
                        },
                        )
                        StandardButton(
                            text = Strings.selectFolder,
                            icon = rememberVectorPainter(Icons.Default.Folder),
                            onClick = {
                            val dir = pickers.directory() ?: return@StandardButton
                            // Walked on IO: a big or network folder held the window while it was searched
                            // (CHURCH-PRESENTER-DESKTOP-ZD).
                            model.chooseFolder(dir, format) { Strings.folderSelected(dir.absolutePath, it.size) }
                        },
                            hierarchy = ButtonHierarchy.Secondary,
                            intent = ButtonIntent.Neutral,
                        )
                    }
                } else {
                    SelectedFilesCard(
                        summary = summary,
                        entries = rememberSelectedEntries(files),
                        onChange = {
                            val picked = pickers.sourceFiles(source, format)
                            choose(picked, Strings.filesSelected(picked.size))
                        },
                        onClear = { model.startOver() }
                    )
                }
            }
        }

        item {
            Column {
                StepHeader(index = 2, complete = outputDir != null, label = Strings.stepDestination)
                val needsFolder = format.needsOutputFolder
                DestinationRow(
                    path = outputDir?.absolutePath
                        ?: if (needsFolder) Strings.chooseOutputFolder else Strings.sameAsInput,
                    chosen = outputDir != null,
                    warning = if (needsFolder && outputDir == null) Strings.outputManyFilesWarning else null,
                    onBrowse = { pickers.directory()?.let { model.chooseOutputDir(it) } }
                )
            }
        }

        item {
            ConversionActionBar(
                state = state,
                canPreview = files.isNotEmpty(),
                canConvert = files.isNotEmpty() && (outputDir != null || !format.needsOutputFolder),
                convertLabel = if (state == ConvertState.PREVIEW) Strings.convertNFiles(files.size) else Strings.convert,
                doneLabel = if (state == ConvertState.DONE) Strings.nConverted(log.count { it.startsWith("OK") }) else null,
                onPreview = { model.runPreview() },
                onConvert = { model.runConvert() },
                onStartOver = { model.startOver() }
            )
        }

        if (state == ConvertState.CONVERTING) {
            item {
                ConversionProgressRow(
                    Strings.convertingFiles(files.size),
                    if (files.isEmpty() || model.previewing) null else model.completed.toFloat() / files.size
                )
            }
        }

        if (state == ConvertState.PREVIEW && previewItems.isNotEmpty()) {
            item { Text(Strings.previewLabel, style = AppTheme.typography.subtitle) }
            items(previewItems) { item -> PreviewRow(item) }
        }
        if (state == ConvertState.DONE && log.isNotEmpty()) {
            item {
                val ok = log.count { it.startsWith("OK") }
                val err = log.count { it.startsWith("ERROR") }
                Text(
                    Strings.doneConverted(ok, err),
                    style = AppTheme.typography.subtitle,
                    color = if (err > 0) AppTheme.colors.error else AppTheme.colors.primary
                )
            }
            items(log) { msg -> LogLine(msg) }
        }
    }
}

/**
 * SoftProjector: every chosen `.sps` song book explodes into a folder of `.song` files.
 *
 * Kept apart from the generic panel because a song book previews as a list of the songs inside it
 * rather than as one output file — but it takes several books at once, since a church migrating off
 * SoftProjector has one file per songbook and converting them one at a time is the whole job done
 * by hand.
 */
@Composable
private fun SoftProjectorPanel(onConverted: (sourceId: String) -> Unit) {
    val pickers = LocalConverterPickers.current
    val spsSource = SongSources.byId(SongSources.SOFTPROJECTOR)
    val scope = rememberCoroutineScope()
    val model = remember { ConversionViewModel(scope, SoftProjectorJob()) { onConverted(spsSource.id) } }
    val files = model.files
    val summary = model.summary
    val outputDir = model.outputDir
    val previews = model.preview.orEmpty()
    val log = model.log
    val state = model.state

    fun choose(picked: List<File>, describedAs: String) = model.choose(picked, describedAs)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing16, end = spacing16, top = spacing16, bottom = spacing20),
        verticalArrangement = Arrangement.spacedBy(spacing12)
    ) {
        item {
            Column {
                StepHeader(
                    index = 1,
                    complete = files.isNotEmpty(),
                    label = Strings.stepSourceFiles,
                    hint = if (files.isEmpty()) spsSource.ext else ""
                )
                if (files.isEmpty()) {
                    FileDropZone(Strings.dropFilesHere(spsSource.ext), spsSource.accepts) {
                        StandardButton(
                            text = Strings.selectFiles,
                            icon = rememberVectorPainter(Icons.Default.FileOpen),
                            onClick = {
                            val picked = pickers.sourceFiles(spsSource, SoftProjectorFormat)
                            choose(picked, Strings.filesSelected(picked.size))
                        },
                        )
                        StandardButton(
                            text = Strings.selectFolder,
                            icon = rememberVectorPainter(Icons.Default.Folder),
                            onClick = {
                            val dir = pickers.directory() ?: return@StandardButton
                            // Walked on IO: a big or network folder held the window while it was searched
                            // (CHURCH-PRESENTER-DESKTOP-ZD).
                            model.chooseFolder(dir, SoftProjectorFormat) { Strings.folderSelected(dir.absolutePath, it.size) }
                        },
                            hierarchy = ButtonHierarchy.Secondary,
                            intent = ButtonIntent.Neutral,
                        )
                    }
                } else {
                    SelectedFilesCard(
                        summary = summary,
                        entries = rememberSelectedEntries(files),
                        onChange = {
                            val picked = pickers.sourceFiles(spsSource, SoftProjectorFormat)
                            choose(picked, Strings.filesSelected(picked.size))
                        },
                        onClear = { model.startOver() }
                    )
                }
            }
        }

        item {
            Column {
                StepHeader(index = 2, complete = outputDir != null, label = Strings.stepDestination)
                DestinationRow(
                    path = outputDir?.absolutePath ?: Strings.chooseOutputFolder,
                    chosen = outputDir != null,
                    warning = if (outputDir == null) Strings.outputManyFilesWarning else null,
                    onBrowse = { pickers.directory()?.let { model.chooseOutputDir(it) } }
                )
            }
        }

        item {
            val ready = files.isNotEmpty() && outputDir != null
            ConversionActionBar(
                state = state,
                canPreview = ready,
                canConvert = ready && previews.none { it.error != null },
                convertLabel = if (state == ConvertState.PREVIEW) {
                    Strings.convertNSongs(previews.sumOf { it.songCount })
                } else Strings.convert,
                doneLabel = if (state == ConvertState.DONE && log.none { it.startsWith("ERROR") }) Strings.doneLabel else null,
                onPreview = { if (outputDir != null) model.runPreview() },
                onConvert = { model.runConvert() },
                onStartOver = { model.startOver() }
            )
        }

        if (state == ConvertState.CONVERTING) {
            item {
                ConversionProgressRow(
                    Strings.convertingFiles(files.size),
                    if (files.isEmpty() || model.previewing) null else model.completed.toFloat() / files.size
                )
            }
        }

        if (state == ConvertState.PREVIEW) {
            items(previews) { preview -> SpsPreviewCard(preview, showTitles = previews.size == 1) }
        }
        if (state == ConvertState.DONE && log.isNotEmpty()) {
            item {
                val hasErr = log.any { it.startsWith("ERROR") }
                Text(
                    if (hasErr) Strings.completedWithErrors else Strings.doneLabel,
                    style = AppTheme.typography.subtitle,
                    color = if (hasErr) AppTheme.colors.error else AppTheme.colors.primary
                )
            }
            items(log) { msg -> LogLine(msg) }
        }
    }
}

/** One song book's preview: what it holds, where it lands, and whether that folder is already there. */
@Composable
private fun SpsPreviewCard(preview: SpsPreviewData, showTitles: Boolean) {
    if (preview.error != null) {
        Text(Strings.errorPrefix(preview.error), color = AppTheme.colors.error)
        return
    }
    Column {
        Text(Strings.songbookPrefix(preview.songbookName), style = AppTheme.typography.body)
        Text(Strings.songsFound(preview.songCount), style = AppTheme.typography.body)
        Text(
            Strings.outputFolderPrefix(preview.outputFolder),
            style = AppTheme.typography.caption.copy(fontFamily = AppTheme.typography.code.fontFamily),
            color = AppTheme.colors.onSurfaceVariant
        )
        if (preview.folderExists) {
            Text(
                Strings.outputFolderOverwrite,
                style = AppTheme.typography.caption,
                color = AppTheme.colors.error
            )
        }
        if (showTitles && preview.sampleTitles.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(Strings.songsLabel, style = AppTheme.typography.subtitle)
            preview.sampleTitles.forEach { title ->
                Text(
                    title,
                    style = AppTheme.typography.caption,
                    color = AppTheme.colors.onSurfaceVariant
                )
            }
        }
    }
}

/** One song book converted, reported in the same OK/ERROR lines every other format's log uses. */
private fun convertSongBook(file: File, outputDir: File): List<String> = runCatching {
    val result = SpsToSongConverter.convert(file, outputDir)
    val folder = result.songbookFolder.substringAfterLast('/').substringAfterLast('\\')
    listOf("OK: ${file.name} -> $folder, ${Strings.songsConverted(result.songsConverted)}") +
        result.errors.map { "ERROR: ${file.name} - $it" }
}.getOrElse { failure -> listOf("ERROR: ${file.name} - ${failure.message}") }

/** PDF / PPTX / DOCX: text is extracted, split into songs, then written out. */
@Composable
private fun DocumentsPanel(source: SongSource, onConverted: (sourceId: String) -> Unit) {
    val pickers = LocalConverterPickers.current
    val scope = rememberCoroutineScope()
    val model = remember(source.id) { ConversionViewModel(scope, DocumentsJob()) { onConverted(source.id) } }
    val files = model.files
    val outputDir = model.outputDir
    val parsedSongs = model.preview?.songs.orEmpty()
    val markdown = model.preview?.markdown.orEmpty()
    val log = model.log
    val state = model.state
    var showMarkdown by remember { mutableStateOf(false) }

    fun pick(): List<File> = pickers.sourceFiles(source, DocumentFormat)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing16, end = spacing16, top = spacing16, bottom = spacing20),
        verticalArrangement = Arrangement.spacedBy(spacing12)
    ) {
        item {
            Column {
                StepHeader(
                    index = 1,
                    complete = files.isNotEmpty(),
                    label = Strings.stepSourceFiles,
                    hint = if (files.isEmpty()) source.ext else ""
                )
                if (files.isEmpty()) {
                    FileDropZone(Strings.dropFilesHere(source.ext), source.accepts) {
                        StandardButton(
                            text = Strings.selectFiles,
                            icon = rememberVectorPainter(Icons.Default.FileOpen),
                            onClick = {
                            val picked = pick()
                            model.choose(picked, Strings.filesSelected(picked.size))
                        },
                        )
                        StandardButton(
                            text = Strings.selectFolder,
                            icon = rememberVectorPainter(Icons.Default.Folder),
                            onClick = {
                            val dir = pickers.directory() ?: return@StandardButton
                            model.chooseFolder(dir, DocumentFormat) { Strings.filesSelected(it.size) }
                        },
                            hierarchy = ButtonHierarchy.Secondary,
                            intent = ButtonIntent.Neutral,
                        )
                    }
                } else {
                    SelectedFilesCard(
                        summary = Strings.filesSelected(files.size),
                        entries = rememberSelectedEntries(files),
                        onChange = {
                            val picked = pick()
                            model.choose(picked, Strings.filesSelected(picked.size))
                        },
                        onClear = { model.startOver() }
                    )
                }
            }
        }

        item {
            Column {
                StepHeader(index = 2, complete = outputDir != null, label = Strings.stepDestination)
                DestinationRow(
                    path = outputDir?.absolutePath ?: Strings.chooseOutputFolder,
                    chosen = outputDir != null,
                    warning = if (outputDir == null) Strings.outputManyFilesWarning else null,
                    onBrowse = { pickers.directory()?.let { model.chooseOutputDir(it) } }
                )
            }
        }

        item {
            ConversionActionBar(
                state = state,
                canPreview = files.isNotEmpty(),
                canConvert = files.isNotEmpty() && outputDir != null,
                convertLabel = if (state == ConvertState.PREVIEW) {
                    Strings.convertNSongs(parsedSongs.size)
                } else Strings.convert,
                doneLabel = if (state == ConvertState.DONE) Strings.nConverted(log.count { it.startsWith("OK") }) else null,
                onPreview = { model.runPreview() },
                onConvert = { model.runConvert() },
                onStartOver = { model.startOver() }
            )
        }

        if (state == ConvertState.CONVERTING) {
            item {
                ConversionProgressRow(
                    Strings.convertingFiles(files.size),
                    if (files.isEmpty() || model.previewing) null else model.completed.toFloat() / files.size
                )
            }
        }

        if (state == ConvertState.PREVIEW && parsedSongs.isNotEmpty()) {
            item {
                Column {
                    Text(Strings.songsExtracted(parsedSongs.size), style = AppTheme.typography.subtitle)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing04)) {
                        FilterChip(
                            label = Strings.docPreviewSong,
                            selected = !showMarkdown,
                            onSelectedChange = { showMarkdown = false },
                        )
                        FilterChip(
                            label = Strings.docPreviewMarkdown,
                            selected = showMarkdown,
                            onSelectedChange = { showMarkdown = true },
                        )
                    }
                }
            }
            if (showMarkdown) {
                item {
                    Panel(
                        shape = AppTheme.shapes.l,
                        modifier = Modifier.fillMaxWidth(),
                        color = AppTheme.colors.surfaceContainer
                    ) {
                        Text(
                            markdown,
                            style = AppTheme.typography.caption.copy(fontFamily = AppTheme.typography.code.fontFamily),
                            modifier = Modifier.padding(spacing10).horizontalScroll(rememberScrollState())
                        )
                    }
                }
            } else {
                items(parsedSongs) { song ->
                    Panel(
                        shape = AppTheme.shapes.l,
                        modifier = Modifier.fillMaxWidth(),
                        color = AppTheme.colors.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(spacing10)) {
                            Text(song.title, style = AppTheme.typography.body)
                            val details = mutableListOf<String>()
                            if (song.author.isNotBlank()) details.add(song.author)
                            details.add(Strings.sectionsLines(song.sections.size,
                                song.sections.sumOf { it.lines.size }))
                            Text(
                                details.joinToString(" | "),
                                style = AppTheme.typography.caption,
                                color = AppTheme.colors.onSurfaceVariant
                            )
                            if (song.sections.isNotEmpty()) {
                                Text(
                                    song.sections.joinToString(", ") { it.label },
                                    style = AppTheme.typography.caption,
                                    color = AppTheme.colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        if (state == ConvertState.DONE && log.isNotEmpty()) {
            item {
                val ok = log.count { it.startsWith("OK") }
                val err = log.count { it.startsWith("ERROR") }
                Text(
                    Strings.doneConverted(ok, err),
                    style = AppTheme.typography.subtitle,
                    color = if (err > 0) AppTheme.colors.error else AppTheme.colors.primary
                )
            }
            items(log) { msg -> LogLine(msg) }
        }
    }
}

/** Preview / Convert / Start over, plus the "n converted" pill once a run finishes. */
@Composable
private fun ConversionActionBar(
    state: ConvertState,
    canPreview: Boolean,
    canConvert: Boolean,
    convertLabel: String,
    doneLabel: String?,
    onPreview: () -> Unit,
    onConvert: () -> Unit,
    onStartOver: () -> Unit
) {
    Column {
        HorizontalDivider(modifier = Modifier.padding(bottom = spacing12))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing08)) {
            when (state) {
                ConvertState.SELECT, ConvertState.PREVIEW -> {
                    StandardButton(
                        text = Strings.preview,
                        icon = rememberVectorPainter(Icons.Default.Preview),
                        onClick = onPreview,
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                        enabled = canPreview,
                    )
                    StandardButton(
                        text = convertLabel,
                        icon = rememberVectorPainter(Icons.Default.Transform),
                        onClick = onConvert,
                        enabled = canConvert,
                    )
                }
                ConvertState.CONVERTING -> {
                    StandardButton(
                        text = Strings.converting,
                        onClick = {},
                        loading = true,
                    )
                }
                ConvertState.DONE -> {
                    StandardButton(
                        text = Strings.startOver,
                        onClick = onStartOver,
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (state == ConvertState.DONE && doneLabel != null) {
                DoneChip(doneLabel)
            }
        }
    }
}

/** Any format that turns each input file into one `.song`: previews rows, converts file by file. */
private class BatchFileJob(private val format: SongFormatConverter) : ConversionJob<List<PreviewItem>> {
    override fun preview(files: List<File>, destination: File?) = buildFormatPreview(format, files, destination)

    override fun converterFor(files: List<File>, destination: File?): (File) -> List<String> {
        val names = files.zip(format.outputNamesFor(files, destination)).toMap()
        return { file ->
            try {
                val result = format.convert(file, destination, names.getValue(file))
                result.outputFiles.map { "OK: ${file.name} -> ${it.name}" } +
                    result.errors.map { "ERROR: ${file.name} - $it" }
            } catch (e: Exception) {
                listOf("ERROR: ${file.name} - ${e.message}")
            }
        }
    }
}

/** SoftProjector song books: previews the songs inside each, converts a book into a folder. */
private class SoftProjectorJob : ConversionJob<List<SpsPreviewData>> {
    override fun preview(files: List<File>, destination: File?): List<SpsPreviewData> =
        destination?.let { dir -> files.map { buildSpsPreview(it, dir) } }.orEmpty()

    override fun converterFor(files: List<File>, destination: File?): (File) -> List<String> =
        { file -> destination?.let { convertSongBook(file, it) } ?: emptyList() }
}

/** What a document preview shows: the songs found and the text they were found in. */
internal data class DocumentPreview(val songs: List<ParsedSong>, val markdown: String)

/** PDF / PPTX / DOCX: text is extracted and split into songs. */
private class DocumentsJob : ConversionJob<DocumentPreview> {
    override fun preview(files: List<File>, destination: File?): DocumentPreview {
        val songs = mutableListOf<ParsedSong>()
        val parts = mutableListOf<String>()
        for (file in files) {
            val (text, found) = MarkdownToSongConverter.preview(file)
            parts.add("── ${file.name} ──\n$text")
            songs.addAll(found)
        }
        return DocumentPreview(songs, parts.joinToString("\n\n"))
    }

    override fun converterFor(files: List<File>, destination: File?): (File) -> List<String> = { file ->
        try {
            val result = DocumentTextExtractor.extract(file)
            if (!result.success) {
                listOf("ERROR: ${file.name} - ${result.errorMessage}")
            } else {
                val converted = MarkdownToSongConverter.convert(result.text, file.name, requireNotNull(destination))
                converted.outputFiles.map { "OK: ${file.name} -> ${it.name}" } +
                    converted.errors.map { "ERROR: ${file.name} - $it" }
            }
        } catch (e: Exception) {
            listOf("ERROR: ${file.name} - ${e.message}")
        }
    }
}
