@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package org.churchpresenter.media.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.button.StandardButton
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.media.composables.SoftwareVideoPlayer
import org.churchpresenter.media.composables.VideoPlayer
import org.churchpresenter.media.tabs.LocalMediaVlcPlayers
import org.churchpresenter.media.tabs.MediaOutputPreview
import org.churchpresenter.media.tabs.MediaTabScope
import org.churchpresenter.media.tabs.RecentMediaFiles
import org.churchpresenter.media.viewmodel.MediaViewModel
import org.churchpresenter.sharedui.composables.bibleListCard
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.utils.PreviewOutput
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.media_library_collapse
import org.churchpresenter.strings.generated.resources.media_library_default_announcements
import org.churchpresenter.strings.generated.resources.media_library_default_backgrounds
import org.churchpresenter.strings.generated.resources.media_library_default_music
import org.churchpresenter.strings.generated.resources.media_library_default_testimonies
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MediaTabScope.MediaLibraryLayout(
    viewModel: MediaViewModel,
    previewOutputPicker: @Composable (Modifier) -> PreviewOutput,
    modifier: Modifier = Modifier,
) {
    val libraryScope = rememberCoroutineScope()
    val library = remember { MediaLibraryViewModel(libraryScope) }
    val music = stringResource(Res.string.media_library_default_music)
    val backgrounds = stringResource(Res.string.media_library_default_backgrounds)
    val starting = listOf(
        stringResource(Res.string.media_library_default_announcements),
        backgrounds,
        music,
        stringResource(Res.string.media_library_default_testimonies),
    )
    val import = remember { MediaImport(libraryScope, SuggestedCategories(music, backgrounds)) }
    LaunchedEffect(library) {
        val recent = RecentMediaFiles.pinned + RecentMediaFiles.paths
        library.open(LibrarySeed(starting, recent, RecentMediaFiles.pinned.toSet()))
    }

    val onScreen = presenterManager
        ?.takeIf { it.isLive(Presenting.MEDIA) && it.showPresenterWindow.value }?.mediaOnAir
    // In this order: a clip the Schedule loads is the selection before the effect below asks for it.
    LaunchedEffect(viewModel.mediaUrl) {
        if (viewModel.mediaUrl.isNotBlank()) state.libraryPath = viewModel.mediaUrl
    }
    LaunchedEffect(onScreen == null) {
        val wanted = state.libraryPath
        if (onScreen == null && wanted != null && wanted != viewModel.mediaUrl) {
            viewModel.loadMedia(wanted, mediaTypeOf(wanted))
        }
    }
    val select = { item: LibraryItem ->
        state.libraryPath = item.path
        if (onScreen == null && viewModel.mediaUrl != item.path) viewModel.loadMedia(item.path, item.type)
    }

    val selected = state.libraryPath?.let { path ->
        library.document.item(path) ?: libraryItemOf(path).let { item ->
            // A clip from the Schedule goes by the title it has there.
            if (path == viewModel.mediaUrl && viewModel.mediaTitle.isNotBlank()) {
                item.copy(name = viewModel.mediaTitle, type = viewModel.mediaType)
            } else {
                item
            }
        }
    }
    SharedTransitionLayout(modifier.fillMaxWidth()) {
        val sharedPreview: @Composable AnimatedVisibilityScope.() -> Modifier = {
            Modifier.sharedElement(
                rememberSharedContentState(PREVIEW_KEY),
                animatedVisibilityScope = this,
                boundsTransform = { _, _ -> previewTween() },
            )
        }
        Column(Modifier.fillMaxSize()) {
            MediaLibraryPlayers(viewModel)
            MediaPlayerCard(viewModel, selected, onScreen, sharedPreview)
            AnimatedContent(
                targetState = state.previewExpanded,
                transitionSpec = { fadeIn(previewTween()) togetherWith fadeOut(previewTween()) },
                modifier = Modifier.weight(1f),
            ) { expanded ->
                if (expanded) {
                    MediaLargePreview(viewModel, selected, previewOutputPicker, sharedPreview()) {
                        state.previewExpanded = false
                    }
                } else {
                    LibraryPanel(library, import, state.libraryPath, onScreen, select, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun MediaLibraryPlayers(viewModel: MediaViewModel) {
    if (!viewModel.isLoaded || !LocalMediaVlcPlayers.current) return
    if (viewModel.isAudioFile) {
        VideoPlayer(viewModel = viewModel, modifier = Modifier.size(0.dp))
    } else {
        SoftwareVideoPlayer(viewModel = viewModel, modifier = Modifier.size(0.dp))
    }
}

@Composable
private fun MediaTabScope.MediaLargePreview(
    viewModel: MediaViewModel,
    item: LibraryItem?,
    previewOutputPicker: @Composable (Modifier) -> PreviewOutput,
    frame: Modifier,
    onCollapse: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize()
            .padding(start = AppTheme.spacing.xs, end = AppTheme.spacing.xs, bottom = AppTheme.spacing.xs)
            .bibleListCard(),
    ) {
        Column(Modifier.fillMaxSize()) {
            MediaOutputPreview(
                viewModel = viewModel,
                isPresenting = false,
                previewOutputPicker = previewOutputPicker,
                modifier = Modifier.weight(1f),
                picture = item?.let { { ClipPicture(viewModel, it) } },
                frame = frame,
            )
        }
        StandardButton(
            text = stringResource(Res.string.media_library_collapse),
            icon = rememberVectorPainter(Icons.Default.CloseFullscreen),
            onClick = onCollapse,
            hierarchy = ButtonHierarchy.Secondary,
            modifier = Modifier.align(Alignment.TopEnd).padding(AppTheme.spacing.l),
        )
    }
}

private const val PREVIEW_KEY = "preview"
