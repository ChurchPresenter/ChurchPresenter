package org.churchpresenter.converter.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TextFormat
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.icon.Icon
import androidx.compose.material3.MaterialTheme
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.converter.library.DuplicateFinder
import org.churchpresenter.converter.library.TextUtils
import org.churchpresenter.converter.library.DuplicateGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.hosanna.composables.selection.Slider
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.chip.FilterChip

// =============================================================================
// Duplicate Finder Tab
// =============================================================================

enum class ScanState { IDLE, SCANNING, DONE }

@Composable
fun DuplicateFinderTab() {
    val scope = rememberCoroutineScope()
    val state = remember { DuplicateFinderState(scope) }
    with(state) {
        // When keep folder changes, auto-mark files outside it for deletion
        LaunchedEffect(keepFolder, filteredGroups) {
            if (keepFolder != null && filteredGroups.isNotEmpty()) {
                val autoMarked = DuplicateFinder.resolveDeletes(filteredGroups, keepFolder!!)
                    .map { it.canonicalPath }.toSet()
                markedForDelete = autoMarked
            } else {
                markedForDelete = emptySet()
            }
        }

        Row(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Left panel — controls
            DuplicateControlsPanel()

            DuplicateDeleteConfirmDialog()

            HomoglyphPromptDialog()

            DuplicateCompareWindow()

            // Right panel — results
            DuplicateResultsPanel(Modifier.weight(1f))
        }
    }
}

/** What the Duplicate Finder remembers while it is open, and the scan it runs. */
@Stable
internal class DuplicateFinderState(val scope: CoroutineScope) {
    var directory by mutableStateOf<File?>(null)
    var scanState by mutableStateOf(ScanState.IDLE)
    var duplicateGroups by mutableStateOf<List<DuplicateGroup>>(emptyList())
    var totalScanned by mutableStateOf(0)
    var expandedGroups by mutableStateOf<Set<Int>>(emptySet())
    var songFolders by mutableStateOf<List<File>>(emptyList())
    var keepFolder by mutableStateOf<File?>(null)
    var markedForDelete by mutableStateOf<Set<String>>(emptySet()) // canonical paths
    var deleteLog by mutableStateOf<List<String>>(emptyList())
    var showDeleteConfirm by mutableStateOf(false)
    var compareGroup by mutableStateOf<DuplicateGroup?>(null)
    var compareLeft by mutableStateOf(0)
    var compareRight by mutableStateOf(1)
    var showHomoglyphPrompt by mutableStateOf(false)
    var pendingHomoglyphFiles by mutableStateOf<List<File>>(emptyList())
    var matchByNumber by mutableStateOf(false)
    var matchByTitle by mutableStateOf(true)
    var threshold by mutableStateOf(0.9f)
    var filterMinSimilarity by mutableStateOf(0f)
    var filterMinFiles by mutableStateOf(2)
    var filterMaxFiles by mutableStateOf(10)
    var filterCategories by mutableStateOf(setOf("Same song number", "Same title", "Similar lyrics"))

    val filteredGroups by derivedStateOf {
        duplicateGroups.filter { group ->
            group.reason in filterCategories &&
            group.songs.size >= filterMinFiles &&
            group.songs.size <= filterMaxFiles &&
            (group.similarities.isEmpty() || run {
                val avgSim = if (group.similarities.size > 1)
                    group.similarities.drop(1).average() else 1.0
                avgSim >= filterMinSimilarity
            })
        }
    }

    val filesToDelete by derivedStateOf {
        val allSongFiles = filteredGroups.flatMap { it.songs }.map { it.file }
        allSongFiles.filter { it.canonicalPath in markedForDelete }
    }

    fun startScan() {
        scanState = ScanState.SCANNING
        val useNumber = matchByNumber
        val useTitle = matchByTitle
        val useThreshold = threshold.toDouble()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val songs = DuplicateFinder.scanSongs(directory!!)
                val groups = DuplicateFinder.findDuplicates(directory!!, threshold = useThreshold, matchByNumber = useNumber, matchByTitle = useTitle)
                val folders = songs.map { it.file.parentFile }.distinct().sortedBy { it.absolutePath }
                Triple(songs.size, groups, folders)
            }
            totalScanned = result.first
            duplicateGroups = result.second
            songFolders = result.third
            scanState = ScanState.DONE
        }
    }
}

@Composable
private fun DuplicateFinderState.DuplicateControlsPanel() {
    val leftScrollState = rememberScrollState()
    Column(
        modifier = Modifier.width(360.dp).fillMaxHeight().verticalScroll(leftScrollState),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            Strings.dupesTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            Strings.dupesDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider()
        DuplicateScanControls()

        if (scanState == ScanState.DONE) {
            DuplicateScanSummary()

            DuplicateHomoglyphSection()

            DuplicateSanitizeSection()

            DuplicateFilters()
        }
    }
}

/** The folder, the match options, the threshold and the scan button. */
@Composable
private fun DuplicateFinderState.DuplicateScanControls() {
    val pickers = LocalConverterPickers.current
    // Folder picker
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StandardButton(
            text = Strings.selectFolder,
            icon = rememberVectorPainter(Icons.Default.Folder),
            onClick = {
            val dir = pickers.directory()
            if (dir != null) {
                directory = dir; scanState = ScanState.IDLE; duplicateGroups = emptyList()
                expandedGroups = emptySet(); keepFolder = null; deleteLog = emptyList(); markedForDelete = emptySet()
                songFolders = emptyList()
            }
        },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (directory != null) {
        Text(directory!!.absolutePath, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    // Match options
    OptionToggleRow(
        checked = matchByNumber,
        label = Strings.matchByNumber,
        enabled = scanState != ScanState.SCANNING
    ) { matchByNumber = !matchByNumber }
    OptionToggleRow(
        checked = matchByTitle,
        label = Strings.matchByTitle,
        enabled = scanState != ScanState.SCANNING
    ) { matchByTitle = !matchByTitle }

    Column {
        Text(
            Strings.similarityThreshold,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = threshold.toDouble(),
            onValueChange = { threshold = it.toFloat() },
            contentDescription = Strings.similarityThreshold,
            modifier = Modifier.fillMaxWidth(),
            range = NumberRange(min = 0.3, max = 1.0, step = 0.01, decimals = 2),
            valueText = "${(threshold * 100).toInt()}%",
            enabled = scanState != ScanState.SCANNING,
        )
    }

    // Scan button
    when (scanState) {
        ScanState.IDLE -> {
            StandardButton(
                text = Strings.scanForDuplicates,
                icon = rememberVectorPainter(Icons.Default.Search),
                onClick = {
                scanState = ScanState.SCANNING
                // Check for homoglyphs first
                scope.launch {
                    val hFiles = withContext(Dispatchers.IO) {
                        DuplicateFinder.findHomoglyphFiles(directory!!)
                    }
                    if (hFiles.isNotEmpty()) {
                        scanState = ScanState.IDLE
                        pendingHomoglyphFiles = hFiles
                        showHomoglyphPrompt = true
                    } else {
                        startScan()
                    }
                }
            },
                modifier = Modifier.fillMaxWidth(),
                enabled = directory != null,
            )
        }
        ScanState.SCANNING -> {
            StandardButton(
                text = Strings.scanning,
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                loading = true,
            )
        }
        ScanState.DONE -> {
            StandardButton(
                text = Strings.scanAgain,
                onClick = {
                scanState = ScanState.IDLE; duplicateGroups = emptyList(); expandedGroups = emptySet()
                keepFolder = null; deleteLog = emptyList(); songFolders = emptyList(); markedForDelete = emptySet()
            },
                modifier = Modifier.fillMaxWidth(),
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
        }
    }
}

/** What the scan found, the folder to keep, and deleting the rest. */
@Composable
private fun DuplicateFinderState.DuplicateScanSummary() {
    HorizontalDivider()

    val dupeCount = duplicateGroups.sumOf { it.songs.size }
    if (duplicateGroups.isEmpty()) {
        Text(Strings.noDupesFound(totalScanned),
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    } else {
        Text(Strings.groupSummary(duplicateGroups.size, dupeCount, totalScanned),
            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)

        // Keep folder
        Dropdown(
            entries = songFolders.mapIndexed { idx, folder ->
                MenuEntry.Item(idx.toString(), directory?.let { folder.toRelativeString(it).ifEmpty { "." } } ?: folder.name)
            },
            selectedKey = songFolders.indexOf(keepFolder).takeIf { it >= 0 }?.toString(),
            onSelect = { key ->
                keepFolder = songFolders[key.toInt()]; deleteLog = emptyList(); markedForDelete = emptySet()
            },
            placeholder = Strings.keepFolder,
        )

        if (filesToDelete.isNotEmpty() && deleteLog.isEmpty()) {
            StandardButton(
                text = Strings.deleteNSelected(filesToDelete.size),
                icon = rememberVectorPainter(Icons.Default.Delete),
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                intent = ButtonIntent.Critical,
            )
        }
        if (markedForDelete.isEmpty() && deleteLog.isEmpty()) {
            Text(Strings.selectHint,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (deleteLog.isNotEmpty()) {
            val deleted = deleteLog.count { it.startsWith("Deleted") }
            val errors = deleteLog.count { it.startsWith("ERROR") }
            Text(Strings.doneDeleted(deleted, errors),
                style = MaterialTheme.typography.titleSmall,
                color = if (errors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            StandardButton(
                text = Strings.rescan,
                icon = rememberVectorPainter(Icons.Default.Refresh),
                onClick = {
                deleteLog = emptyList(); markedForDelete = emptySet()
                expandedGroups = emptySet(); keepFolder = null
                startScan()
            },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DuplicateFinderState.DuplicateHomoglyphSection() {
    // Homoglyph fix
    HorizontalDivider()
    var homoglyphFiles by remember { mutableStateOf<List<File>?>(null) }
    var homoglyphLog by remember { mutableStateOf<List<String>>(emptyList()) }
    StandardButton(
        text = Strings.findHomoglyphs,
        icon = rememberVectorPainter(Icons.Default.TextFormat),
        onClick = {
        scope.launch {
            homoglyphFiles = withContext(Dispatchers.IO) {
                DuplicateFinder.findHomoglyphFiles(directory!!)
            }
        }
    },
        modifier = Modifier.fillMaxWidth(),
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
        enabled = directory != null,
    )
    if (homoglyphFiles != null && homoglyphFiles!!.isEmpty()) {
        Text(Strings.noHomoglyphs,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
    if (homoglyphFiles != null && homoglyphFiles!!.isNotEmpty() && homoglyphLog.isEmpty()) {
        Text(Strings.filesWithHomoglyphs(homoglyphFiles!!.size),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        homoglyphFiles!!.take(5).forEach { f ->
            Text(f.name, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp))
        }
        if (homoglyphFiles!!.size > 5) {
            Text(Strings.andNMore(homoglyphFiles!!.size - 5),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StandardButton(
            text = Strings.fixNFiles(homoglyphFiles!!.size),
            icon = rememberVectorPainter(Icons.Default.Build),
            onClick = {
            scope.launch {
                homoglyphLog = withContext(Dispatchers.IO) {
                    homoglyphFiles!!.map { f ->
                        try {
                            val count = DuplicateFinder.fixHomoglyphs(f)
                            "Fixed $count chars: ${f.name}"
                        } catch (e: Exception) { "ERROR: ${f.name} - ${e.message}" }
                    }
                }
            }
        },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(Strings.homoglyphFixNote,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (homoglyphLog.isNotEmpty()) {
        val fixed = homoglyphLog.count { it.startsWith("Fixed") }
        val errors = homoglyphLog.count { it.startsWith("ERROR") }
        Text(Strings.doneFixed(fixed, errors),
            style = MaterialTheme.typography.titleSmall,
            color = if (errors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun DuplicateFinderState.DuplicateSanitizeSection() {
    // Sanitize control characters
    HorizontalDivider()
    var sanitizeFiles by remember { mutableStateOf<List<File>?>(null) }
    var sanitizeLog by remember { mutableStateOf<List<String>>(emptyList()) }
    StandardButton(
        text = Strings.findControlChars,
        icon = rememberVectorPainter(Icons.Default.CleaningServices),
        onClick = {
        scope.launch {
            sanitizeFiles = withContext(Dispatchers.IO) {
                TextUtils.findFilesWithControlChars(directory!!)
            }
        }
    },
        modifier = Modifier.fillMaxWidth(),
        hierarchy = ButtonHierarchy.Secondary,
        intent = ButtonIntent.Neutral,
        enabled = directory != null,
    )
    if (sanitizeFiles != null && sanitizeFiles!!.isEmpty()) {
        Text(Strings.noControlChars,
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
    if (sanitizeFiles != null && sanitizeFiles!!.isNotEmpty() && sanitizeLog.isEmpty()) {
        Text(Strings.filesWithControlChars(sanitizeFiles!!.size),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        sanitizeFiles!!.take(5).forEach { f ->
            Text(f.name, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp))
        }
        if (sanitizeFiles!!.size > 5) {
            Text(Strings.andNMore(sanitizeFiles!!.size - 5),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StandardButton(
            text = Strings.fixNFiles(sanitizeFiles!!.size),
            icon = rememberVectorPainter(Icons.Default.Build),
            onClick = {
            scope.launch {
                sanitizeLog = withContext(Dispatchers.IO) {
                    sanitizeFiles!!.map { f ->
                        try {
                            val changed = TextUtils.sanitizeFile(f)
                            if (changed) "Fixed: ${f.name}" else "Unchanged: ${f.name}"
                        } catch (e: Exception) { "ERROR: ${f.name} - ${e.message}" }
                    }
                }
            }
        },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (sanitizeLog.isNotEmpty()) {
        val fixed = sanitizeLog.count { it.startsWith("Fixed") }
        val errors = sanitizeLog.count { it.startsWith("ERROR") }
        Text(Strings.doneFixed(fixed, errors),
            style = MaterialTheme.typography.titleSmall,
            color = if (errors > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun DuplicateFinderState.DuplicateFilters() {
    // Filters
    HorizontalDivider()
    Text(Strings.filters, style = MaterialTheme.typography.labelMedium)

    val allCategories = listOf("Same song number", "Same title", "Similar lyrics")
    val categoryLabels = mapOf("Same song number" to Strings.catSameNumber, "Same title" to Strings.catSameTitle, "Similar lyrics" to Strings.catSimilarLyrics)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        allCategories.forEach { cat ->
            FilterChip(
                label = categoryLabels[cat] ?: cat,
                selected = cat in filterCategories,
                onSelectedChange = {
                    filterCategories = if (cat in filterCategories)
                        filterCategories - cat else filterCategories + cat
                },
            )
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Strings.minSim, style = MaterialTheme.typography.bodySmall)
        Slider(
            value = filterMinSimilarity.toDouble(),
            onValueChange = { filterMinSimilarity = it.toFloat() },
            contentDescription = Strings.minSim,
            modifier = Modifier.weight(1f),
            range = NumberRange(min = 0.0, max = 1.0, step = 0.01, decimals = 2),
            valueText = "${(filterMinSimilarity * 100).toInt()}%",
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Strings.filesPerGroup, style = MaterialTheme.typography.bodySmall)
        TextField(value = filterMinFiles.toString(), onValueChange = { v -> v.filter { it.isDigit() }.toIntOrNull()?.let { if (it >= 2) filterMinFiles = it } }, modifier = Modifier.width(55.dp))
        Text("-", style = MaterialTheme.typography.bodySmall)
        TextField(value = filterMaxFiles.toString(), onValueChange = { v -> v.filter { it.isDigit() }.toIntOrNull()?.let { if (it >= 2) filterMaxFiles = it } }, modifier = Modifier.width(55.dp))
    }

    if (filterMinSimilarity > 0f || filterMinFiles > 2 || filterMaxFiles < 10 || filterCategories.size < 3) {
        StandardButton(
            text = Strings.clearFilters,
            icon = rememberVectorPainter(Icons.Default.Clear),
            onClick = {
            filterMinSimilarity = 0f; filterMinFiles = 2; filterMaxFiles = 10
            filterCategories = setOf("Same song number", "Same title", "Similar lyrics")
        },
            hierarchy = ButtonHierarchy.Tertiary,
            intent = ButtonIntent.Neutral,
        )
    }
}
