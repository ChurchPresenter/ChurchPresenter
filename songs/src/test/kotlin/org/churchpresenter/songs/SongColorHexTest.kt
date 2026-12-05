package org.churchpresenter.songs

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongColorHexTest {

    @Test
    fun `six and eight digit hex read as colors`() {
        assertEquals(Color(0xFFA8D8FF), parseSongColor("#A8D8FF"))
        assertEquals(Color(0x80A8D8FF), parseSongColor("#80A8D8FF"))
        assertEquals(Color(0xFFA8D8FF), parseSongColor(" a8d8ff "))
    }

    @Test
    fun `anything else reads as no color`() {
        assertNull(parseSongColor(""))
        assertNull(parseSongColor("#FFF"))
        assertNull(parseSongColor("#GGGGGG"))
    }

    @Test
    fun `a color is written as RGB`() {
        assertEquals("#A8D8FF", songColorHex(Color(0xFFA8D8FF)))
        assertEquals("#A8D8FF", songColorHex(Color(0x80A8D8FF)), "the song looks store no opacity")
    }
}
