package org.churchpresenter.slides.tabs

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import org.churchpresenter.sharedui.composables.SplitPreviewPane
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.slides.SlidesOutput
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import java.io.File

/**
 * The Pictures tab's split column: the picture picked in the grid, and the one on screen. Both are
 * drawn from the grid's thumbnails, which are already decoded -- the preview is for recognising a
 * picture, not for judging it at full size.
 */
@Composable
internal fun PicturesSplitPane(viewModel: PicturesViewModel, presenterManager: SlidesOutput?, width: Dp) {
    val selected = viewModel.images.getOrNull(viewModel.selectedImageIndex)
    val onAir = presenterManager?.isLive(Presenting.PICTURES) == true
    val live = viewModel.liveImagePath?.takeIf { onAir }?.let(::File)
    SplitPreviewPane(
        previewName = selected?.name,
        liveName = live?.name,
        preview = selected?.let { file -> { PictureFill(viewModel, file) } },
        live = live?.let { file -> { PictureFill(viewModel, file) } },
        width = width,
    )
}

@Composable
private fun PictureFill(viewModel: PicturesViewModel, file: File) {
    val bitmap = viewModel.thumbnails[file] ?: return
    Image(
        bitmap = bitmap,
        contentDescription = file.name,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
    )
}
