package org.churchpresenter.presenter

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.alexzhirkevich.compottie.internal.helpers.text.TextJustify
import org.churchpresenter.sharedui.utils.VoiceColors
import org.churchpresenter.sharedui.utils.VoicedRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * How the band lays out one slot before the player draws it: wrapped into its box, or one running
 * line for a ticker, and where a song's other voices sit.
 *
 * Whole-line text (Compottie 2.4 shapes it) keeps its own justification and box: the band no longer
 * pads each line and hands the player a left-justified, unwrappable box.
 */
@OptIn(InternalComposeUiApi::class)
class BandSlotLayoutTest {

    // Compose 1.13 measures text only once its implementation is registered; no window does it here.
    init {
        registerSkikoComposeImplementation()
    }

    private val measurer = TextMeasurer(createFontFamilyResolver(), Density(1f), LayoutDirection.Ltr)
    private val box = LottieSlotBox(x = 100f, y = 50f, w = 400f, h = 200f)
    private val verse = "In the beginning God created the heaven and the earth and the earth was without form"

    private fun style(
        family: String = "Open Sans",
        bold: Boolean = false,
        italic: Boolean = false,
        justify: TextJustify = TextJustify.Center,
        voiceColors: VoiceColors? = null,
    ) = BandSlotStyle(
        font = BandFontKey(family, bold, italic),
        fontSizePt = 30,
        color = Color.White,
        letterSpacingPt = 0,
        transform = "none",
        justify = justify,
        shadow = true,
        shadowColor = Color.Black,
        shadowSizePercent = 100,
        shadowOpacityPercent = 50,
        voiceColors = voiceColors ?: VoiceColors(Color.White, Color.White),
    )

    private fun geometry(
        motion: BandTextMotion = BandTextMotion.NONE,
        singleLine: Boolean = false,
        wholeLines: Boolean = false,
    ) = SlotGeometry(
        box,
        pxPerPoint = 1f,
        singleLine = singleLine,
        motion = motion,
        ascent = 0.8f,
        wholeLines = wholeLines,
    )

    @Test
    fun `a long verse is wrapped into lines that keep the slot's justification and box`() {
        val render = layoutSlot(BandSlotText(verse, style(justify = TextJustify.Right)), geometry(), measurer)

        assertTrue(render.text.contains('\n'), "wrapped into more than one line")
        assertEquals(verse.split(' '), render.text.split('\n').flatMap { it.split(' ') })
        assertEquals(TextJustify.Right, render.justify)
        assertEquals(box, render.box)
        assertFalse(render.ticker)
        assertTrue(render.visible)
    }

    @Test
    fun `whole lines keep their justification and box, with nothing put before a line`() {
        val render = layoutSlot(
            BandSlotText(verse, style(justify = TextJustify.Center)),
            geometry(wholeLines = true),
            measurer,
        )

        assertEquals(TextJustify.Center, render.justify, "the player centres the lines itself")
        assertEquals(box, render.box, "the box the lines were wrapped to, not one too wide to wrap")
        assertTrue(render.text.lines().none { it.startsWith(" ") }, "no line is padded")
    }

    @Test
    fun `a ticker is one running line drawn from the left in a box wide enough for all of it`() {
        val render = layoutSlot(
            BandSlotText(verse, style(bold = true, italic = true)),
            geometry(motion = BandTextMotion.TICKER),
            measurer,
        )

        assertTrue(render.ticker)
        assertEquals(verse, render.text, "not wrapped")
        assertEquals(TextJustify.Left, render.justify)
        assertEquals(render.lineWidth + box.w, render.box.w)
        assertEquals(box, render.slot)
    }

    @Test
    fun `a single-line slot under a ticker stays put, as the reference does`() {
        val render = layoutSlot(
            BandSlotText("John 3:16", style()),
            geometry(motion = BandTextMotion.TICKER, singleLine = true),
            measurer,
        )

        assertFalse(render.ticker)
        assertEquals("John 3:16", render.text)
    }

    @Test
    fun `an empty slot is laid out but not shown, and a face the band lacks still measures`() {
        val render = layoutSlot(BandSlotText("", style(family = "No Such Face")), geometry(), measurer)
        assertFalse(render.visible)

        val fallback = layoutSlot(BandSlotText("Amen", style(family = "No Such Face")), geometry(), measurer)
        assertTrue(fallback.visible)
        assertTrue(fallback.fontSize > 0f)
    }

    @Test
    fun `a second voice in its own colour is laid out, and one in the slot's colour is not`() {
        val text = "Glory to God in the highest"
        val sung = listOf(VoicedRange(0..4, voice = 2))
        val coloured = style(voiceColors = VoiceColors(Color.Red, Color.Blue))

        val voiced = layoutSlot(BandSlotText(text, coloured, sung), geometry(), measurer)
        assertEquals(listOf(Color.Red), voiced.voices.map { it.color })

        val plain = layoutSlot(BandSlotText(text, style(), sung), geometry(), measurer)
        assertTrue(plain.voices.isEmpty(), "the second voice is the text's own colour: nothing to draw over it")

        val mainVoice = layoutSlot(
            BandSlotText(text, coloured, listOf(VoicedRange(0..4, voice = 1))),
            geometry(),
            measurer,
        )
        assertTrue(mainVoice.voices.isEmpty(), "the main voice has no colour of its own")
    }

    @Test
    fun `a ticker's second voice is laid along its one line, drawn from the left`() {
        val sung = listOf(VoicedRange(0..1, voice = 2))
        val render = layoutSlot(
            BandSlotText(verse, style(voiceColors = VoiceColors(Color.Red, Color.Blue)), sung),
            geometry(motion = BandTextMotion.TICKER),
            measurer,
        )

        assertEquals(1, render.voices.size)
        assertTrue(render.ticker)
    }
}
