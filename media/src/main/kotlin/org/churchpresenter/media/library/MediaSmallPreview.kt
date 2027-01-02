package org.churchpresenter.media.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.feedback.Tooltip
import org.churchpresenter.hosanna.composables.icon.Icon
import org.churchpresenter.hosanna.composables.interaction.iconClick
import org.churchpresenter.media.composables.SharedVideoOutputDisplay
import org.churchpresenter.media.tabs.MediaTabScope
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.contentScale
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.media_library_expand
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.StateAlpha
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MediaTabScope.SmallPreview(
    viewModel: MediaViewModel,
    item: LibraryItem?,
    modifier: Modifier,
    onExpand: () -> Unit,
) {
    val shape = AppTheme.shapes.control
    Box(
        modifier.size(PREVIEW_WIDTH, PREVIEW_HEIGHT).clip(shape)
            .background(AppTheme.colors.projector)
            .border(1.dp, AppTheme.colors.outlineVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        ClipPicture(viewModel, item)
        Box(Modifier.align(Alignment.BottomEnd).padding(AppTheme.spacing.s)) { ExpandButton(onExpand) }
    }
}

/** The same near-black plate and white icon as the star on a thumbnail, in every theme. */
@Composable
private fun ExpandButton(onClick: () -> Unit) {
    val name = stringResource(Res.string.media_library_expand)
    val colors = AppTheme.colors
    val shape = AppTheme.shapes.chip
    Tooltip(text = name) {
        Box(
            Modifier.keyboardFocusRing(shape)
                .clip(shape)
                .background(colors.screen.copy(alpha = StateAlpha.OVERLAY))
                .iconClick(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = name }
                .padding(AppTheme.spacing.s),
        ) {
            Icon(Icons.Default.OpenInFull, null, Modifier.size(EXPAND_ICON), tint = colors.onScreen)
        }
    }
}

@Composable
internal fun MediaTabScope.ClipPicture(viewModel: MediaViewModel, item: LibraryItem?) {
    val plays = viewModel.isLoaded && !viewModel.isAudioFile && item?.path == viewModel.mediaUrl
    val still = rememberLibraryStill(item)
    val scale = appSettings.mediaScaleMode.contentScale
    when {
        plays && viewModel.currentPosition > 0 -> SharedVideoOutputDisplay(Modifier.fillMaxSize(), scale)
        still != null -> Image(still, null, Modifier.fillMaxSize(), contentScale = scale)
        else -> LibraryGlyph(item)
    }
}

@Composable
internal fun LibraryGlyph(item: LibraryItem?) {
    val audio = item?.type == Constants.MEDIA_TYPE_AUDIO
    Icon(
        if (audio) Icons.Default.GraphicEq else Icons.Default.Videocam,
        contentDescription = null,
        modifier = Modifier.size(if (audio) WAVE_SIZE else GLYPH_SIZE),
        tint = if (audio) AppTheme.colors.tertiary else AppTheme.colors.onScreen.copy(alpha = GLYPH_ALPHA),
    )
}

private val PREVIEW_WIDTH = 156.dp
private val PREVIEW_HEIGHT = 88.dp
private val EXPAND_ICON = 16.dp
private val GLYPH_SIZE = 32.dp
private val WAVE_SIZE = 44.dp
private const val GLYPH_ALPHA = 0.6f
