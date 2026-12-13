package org.churchpresenter.converter.ui

import org.churchpresenter.converter.viewmodel.ConversionJob
import org.churchpresenter.converter.viewmodel.ConversionViewModel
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
import org.churchpresenter.hosanna.composables.text.Text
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
import java.io.File
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ButtonIntent
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.churchpresenter.theme.AppTheme

// =============================================================================
// Bible Tab
// =============================================================================

@Composable
fun BibleConverterTab(
    onConverted: (sourceId: String) -> Unit = {},
) {
    val pickers = LocalConverterPickers.current
    val scope = rememberCoroutineScope()
    val model = remember { ConversionViewModel(scope, BibleXmlJob()) { onConverted(BIBLE_CONVERSION) } }
    val fixModel = remember { ConversionViewModel(scope, SpbFixJob()) {} }
    val inputFiles = model.files
    val outputDir = model.outputDir
    val state = model.state
    val previewItems = model.preview.orEmpty()
    val logMessages = model.log
    val spbFiles = fixModel.files
    val fixState = fixModel.state
    val fixLog = fixModel.log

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
                icon = rememberVectorPainter(Icons.Default.FileOpen),
                onClick = {
                val files = pickers.files(Strings.xmlBibleFiles, "xml", multiSelection = true)
                model.choose(files, Strings.fileCount(files.size))
            },
            )
            StandardButton(
                text = Strings.selectFolder,
                icon = rememberVectorPainter(Icons.Default.Folder),
                onClick = {
                val dir = pickers.directory()
                if (dir != null) {
                    // A folder of Bibles can be a whole tree, on a network share: walked off the event thread.
                    model.chooseFolder(dir, ::findXmlFilesRecursive) { Strings.fileCount(it.size) }
                }
            },
                hierarchy = ButtonHierarchy.Secondary,
                intent = ButtonIntent.Neutral,
            )
            if (inputFiles.isNotEmpty()) {
                Text(Strings.fileCount(inputFiles.size), style = AppTheme.typography.caption)
            }
        }

        DestinationRow(
            path = outputDir?.absolutePath ?: Strings.sameAsInput,
            chosen = outputDir != null,
            warning = null,
            onBrowse = { pickers.directory()?.let { model.chooseOutputDir(it) } }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state) {
                ConvertState.SELECT -> {
                    StandardButton(
                        text = Strings.preview,
                        icon = rememberVectorPainter(Icons.Default.Preview),
                        onClick = {
                        model.runPreview()
                    },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                        enabled = inputFiles.isNotEmpty(),
                    )
                    StandardButton(
                        text = Strings.convert,
                        icon = rememberVectorPainter(Icons.Default.Transform),
                        onClick = {
                        model.runConvert()
                    },
                        enabled = inputFiles.isNotEmpty(),
                    )
                }
                ConvertState.PREVIEW -> {
                    StandardButton(
                        text = Strings.convertNFiles(inputFiles.size),
                        icon = rememberVectorPainter(Icons.Default.Transform),
                        onClick = {
                        model.runConvert()
                    },
                    )
                    StandardButton(
                        text = Strings.back,
                        onClick = { model.backToSelect() },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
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
                        onClick = {
                        model.startOver()
                    },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
            }
        }

        when (state) {
            ConvertState.PREVIEW -> {
                Text(Strings.previewLabel, style = AppTheme.typography.subtitle)
                previewItems.forEach { item -> PreviewRow(item) }
            }
            ConvertState.DONE -> {
                val ok = logMessages.count { it.startsWith("OK") }; val err = logMessages.count { it.startsWith("ERROR") }
                Text(Strings.doneConverted(ok, err), style = AppTheme.typography.subtitle,
                    color = if (err > 0) AppTheme.colors.error else AppTheme.colors.primary)
                logMessages.forEach { msg -> LogLine(msg) }
            }
            else -> {}
        }
      }

      SectionCard(Strings.fixVersesTitle, Strings.fixVersesDesc) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StandardButton(
                text = Strings.selectSpbFiles,
                icon = rememberVectorPainter(Icons.Default.FileOpen),
                onClick = {
                val files = pickers.files(Strings.spbBibleFiles, "spb", multiSelection = true)
                fixModel.choose(files, Strings.fileCount(files.size))
            },
            )

            when (fixState) {
                ConvertState.SELECT -> {
                    StandardButton(
                        text = Strings.fixVerses,
                        icon = rememberVectorPainter(Icons.Default.Build),
                        onClick = {
                        fixModel.runConvert()
                    },
                        enabled = spbFiles.isNotEmpty(),
                    )
                }
                ConvertState.CONVERTING -> {
                    StandardButton(
                        text = Strings.fixingVerses,
                        onClick = {},
                        loading = true,
                    )
                }
                ConvertState.DONE -> {
                    StandardButton(
                        text = Strings.startOver,
                        onClick = {
                        fixModel.startOver()
                    },
                        hierarchy = ButtonHierarchy.Secondary,
                        intent = ButtonIntent.Neutral,
                    )
                }
                ConvertState.PREVIEW -> {}
            }

            if (spbFiles.isNotEmpty()) {
                Text(Strings.fileCount(spbFiles.size), style = AppTheme.typography.caption)
            }
        }

        if (fixState == ConvertState.DONE && fixLog.isNotEmpty()) {
            val fixedCount = fixLog.count { it.startsWith("OK") && it.contains("patched") }
            val errCount = fixLog.count { it.startsWith("ERROR") }
            Text(
                Strings.doneFixed(fixedCount, errCount),
                style = AppTheme.typography.subtitle,
                color = if (errCount > 0) AppTheme.colors.error else AppTheme.colors.primary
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

/** Zefania XML Bibles to `.spb`, written beside each input unless a folder was chosen. */
private class BibleXmlJob : ConversionJob<List<PreviewItem>> {
    override fun preview(files: List<File>, destination: File?) = buildBiblePreview(files, destination)

    override fun converterFor(files: List<File>, destination: File?): (File) -> List<String> = { file ->
        try {
            val outFile = File(destination ?: file.parentFile, file.nameWithoutExtension + ".spb")
            XmlToSpbConverter.convert(file, outFile)
            listOf("OK: ${file.name} -> ${outFile.name}")
        } catch (e: Exception) {
            listOf("ERROR: ${file.name} - ${e.message}")
        }
    }
}

/** Patches damaged verse ids in chosen `.spb` Bibles in place; there is no preview. */
private class SpbFixJob : ConversionJob<Unit> {
    override fun preview(files: List<File>, destination: File?) = Unit

    override fun converterFor(files: List<File>, destination: File?): (File) -> List<String> = { file ->
        try {
            val count = SpbVersePatcher.applyPatches(file)
            val left = malformedSpbIdCount(file)
            val rest = if (left > 0) " \u2014 ${Strings.fixStillDamaged(left)}" else ""
            if (count > 0) listOf("OK: ${file.name} \u2014 $count verse(s) patched$rest")
            else listOf("OK: ${file.name} \u2014 no patches needed$rest")
        } catch (e: Exception) {
            listOf("ERROR: ${file.name} \u2014 ${e.message}")
        }
    }
}
