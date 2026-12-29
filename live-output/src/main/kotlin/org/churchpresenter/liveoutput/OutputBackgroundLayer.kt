package org.churchpresenter.liveoutput

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.churchpresenter.liveshow.BackgroundSource
import org.churchpresenter.liveshow.Cue
import org.churchpresenter.presenter.BibleBackdrop
import org.churchpresenter.presenter.OutputBackdrop
import org.churchpresenter.presenter.OutputBackground
import org.churchpresenter.presenter.SlideContentBackdrop
import org.churchpresenter.presenter.SongBackdrop
import org.churchpresenter.presenter.contentRegion
import org.churchpresenter.settings.ContentRegion
import org.churchpresenter.settings.SlideBackdrop
import org.churchpresenter.sharedui.models.Presenting

/** The background that goes up with the content, on the background layer. */
@Composable
internal fun BackgroundCue(cue: Cue.Background, surface: OutputSurface) = OutputBackground(backdropFor(cue, surface))

/**
 * The full-screen background under everything [mode] draws on [surface], for an output that draws it
 * apart from its content: outside the crossfade between content types, so a background both sides
 * share is left alone. A lower third's is part of its band, drawn with the content.
 *
 * [modeChangeMs] is how long that crossfade runs, 0 when the content cuts.
 */
@Composable
fun OutputBackgroundLayer(mode: Presenting, surface: OutputSurface, modeChangeMs: Int) {
    if (surface.profile.isLowerThird) return
    val cue by remember(mode, surface.presenterManager) {
        derivedStateOf { legacyBackground(mode, surface.presenterManager) }
    }
    OutputBackground(cue?.let { backdropFor(it, surface) }, contentKind = mode, modeChangeMs = modeChangeMs)
}

/** The background [cue] is on [surface], or null for none. */
@Composable
private fun backdropFor(cue: Cue.Background, surface: OutputSurface): OutputBackdrop? {
    val profile = surface.profile
    val appSettings = surface.appSettings
    val presenterManager = surface.presenterManager
    return when (cue.source) {
        BackgroundSource.BIBLE -> if (!profile.showBible) {
            null
        } else {
            BibleBackdrop(
                region = surface.backgroundRegion(appSettings.bibleSettings.contentRegion),
                selectedVerses = presenterManager.displayedVerses.value,
                appSettings = appSettings,
                isLowerThird = profile.isLowerThird,
                outputRole = surface.outputRole,
                transitionAlpha = presenterManager.bibleTransitionAlpha.value,
                clearing = presenterManager.clearDisplayRequested.value,
                showBackground = surface.showsBackground(profile.look.background.bible),
                bibleTranslations = profile.bibleTranslations,
            )
        }
        BackgroundSource.SONGS -> if (!profile.showSongs) {
            null
        } else {
            SongBackdrop(
                region = surface.backgroundRegion(appSettings.songSettings.layoutExtras.contentRegion),
                lyricSection = presenterManager.displayedLyricSection.value,
                appSettings = appSettings,
                isLowerThird = profile.isLowerThird,
                transitionAlpha = presenterManager.songTransitionAlpha.value,
                clearing = presenterManager.clearDisplayRequested.value,
                showBackground = surface.showsBackground(profile.look.background.songs),
            )
        }
        BackgroundSource.PICTURES -> surface.SlideContentBackdrop(profile.slideBackdrops.forPictures)
        BackgroundSource.PRESENTATION -> surface.SlideContentBackdrop(profile.slideBackdrops.forPresentation)
    }
}

@Composable
private fun OutputSurface.SlideContentBackdrop(backdrop: SlideBackdrop): OutputBackdrop? =
    if (profile.look.media.pictures) {
        SlideContentBackdrop(backdrop, appSettings, profile.isLowerThird, showsBackground(contentTypeShows = true))
    } else {
        null
    }

/** The part of the output a slide's background fills when its text is placed in [region]: null for all. */
private fun OutputSurface.backgroundRegion(region: ContentRegion): ContentRegion? = region.takeIf {
    (kind == OutputSurfaceKind.PREVIEW || it.movesBackground) &&
        it.copy(movesBackground = true) != ContentRegion()
}
