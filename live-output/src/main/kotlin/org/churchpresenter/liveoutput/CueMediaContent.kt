package org.churchpresenter.liveoutput

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.churchpresenter.lowerthird.presenter.LowerThirdPresenter
import org.churchpresenter.media.presenter.MediaPresenter
import org.churchpresenter.presenter.LocalInMergedTile
import org.churchpresenter.settings.SlideBackdrop
import org.churchpresenter.settings.WebPageView
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.utils.contentScale
import org.churchpresenter.slides.presenter.PicturePresenter
import org.churchpresenter.slides.presenter.PresentationPresenter
import org.churchpresenter.slides.presenter.SlideGround
import org.churchpresenter.web.offscreen.OffscreenWebView
import org.churchpresenter.web.presenter.WebsitePresenter

// What the media, graphics and web cues draw on one output -- see [CueContent]. Where the three
// kinds of output have drawn a cue differently, the difference is written against
// [OutputSurfaceKind] here.

@Composable
internal fun PictureCue(surface: OutputSurface) {
    val presenterManager = surface.presenterManager
    PicturePresenter(
        imagePath = presenterManager.displayedImagePath.value,
        previousImagePath = presenterManager.previousDisplayedImagePath.value,
        transitionAlpha = presenterManager.pictureTransitionAlpha.value,
        slideOffset = presenterManager.pictureSlideOffset.value,
        animationType = presenterManager.animationType.value,
        contentScale = surface.appSettings.pictureSettings.scaleMode.contentScale,
        ground = surface.profile.slideBackdrops.forPictures.ground(),
    )
}

/**
 * A page drawn on a remote device, fitted to the output and framed by its own paper colour. Reads
 * state only: the picture was decoded off the event thread before it reached [LiveDrawing].
 */
@Composable
internal fun DrawingCue(surface: OutputSurface) {
    val presenterManager = surface.presenterManager
    DrawingPage(
        frame = presenterManager.drawingFrame.value,
        paper = presenterManager.drawingPaper.value,
    )
}

/** [frame] fitted inside the output on [paper]; just the paper while no page has arrived. */
@Composable
internal fun DrawingPage(frame: ImageBitmap?, paper: Color) {
    Box(Modifier.fillMaxSize().background(paper).testTag(DRAWING_TAG)) {
        if (frame != null) {
            Image(
                bitmap = frame,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Names the drawing's surface for a test. */
internal const val DRAWING_TAG = "output:drawing"

@Composable
internal fun PresentationCue(surface: OutputSurface) {
    val presenterManager = surface.presenterManager
    PresentationPresenter(
        frame = presenterManager.presentationFrame.value,
        slide = presenterManager.displayedSlide.value,
        previousSlide = presenterManager.previousDisplayedSlide.value,
        transitionAlpha = presenterManager.slideTransitionAlpha.value,
        slideOffset = presenterManager.slideSlideOffset.value,
        animationType = presenterManager.animationType.value,
        frozen = presenterManager.slideFrozen.value,
        ground = surface.profile.slideBackdrops.forPresentation.ground(),
    )
}

/** What the slide itself paints: black with no background, otherwise nothing over the one below it. */
private fun SlideBackdrop.ground(): SlideGround =
    if (config == null) SlideGround() else SlideGround(behind = Color.Transparent, key = activeKey)

@Composable
internal fun MediaCue(surface: OutputSurface) {
    val mediaViewModel = surface.mediaViewModel ?: return
    // Audio-only media shows the background alone; playback is the hidden player in MainDesktop.
    if (mediaViewModel.isAudioFile) return
    val appSettings = surface.appSettings
    MediaPresenter(
        modifier = Modifier.fillMaxSize(),
        transitionAlpha = surface.presenterManager.mediaTransitionAlpha.value,
        // The preview tile has always drawn media in the normal role.
        outputRole = if (surface.kind == OutputSurfaceKind.PREVIEW) {
            Constants.OUTPUT_ROLE_NORMAL
        } else {
            surface.outputRole
        },
        showSubtitles = surface.profile.look.media.subtitles,
        profileId = surface.profile.id,
        mediaSettings = appSettings.mediaSettings,
        contentScale = appSettings.mediaScaleMode.contentScale,
    )
}

@Composable
internal fun LowerThirdCue(surface: OutputSurface) {
    val presenterManager = surface.presenterManager
    // An output holds its pixel size, so one larger than the desktop frames gets frames of its own
    // and draws them one to one. The preview tiles are small: they draw the desktop frames.
    val outputFrames = presenterManager.lowerThird.outputFrames
    val hold = if (surface.kind == OutputSurfaceKind.PREVIEW) null else remember(outputFrames) { outputFrames.hold() }
    if (hold != null) DisposableEffect(hold) { onDispose { hold.close() } }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val frame = hold?.let { outputFrames.frameFor(size.width, size.height) } ?: presenterManager.lottieFrame.value
    val composition = if (surface.kind == OutputSurfaceKind.WINDOW) {
        surface.lottieComposition
    } else {
        val json = presenterManager.lottieJsonContent.value
        val parsed by rememberLottieComposition(json) { LottieCompositionSpec.JsonString(json.ifBlank { "{}" }) }
        parsed
    }
    Box(
        Modifier.fillMaxSize().onSizeChanged {
            size = it
            hold?.resize(it.width, it.height)
        },
    ) {
        LowerThirdPresenter(
            composition = composition,
            progress = { presenterManager.lottieProgress.value },
            frame = frame?.imageBitmap,
        )
    }
}

@Composable
internal fun WebCue(surface: OutputSurface) {
    val presenterManager = surface.presenterManager
    if (surface.kind != OutputSurfaceKind.PREVIEW && presenterManager.offscreenWebAvailable.value) {
        OffscreenWebCue(surface)
        return
    }
    when {
        surface.kind == OutputSurfaceKind.PREVIEW -> Unit
        surface.kind == OutputSurfaceKind.OFFSCREEN || LocalInMergedTile.current ->
            presenterManager.webSnapshot.value?.let { snapshot ->
                Image(
                    bitmap = snapshot,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize().testTag(WEB_SNAPSHOT_TAG),
                )
            }
        else -> WebsitePresenter(
            url = presenterManager.websiteUrl.value,
            modifier = Modifier.fillMaxSize(),
            mobile = surface.showsMobileWeb(),
            onSnapshot = { bitmap -> presenterManager.setWebSnapshot(bitmap) },
            onBrowserCreated = { browser -> presenterManager.setLiveBrowser(browser) },
            onUrlChanged = { newUrl -> presenterManager.setWebsiteUrl(newUrl) },
            onTitleChanged = { title -> presenterManager.setWebPageTitle(title) },
            audioDeviceId = surface.appSettings.projectionSettings.audioOutputDeviceId,
        )
    }
}

/** Whether this surface shows the website's mobile layout: its profile's choice, or the Web tab's button. */
@Composable
private fun OutputSurface.showsMobileWeb(): Boolean =
    profile.webPageView.isMobile(presenterManager.webMobile.value)

/**
 * The web cue drawn from the off-screen page every output in its layout shares: an output window
 * draws it at its own size and tells the page that size, while an off-screen output or a merged tile
 * draws the same frames at whatever size it is. The page opens with the first surface that shows it;
 * the desktop and mobile layouts are a page each (see [WebPageView]).
 */
@Composable
private fun OffscreenWebCue(surface: OutputSurface) {
    val presenterManager = surface.presenterManager
    val mobile = surface.showsMobileWeb()
    DisposableEffect(presenterManager, mobile) {
        presenterManager.useOffscreenPage(mobile)
        onDispose { presenterManager.releaseOffscreenPage(mobile) }
    }
    val page = presenterManager.offscreenPageFor(mobile) ?: return
    val url = presenterManager.websiteUrl.value
    LaunchedEffect(page, url) { page.load(url) }
    val modifier = Modifier.fillMaxSize().testTag(WEB_OFFSCREEN_TAG)
    if (surface.kind == OutputSurfaceKind.OFFSCREEN || LocalInMergedTile.current) {
        OffscreenWebView(page, modifier)
    } else {
        WebsitePresenter(
            url = url,
            modifier = modifier,
            audioDeviceId = surface.appSettings.projectionSettings.audioOutputDeviceId,
            offscreenPage = page,
        )
    }
}
