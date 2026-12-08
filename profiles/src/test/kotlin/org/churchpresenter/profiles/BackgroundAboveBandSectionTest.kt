@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.profiles

import kotlin.math.roundToInt
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BackgroundConfig
import org.churchpresenter.settings.BackgroundSettings
import kotlin.test.assertTrue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Above The Band section: which surfaces offer it, what it offers them, and what it writes.
 *
 * The wash is drawn with the band's own controls, so its segments read "Color" and "Transparent"
 * exactly as the type row above it does. That is the point, and it means the two rows are told
 * apart here by order — [inControls] with `nth = 1` — rather than by wording.
 */
class BackgroundAboveBandSectionTest {

    private companion object {
        const val CAPTION = "ABOVE THE BAND"
        const val FILL_COLOR = "FILL COLOR"
        const val FILL_OPACITY = "FILL OPACITY"
    }

    /** The wash's own segment: the second node in the column reading [label]. */
    private fun ComposeUiTest.washSegment(label: String) = inControls(label, nth = 1)

    @Test
    fun `only a lower third has an area above a band to wash`() = backgroundTab { _ ->
        val offered = Surface.entries.filter { surface ->
            openSurface(surface)
            controlsCount(CAPTION) == 1
        }
        assertEquals(
            listOf(Surface.DEFAULT_LOWER_THIRD, Surface.BIBLE_LOWER_THIRD, Surface.SONG_LOWER_THIRD),
            offered,
            "a full screen paints the whole output and has nothing above a band",
        )
    }

    @Test
    fun `the default lower third is the top of the wash chain and offers no Default`() =
        backgroundTab { _ ->
            openSurface(Surface.DEFAULT_LOWER_THIRD)
            // Its band offers Follow Default; its wash offers neither that nor Default, because a
            // full screen has no area above a band for this one to follow.
            assertEquals(0, controlsCount(TypeLabel.DEFAULT), "no Default segment anywhere")
            assertEquals(1, controlsCount(TypeLabel.FOLLOW_DEFAULT), "that is the band's, not the wash's")
            assertEquals(2, controlsCount(TypeLabel.COLOR), "the band's Color and the wash's")
            assertEquals(2, controlsCount(TypeLabel.TRANSPARENT), "likewise Transparent")
        }

    @Test
    fun `a content lower third can defer its wash to the default`() = backgroundTab { _ ->
        openSurface(Surface.BIBLE_LOWER_THIRD)
        assertEquals(2, controlsCount(TypeLabel.DEFAULT), "the band's Default and the wash's")
    }

    @Test
    fun `a lower third starts deferring and shows no colour of its own`() = backgroundTab { _ ->
        openSurface(Surface.BIBLE_LOWER_THIRD)
        assertEquals(0, controlsCount(FILL_COLOR), "nothing to set while it follows the default")
        assertEquals(0, controlsCount(FILL_OPACITY))
    }

    private fun washOn(type: String, color: String = BackgroundConfig().aboveBandColor) = AppSettings(
        backgroundSettings = BackgroundSettings(
            bibleLowerThirdBackground = BackgroundConfig(aboveBandType = type, aboveBandColor = color),
        ),
    )

    @Test
    fun `a wash on a picture, a clip or a camera shows its picker and keeps the opacity slider`() {
        mapOf(
            Constants.BACKGROUND_IMAGE to "IMAGE FILE",
            Constants.BACKGROUND_VIDEO to "VIDEO FILE",
            Constants.BACKGROUND_CAMERA to "CAMERA",
        ).forEach { (type, caption) ->
            backgroundTab(washOn(type)) { _ ->
                openSurface(Surface.BIBLE_LOWER_THIRD)
                assertTrue(controlsCount(caption) >= 1, "$type shows its picker under \"$caption\"")
                assertEquals(1, controlsCount(FILL_OPACITY), "$type keeps its opacity slider")
                assertEquals(0, controlsCount(FILL_COLOR), "$type has no fill colour")
            }
        }
    }

    @Test
    fun `a picture's wash opacity is stored from its slider`() =
        backgroundTab(washOn(Constants.BACKGROUND_IMAGE)) { get ->
            openSurface(Surface.BIBLE_LOWER_THIRD)
            val shown = dragSlider(FILL_OPACITY, 0.3f)
            val stored = get().backgroundSettings.bibleLowerThirdBackground.aboveBandOpacity
            assertEquals(shown, (stored * 100).roundToInt())
        }

    @Test
    fun `a wash swatch stores its colour`() = backgroundTab(washOn(Constants.BACKGROUND_COLOR, "#515253")) { get ->
        openSurface(Surface.BIBLE_LOWER_THIRD)
        val picked = clickSwatch("#515253", 1)
        assertEquals(picked, get().backgroundSettings.bibleLowerThirdBackground.aboveBandColor.lowercase())
    }

    @Test
    fun `choosing Color reveals the colour field, which carries the opacity`() = backgroundTab { get ->
        openSurface(Surface.BIBLE_LOWER_THIRD)
        washSegment(TypeLabel.COLOR).performScrollTo().performClick()
        waitForIdle()
        assertEquals(1, controlsCount(FILL_COLOR), "the wash's colour field arrives")
        assertEquals(0, controlsCount(FILL_OPACITY), "its opacity is in the field, not a slider")
        assertEquals(
            Constants.BACKGROUND_COLOR,
            get().backgroundSettings.bibleLowerThirdBackground.aboveBandType,
        )
    }

    @Test
    fun `choosing Color leaves the band untouched`() = backgroundTab { get ->
        openSurface(Surface.SONG_LOWER_THIRD)
        val before = get().backgroundSettings.songLowerThirdBackground.backgroundType
        washSegment(TypeLabel.COLOR).performScrollTo().performClick()
        waitForIdle()
        assertEquals(
            before,
            get().backgroundSettings.songLowerThirdBackground.backgroundType,
            "the wash and the band are two decisions",
        )
    }

    @Test
    fun `choosing Transparent stores it and hides the colour controls`() = backgroundTab { get ->
        openSurface(Surface.BIBLE_LOWER_THIRD)
        washSegment(TypeLabel.COLOR).performScrollTo().performClick()
        waitForIdle()
        washSegment(TypeLabel.TRANSPARENT).performScrollTo().performClick()
        waitForIdle()
        assertEquals(
            Constants.BACKGROUND_TRANSPARENT,
            get().backgroundSettings.bibleLowerThirdBackground.aboveBandType,
        )
        assertEquals(0, controlsCount(FILL_COLOR), "there is no colour to set")
        assertEquals(0, controlsCount(FILL_OPACITY))
    }

    @Test
    fun `the default lower third writes its wash to the flat fields`() = backgroundTab { get ->
        openSurface(Surface.DEFAULT_LOWER_THIRD)
        washSegment(TypeLabel.COLOR).performScrollTo().performClick()
        waitForIdle()
        assertEquals(
            Constants.BACKGROUND_COLOR,
            get().backgroundSettings.defaultLowerThirdAboveBandType,
        )
    }

    @Test
    fun `the wash starts black, as the band's own colour does`() = backgroundTab { get ->
        openSurface(Surface.BIBLE_LOWER_THIRD)
        washSegment(TypeLabel.COLOR).performScrollTo().performClick()
        waitForIdle()
        assertEquals("#000000", get().backgroundSettings.bibleLowerThirdBackground.aboveBandColor)
    }

    @Test
    fun `above the band offers a picture, clip and camera but no gradient`() = backgroundTab { _ ->
        openSurface(Surface.BIBLE_LOWER_THIRD)
        // Two each — the band's and the area above it — so a feed can fill the rest of the output.
        listOf(TypeLabel.IMAGE, TypeLabel.VIDEO, TypeLabel.CAMERA).forEach {
            assertEquals(2, controlsCount(it), "above the band must offer $it")
        }
        // One — the band's. A gradient fades the band into what is behind it; above it, it means nothing.
        assertEquals(1, controlsCount(TypeLabel.GRADIENT), "above the band must not offer a gradient")
    }
}
