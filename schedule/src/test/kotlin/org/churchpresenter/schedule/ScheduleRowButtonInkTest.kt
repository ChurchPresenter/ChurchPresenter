package org.churchpresenter.schedule

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import org.churchpresenter.sharedui.utils.Utils
import org.churchpresenter.theme.HOVER_BRIGHTEN
import org.churchpresenter.theme.StateAlpha
import org.churchpresenter.theme.ThemeMode
import org.churchpresenter.theme.themeColorsFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduleRowButtonInkTest {

    @Test
    fun `the row buttons read on a hovered and on a selected row in every theme`() {
        ThemeMode.entries.forEach { mode ->
            val c = themeColorsFor(mode)
            val hovered = lerp(c.surfaceContainer, c.shine, HOVER_BRIGHTEN)
            val selected = c.selectedFill().compositeOver(c.surfaceContainer)
            listOf("hovered" to hovered, "selected" to selected).forEach { (row, cardBg) ->
                val ink = rowButtonInkColor(c.primary, cardBg)
                val pressed = ink.copy(alpha = StateAlpha.PRESSED).compositeOver(cardBg)
                assertTrue(Utils.contrastRatio(ink, cardBg) >= MIN_CONTRAST, "$mode $row")
                assertTrue(Utils.contrastRatio(ink, pressed) >= MIN_CONTRAST, "$mode $row, pressed")
            }
        }
    }

    @Test
    fun `an accent that reads is kept`() {
        assertEquals(Color.Blue, rowButtonInkColor(Color.Blue, Color.White))
    }

    @Test
    fun `an accent lost on a label's own color gives way to white or black`() {
        assertEquals(Color.White, rowButtonInkColor(Color.Blue, Color(0xFF101080)))
        assertEquals(Color.Black, rowButtonInkColor(Color.Yellow, Color(0xFFFFFFCC)))
    }

    private companion object {
        const val MIN_CONTRAST = 4.5
    }
}
