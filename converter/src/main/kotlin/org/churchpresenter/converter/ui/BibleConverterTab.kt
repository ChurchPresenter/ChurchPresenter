package org.churchpresenter.converter.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.bibleformats.SpbVersePatcher
import org.churchpresenter.bibleformats.malformedSpbIdCount
import org.churchpresenter.bibleformats.XmlToSpbConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.ui.graphics.vector.rememberVectorPainter

// =============================================================================
// Bible Tab
// =============================================================================

@Composable
fun BibleConverterTab(
    onConverted: (sourceId: String) -> Unit = {},
) {
    val pickers = LocalConverterPickers.current
    var inputFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var outputDir by remember { mutableStateOf<File?>(null) }
    var logMessages by remember { mutableStateOf<List<String>>(emptyList()) }
    var state by remember { mutableStateOf(ConvertState.SELECT) }
    var previewItems by remember { mutableStateOf<List<PreviewItem>>(emptyList()) }
    val scope = rememberCoroutineScope()
    var spbFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var fixState by remember { mutableStateOf(ConvertState.SELECT) }
    var fixLog by remember { mutableStateOf<List<String>>(emptyList()) }

    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        // fillMaxHeight, not fillMaxSize: the latter pins min width to the parent too, which would
        // override the max below and leave the cards spanning the whole window.
        modifier = Modifier.fillMaxHeight().widthIn(max = CONTENT_MAX_WIDTH)
            .verticalScroll(scrollState).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      SectionCard(Strings.bibleTitle, Strings.bibleDesc) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StandardButton(
                text = Strings.selectXmlFiles,
                onClick = {
                    val files = pickers.files(Strings.xmlBibleFiles, "xml", multiSelection = true)
                    if (files.isNotEmpty()) {
                        inputFiles = files; state = ConvertState.SELECT; previewItems = emptyList(); logMessages = emptyList()
                    }
                },
                icon = rememberVectorPainter(Icons.Default.FileOpen),
            )
            StandardButton(
                text = Strings.selectFolder,
                onClick = {
                    val dir = pickers.directory()
                    if (dir != null) {
                        // A folder of Bibles can be a whole tree, on a network share: walked off the event thread.
                        scope.launch {
                            val files = withContext(Dispatchers.IO) { findXmlFilesRecursive(dir) }
                            inputFiles = files; state = ConvertState.SELECT; previewItems = emptyList(); logMessages = emptyList()
                        }
                    }
                },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
                icon = rememberVectorPainter(Icons.Default.Folder),
            )
            if (inputFiles.isNotEmpty()) {
                Text(Strings.fileCount(inputFiles.size), style = MaterialTheme.typography.bodySmall)
            }
        }

        DestinationRow(
            path = outputDir?.absolutePath ?: Strings.sameAsInput,
            chosen = outputDir != null,
            warning = null,
            onBrowse = { pickers.directory()?.let { outputDir = it } }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state) {
                ConvertState.SELECT -> {
                    StandardButton(
                        text = Strings.preview,
                        onClick = {
                            val chosen = inputFiles
                            val destination = outputDir
                            state = ConvertState.CONVERTING
                            scope.launch {
                                // Every file is parsed as XML, so the preview is built off the event thread.
                                val items = withContext(Dispatchers.IO) { buildBiblePreview(chosen, destination) }
                                if (inputFiles == chosen && state == ConvertState.CONVERTING) {
                                    previewItems = items
                                    state = ConvertState.PREVIEW
                                }
                            }
                        },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                        icon = rememberVectorPainter(Icons.Default.Preview),
                        enabled = inputFiles.isNotEmpty(),
                    )
                    StandardButton(
                        text = Strings.convert,
                        onClick = {
                            state = ConvertState.CONVERTING
                            scope.launch {
                                logMessages = withContext(Dispatchers.IO) {
                                    inputFiles.map { file ->
                                        try {
                                            val outDir = outputDir ?: file.parentFile
                                            val outFile = File(outDir, file.nameWithoutExtension + ".spb")
                                            XmlToSpbConverter.convert(file, outFile)
                                            "OK: ${file.name} -> ${outFile.name}"
                                        } catch (e: Exception) { "ERROR: ${file.name} - ${e.message}" }
                                    }
                                }
                                if (logMessages.anyConverted()) onConverted(BIBLE_CONVERSION)
                                state = ConvertState.DONE
                            }
                        },
                        icon = rememberVectorPainter(Icons.Default.Transform),
                        enabled = inputFiles.isNotEmpty(),
                    )
                }
                ConvertState.PREVIEW -> {
                    StandardButton(
                        text = Strings.convertNFiles(inputFiles.size),
                        onClick = {
                            state = ConvertState.CONVERTING
                            scope.launch {
                                logMessages = withContext(Dispatchers.IO) {
                                    inputFiles.map { file ->
                                        try {
                                            val outDir = outputDir ?: file.parentFile
                                            val outFile = File(outDir, file.nameWithoutExtension + ".spb")
                                            XmlToSpbConverter.convert(file, outFile)
                                            "OK: ${file.name} -> ${outFile.name}"
                                        } catch (e: Exception) { "ERROR: ${file.name} - ${e.message}" }
                                    }
                                }
                                if (logMessages.anyConverted()) onConverted(BIBLE_CONVERSION)
                                state = ConvertState.DONE
                            }
                        },
                        icon = rememberVectorPainter(Icons.Default.Transform),
                    )
                    StandardButton(
                        text = Strings.back,
                        onClick = { state = ConvertState.SELECT; previewItems = emptyList() },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
                ConvertState.CONVERTING -> {
                    StandardButton(
                        text = Strings.converting,
                        onClick = {},
                        enabled = false,
                        loading = true,
                    )
                }
                ConvertState.DONE -> {
                    StandardButton(
                        text = Strings.startOver,
                        onClick = {
                            state = ConvertState.SELECT; inputFiles = emptyList(); previewItems = emptyList(); logMessages = emptyList()
                        },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
        }

        when (state) {
            ConvertState.PREVIEW -> {
                Text(Strings.previewLabel, style = MaterialTheme.typography.titleSmall)
                previewItems.forEach { item -> PreviewRow(item) }
            }
            ConvertState.DONE -> {
                val ok = logMessages.count { it.startsWith("OK") }; val err = logMessages.count { it.startsWith("ERROR") }
                Text(Strings.doneConverted(ok, err), style = MaterialTheme.typography.titleSmall,
                    color = if (err > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                logMessages.forEach { msg -> LogLine(msg) }
            }
            else -> {}
        }
      }

      SectionCard(Strings.fixVersesTitle, Strings.fixVersesDesc) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StandardButton(
                text = Strings.selectSpbFiles,
                onClick = {
                    val files = pickers.files(Strings.spbBibleFiles, "spb", multiSelection = true)
                    if (files.isNotEmpty()) {
                        spbFiles = files; fixState = ConvertState.SELECT; fixLog = emptyList()
                    }
                },
                icon = rememberVectorPainter(Icons.Default.FileOpen),
            )

            when (fixState) {
                ConvertState.SELECT -> {
                    StandardButton(
                        text = Strings.fixVerses,
                        onClick = {
                            fixState = ConvertState.CONVERTING
                            scope.launch {
                                fixLog = withContext(Dispatchers.IO) {
                                    spbFiles.map { file ->
                                        try {
                                            val count = SpbVersePatcher.applyPatches(file)
                                            val left = malformedSpbIdCount(file)
                                            val rest = if (left > 0) " \u2014 ${Strings.fixStillDamaged(left)}" else ""
                                            if (count > 0) "OK: ${file.name} \u2014 $count verse(s) patched$rest"
                                            else "OK: ${file.name} \u2014 no patches needed$rest"
                                        } catch (e: Exception) { "ERROR: ${file.name} \u2014 ${e.message}" }
                                    }
                                }
                                fixState = ConvertState.DONE
                            }
                        },
                        icon = rememberVectorPainter(Icons.Default.Build),
                        enabled = spbFiles.isNotEmpty(),
                    )
                }
                ConvertState.CONVERTING -> {
                    StandardButton(
                        text = Strings.fixingVerses,
                        onClick = {},
                        enabled = false,
                        loading = true,
                    )
                }
                ConvertState.DONE -> {
                    StandardButton(
                        text = Strings.startOver,
                        onClick = {
                            fixState = ConvertState.SELECT; spbFiles = emptyList(); fixLog = emptyList()
                        },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
                ConvertState.PREVIEW -> {}
            }

            if (spbFiles.isNotEmpty()) {
                Text(Strings.fileCount(spbFiles.size), style = MaterialTheme.typography.bodySmall)
            }
        }

        if (fixState == ConvertState.DONE && fixLog.isNotEmpty()) {
            val fixedCount = fixLog.count { it.startsWith("OK") && it.contains("patched") }
            val errCount = fixLog.count { it.startsWith("ERROR") }
            Text(
                Strings.doneFixed(fixedCount, errCount),
                style = MaterialTheme.typography.titleSmall,
                color = if (errCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            fixLog.forEach { msg -> LogLine(msg) }
        }
      }
    }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(scrollState)
        )
    }
}
