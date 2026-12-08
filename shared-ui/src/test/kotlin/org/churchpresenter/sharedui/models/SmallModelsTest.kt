package org.churchpresenter.sharedui.models

import androidx.compose.ui.unit.dp
import org.churchpresenter.sharedui.guide.SettingsPage
import org.churchpresenter.sharedui.guide.WickPlace
import org.churchpresenter.sharedui.utils.FfmpegBinary
import org.churchpresenter.sharedui.utils.ScreenArea
import org.churchpresenter.sharedui.utils.VoicedRange
import org.churchpresenter.sharedui.utils.isSlideBreak
import org.churchpresenter.sharedui.utils.songBackgroundDirectiveOf
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The small value types and name-forwarding helpers of `:shared-ui`, read through their public faces. */
class SmallModelsTest {

    private val customPath = FfmpegBinary.customPath

    @AfterTest
    fun restoreFfmpegPath() {
        FfmpegBinary.customPath = customPath
    }

    @Test
    fun `a screen area is where it was put, and two of the same place are equal`() {
        val area = ScreenArea(1.dp, 2.dp, 300.dp, 400.dp)
        assertEquals(1.dp, area.x)
        assertEquals(2.dp, area.y)
        assertEquals(300.dp, area.width)
        assertEquals(400.dp, area.height)
        assertEquals(area, ScreenArea(1.dp, 2.dp, 300.dp, 400.dp))
        assertNotEquals(area, area.copy(x = 9.dp))
    }

    @Test
    fun `a voiced range keeps its voice and colour, and has no colour unless given one`() {
        val plain = VoicedRange(0..4, voice = 2)
        assertEquals(2, plain.voice)
        assertEquals("", plain.color)
        assertEquals("#FF0000", VoicedRange(0..4, voice = 1, color = "#FF0000").color)
    }

    @Test
    fun `a place for Wick says which tab or page it is on`() {
        assertEquals(Tabs.BIBLE, WickPlace.Main(Tabs.BIBLE).tab)
        assertNull(WickPlace.Main(null).tab)
        val page = SettingsPage.entries.first()
        assertEquals(page, WickPlace.Settings(page).page)
        assertNull(WickPlace.Settings(null).page)
    }

    @Test
    fun `every shortcut scope has a title and a hint`() {
        ShortcutScope.entries.forEach { scope ->
            assertTrue(scope.titleRes.key.isNotBlank(), "$scope has a title")
            assertTrue(scope.hintRes.key.isNotBlank(), "$scope has a hint")
        }
    }

    @Test
    fun `an ffmpeg path set by the operator is the one the binary is told to use`() {
        FfmpegBinary.customPath = "/opt/ffmpeg"
        assertEquals("/opt/ffmpeg", FfmpegBinary.customPath)
    }

    @Test
    fun `the song line helpers read a slide break and a background directive`() {
        assertTrue(isSlideBreak("[---]"))
        assertEquals("background" to "gradient", songBackgroundDirectiveOf("[background: gradient]"))
        assertNull(songBackgroundDirectiveOf("Amazing grace"))
    }
}
