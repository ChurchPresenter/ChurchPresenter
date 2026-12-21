/*
 * The left half of the Background panel: the Colors / Images / Videos categories and the grid of
 * tiles under them — the design's library, with the app's own stock backgrounds standing where the
 * mockup drew placeholder art.
 */
package org.churchpresenter.profiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.churchpresenter.canvas.CameraDevice
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongBackgroundType
import org.churchpresenter.hosanna.composables.surface.HorizontalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.media.data.StockMediaClient
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.utils.Utils.parseHexColor
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.song_background_browse
import org.churchpresenter.strings.generated.resources.song_background_category_cameras
import org.churchpresenter.strings.generated.resources.song_background_category_colors
import org.churchpresenter.strings.generated.resources.song_background_category_images
import org.churchpresenter.strings.generated.resources.song_background_category_videos
import org.churchpresenter.strings.generated.resources.song_background_option_count
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.jetbrains.compose.resources.stringResource
import java.io.File
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.coroutines.CoroutineContext
import kotlin.io.path.Path

/** The design's library column: the category row, then the only part of the panel that scrolls. */
@Composable
internal fun SongBackgroundLibrary(
    background: SongBackground,
    onChange: (SongBackground) -> Unit,
    swatchAspect: Float,
    modifier: Modifier = Modifier,
    /**
     * The cameras to offer, or null to ask this machine. A test passes a list: enumeration shells
     * out to ffmpeg and answers differently on every machine, which is neither fast nor repeatable.
     */
    devices: List<CameraDevice>? = null,
) {
    var category by remember(background.type) { mutableStateOf(categoryOf(background.type)) }
    val entries = rememberMediaEntries(category)
    val cameras = rememberCameras(category, devices, keeping = background.camera.deviceName)
    val count = when (category) {
        SongBackgroundType.COLOR -> SONG_BACKGROUND_COLORS.size
        SongBackgroundType.CAMERA -> cameras.size
        else -> entries.size + 1
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing10, vertical = spacing08),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing04),
        ) {
            CategoryPill(
                stringResource(Res.string.song_background_category_colors),
                category == SongBackgroundType.COLOR,
            ) { category = SongBackgroundType.COLOR }
            CategoryPill(
                stringResource(Res.string.song_background_category_images),
                category == SongBackgroundType.IMAGE,
            ) { category = SongBackgroundType.IMAGE }
            CategoryPill(
                stringResource(Res.string.song_background_category_videos),
                category == SongBackgroundType.VIDEO,
            ) { category = SongBackgroundType.VIDEO }
            CategoryPill(
                stringResource(Res.string.song_background_category_cameras),
                category == SongBackgroundType.CAMERA,
            ) { category = SongBackgroundType.CAMERA }
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(Res.string.song_background_option_count, count),
                fontSize = AppTheme.typography.micro.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = AppTheme.colors.outlineVariant)
        // A grid state per category: the scrollbar and the grid have to agree about which list is
        // under them, and a category change starts at the top rather than at the old offset.
        val gridState = remember(category) { LazyGridState() }
        Box(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(TILE_MIN_WIDTH),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = spacing10,
                    end = spacing10 + SCROLLBAR_GUTTER,
                    top = spacing08,
                    bottom = spacing10,
                ),
                horizontalArrangement = Arrangement.spacedBy(spacing06),
                verticalArrangement = Arrangement.spacedBy(spacing06),
            ) {
                if (category == SongBackgroundType.COLOR) {
                    items(SONG_BACKGROUND_COLORS) { entry ->
                        SwatchTile(
                            label = stringResource(entry.label),
                            selected = entry.selects(background, SONG_BACKGROUND_NAMED_COLORS),
                            badge = if (entry.own) SwatchBadge.PLUS else SwatchBadge.NONE,
                            swatchAspect = swatchAspect,
                            onClick = { onChange(entry.applyTo(background)) },
                        ) {
                            ColorTileFill(entry, background)
                        }
                    }
                } else if (category == SongBackgroundType.CAMERA) {
                    cameraTiles(cameras, background, swatchAspect, onChange)
                } else {
                    mediaTiles(category, entries, background, swatchAspect, onChange)
                }
            }
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = spacing04),
                adapter = rememberScrollbarAdapter(gridState),
            )
        }
    }
}

/** What the grid keeps clear on its right so a tile never sits under the scrollbar. */
private val SCROLLBAR_GUTTER = 8.dp

/** The tiles for Images and Videos: Browse… first, then the stock library. */
private fun LazyGridScope.mediaTiles(
    category: String,
    entries: List<LibraryEntry>,
    background: SongBackground,
    swatchAspect: Float,
    onChange: (SongBackground) -> Unit,
) {
    val isVideo = category == SongBackgroundType.VIDEO
    val chosen = if (isVideo) background.video else background.image
    item {
        val scope = rememberCoroutineScope()
        val label = stringResource(Res.string.song_background_browse)
        val browsedIsChosen = chosen.isNotBlank() && entries.none {
            (it as? DownloadedEntry)?.file?.absolutePath == chosen
        }
        SwatchTile(
            label = if (browsedIsChosen) File(chosen).name else label,
            selected = browsedIsChosen,
            badge = SwatchBadge.PLUS,
            swatchAspect = swatchAspect,
            onClick = {
                scope.launch {
                    browseForMedia(isVideo, label)?.let { onChange(mediaBackground(background, isVideo, it)) }
                }
            },
        ) {
            if (browsedIsChosen && !isVideo) {
                MediaTileFill(DownloadedEntry(File(chosen)), false)
            } else {
                Box(Modifier.fillMaxSize().background(AppTheme.colors.surfaceContainerHighest))
            }
        }
    }
    items(entries) { entry ->
        val scope = rememberCoroutineScope()
        val path = (entry as? DownloadedEntry)?.file?.absolutePath
        SwatchTile(
            label = entry.name,
            selected = path != null && path == chosen,
            badge = if (isVideo) SwatchBadge.PLAY else SwatchBadge.NONE,
            swatchAspect = swatchAspect,
            onClick = {
                scope.launch {
                    val file = when (entry) {
                        is DownloadedEntry -> entry.file
                        is BundledEntry -> materializeBundledEntry(entry.name)
                    }
                    onChange(mediaBackground(background, isVideo, file.absolutePath))
                }
            },
        ) {
            MediaTileFill(entry, isVideo)
        }
    }
}

@Composable
private fun ColorTileFill(entry: ColorSwatchDef, background: SongBackground) {
    val modifier = Modifier.fillMaxSize()
    when {
        entry.own -> Box(modifier.background(parseHexColor(background.color)))
        entry.gradient -> Box(
            modifier.background(
                Brush.verticalGradient(
                    listOf(parseHexColor(entry.color), parseHexColor(entry.colorEnd.orEmpty())),
                ),
            ),
        )
        else -> Box(modifier.background(parseHexColor(entry.color)))
    }
}

@Composable
private fun MediaTileFill(entry: LibraryEntry, isVideo: Boolean) {
    if (isVideo) {
        Box(Modifier.fillMaxSize().background(AppTheme.colors.projector))
        return
    }
    var bitmap by remember(entry.key) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(entry.key) { mutableStateOf(true) }
    val decodeOn = LocalThumbnailContext.current
    LaunchedEffect(entry.key) {
        bitmap = withContext(decodeOn) { loadThumbnailBitmap(entry) }
        loading = false
    }
    val shot = bitmap
    if (shot == null) {
        val placeholder = Modifier.fillMaxSize().background(AppTheme.colors.surfaceContainerHighest)
        Box(if (loading) placeholder.testTag(SONG_BACKGROUND_THUMBNAIL_LOADING_TAG) else placeholder)
    } else {
        Image(
            bitmap = shot,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().testTag(SONG_BACKGROUND_THUMBNAIL_TAG),
        )
    }
}

/**
 * Where the library's folder is listed and a tile's thumbnail decoded: off the UI thread, on the IO
 * pool. A screenshot test provides [kotlinx.coroutines.Dispatchers.Unconfined] so the work runs inside
 * the composition's own and `waitForIdle` covers it -- otherwise it can only poll against a clock.
 */
internal val LocalThumbnailContext = staticCompositionLocalOf<CoroutineContext> { Dispatchers.IO }

/** A library picture whose thumbnail has been decoded and drawn. */
internal const val SONG_BACKGROUND_THUMBNAIL_TAG = "song_background_thumbnail"

/** A library picture whose thumbnail is still being decoded off the UI thread. */
internal const val SONG_BACKGROUND_THUMBNAIL_LOADING_TAG = "song_background_thumbnail_loading"

/**
 * The stock library's entries for [category], bundled ones included. The folder is listed and the
 * bundled index read on [LocalThumbnailContext], off the UI thread: the list starts empty and fills
 * in, and every category switch lists the folder again.
 */
@Composable
private fun rememberMediaEntries(category: String): List<LibraryEntry> {
    if (category == SongBackgroundType.COLOR) return emptyList()
    val mediaType = if (category == SongBackgroundType.VIDEO) {
        StockMediaClient.StockMediaType.VIDEO
    } else {
        StockMediaClient.StockMediaType.PHOTO
    }
    val loadOn = LocalThumbnailContext.current
    var library by remember(category) { mutableStateOf(StockLibrary()) }
    LaunchedEffect(category) {
        library = loadStockLibrary(File(System.getProperty("user.home"), STOCK_LIBRARY_DIR), mediaType, loadOn)
    }
    return remember(library) { libraryEntries(library.downloaded, library.bundled, "") }
}

/** Which category tab a background of [type] belongs to; a gradient is a colour. */
private fun categoryOf(type: String): String = when (type) {
    SongBackgroundType.IMAGE -> SongBackgroundType.IMAGE
    SongBackgroundType.VIDEO -> SongBackgroundType.VIDEO
    SongBackgroundType.CAMERA -> SongBackgroundType.CAMERA
    else -> SongBackgroundType.COLOR
}

/** [background] pointing at [path], as a picture or a clip. */
private fun mediaBackground(background: SongBackground, isVideo: Boolean, path: String): SongBackground =
    if (isVideo) {
        background.copy(type = SongBackgroundType.VIDEO, video = path)
    } else {
        background.copy(type = SongBackgroundType.IMAGE, image = path)
    }

private suspend fun browseForMedia(isVideo: Boolean, filterLabel: String): String? {
    val filter = if (isVideo) {
        FileNameExtensionFilter(filterLabel, "mp4", "mov", "avi", "mkv", "webm")
    } else {
        FileNameExtensionFilter(filterLabel, "jpg", "jpeg", "png", "gif", "bmp", "webp")
    }
    return FileChooser.platformInstance.chooseSingle(
        path = Path(System.getProperty("user.home")),
        filters = listOf(filter),
        title = "",
        selectDirectory = false,
    )?.toString()
}

private val TILE_MIN_WIDTH = 82.dp
