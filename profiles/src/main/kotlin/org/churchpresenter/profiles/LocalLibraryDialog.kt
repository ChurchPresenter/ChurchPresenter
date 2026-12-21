package org.churchpresenter.profiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.model.ProgressSpinnerSize
import org.churchpresenter.hosanna.composables.progress.ProgressSpinner
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.surface.Panel
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.media.data.StockMediaClient
import org.churchpresenter.sharedui.utils.LocalMainWindowState
import org.churchpresenter.sharedui.utils.OwnedDialogWindow
import org.churchpresenter.sharedui.utils.rememberCenteredDialogState
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.stock_library_empty
import org.churchpresenter.strings.generated.resources.stock_library_search_placeholder
import org.churchpresenter.strings.generated.resources.stock_library_title_photos
import org.churchpresenter.strings.generated.resources.stock_library_title_videos
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.ProvideUiScale
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing20
import org.jetbrains.compose.resources.stringResource
import java.io.File
import kotlin.coroutines.CoroutineContext
import org.churchpresenter.profiles.generated.resources.Res as BundledRes
import org.jetbrains.skia.Image as SkiaImage

private const val THUMB_ASPECT_W = 4f
private const val THUMB_ASPECT_H = 3f

private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "bmp")
private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "avi", "mkv", "webm")
private const val BUNDLED_BACKGROUNDS_PATH = "files/backgrounds"

/** The stock library's folder under the user's home, where downloads and picked bundled files land. */
internal const val STOCK_LIBRARY_DIR = ".churchpresenter/stock-backgrounds"

/** Tags the decoded thumbnail [Image] so tests can wait for the async load to finish. */
internal const val LIBRARY_THUMBNAIL_IMAGE_TAG = "library_thumbnail_image"

/** An entry in the local library grid — either a file the user already downloaded, or one shipped with the app. */
internal sealed interface LibraryEntry {
    val name: String
    val key: String
}
internal data class DownloadedEntry(val file: File) : LibraryEntry {
    override val name get() = file.name
    override val key get() = file.absolutePath
}
internal data class BundledEntry(override val name: String) : LibraryEntry {
    override val key get() = "bundled:$name"
}

/** Combines downloaded and bundled entries (bundled ones already downloaded under the same name are
 * hidden), then applies the search filter. */
internal fun libraryEntries(
    downloadedFiles: List<File>,
    bundledFileNames: List<String>,
    searchQuery: String,
): List<LibraryEntry> {
    val downloadedNames = downloadedFiles.map { it.name }.toSet()
    val downloaded: List<LibraryEntry> = downloadedFiles.map { DownloadedEntry(it) }
    val bundled: List<LibraryEntry> = bundledFileNames
        .filter { it !in downloadedNames }
        .sorted()
        .map { BundledEntry(it) }
    val combined = downloaded + bundled
    return if (searchQuery.isBlank()) combined else combined.filter { it.name.contains(searchQuery, ignoreCase = true) }
}

/** Lists the user's already-downloaded stock files of [mediaType] from [storageDir], newest first. */
internal fun scanDownloadedFiles(storageDir: File, mediaType: StockMediaClient.StockMediaType): List<File> {
    val extensions = if (mediaType == StockMediaClient.StockMediaType.PHOTO) IMAGE_EXTENSIONS else VIDEO_EXTENSIONS
    return storageDir.listFiles { file -> file.isFile && file.extension.lowercase() in extensions }
        ?.sortedByDescending { it.lastModified() }
        ?: emptyList()
}

/** Names of the bundled backgrounds shipped with the app for [mediaType] (only photos ship any; videos never do). */
internal suspend fun loadBundledFileNames(mediaType: StockMediaClient.StockMediaType): List<String> {
    if (mediaType != StockMediaClient.StockMediaType.PHOTO) return emptyList()
    return try {
        BundledRes.readBytes("$BUNDLED_BACKGROUNDS_PATH/index.txt")
            .toString(Charsets.UTF_8)
            .lines()
            .filter { it.isNotBlank() }
    } catch (_: Exception) {
        emptyList()
    }
}

/** What the stock library holds for one media type: the downloaded files and the bundled names. */
internal data class StockLibrary(
    val downloaded: List<File> = emptyList(),
    val bundled: List<String> = emptyList(),
)

/**
 * Lists [storageDir] and reads the bundled index for [mediaType] on [context], off the UI thread:
 * the folder may be large, and the index is read out of the app's jar.
 */
internal suspend fun loadStockLibrary(
    storageDir: File,
    mediaType: StockMediaClient.StockMediaType,
    context: CoroutineContext = Dispatchers.IO,
): StockLibrary = withContext(context) {
    StockLibrary(scanDownloadedFiles(storageDir, mediaType), loadBundledFileNames(mediaType))
}

/** Copies a bundled background out of app resources into the stock library folder the first time it's picked. */
internal suspend fun materializeBundledEntry(fileName: String): File = withContext(Dispatchers.IO) {
    val dir = File(System.getProperty("user.home"), ".churchpresenter/stock-backgrounds")
    dir.mkdirs()
    val target = File(dir, fileName)
    if (!target.exists()) {
        target.writeBytes(BundledRes.readBytes("$BUNDLED_BACKGROUNDS_PATH/$fileName"))
    }
    target
}

/**
 * Lets the user pick a previously downloaded stock photo/video from the app's local
 * library (~/.churchpresenter/stock-backgrounds/) without hitting the network again.
 */
@Composable
fun LocalLibraryDialog(
    mediaType: StockMediaClient.StockMediaType,
    onDismiss: () -> Unit,
    onMediaSelected: (filePath: String) -> Unit,
) {
    val titleRes = if (mediaType == StockMediaClient.StockMediaType.PHOTO) {
        Res.string.stock_library_title_photos
    } else {
        Res.string.stock_library_title_videos
    }

    // Listed and read off the UI thread; the grid starts empty and fills in.
    var library by remember(mediaType) { mutableStateOf(StockLibrary()) }
    LaunchedEffect(mediaType) {
        library = loadStockLibrary(File(System.getProperty("user.home"), STOCK_LIBRARY_DIR), mediaType)
    }

    val mainWindowState = LocalMainWindowState.current
    val dialogState = rememberCenteredDialogState(mainWindowState, 1100.dp, 800.dp)

    OwnedDialogWindow(
        onCloseRequest = onDismiss,
        state = dialogState,
        title = stringResource(titleRes),
        resizable = true,
    ) {
        ProvideUiScale {
            LocalLibraryDialogContent(
                mediaType = mediaType,
                downloadedFiles = library.downloaded,
                bundledFileNames = library.bundled,
                onDismiss = onDismiss,
                onMediaSelected = onMediaSelected,
            )
        }
    }
}

@Composable
internal fun LocalLibraryDialogContent(
    mediaType: StockMediaClient.StockMediaType,
    downloadedFiles: List<File>,
    bundledFileNames: List<String>,
    onDismiss: () -> Unit,
    onMediaSelected: (filePath: String) -> Unit,
) {
    val titleRes = if (mediaType == StockMediaClient.StockMediaType.PHOTO) {
        Res.string.stock_library_title_photos
    } else {
        Res.string.stock_library_title_videos
    }

    var searchQuery by remember { mutableStateOf("") }
    val entries: List<LibraryEntry> = remember(downloadedFiles, bundledFileNames, searchQuery) {
        libraryEntries(downloadedFiles, bundledFileNames, searchQuery)
    }
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()

    Panel(modifier = Modifier.fillMaxSize(), color = AppTheme.colors.surface) {
        Column(modifier = Modifier.fillMaxSize().padding(spacing20)) {
            Text(
                text = stringResource(titleRes),
                style = AppTheme.typography.headline,
                color = AppTheme.colors.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(Res.string.stock_library_search_placeholder),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (entries.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.stock_library_empty),
                        modifier = Modifier.align(Alignment.Center),
                        color = AppTheme.colors.onSurface.copy(alpha = 0.6f),
                    )
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(160.dp),
                        horizontalArrangement = Arrangement.spacedBy(spacing08),
                        verticalArrangement = Arrangement.spacedBy(spacing08),
                        modifier = Modifier.fillMaxSize().padding(end = spacing12),
                    ) {
                        items(entries, key = { it.key }) { entry ->
                            LibraryThumbnail(
                                entry = entry,
                                isVideo = mediaType == StockMediaClient.StockMediaType.VIDEO,
                                onClick = {
                                    when (entry) {
                                        is DownloadedEntry -> {
                                            onMediaSelected(entry.file.absolutePath)
                                            onDismiss()
                                        }
                                        is BundledEntry -> coroutineScope.launch {
                                            val file = materializeBundledEntry(entry.name)
                                            onMediaSelected(file.absolutePath)
                                            onDismiss()
                                        }
                                    }
                                },
                            )
                        }
                    }
                    VerticalScrollbar(
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        adapter = rememberScrollbarAdapter(scrollState = gridState),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                StandardButton(
                    text = stringResource(Res.string.cancel),
                    onClick = onDismiss,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            }
        }
    }
}

/** Decodes an entry's thumbnail image, or `null` if the file is missing/corrupt/unreadable. */
internal suspend fun loadThumbnailBitmap(entry: LibraryEntry): ImageBitmap? = try {
    val bytes = when (entry) {
        is DownloadedEntry -> entry.file.readBytes()
        is BundledEntry -> BundledRes.readBytes("$BUNDLED_BACKGROUNDS_PATH/${entry.name}")
    }
    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
} catch (_: Exception) {
    null
}

@Composable
private fun LibraryThumbnail(
    entry: LibraryEntry,
    isVideo: Boolean,
    onClick: () -> Unit,
) {
    var bitmap by remember(entry.key) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(entry.key) {
        if (!isVideo) {
            bitmap = withContext(Dispatchers.IO) { loadThumbnailBitmap(entry) }
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(THUMB_ASPECT_W / THUMB_ASPECT_H)
            .clip(AppTheme.shapes.chip)
            .background(AppTheme.colors.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        when {
            isVideo -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = AppTheme.colors.onSurfaceVariant,
                    )
                    Text(
                        text = entry.name,
                        style = AppTheme.typography.captionSmall,
                        color = AppTheme.colors.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = spacing04),
                    )
                }
            }
            bitmap != null -> {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().testTag(LIBRARY_THUMBNAIL_IMAGE_TAG),
                )
            }
            else -> {
                ProgressSpinner(modifier = Modifier.align(Alignment.Center), size = ProgressSpinnerSize.Inline)
            }
        }
    }
}
