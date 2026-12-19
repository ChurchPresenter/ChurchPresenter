package org.churchpresenter.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ThemeTokensTest {

    @Test
    fun `every semantic role is reachable under the name the components use`() {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            val s = semanticColorsFor(mode, colorSchemeFor(mode))
            val c = themeColorsFor(mode)
            assertEquals(
                listOf(
                    s.warning, s.onWarning, s.warningContainer, s.onWarningContainer, s.info, s.marker,
                    s.dropIndicator, s.hebrew, s.greek, s.override, s.overrideContainer, s.onOverrideContainer,
                    s.inherited, s.targetContainer, s.onTargetContainer, s.adjustHandle, s.onAdjustHandle,
                    s.adjustAccent, s.onAdjustAccent, s.contentCalendar, s.contentSchedule, s.chordTag,
                ),
                listOf(
                    c.warning, c.onWarning, c.warningContainer, c.onWarningContainer, c.info, c.marker,
                    c.dropIndicator, c.hebrew, c.greek, c.override, c.overrideContainer, c.onOverrideContainer,
                    c.inherited, c.targetContainer, c.onTargetContainer, c.adjustHandle, c.onAdjustHandle,
                    c.adjustAccent, c.onAdjustAccent, c.calendar, c.schedule, c.tag,
                ),
                mode.name,
            )
            assertEquals(colorSchemeFor(mode).primary, c.materialScheme.primary)
        }
    }

    @Test
    fun `a theme says whether it is a dark one`() {
        assertEquals(false, themeColorsFor(ThemeMode.LIGHT).isDark)
        assertEquals(true, themeColorsFor(ThemeMode.DARK).isDark)
    }

    @Test
    fun `what depicts an output, a puzzle or a comparison is the same in every theme`() {
        fun fixed(c: ThemeColors) = listOf(
            c.projector, c.shine, c.checkerLight, c.checkerDark, c.diffAddedFill, c.diffAddedInk,
            c.diffRemovedFill, c.diffRemovedInk, c.tallyProgram, c.tallyPreview, c.paper, c.onPaper, c.paperLine,
            c.paperMarker, c.paperMarkerContainer, c.screen, c.onScreen,
        )
        val light = fixed(themeColorsFor(ThemeMode.LIGHT))
        ThemeMode.entries.forEach { assertEquals(light, fixed(themeColorsFor(it)), it.name) }
        assertEquals(Color.Black, themeColorsFor(ThemeMode.DARK).projector)
        assertEquals(Color.White, themeColorsFor(ThemeMode.DARK).shine)
    }

    @Test
    fun `the small and the large text styles are set in the font they are given`() {
        val scale = typeScale(FontFamily.Serif)
        val added = listOf(scale.captionSmall, scale.micro, scale.gridNumber, scale.readout, scale.specimen)

        assertEquals(listOf(11.sp, 9.sp, 7.sp, 45.sp, 52.sp), added.map { it.fontSize })
        added.forEach { assertEquals(FontFamily.Serif, it.fontFamily) }
    }

    @Test
    fun `a size a parameter defaults to is the scale's own`() {
        val scale = typeScale(FontFamily.Serif)

        assertEquals(
            listOf(scale.title, scale.label, scale.caption, scale.overline, scale.micro).map { it.fontSize },
            with(TypeSizes) { listOf(title, label, caption, overline, micro) },
        )
    }

    @Test
    fun `a speech bubble's two shapes differ`() {
        assertNotEquals(SpeechFromStartShape, SpeechFromEndShape)
    }

    @Test
    fun `each live tool has its own tint, and a dark and a light one`() {
        val tools = with(LiveToolPalette) { listOf(message, props, macros, clear, preview) }

        assertEquals(tools.size, tools.map { it.dark }.toSet().size)
        assertEquals(tools.size, tools.map { it.light }.toSet().size)
        tools.forEach { assertNotEquals(it.dark.chip, it.light.chip) }
        tools.forEach { assertNotEquals(it.dark.chip, it.dark.icon) }
    }

    @Test
    fun `no two groups of macro steps share an ink`() {
        val inks = with(MacroPalette) {
            listOf(
                displayInk,
                lowerThirdInk,
                announcementsInk,
                mediaInk,
                scheduleInk,
                bibleInk,
            )
        }

        assertEquals(inks.size, inks.toSet().size)
    }

    @Test
    fun `an unreadable stored color has a fallback`() {
        assertEquals(Color.Gray, FallbackColors.swatch)
        assertEquals(Color.Black, FallbackColors.ink)
    }
}
