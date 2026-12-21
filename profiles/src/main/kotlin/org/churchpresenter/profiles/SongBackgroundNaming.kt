/*
 * What the Background panel calls the thing it is showing — the name over the preview, the meta
 * line under it, the badge in the preview's corner, and the fill every one of those previews draws.
 */
package org.churchpresenter.profiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.core.models.songs.SONG_BACKGROUND_FULL_OPACITY
import org.churchpresenter.core.models.songs.SongBackground
import org.churchpresenter.core.models.songs.SongBackgroundType
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.presenter.backgroundBlurRadius
import org.churchpresenter.sharedui.utils.Utils.parseHexColor
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.song_background_camera_live
import org.churchpresenter.strings.generated.resources.song_background_category_cameras
import org.churchpresenter.strings.generated.resources.song_background_category_colors
import org.churchpresenter.strings.generated.resources.song_background_category_images
import org.churchpresenter.strings.generated.resources.song_background_category_videos
import org.churchpresenter.strings.generated.resources.song_background_custom_color
import org.churchpresenter.strings.generated.resources.song_background_follows_settings
import org.churchpresenter.strings.generated.resources.song_background_inherited
import org.churchpresenter.strings.generated.resources.song_background_meta
import org.churchpresenter.strings.generated.resources.song_background_video_loop
import org.churchpresenter.strings.generated.resources.unit_px
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing01
import org.churchpresenter.theme.spacing02
import org.jetbrains.compose.resources.stringResource
import java.io.File

/** The name over the preview: the file, the swatch, or the fact that nothing is overridden. */
@Composable
internal fun songBackgroundName(background: SongBackground): String = when {
    !background.isCustom -> stringResource(Res.string.song_background_inherited)
    // A camera has no mediaPath — that is a file, and File(...).name on "avfoundation://0" is "0".
    background.type == SongBackgroundType.CAMERA ->
        background.camera.deviceName.ifBlank { background.camera.devicePath }
    background.mediaPath.isNotBlank() -> File(background.mediaPath).name
    else ->
        SONG_BACKGROUND_COLORS
            .firstOrNull { !it.own && it.selects(background, SONG_BACKGROUND_NAMED_COLORS) }
            ?.let { stringResource(it.label) }
            ?: stringResource(Res.string.song_background_custom_color)
}

/** The line under it: which category, and what dim and blur are set to. */
@Composable
internal fun songBackgroundMeta(background: SongBackground): String {
    if (!background.isCustom) return stringResource(Res.string.song_background_follows_settings)
    return stringResource(
        Res.string.song_background_meta,
        stringResource(songBackgroundCategoryLabel(background.type)),
        "${background.dim}%",
        "${background.blur}${stringResource(Res.string.unit_px)}",
    )
}

/** The preview's corner badge: "video loop" for a clip, the background's own name otherwise. */
@Composable
internal fun songBackgroundBadge(background: SongBackground): String = when {
    !background.isCustom -> stringResource(Res.string.song_background_inherited)
    background.type == SongBackgroundType.VIDEO -> stringResource(Res.string.song_background_video_loop)
    background.type == SongBackgroundType.CAMERA -> stringResource(Res.string.song_background_camera_live)
    else -> songBackgroundName(background)
}

private fun songBackgroundCategoryLabel(type: String) = when (type) {
    SongBackgroundType.IMAGE -> Res.string.song_background_category_images
    SongBackgroundType.VIDEO -> Res.string.song_background_category_videos
    SongBackgroundType.CAMERA -> Res.string.song_background_category_cameras
    else -> Res.string.song_background_category_colors
}

/**
 * Draws whatever [background] points at, blurred and overscanned the way the presenter does it, so
 * the preview and the screen agree. A clip and a camera show as black — spinning up VLC, or opening
 * a capture device, for a thumbnail inside the editor is not worth what it costs — unless [stills]
 * is set, when a clip shows its first frame instead (one cached ffmpeg run, see [PreviewStills]).
 */
@Composable
fun SongBackgroundFill(background: SongBackground, modifier: Modifier, stills: Boolean = false) {
    // Measured, because a blur is stored against a 1920-wide output and this draws a tile a
    // fraction of that. Passing the stored radius straight to Modifier.blur made a tile roughly
    // twelve times softer than the screen it stands for.
    BoxWithConstraints(modifier) {
        val fill = Modifier.fillMaxSize()
        val blurred = if (background.blur > 0) {
            fill.graphicsLayer {
                scaleX = BLUR_OVERSCAN
                scaleY = BLUR_OVERSCAN
            }
                .blur(backgroundBlurRadius(background.blur, maxWidth))
        } else {
            fill
        }
        // The presenter fades the background itself and then washes black over it; a preview that
        // skipped either would show a look the screen never produces.
        val shaped =
            if (background.opacity < SONG_BACKGROUND_FULL_OPACITY) {
                blurred.alpha(background.opacity / PERCENT)
            } else {
                blurred
            }
        when {
            !background.isCustom -> Box(shaped.background(AppTheme.colors.projector))
            background.type == SongBackgroundType.GRADIENT -> Box(
                shaped.background(
                    Brush.verticalGradient(
                        listOf(parseHexColor(background.color), parseHexColor(background.colorEnd)),
                    ),
                ),
            )
            background.type == SongBackgroundType.IMAGE -> ImageFill(background.image, shaped)
            background.type == SongBackgroundType.VIDEO && stills -> {
                val density = LocalDensity.current
                val width = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
                val height = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
                VideoStillFill(background.video, width, height, shaped)
            }
            // A camera is black here for the reason a clip is, and more so: this tile is drawn by
            // every quick-tray button and every settings strip at once, so a live preview would
            // hold the device open for as long as any of them is on screen.
            background.type == SongBackgroundType.VIDEO ||
                background.type == SongBackgroundType.CAMERA -> Box(shaped.background(AppTheme.colors.projector))
            else -> Box(shaped.background(parseHexColor(background.color)))
        }
        // The wash the comment above promises, which was never actually drawn.
        if (background.dim > 0) {
            Box(Modifier.fillMaxSize().background(AppTheme.colors.projector.copy(alpha = background.dim / PERCENT)))
        }
    }
}

/** A percentage as a fraction. */
private const val PERCENT = 100f

@Composable
private fun ImageFill(path: String, modifier: Modifier) {
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        bitmap = withContext(Dispatchers.IO) { loadThumbnailBitmap(DownloadedEntry(File(path))) }
    }
    val shot = bitmap
    if (shot == null) {
        Box(modifier.background(AppTheme.colors.projector))
    } else {
        Image(bitmap = shot, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

@Composable
private fun VideoStillFill(path: String, width: Int, height: Int, modifier: Modifier) {
    var bitmap by remember(path, width, height) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path, width, height) {
        bitmap = withContext(Dispatchers.IO) { PreviewStills.videoFrame(File(path), width, height) }
    }
    val shot = bitmap
    if (shot == null) {
        Box(modifier.background(AppTheme.colors.projector))
    } else {
        Image(
            bitmap = shot,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.testTag(SONG_BACKGROUND_VIDEO_STILL_TAG),
        )
    }
}

const val SONG_BACKGROUND_VIDEO_STILL_TAG = "song_background_video_still"
const val SONG_BACKGROUND_VIDEO_BADGE_TAG = "song_background_video_badge"

/** The small video glyph a tile wears in a corner when its background is a clip; nothing otherwise. */
@Composable
fun SongBackgroundVideoBadge(background: SongBackground, modifier: Modifier = Modifier) {
    if (background.type != SongBackgroundType.VIDEO) return
    Box(
        modifier = modifier
            .testTag(SONG_BACKGROUND_VIDEO_BADGE_TAG)
            .clip(AppTheme.shapes.badge)
            .background(AppTheme.colors.projector.copy(alpha = VIDEO_BADGE_SCRIM_ALPHA))
            .padding(horizontal = spacing02, vertical = spacing01),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Movie,
            contentDescription = null,
            modifier = Modifier.size(10.dp),
            tint = AppTheme.colors.shine.copy(alpha = VIDEO_BADGE_INK_ALPHA),
        )
    }
}

private const val VIDEO_BADGE_SCRIM_ALPHA = 0.4f
private const val VIDEO_BADGE_INK_ALPHA = 0.85f

/** The presenter overscans a blurred background by the same amount; the preview must match. */
private const val BLUR_OVERSCAN = 1.08f
