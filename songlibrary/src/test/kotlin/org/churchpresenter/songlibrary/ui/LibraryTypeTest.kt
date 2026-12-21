@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.songlibrary.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.font.FontFamily
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeCustomization
import org.churchpresenter.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryTypeTest {

    @Test
    fun `every style of the Song Library is set in the theme's font`() = runComposeUiTest {
        var families = emptyList<FontFamily?>()
        setContent {
            ChurchPresenterTheme(
                themeMode = ThemeMode.LIGHT,
                customization = ThemeCustomization(fontFamily = FontFamily.Cursive),
            ) {
                families = listOf(
                    LibraryType.title, LibraryType.body, LibraryType.bodySemiBold,
                    LibraryType.small, LibraryType.button, LibraryType.columnHead,
                ).map { it.fontFamily }
            }
        }
        waitForIdle()
        assertEquals(List<FontFamily?>(6) { FontFamily.Cursive }, families)
    }
}
