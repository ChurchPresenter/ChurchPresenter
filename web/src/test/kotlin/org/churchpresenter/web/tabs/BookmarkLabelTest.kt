package org.churchpresenter.web.tabs

import kotlin.test.Test
import kotlin.test.assertEquals

class BookmarkLabelTest {

    @Test
    fun `a short name is kept whole`() {
        assertEquals("Church News", bookmarkLabel("Church News"))
        assertEquals("a".repeat(28), bookmarkLabel("a".repeat(28)))
    }

    @Test
    fun `a long name is cut to 28 characters ending in an ellipsis`() {
        val cut = bookmarkLabel("The Weekly Bulletin of Grace Community Church")
        assertEquals(28, cut.length)
        assertEquals("The Weekly Bulletin of Grac…", cut)
    }

    @Test
    fun `no space is left before the ellipsis`() {
        assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaa…", bookmarkLabel("a".repeat(26) + " bbbbbbbbbb"))
    }
}
