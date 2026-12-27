package org.churchpresenter.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.presenter.backgroundBlurRadius
import org.churchpresenter.presenter.lowerThirdBandFraction
import org.churchpresenter.presenter.resolveAboveBand
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.LowerThirdPlacement
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.PlaceableContent
import org.churchpresenter.settings.SlideBackdrop
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.slides.presenter.colorKey
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.pictures
import org.churchpresenter.strings.generated.resources.presentation
import org.churchpresenter.strings.generated.resources.slide_bg_both
import org.churchpresenter.strings.generated.resources.slide_sample_body
import org.churchpresenter.strings.generated.resources.slide_sample_title
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The preview beside the Pictures & Presentation page: a sample slide with white words on black, over
 * the background it would have on screen. While the two are set apart, one of each, side by side.
 */
@Composable
internal fun SlidesStage(
    settings: AppSettings,
    profile: OutputProfile,
    output: PreviewOutputSize,
    lowerThird: Boolean,
    mode: PreviewBackgroundMode,
) {
    val backdrops = profile.slideBackdrops
    val stage: @Composable (SlideBackdrop, PlaceableContent, String) -> Unit = { backdrop, content, badge ->
        val inBand = lowerThird && profile.placementFor(content) == LowerThirdPlacement.IN_BAND
        StageFrame(output) {
            SlideOnBackdrop(settings, profile, backdrop, lowerThird, inBand, mode)
            PreviewBadge(label = badge, modifier = Modifier.padding(6.dp))
        }
    }
    if (backdrops.sameForBoth) {
        stage(backdrops.pictures, PlaceableContent.PRESENTATION, stringResource(Res.string.slide_bg_both))
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            stage(backdrops.forPictures, PlaceableContent.PICTURES, stringResource(Res.string.pictures))
        }
        Box(Modifier.weight(1f)) {
            stage(backdrops.forPresentation, PlaceableContent.PRESENTATION, stringResource(Res.string.presentation))
        }
    }
}

/** The sample slide where the output places it, on what [backdrop] puts behind it. */
@Composable
private fun SlideOnBackdrop(
    settings: AppSettings,
    profile: OutputProfile,
    backdrop: SlideBackdrop,
    lowerThird: Boolean,
    inBand: Boolean,
    mode: PreviewBackgroundMode,
) {
    val switches = profile.look.background
    val config = backdrop.config.takeIf { if (lowerThird) switches.lowerThird else switches.fullscreen }
    BoxWithConstraints(Modifier.fillMaxSize().background(AppTheme.colors.projector)) {
        val stageWidth = maxWidth
        val blur = config?.let { backgroundBlurRadius(it.blur, maxWidth) } ?: 0.dp
        if (inBand && config != null && mode == PreviewBackgroundMode.ACTUAL) {
            resolveAboveBand(settings.backgroundSettings, config).fill
                ?.let { Box(Modifier.fillMaxSize().background(it)) }
        }
        val fraction = if (inBand) settings.lowerThirdBandFraction(Presenting.BIBLE) else 1f
        Box(Modifier.fillMaxWidth().fillMaxHeight(fraction).align(Alignment.BottomCenter).clipToBounds()) {
            when {
                mode == PreviewBackgroundMode.OFF || config == null -> Unit
                mode == PreviewBackgroundMode.CHECKER -> PreviewCheckerboard(Modifier.fillMaxSize())
                else -> settings.drawnConfig(config, lowerThird)
                    .takeIf { it.backgroundType != Constants.BACKGROUND_TRANSPARENT }
                    ?.let { BackgroundConfigFill(it, Modifier.fillMaxSize(), blur, stills = true) }
            }
            SampleSlide(stageWidth / SAMPLE_WIDTH * fraction, Modifier.colorKey(backdrop.activeKey))
        }
    }
}

/** [config], or the default it follows. */
private fun AppSettings.drawnConfig(config: BackgroundConfig, lowerThird: Boolean): BackgroundConfig =
    if (config.backgroundType == Constants.BACKGROUND_DEFAULT) {
        val scope = if (lowerThird) BackgroundScope.DEFAULT_LOWER_THIRD else BackgroundScope.DEFAULT
        backgroundSettings.resolvedConfigFor(scope)
    } else {
        config
    }

@Composable
private fun SampleSlide(scale: Float, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().background(AppTheme.colors.projector),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(Res.string.slide_sample_title),
            color = AppTheme.colors.shine,
            fontSize = AppTheme.typography.displayBold.fontSize * scale,
            fontWeight = FontWeight.Bold,
        )
        Text(
            stringResource(Res.string.slide_sample_body),
            color = AppTheme.colors.shine,
            fontSize = AppTheme.typography.body.fontSize * scale,
        )
    }
}

/** The width the sample's words are sized for; the preview draws them in proportion. */
private val SAMPLE_WIDTH = 400.dp
