package org.churchpresenter.presenter

import androidx.compose.runtime.Composable
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.ContentRegion
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.SlideBackdrop
import org.churchpresenter.settings.titleSlideHidesBackground
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting

// The full-screen backgrounds Bible and song slides draw, alone, for an output's background layer.
//
// Each is worked out here and drawn by one [OutputBackground] per output, which is what carries a
// background on when the content changes kind and the background does not.
//
// Unlike the slide, the background does not fade out and back in with each new verse or section: it
// stays up while it is the same background, crossfades when it changes, and follows the slide's fade
// only while the display is being cleared.

/**
 * The full-screen background [BiblePresenter] draws for the same arguments, alone -- what an output
 * puts on its background layer while the verse is on the slide layer. It makes the presenter's own
 * decisions, from the same [BibleLook]: nothing on a lower third (the band carries it), and nothing
 * until a verse this output shows is up.
 */
@Composable
fun BibleBackdrop(
    region: ContentRegion?,
    selectedVerses: List<SelectedVerse>,
    appSettings: AppSettings,
    isLowerThird: Boolean,
    outputRole: String,
    transitionAlpha: Float,
    clearing: Boolean,
    showBackground: Boolean,
    bibleTranslations: List<Int>,
): OutputBackdrop? {
    if (isLowerThird) return null
    val look = BibleLook(
        selectedVerses = selectedVerses,
        appSettings = appSettings,
        isLowerThird = false,
        isLowerThirdVertical = false,
        outputRole = outputRole,
        transitionAlpha = transitionAlpha,
        showBackground = showBackground,
        crossfadeEnabled = false,
        bibleTranslations = bibleTranslations,
    )
    look.effectiveVerses.firstOrNull() ?: return null
    val resolvedBg = resolveBackground(
        settings = appSettings.backgroundSettings,
        config = look.bgConfig,
        isLowerThird = false,
        showBackground = showBackground,
        transparentWhenBlank = LocalTransparentBlanking.current,
    )
    return OutputBackdrop(
        background = resolvedBg,
        region = region,
        alpha = if (clearing) transitionAlpha else 1f,
        fadeInMs = appSettings.bibleSettings.run { if (fadeIn) enterFadeMs(transitionDuration) else 0 },
        changeMs = appSettings.bibleSettings.transitionDuration.toInt(),
    )
}

@Composable
internal fun rememberBibleEnterAlpha(appSettings: AppSettings) = rememberEnterAlpha(
    fadeIn = appSettings.bibleSettings.fadeIn,
    durationMs = enterFadeMs(appSettings.bibleSettings.transitionDuration),
)

/**
 * The full-screen background [SongPresenter] draws for [lyricSection], alone -- what an output puts
 * on its background layer while the section is on the slide layer. Nothing on a lower third, whose
 * band carries it; otherwise the section's own background, the quick tray's pick or the Songs
 * background, resolved exactly as the presenter resolves it.
 */
@Composable
fun SongBackdrop(
    region: ContentRegion?,
    lyricSection: LyricSection,
    appSettings: AppSettings,
    isLowerThird: Boolean,
    transitionAlpha: Float,
    clearing: Boolean,
    showBackground: Boolean,
): OutputBackdrop? {
    if (isLowerThird) return null
    val resolvedBg = resolveBackground(
        settings = appSettings.backgroundSettings,
        config = appSettings.backgroundSettings.songBackground,
        isLowerThird = false,
        showBackground = showBackground,
        transparentWhenBlank = LocalTransparentBlanking.current,
        ownBackground = lyricSection.background,
        hideOwnBackground = lyricSection.type == Constants.SECTION_TYPE_TITLE_SLIDE &&
            appSettings.songSettings.titleSlideHidesBackground(lowerThird = false),
    )
    return OutputBackdrop(
        background = resolvedBg,
        region = region,
        alpha = if (clearing) transitionAlpha else 1f,
        fadeInMs = appSettings.songSettings.run { if (fadeIn) enterFadeMs(transitionDuration) else 0 },
        changeMs = appSettings.songSettings.transitionDuration.toInt(),
    )
}

@Composable
internal fun rememberSongEnterAlpha(appSettings: AppSettings) = rememberEnterAlpha(
    fadeIn = appSettings.songSettings.fadeIn,
    durationMs = enterFadeMs(appSettings.songSettings.transitionDuration),
)

/**
 * The background behind a picture or slide drawn on [backdrop]: null for none. On a lower third it is
 * the band's, or the whole output's, whichever the content is placed in.
 */
@Composable
fun SlideContentBackdrop(
    backdrop: SlideBackdrop,
    appSettings: AppSettings,
    isLowerThird: Boolean,
    showBackground: Boolean,
): OutputBackdrop? {
    val config = backdrop.config ?: return null
    val resolvedBg = resolveBackground(
        settings = appSettings.backgroundSettings,
        config = config,
        isLowerThird = isLowerThird,
        showBackground = showBackground,
        transparentWhenBlank = LocalTransparentBlanking.current,
    )
    return OutputBackdrop(resolvedBg, changeMs = SLIDE_BACKGROUND_CHANGE_MS)
}

/** What [mode] is drawn on here, or null for content that is not a picture or a slide. */
fun OutputProfile.slideBackdropFor(mode: Presenting): SlideBackdrop? = when (mode) {
    Presenting.PICTURES -> slideBackdrops.forPictures
    Presenting.PRESENTATION -> slideBackdrops.forPresentation
    else -> null
}

private fun enterFadeMs(transitionDuration: Float): Int = transitionDuration.toInt().coerceAtLeast(MIN_FADE_IN_MS)

private const val MIN_FADE_IN_MS = 100
private const val SLIDE_BACKGROUND_CHANGE_MS = 500
