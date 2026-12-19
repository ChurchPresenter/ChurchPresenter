package org.churchpresenter.appsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.bibleformats.catalog.BibleInstallSupport
import org.churchpresenter.bibletab.catalog.BibleCatalogBrowserDialog
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.icons.generated.resources.ic_add
import org.churchpresenter.icons.generated.resources.ic_download
import org.churchpresenter.icons.generated.resources.ic_storage_bible
import org.churchpresenter.icons.generated.resources.ic_storage_songs
import org.churchpresenter.profiles.FileManager
import org.churchpresenter.sharedui.composables.ScanningRow
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.add_song_samples
import org.churchpresenter.strings.generated.resources.bible_catalog_button
import org.churchpresenter.strings.generated.resources.bible_catalog_folder_not_writable
import org.churchpresenter.strings.generated.resources.scanning_directory
import org.churchpresenter.strings.generated.resources.setup_bible_download_body
import org.churchpresenter.strings.generated.resources.setup_bible_folder
import org.churchpresenter.strings.generated.resources.setup_bible_have_files
import org.churchpresenter.strings.generated.resources.setup_bible_later
import org.churchpresenter.strings.generated.resources.setup_bible_other_format_body
import org.churchpresenter.strings.generated.resources.setup_bible_other_format_title
import org.churchpresenter.strings.generated.resources.setup_bible_subtitle
import org.churchpresenter.strings.generated.resources.setup_path_bible
import org.churchpresenter.strings.generated.resources.setup_path_storage
import org.churchpresenter.strings.generated.resources.setup_songs_book_count
import org.churchpresenter.strings.generated.resources.setup_songs_folder
import org.churchpresenter.strings.generated.resources.setup_songs_later
import org.churchpresenter.strings.generated.resources.setup_songs_no_songs
import org.churchpresenter.strings.generated.resources.setup_songs_other_app_body
import org.churchpresenter.strings.generated.resources.setup_songs_other_app_title
import org.churchpresenter.strings.generated.resources.setup_songs_subtitle
import org.churchpresenter.strings.generated.resources.setup_step2_title
import org.churchpresenter.strings.generated.resources.setup_step3_title
import org.churchpresenter.strings.generated.resources.song_folder_with_count
import org.churchpresenter.strings.generated.resources.system_storage_status_file_count
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing02
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.icons.generated.resources.Res as IconRes

// ── Step 4: Bible ────────────────────────────────────────────────────────────────────────────

/**
 * The Bible folder, set and filled from the wizard itself: Browse…, what is in it, and the
 * catalogue to download from.
 *
 * @param onDirectoryChange called with the folder the person picked.
 * @param onBibleInstalled called with the file name of a translation just downloaded.
 */
@Composable
internal fun BibleStep(
    directory: String,
    fileManager: FileManager,
    onDirectoryChange: (String) -> Unit,
    onBibleInstalled: (String) -> Unit,
    onOpenConverter: () -> Unit,
) {
    WizardPanelHeader(
        icon = Icons.Filled.Book,
        title = stringResource(Res.string.setup_step2_title),
        subtitle = stringResource(Res.string.setup_bible_subtitle),
    )
    val status = rememberDirStatus(directory)
    val files = rememberBibleFiles(fileManager, directory)
    var showCatalog by remember(directory) { mutableStateOf(false) }
    var notWritable by remember(directory) { mutableStateOf(false) }
    val found = files.value
    WizardFolderCard(
        title = stringResource(Res.string.setup_bible_folder),
        icon = IconRes.drawable.ic_storage_bible,
        tint = AppTheme.colors.bible,
        path = directory,
        status = status,
        linkedDetail = found?.takeIf { it.isNotEmpty() }
            ?.let { stringResource(Res.string.system_storage_status_file_count, it.size) },
        fileManager = fileManager,
        onPathChange = onDirectoryChange,
    ) {
        when {
            directory.isEmpty() -> WizardCardText(stringResource(Res.string.setup_bible_have_files))
            found == null -> ScanningRow(stringResource(Res.string.scanning_directory))
            found.isNotEmpty() -> WizardDetected(found, directory)
        }
        WizardCardRule()
        WizardCardText(stringResource(Res.string.setup_bible_download_body))
        StandardButton(
            text = stringResource(Res.string.bible_catalog_button),
            icon = painterResource(IconRes.drawable.ic_download),
            // Downloads are written the moment they finish, so only into a folder that is really there.
            enabled = status == DirStatus.WRITABLE,
            onClick = {
                notWritable = !BibleInstallSupport.usableDirectory(File(directory))
                showCatalog = !notWritable
            },
        )
        if (notWritable) {
            Text(
                text = stringResource(Res.string.bible_catalog_folder_not_writable),
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.error,
            )
        }
    }
    ConverterCard(
        title = stringResource(Res.string.setup_bible_other_format_title),
        body = stringResource(Res.string.setup_bible_other_format_body),
        onOpenConverter = onOpenConverter,
    )
    LaterNote(
        stringResource(Res.string.setup_bible_later),
        stringResource(Res.string.setup_path_storage),
        stringResource(Res.string.setup_path_bible),
    )
    val childWindowOpen = LocalWizardChildWindowOpen.current
    DisposableEffect(showCatalog) {
        childWindowOpen.value = showCatalog
        onDispose { childWindowOpen.value = false }
    }
    if (showCatalog) {
        BibleCatalogBrowserDialog(
            storageDirectory = directory,
            onDismiss = { showCatalog = false },
            onBibleInstalled = { fileName ->
                onBibleInstalled(fileName)
                files.value = files.value.orEmpty() + fileName
            },
        )
    }
}

// ── Step 5: song books ───────────────────────────────────────────────────────────────────────

/**
 * The songs folder, set and filled from the wizard: Browse…, the song books in it, the samples,
 * and the Converter for a library in another app's format.
 *
 * @param onDirectoryChange called with the folder the person picked.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SongsStep(
    directory: String,
    fileManager: FileManager,
    onDirectoryChange: (String) -> Unit,
    onOpenConverter: () -> Unit,
) {
    WizardPanelHeader(
        icon = Icons.Filled.MusicNote,
        title = stringResource(Res.string.setup_step3_title),
        subtitle = stringResource(Res.string.setup_songs_subtitle),
    )
    val status = rememberDirStatus(directory)
    // Bumped after the samples are copied, so the folder is scanned again and shows them.
    var rescan by remember { mutableIntStateOf(0) }
    val scan = key(rescan) { rememberSongScan(fileManager, directory) }
    val scope = rememberCoroutineScope()
    var copyingSamples by remember { mutableStateOf(false) }
    val samplePrompts = songSamplePrompts(onTop = true)
    val bookChips = scan.folders.map { (name, count) -> stringResource(Res.string.song_folder_with_count, name, count) }
    WizardFolderCard(
        title = stringResource(Res.string.setup_songs_folder),
        icon = IconRes.drawable.ic_storage_songs,
        tint = AppTheme.colors.song,
        path = directory,
        status = status,
        linkedDetail = scan.folders.takeIf { it.isNotEmpty() }
            ?.let { stringResource(Res.string.setup_songs_book_count, it.size) },
        fileManager = fileManager,
        onPathChange = onDirectoryChange,
    ) {
        when {
            scan.scanning -> ScanningRow(stringResource(Res.string.scanning_directory))
            bookChips.isNotEmpty() -> WizardDetected(bookChips, directory)
            else -> WizardCardText(stringResource(Res.string.setup_songs_no_songs))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing08), verticalAlignment = Alignment.CenterVertically) {
            StandardButton(
                text = stringResource(Res.string.add_song_samples),
                icon = painterResource(IconRes.drawable.ic_add),
                enabled = status == DirStatus.WRITABLE && !copyingSamples,
                onClick = {
                    if (samplePrompts.confirmOverwrite(directory)) {
                        copyingSamples = true
                        scope.launch {
                            val count = withContext(Dispatchers.IO) { copySongSamples(directory) }
                            copyingSamples = false
                            // No message box: the new song book shows up in Detected on the rescan.
                            if (count > 0) rescan++
                        }
                    }
                },
            )
            if (copyingSamples) ProgressSpinner(size = ProgressSpinnerSize.Small)
        }
    }
    ConverterCard(
        title = stringResource(Res.string.setup_songs_other_app_title),
        body = stringResource(Res.string.setup_songs_other_app_body),
        onOpenConverter = onOpenConverter,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing04),
            verticalArrangement = Arrangement.spacedBy(spacing04),
        ) {
            SONG_IMPORT_APPS.forEach { AppNameChip(it) }
        }
    }
    LaterNote(stringResource(Res.string.setup_songs_later), stringResource(Res.string.setup_path_storage))
}

/** The apps whose song libraries the Converter reads; product names, so not translated. */
private val SONG_IMPORT_APPS = listOf(
    "SongBeamer", "OpenLP", "OpenSong", "FreeShow", "Free Worship",
    "EasySlides", "Quelea", "VideoPsalm", "SoftProjector",
)

/** One app name under the Converter card. */
@Composable
private fun AppNameChip(name: String) {
    Text(
        text = name,
        style = AppTheme.typography.captionSmall,
        color = AppTheme.colors.onSurface,
        maxLines = 1,
        modifier = Modifier
            .clip(AppTheme.shapes.chip)
            .background(AppTheme.colors.surfaceContainerHighest)
            .padding(horizontal = spacing08, vertical = spacing02),
    )
}
