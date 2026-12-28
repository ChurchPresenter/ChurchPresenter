package org.churchpresenter.signage.tab

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.surface.AlertDialog
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.signage.core.PlayerMessage
import org.churchpresenter.signage.hub.ScreenLink
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.signage_no_preview
import org.churchpresenter.strings.generated.resources.signage_preview
import org.churchpresenter.strings.generated.resources.signage_preview_close
import org.churchpresenter.strings.generated.resources.signage_preview_large
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource
import java.util.Base64
import org.jetbrains.skia.Image as SkiaImage

/**
 * A small picture of what a screen shows, as it last sent one; black with [placeholder] until the
 * first arrives. Clicking it opens it larger. The box is always there, so the card's text keeps its
 * place whether the screen is connected or not.
 */
@Composable
internal fun PreviewThumbnail(
    preview: PlayerMessage.Preview?,
    placeholder: String = stringResource(Res.string.signage_no_preview),
    onOpen: () -> Unit,
) {
    val shape = AppTheme.shapes.s
    val bitmap = rememberPreview(preview)
    val description = stringResource(Res.string.signage_preview)
    Box(
        modifier = Modifier.width(THUMBNAIL_WIDTH.dp).aspectRatio(TV_ASPECT)
            .keyboardFocusRing(shape)
            .clip(shape)
            // The TV's own black, in either theme: this is a picture of the screen.
            .background(AppTheme.colors.projector)
            .clickable(
                enabled = bitmap != null,
                onClickLabel = description,
                role = Role.Button,
                onClick = onOpen,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap,
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                placeholder,
                style = AppTheme.typography.captionSmall,
                color = AppTheme.colors.shine.copy(alpha = NO_PREVIEW_ALPHA),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
}

/**
 * [link]'s last picture while it is recent; null once none has come for [STALE_MS], so a screen that
 * stops sending (an older player, mpv restarting) does not keep showing an old picture as its own.
 */
@Composable
internal fun currentPreview(link: ScreenLink?): PlayerMessage.Preview? {
    val now = rememberNow()
    val at = link?.previewAtMs ?: return null
    return link.preview?.takeIf { now - at <= STALE_MS }
}

/** [screenName]'s picture, large; it sharpens once the screen answers the request for a bigger one. */
@Composable
internal fun LargePreviewDialog(screenName: String, preview: PlayerMessage.Preview?, onDismiss: () -> Unit) {
    val bitmap = rememberPreview(preview)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.signage_preview_large, screenName)) },
        text = {
            Box(
                modifier = Modifier.widthIn(max = LARGE_WIDTH.dp).aspectRatio(TV_ASPECT)
                    .background(AppTheme.colors.projector),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        },
        confirmButton = {
            StandardButton(
                text = stringResource(Res.string.signage_preview_close),
                onClick = onDismiss,
                hierarchy = ButtonHierarchy.Tertiary,
            )
        },
    )
}

/**
 * Decoded once per picture, off the UI thread: up to 720 px a screen, refreshed as each screen
 * reports. The last picture stays until the next is ready; one that will not decode shows as none.
 */
@Composable
private fun rememberPreview(preview: PlayerMessage.Preview?): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(null, preview?.takenAtMs, preview?.width) {
        value = preview?.let {
            withContext(Dispatchers.Default) {
                runCatching {
                    SkiaImage.makeFromEncoded(Base64.getDecoder().decode(it.jpegBase64)).toComposeImageBitmap()
                }.getOrNull()
            }
        }
    }
    return bitmap
}

private const val THUMBNAIL_WIDTH = 176
private const val STALE_MS = 20_000L
private const val LARGE_WIDTH = 720
private const val TV_ASPECT = 16f / 9f
private const val NO_PREVIEW_ALPHA = 0.7f
