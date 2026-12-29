@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.sharedui.screenshot

import org.churchpresenter.sharedui.composables.TextStyleButtons
import kotlin.test.Test

/**
 * The B / I / U / S toggles of the settings pages.
 *
 * The four style toggles are independent rather than exclusive, so each is shot on its own as well
 * as all four together — a single "everything on" image would not show which button is which.
 */
class TextFormatControlsScreenshotTest {

    private fun styles(
        name: String,
        bold: Boolean = false,
        italic: Boolean = false,
        underline: Boolean = false,
        shadow: Boolean = false,
    ) = captureComponent(SECTION, name) {
        TextStyleButtons(
            bold = bold,
            italic = italic,
            underline = underline,
            shadow = shadow,
            onBoldChange = {},
            onItalicChange = {},
            onUnderlineChange = {},
            onShadowChange = {},
        )
    }

    @Test
    fun `no style applied`() = styles("style_none")

    @Test
    fun `bold on`() = styles("style_bold", bold = true)

    @Test
    fun `italic on`() = styles("style_italic", italic = true)

    @Test
    fun `underline on`() = styles("style_underline", underline = true)

    @Test
    fun `shadow on`() = styles("style_shadow", shadow = true)

    private companion object {
        const val SECTION = "textFormatControls"
    }
}
