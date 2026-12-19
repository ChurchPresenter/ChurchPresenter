package org.churchpresenter.profiles

import org.churchpresenter.presenter.BibleStyleTarget
import org.churchpresenter.presenter.isLowerThird
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import org.churchpresenter.presenter.textOnly
import org.churchpresenter.presenter.wholeOutputRegion
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.bible_preview_full_screen
import org.churchpresenter.strings.generated.resources.bible_preview_lower_third
import org.churchpresenter.strings.generated.resources.bible_preview_no_translations
import org.churchpresenter.strings.generated.resources.bible_preview_sample_book
import org.churchpresenter.strings.generated.resources.bible_preview_sample_verse
import org.churchpresenter.strings.generated.resources.bible_preview_sample_verse_long
import org.churchpresenter.strings.generated.resources.bible_preview_sample_verse_short
import org.churchpresenter.presenter.BiblePresenter
import org.churchpresenter.presenter.usesBibleLottieBand
import org.churchpresenter.bible.PreviewVerse
import org.churchpresenter.bible.defaultTranslationAbbreviation
import org.churchpresenter.bible.VerseTarget
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.presenter.LocalTransparentBlanking
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.jetbrains.compose.resources.stringResource
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing06

private const val EMPTY_NOTE_ALPHA = 0.45f

/** John, in the internal numbering every `.spb` is keyed by. */
private const val JOHN = 43

/**
 * The three verses the sample selector switches between, all in John.
 *
 * One book, so [org.churchpresenter.bible.readPreviewVerses] reaches all three in a single forward
 * scan, and the New Testament, so any module with one carries them. The lengths are the point:
 * "Jesus wept." proves auto-fit does not blow two words up past the margins, and John 6:53 proves a
 * long verse still fits the band. A module that has none of them falls back to its own first verse
 * for all three, which is the honest report for an Old-Testament-only shelf.
 */
internal val BIBLE_PREVIEW_TARGETS: Map<PreviewSampleSlot, VerseTarget> = mapOf(
    PreviewSampleSlot.SHORT to VerseTarget(JOHN, 11, 35),
    PreviewSampleSlot.MEDIUM to VerseTarget(JOHN, 3, 16),
    PreviewSampleSlot.LONG to VerseTarget(JOHN, 6, 53),
)

/**
 * What each translation's preview quotes, at [slot]'s length -- the module's own text where it has
 * the verse, and an English sample where it does not.
 *
 * `internal` and separate from the panel because the on-screen preview pushes exactly this list at
 * the real outputs: one definition of "the sample", so the picture in the dialog and the picture on
 * the screen cannot drift apart.
 */
@Composable
internal fun bibleSampleVerses(
    translations: List<BibleTranslationSettings>,
    verses: Map<String, Map<VerseTarget, PreviewVerse>>,
    slot: PreviewSampleSlot,
    /** Each module's own title, keyed by file name -- what an un-renamed abbreviation comes from. */
    moduleTitles: Map<String, String>,
): List<SelectedVerse> {
    val target = BIBLE_PREVIEW_TARGETS.getValue(slot)
    val sampleBook = stringResource(Res.string.bible_preview_sample_book)
    val sampleVerse = stringResource(
        when (slot) {
            PreviewSampleSlot.SHORT -> Res.string.bible_preview_sample_verse_short
            PreviewSampleSlot.MEDIUM -> Res.string.bible_preview_sample_verse
            PreviewSampleSlot.LONG -> Res.string.bible_preview_sample_verse_long
        },
    )
    return translations.map { translation ->
        val verse = verses[translation.fileName]?.get(target)
        val moduleTitle = moduleTitles[translation.fileName].orEmpty()
        SelectedVerse(
            translationFileName = translation.fileName,
            // What a blank abbreviation box falls back to, which is what the presenter draws and
            // what the box offers as its placeholder. Derived from the module title where it has
            // one, and only then from the file name.
            bibleAbbreviation = defaultTranslationAbbreviation(moduleTitle, translation.fileName),
            // The full name the reference can be labelled with: the rename, else the module's own.
            bibleName = translation.customName.trim().ifBlank { moduleTitle },
            bookName = verse?.bookName?.takeIf { it.isNotBlank() } ?: sampleBook,
            chapter = verse?.chapter ?: target.chapter,
            verseNumber = verse?.verseNumber ?: target.verse,
            verseText = verse?.text ?: sampleVerse,
        )
    }
}

/**
 * What the configured styling puts on screen -- drawn by [BiblePresenter] itself.
 *
 * This composes the **real presenter** at the output's own size and scales the result down. It does
 * not reproduce the presenter's layout, and that is the point: an earlier version of this file
 * recomputed the scale factor, the margins, the auto-fit and the band arithmetic by hand, and every
 * one of them was a separate opportunity to disagree with the output. They all did, in different
 * ways and on different screens. Rendering the presenter means the preview is right by
 * construction, and stays right when the presenter changes.
 *
 * Backgrounds are left off: the presenter would decode an image or start a video for a picture a
 * few hundred dp wide, and what is being previewed here is the type.
 */
@Composable
internal fun BiblePreviewPanel(
    settings: AppSettings,
    target: BibleStyleTarget,
    /**
     * The output this preview stands for, in its own pixels -- the caller's decision, not this
     * panel's. The Profiles tab's stage panel picks a fixed representative size; it is not tied to
     * one output's real size.
     */
    output: PreviewOutputSize,
    /** What each translation quotes -- see [bibleSampleVerses]. */
    selectedVerses: List<SelectedVerse>,
    modifier: Modifier = Modifier,
    /**
     * Whether this band stacks its parallel translations rather than setting them side by side.
     *
     * The caller's profile answers it, not the document: read as "does *any* output happen to be
     * portrait" a landscape band previewed as a stacked one because some unrelated screen was
     * portrait, which is a picture of an output that does not exist.
     */
    vertical: Boolean = false,
    /**
     * What is drawn behind the text, under the presenter -- the Profiles tab's background still
     * ([PreviewBackgroundLayer]). Nothing by default: the settings tabs preview the type alone.
     */
    background: @Composable BoxScope.() -> Unit = {},
) {
    val bible = settings.bibleSettings

    Box(
        modifier = modifier
            .aspectRatio(output.aspectRatio)
            .clipToBounds()
            .background(Color(PREVIEW_BACKGROUND), AppTheme.shapes.chip)
            .border(1.dp, AppTheme.colors.outlineVariant, AppTheme.shapes.chip),
    ) {
        background()
        if (selectedVerses.isEmpty()) {
            Text(
                text = stringResource(Res.string.bible_preview_no_translations),
                style = AppTheme.typography.caption,
                color = AppTheme.colors.shine.copy(alpha = EMPTY_NOTE_ALPHA),
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            ScaledPresenterBox(output) {
                // The presenter's own "no background" is solid black, which would paint over the
                // still [background] drew; transparent blanking leaves it showing, and over the
                // plate's own black the settings tabs' previews look exactly as they did.
                CompositionLocalProvider(LocalTransparentBlanking provides true) {
                    BiblePresenter(
                        // The region the output confines its text to, applied exactly as
                        // `PresenterModeContent` applies it. Left off, the CONTENT REGION controls
                        // moved the screen and not the picture of it.
                        modifier = if (target.isLowerThird) {
                            Modifier
                        } else {
                            Modifier.wholeOutputRegion(bible.contentRegion)
                        },
                        textRegion = bible.contentRegion.textOnly(target.isLowerThird),
                        selectedVerses = selectedVerses,
                        appSettings = settings,
                        isLowerThird = target.isLowerThird,
                        isLowerThirdVertical = target.isLowerThird && vertical,
                        // A Lottie band is the text, so it has to be drawn; a backdrop is not.
                        showBackground = target.isLowerThird &&
                            usesBibleLottieBand(settings.backgroundSettings.bibleLowerThirdBackground),
                    )
                }
            }
        }
        MarginGuide(
            output = output,
            settings = settings,
            margins = PreviewMargins(
                left = bible.marginLeft,
                right = bible.marginRight,
                top = bible.marginTop,
                bottom = bible.marginBottom,
            ),
            bandPercent = bible.lowerThirdHeightPercent,
            lowerThird = target.isLowerThird,
        )
        PreviewBadge(
            label = stringResource(
                if (target.isLowerThird) {
                    Res.string.bible_preview_lower_third
                } else {
                    Res.string.bible_preview_full_screen
                },
            ),
            modifier = Modifier.align(Alignment.TopStart).padding(spacing06),
        )
    }
}
