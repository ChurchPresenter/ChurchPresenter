package org.churchpresenter.slides.tabs

import org.churchpresenter.theme.AppTheme
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.sharedui.composables.SplitPreviewPane
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.slides.SlidesOutput
import org.churchpresenter.slides.viewmodel.PresentationViewModel
import org.jetbrains.skia.Image as SkiaImage
import java.io.File

/**
 * The Presentation tab's split column: the slide picked in the grid, and the slide on screen. The
 * live slide is drawn from this deck's rendered slides when it is the deck open here; a slide of
 * another deck is named rather than drawn.
 */
@Composable
internal fun PresentationSplitPane(viewModel: PresentationViewModel, presenterManager: SlidesOutput?, width: Dp) {
    val deckName = viewModel.selectedPresentation?.name
    val selectedIndex = viewModel.selectedSlideIndex
    val selectedFile = viewModel.slideFiles.getOrNull(selectedIndex)
    val onAir = presenterManager?.takeIf { it.isLive(Presenting.PRESENTATION) }?.slideOnAir
    val liveFile = onAir?.takeIf { it.first == deckName }?.let { viewModel.slideFiles.getOrNull(it.second) }
    val liveName = onAir?.let { (file, index) -> listOfNotNull(file, "${index + 1}").joinToString(" · ") }
    SplitPreviewPane(
        previewName = selectedFile?.let { listOfNotNull(deckName, "${selectedIndex + 1}").joinToString(" · ") },
        liveName = liveName,
        preview = selectedFile?.let { file -> { SlideImage(file) } },
        live = when {
            liveFile != null -> { { SlideImage(liveFile) } }
            liveName != null -> { {
                Text(liveName, color = AppTheme.colors.shine, style = AppTheme.typography.caption)
            } }
            else -> null
        },
        width = width,
    )
}

@Composable
private fun SlideImage(file: File) {
    val bitmap by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching { SkiaImage.makeFromEncoded(file.readBytes()).toComposeImageBitmap() }.getOrNull()
        }
    }
    bitmap?.let {
        Image(
            bitmap = it,
            contentDescription = file.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
