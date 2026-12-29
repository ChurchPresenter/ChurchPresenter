@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundLook
import org.churchpresenter.settings.ColorKey
import org.churchpresenter.settings.LowerThirdPlacement
import org.churchpresenter.settings.OutputLook
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.PlaceableContent
import org.churchpresenter.settings.SlideBackdrop
import org.churchpresenter.settings.SlideBackdrops
import org.churchpresenter.settings.SlideBackgroundSource
import org.churchpresenter.settings.utils.Constants
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The Pictures & Slides page (#1264): what each control stores on the profile, and what the preview
 * beside it draws for it.
 */
class ProfileSlidesPageTest {

    private val blueColor = Color(0xFF336699)
    private val blue = BackgroundConfig(backgroundType = Constants.BACKGROUND_COLOR, backgroundColor = "#336699")
    private val ownBlue = SlideBackdrop(SlideBackgroundSource.OWN_BACKGROUND, blue, ColorKey(keyEnabled = true))

    private fun document(
        backdrops: SlideBackdrops = SlideBackdrops(),
        mode: String = Constants.DISPLAY_MODE_FULLSCREEN,
        profile: OutputProfile = OutputProfile(),
    ): AppSettings = profileDocument(mode = mode, profile = profile.copy(slideBackdrops = backdrops)).let { doc ->
        doc.copy(
            backgroundSettings = doc.backgroundSettings.copy(
                defaultBackgroundType = Constants.BACKGROUND_COLOR,
                defaultBackgroundColor = "#336699",
            ),
        )
    }

    private fun page(initial: AppSettings, block: SkikoComposeUiTest.(get: () -> SlideBackdrops) -> Unit) =
        profilesTab(initial) { get ->
            onNodeWithTag(railTag(CustomizePane.SLIDES.name)).performClick()
            waitForIdle()
            block { get().profile().slideBackdrops }
        }

    private fun SkikoComposeUiTest.pick(source: SlideBackgroundSource, path: String = PICTURES) {
        onNodeWithTag(slideSourceTag(path, source)).performScrollTo().performClick()
        waitForIdle()
    }

    /** The preview stage, read a little in from the left edge at [atHeight] of its height. */
    private fun SkikoComposeUiTest.stage(atHeight: Float = 0.5f): Color {
        val pixels = onNodeWithTag(CUSTOMIZE_STAGE_TAG).captureToImage().toPixelMap()
        return pixels[EDGE_INSET, (pixels.height * atHeight).toInt()]
    }

    private fun assertColor(expected: Color, actual: Color, what: String) {
        val close = abs(expected.red - actual.red) < TOLERANCE &&
            abs(expected.green - actual.green) < TOLERANCE &&
            abs(expected.blue - actual.blue) < TOLERANCE
        assertTrue(close, "$what: expected $expected, drew $actual")
    }

    // ── What the controls store ─────────────────────────────────────────────────────────────────

    @Test
    fun `None offers no color to make transparent`() = page(document()) { get ->
        assertEquals(SlideBackgroundSource.NO_BACKGROUND, get().pictures.backgroundSource)
        assertTrue(onAllNodesWithText("Make a color transparent").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `Profile default is stored, and links to the Background page`() = page(document()) { get ->
        pick(SlideBackgroundSource.PROFILE_DEFAULT)
        assertEquals(SlideBackgroundSource.PROFILE_DEFAULT, get().forPresentation.backgroundSource)

        onNodeWithTag(linkTag("Open Background")).performScrollTo().performClick()
        waitForIdle()
        onNodeWithTag(slideSourceTag(PICTURES, SlideBackgroundSource.NO_BACKGROUND)).assertDoesNotExist()
    }

    @Test
    fun `Own starts from the default it was following`() = page(document()) { get ->
        pick(SlideBackgroundSource.OWN_BACKGROUND)
        assertEquals(Constants.BACKGROUND_COLOR, get().pictures.own.backgroundType)
        assertEquals("#336699", get().pictures.own.backgroundColor)
    }

    @Test
    fun `Own is kept while another source is chosen`() =
        page(document(SlideBackdrops(pictures = ownBlue))) { get ->
            recolor("#336699", "#112233")
            pick(SlideBackgroundSource.NO_BACKGROUND)
            pick(SlideBackgroundSource.OWN_BACKGROUND)
            assertEquals("#112233", get().pictures.own.backgroundColor)
        }

    @Test
    fun `the transparent color's rows each store their value`() =
        page(document(SlideBackdrops(pictures = SlideBackdrop(SlideBackgroundSource.PROFILE_DEFAULT)))) { get ->
            toggleCheckbox("Make a color transparent")
            assertTrue(get().pictures.key.keyEnabled)

            recolor("#000000", "#00FF00")
            setProfileStepper("Threshold", "5%", fraction = 0.12f)
            setProfileStepper("Edge softness", "25%", fraction = 0.4f)
            assertEquals(ColorKey(true, "#00FF00", keyThreshold = 12, keySoftness = 40), get().pictures.key)
        }

    @Test
    fun `taken apart, each has its own, and together again the pictures one is kept`() =
        page(document(SlideBackdrops(pictures = ownBlue))) { get ->
            toggleCheckbox("Same for Pictures and Presentation")
            assertFalse(get().sameForBoth)
            assertEquals(ownBlue, get().presentation)

            pick(SlideBackgroundSource.NO_BACKGROUND, PRESENTATION)
            assertEquals(SlideBackgroundSource.NO_BACKGROUND, get().forPresentation.backgroundSource)
            assertEquals(ownBlue, get().forPictures)

            toggleCheckbox("Same for Pictures and Presentation")
            assertEquals(ownBlue, get().forPresentation)
        }

    // ── The preview ─────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the preview shows black for None and the background through the transparent color`() =
        page(document(SlideBackdrops(pictures = ownBlue))) { _ ->
            assertColor(blueColor, stage(), "its own")
            pick(SlideBackgroundSource.PROFILE_DEFAULT)
            assertColor(blueColor, stage(), "the default")
            pick(SlideBackgroundSource.NO_BACKGROUND)
            assertColor(Color.Black, stage(), "none")
        }

    @Test
    fun `Off and Checker take the background out of the preview`() =
        page(document(SlideBackdrops(pictures = ownBlue))) { _ ->
            onNodeWithTag(previewBackgroundTag(PreviewBackgroundMode.OFF)).performClick()
            waitForIdle()
            assertColor(Color.Black, stage(), "Off")
            onNodeWithTag(previewBackgroundTag(PreviewBackgroundMode.CHECKER)).performClick()
            waitForIdle()
            assertNotEquals(blueColor, stage(), "Checker")
        }

    @Test
    fun `in a lower third's band, the preview leaves the rest to the wash above`() {
        val washed = ownBlue.copy(
            own = blue.copy(aboveBandType = Constants.BACKGROUND_COLOR, aboveBandColor = "#CC2200"),
        )
        val placed = OutputProfile(
            lowerThirdPlacements = mapOf(PlaceableContent.PRESENTATION to LowerThirdPlacement.IN_BAND),
        )
        val doc = document(
            SlideBackdrops(pictures = washed),
            LOWER_THIRD,
            placed,
        )
        page(doc) { _ ->
            assertColor(Color(0xFFCC2200), stage(), "above the band")
            assertColor(blueColor, stage(atHeight = 0.95f), "the band")
        }
    }

    @Test
    fun `Checker and Off change the band only`() {
        val placed = OutputProfile(
            lowerThirdPlacements = mapOf(PlaceableContent.PRESENTATION to LowerThirdPlacement.IN_BAND),
        )
        val following = SlideBackdrop(SlideBackgroundSource.PROFILE_DEFAULT, key = ColorKey(keyEnabled = true))
        page(document(SlideBackdrops(pictures = following), LOWER_THIRD, placed)) { _ ->
            onNodeWithTag(previewBackgroundTag(PreviewBackgroundMode.CHECKER)).performClick()
            waitForIdle()
            assertColor(Color.Black, stage(), "above the band")
            assertNotEquals(Color.Black, stage(atHeight = 0.95f), "Checker in the band")
        }
    }

    @Test
    fun `a transparent background, or backgrounds switched off, leave the black plate`() {
        val transparent = ownBlue.copy(own = BackgroundConfig(backgroundType = Constants.BACKGROUND_TRANSPARENT))
        page(document(SlideBackdrops(pictures = transparent))) { _ ->
            assertColor(Color.Black, stage(), "transparent")
        }
        val off = OutputProfile(look = OutputLook(background = BackgroundLook(fullscreen = false)))
        page(document(SlideBackdrops(pictures = ownBlue), profile = off)) { _ ->
            assertColor(Color.Black, stage(), "backgrounds off")
        }
    }

    // ── What a folded group and the source row say ──────────────────────────────────────────────

    @Test
    fun `a folded group says what is chosen`() = page(document(SlideBackdrops(pictures = ownBlue))) { _ ->
        onNodeWithTag(groupFoldTag(PICTURES)).performScrollTo().performClick()
        waitForIdle()
        assertEquals(1, summaries("Own · Color #336699"))
    }

    @Test
    fun `a folded group on None says so`() = page(document()) { _ ->
        val before = summaries("None")
        onNodeWithTag(groupFoldTag(PICTURES)).performScrollTo().performClick()
        waitForIdle()
        // Folded rows stay composed, so the choice reads it once and the summary once more.
        assertEquals(before + 1, summaries("None"))
    }

    @Test
    fun `Profile default names whose default it is`() {
        val following = SlideBackdrops(pictures = SlideBackdrop(SlideBackgroundSource.PROFILE_DEFAULT))
        page(document(following)) { _ -> assertReads("From the app's default background") }
        val owner = OutputProfile(name = "Main", backgroundOverrides = setOf(BackgroundScope.DEFAULT.name))
        page(document(following, profile = owner)) { _ -> assertReads("From Main's default background") }
    }

    private fun SkikoComposeUiTest.summaries(text: String) =
        onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun SkikoComposeUiTest.assertReads(text: String) =
        assertTrue(onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty(), "should read: $text")

    @Test
    fun `apart, each has a picture of its own`() =
        page(document(SlideBackdrops(false, SlideBackdrop(), ownBlue))) { _ ->
            val pixels = onNodeWithTag(CUSTOMIZE_STAGE_TAG).captureToImage().toPixelMap()
            assertColor(Color.Black, pixels[EDGE_INSET, pixels.height / 2], "pictures")
            assertColor(blueColor, pixels[pixels.width - EDGE_INSET, pixels.height / 2], "presentation")
        }

    private companion object {
        const val PICTURES = "slideBackdrops.pictures"
        const val PRESENTATION = "slideBackdrops.presentation"
        const val LOWER_THIRD = Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL
        const val TOLERANCE = 0.03f
        const val EDGE_INSET = 12
    }
}
