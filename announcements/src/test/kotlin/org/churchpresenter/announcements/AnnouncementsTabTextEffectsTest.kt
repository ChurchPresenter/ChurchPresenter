@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.announcements

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import org.churchpresenter.core.models.text.TextBackdrop
import org.churchpresenter.core.models.text.TextOutline
import org.churchpresenter.settings.AnnouncementsSettings
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnnouncementsTabTextEffectsTest {

    @Test
    fun `the outline toggle turns the outline on and keeps its color and width`() =
        announcementsTab(AnnouncementsSettings(outline = TextOutline(color = "#112233", width = 5))) { _, reports ->
            clickStyle(OUTLINE)
            assertEquals(TextOutline(enabled = true, color = "#112233", width = 5), reports.settings?.outline)
            clickStyle(OUTLINE)
            assertFalse(reports.settings?.outline?.enabled == true, "and off again")
        }

    @Test
    fun `the backing toggle turns the backing off and back on in the style it had`() {
        val border = TextBackdrop(border = true, borderColor = "#112233")
        announcementsTab(AnnouncementsSettings(backdrop = border)) { _, reports ->
            clickStyle(BACKING)
            val off = reports.settings?.backdrop
            assertFalse(off?.border == true || off?.lineBackground == true, "off: $off")
            assertEquals("#112233", off?.borderColor, "turning it off keeps its color")

            clickStyle(BACKING)
            assertEquals(border, reports.settings?.backdrop, "back on as a border, not the default fill")
        }
    }

    @Test
    fun `a backing never turned on comes on as a fill`() =
        announcementsTab { _, reports ->
            clickStyle(BACKING)
            val on = reports.settings?.backdrop
            assertTrue(on?.lineBackground == true, "fill: $on")
            assertFalse(on.border)
        }

    @Test
    fun `each caret opens its options and Cancel closes them`() = announcementsTab { _, _ ->
        listOf(OUTLINE_OPTIONS, BACKING_OPTIONS).forEach { caret ->
            clickStyle(caret)
            onNodeWithText(APPLY).assertExists("$caret opens its dialog")
            clickLabel(CANCEL)
            onNodeWithText(APPLY).assertDoesNotExist()
        }
    }

    @Test
    fun `the alignment buttons write the text's alignment`() = announcementsTab { _, reports ->
        clickStyle(ALIGN_LEFT)
        assertEquals(Constants.LEFT, reports.settings?.horizontalAlignment)
        clickStyle(ALIGN_RIGHT)
        assertEquals(Constants.RIGHT, reports.settings?.horizontalAlignment)
        clickStyle(ALIGN_CENTER)
        assertEquals(Constants.CENTER, reports.settings?.horizontalAlignment)
    }

    @Test
    fun `the preview draws the outline`() {
        fun magentaPixels(outline: TextOutline): Int {
            var found = 0
            announcementsTab(
                initial = AnnouncementsSettings(
                    text = "Welcome",
                    animationType = Constants.ANIMATION_NONE,
                    outline = outline,
                ),
            ) { _, _ ->
                waitForIdle()
                val map = onRoot().captureToImage().toPixelMap()
                for (y in 0 until map.height) for (x in 0 until map.width) {
                    val p = map[x, y]
                    val magenta = p.red > 0.6f && p.blue > 0.6f && p.green < 0.35f
                    if (p.alpha > 0.5f && magenta) found++
                }
            }
            return found
        }

        val magenta = TextOutline(color = "#FF00FF", width = 8)
        assertEquals(0, magentaPixels(magenta), "nothing is stroked while the outline is off")
        assertTrue(magentaPixels(magenta.copy(enabled = true)) > 0, "the preview strokes what the output will")
    }
}

private const val OUTLINE = "Outline"
private const val BACKING = "Text backing"
private const val OUTLINE_OPTIONS = "Outline options"
private const val BACKING_OPTIONS = "Text backing options"
private const val APPLY = "Apply"
private const val CANCEL = "Cancel"
private const val ALIGN_LEFT = "Align Left"
private const val ALIGN_CENTER = "Align Center"
private const val ALIGN_RIGHT = "Align Right"
