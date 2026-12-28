package org.churchpresenter.sharedui.utils

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Wrapping between words or after a hyphen is fine; only a row ending inside a word counts. */
@OptIn(ExperimentalTestApi::class)
class SplitsWordTest {

    @Test
    fun `only a break inside a word splits it`() = runComposeUiTest {
        lateinit var measurer: TextMeasurer
        setContent { measurer = rememberTextMeasurer() }
        waitForIdle()

        fun splits(text: String, width: Int) = measurer.measure(
            text = text,
            style = TextStyle(fontSize = 20.sp),
            constraints = Constraints(maxWidth = width),
        ).splitsWord()

        assertTrue(splits("Hallelujahhallelujah", width = 60))
        assertFalse(splits("Amazing grace", width = 2000), "one row has no break")
        assertFalse(splits("aa aa aa aa aa aa", width = 60), "a break after a space")
        assertFalse(splits("aa-\naa", width = 2000), "a break after a hyphen")
        assertFalse(splits("a\n\nb", width = 2000), "an empty row")
    }
}
