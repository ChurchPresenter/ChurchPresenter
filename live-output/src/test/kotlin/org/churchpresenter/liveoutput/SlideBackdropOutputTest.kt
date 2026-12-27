package org.churchpresenter.liveoutput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.ColorKey
import org.churchpresenter.settings.LowerThirdPlacement
import org.churchpresenter.settings.MediaLook
import org.churchpresenter.settings.OutputLook
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.PlaceableContent
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.SlideBackdrop
import org.churchpresenter.settings.SlideBackdrops
import org.churchpresenter.settings.SlideBackgroundSource
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import org.jetbrains.skia.Bitmap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The background behind a picture or a slide (#1264), drawn through a real off-screen output: none
 * unless one is chosen, showing through the slide's transparent color, black while blanked, inside
 * the band of a lower third, and left alone when the content changes to or from a song over the same.
 *
 * The slide is black all over, so the corner says at once what is behind it.
 */
@OptIn(ExperimentalTestApi::class)
class SlideBackdropOutputTest {

    private val blueColor = Color(0xFF336699)
    private val redColor = Color(0xFFCC2200)
    private val blue = BackgroundConfig(backgroundType = Constants.BACKGROUND_COLOR, backgroundColor = "#336699")
    private val red = BackgroundConfig(backgroundType = Constants.BACKGROUND_COLOR, backgroundColor = "#CC2200")
    private val key = ColorKey(keyEnabled = true)
    private val ownBlue = SlideBackdrop(SlideBackgroundSource.OWN_BACKGROUND, blue, key)

    private val blackSlide: ImageBitmap = Bitmap().apply {
        allocN32Pixels(16, 9)
        erase(Color.Black.toArgb())
    }.asComposeImageBitmap()

    private fun settings(profile: OutputProfile, crossfade: Boolean = false): AppSettings {
        val base = AppSettings(
            bibleSettings = BibleSettings(transitionDuration = FADE_MS, crossfade = crossfade, fadeIn = false),
            songSettings = SongSettings(transitionDuration = FADE_MS, crossfade = crossfade, fadeIn = false),
            backgroundSettings = BackgroundSettings(
                defaultBackgroundType = Constants.BACKGROUND_COLOR,
                defaultBackgroundColor = "#CC2200",
                songBackground = blue,
            ),
        )
        val filled = profile.copy(id = "p", bibleSettings = base.bibleSettings, songSettings = base.songSettings)
        return base.copy(projectionSettings = base.projectionSettings.copy(outputProfiles = listOf(filled)))
    }

    private fun output(
        profile: OutputProfile,
        mode: Presenting = Presenting.PRESENTATION,
        crossfade: Boolean = false,
        body: ComposeUiTest.(PresenterManager, MutableState<Presenting>) -> Unit,
    ) = runComposeUiTest {
        val live = mutableStateOf(mode)
        val manager = PresenterManager(showPresenterWindowInitially = false).apply {
            setPresentingMode(mode)
            setDisplayedLyricSection(LyricSection(title = "One"))
            setDisplayedSlide(blackSlide)
        }
        setContent {
            Box(Modifier.size(160.dp, 90.dp).testTag(OUTPUT)) {
                OffscreenOutputContent(
                    OffscreenOutputContext(
                        presenterManager = manager,
                        appSettingsState = mutableStateOf(settings(profile, crossfade)),
                        screenAssignmentState = mutableStateOf(ScreenAssignment(activeProfileId = "p")),
                        effectiveModeState = live,
                        outputIndex = 0,
                        kind = OffscreenOutputKind.NDI,
                    ),
                    transparentBlanking = false,
                )
            }
        }
        waitForIdle()
        body(manager, live)
    }

    private fun ComposeUiTest.topCorner() = onNodeWithTag(OUTPUT).captureToImage().toPixelMap()[1, 1]

    private fun ComposeUiTest.bottomCorner() =
        onNodeWithTag(OUTPUT).captureToImage().toPixelMap().let { it[1, it.height - 2] }

    private fun assertColor(expected: Color, actual: Color, what: String) {
        val close = abs(expected.red - actual.red) < TOLERANCE &&
            abs(expected.green - actual.green) < TOLERANCE &&
            abs(expected.blue - actual.blue) < TOLERANCE
        assertTrue(close, "$what: expected $expected, drew $actual")
    }

    private fun both(backdrop: SlideBackdrop) = OutputProfile(slideBackdrops = SlideBackdrops(pictures = backdrop))

    // ── A full screen ───────────────────────────────────────────────────────────────────────────

    @Test
    fun `no background is chosen, so a slide is on black`() =
        output(OutputProfile()) { _, _ -> assertColor(Color.Black, topCorner(), "none") }

    @Test
    fun `its own background shows through the transparent color`() =
        output(both(ownBlue)) { _, _ -> assertColor(blueColor, topCorner(), "own") }

    @Test
    fun `without a transparent color the slide covers its background`() =
        output(both(ownBlue.copy(key = ColorKey()))) { _, _ -> assertColor(Color.Black, topCorner(), "unkeyed") }

    @Test
    fun `the profile's default is the output's default background`() =
        output(both(SlideBackdrop(SlideBackgroundSource.PROFILE_DEFAULT, key = key))) { _, _ ->
            assertColor(redColor, topCorner(), "default")
        }

    @Test
    fun `a blanked slide is black over its background`() = output(both(ownBlue)) { manager, _ ->
        manager.setSlideFrozen(true)
        waitForIdle()
        assertColor(Color.Black, topCorner(), "blanked")
    }

    @Test
    fun `pictures and slides can each have their own`() {
        val apart = OutputProfile(
            slideBackdrops = SlideBackdrops(
                sameForBoth = false,
                pictures = ownBlue.copy(own = red),
                presentation = ownBlue,
            ),
        )
        output(apart) { _, _ -> assertColor(blueColor, topCorner(), "a slide") }
        // No picture is up yet, so what is behind it is all there is.
        output(apart, Presenting.PICTURES) { _, _ -> assertColor(redColor, topCorner(), "pictures") }
    }

    @Test
    fun `an output that shows no pictures puts up no background for them`() {
        val off = both(ownBlue).copy(look = OutputLook(media = MediaLook(pictures = false)))
        output(off) { _, _ -> assertColor(redColor, topCorner(), "the output's own default") }
    }

    // ── From one kind of content to another ─────────────────────────────────────────────────────

    @Test
    fun `a background both share is left alone while the content crossfades`() =
        output(both(ownBlue), Presenting.LYRICS, crossfade = true) { _, live ->
            assertColor(blueColor, topCorner(), "under the song")
            mainClock.autoAdvance = false
            live.value = Presenting.PRESENTATION
            repeat(STEPS) {
                mainClock.advanceTimeBy(FADE_MS.toLong() / STEPS)
                assertColor(blueColor, topCorner(), "step $it of the change")
            }
        }

    @Test
    fun `another background crossfades in and ends up`() =
        output(both(ownBlue.copy(own = red)), Presenting.LYRICS, crossfade = true) { _, live ->
            live.value = Presenting.PRESENTATION
            waitForIdle()
            assertColor(redColor, topCorner(), "under the slide")
        }

    @Test
    fun `a faded clear does not bring the background back as it ends`() =
        output(both(ownBlue), Presenting.LYRICS) { manager, live ->
            manager.requestClearDisplay()
            manager.setSongTransitionAlpha(0f)
            waitForIdle()
            assertColor(redColor, topCorner(), "cleared, down to the output's default")
            mainClock.autoAdvance = false
            live.value = Presenting.NONE
            repeat(STEPS) {
                mainClock.advanceTimeByFrame()
                assertColor(redColor, topCorner(), "frame $it after the clear")
            }
        }

    // ── A lower third ───────────────────────────────────────────────────────────────────────────

    private fun lowerThird(placement: LowerThirdPlacement, own: BackgroundConfig = blue) =
        both(ownBlue.copy(own = own)).copy(
            displayMode = Constants.DISPLAY_MODE_LOWER_THIRD_HORIZONTAL,
            lowerThirdPlacements = mapOf(PlaceableContent.PRESENTATION to placement),
        )

    @Test
    fun `in the band, the background is the band's`() =
        output(lowerThird(LowerThirdPlacement.IN_BAND)) { _, _ ->
            assertColor(blueColor, bottomCorner(), "the band")
            assertColor(Color.Black, topCorner(), "above it")
        }

    @Test
    fun `in the band, the wash above it is drawn too`() {
        val washed = blue.copy(aboveBandType = Constants.BACKGROUND_COLOR, aboveBandColor = "#CC2200")
        output(lowerThird(LowerThirdPlacement.IN_BAND, washed)) { _, _ ->
            assertColor(blueColor, bottomCorner(), "the band")
            assertColor(redColor, topCorner(), "above it")
        }
    }

    @Test
    fun `placed full screen, it fills the output`() =
        output(lowerThird(LowerThirdPlacement.FULL_SCREEN)) { _, _ ->
            assertColor(blueColor, topCorner(), "the top")
            assertColor(blueColor, bottomCorner(), "the bottom")
        }

    private companion object {
        const val OUTPUT = "output"
        const val TOLERANCE = 0.03f
        const val FADE_MS = 400f
        const val STEPS = 4
    }
}
