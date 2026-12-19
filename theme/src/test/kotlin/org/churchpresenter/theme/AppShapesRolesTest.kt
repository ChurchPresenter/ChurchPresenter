@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.theme

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.theme.components.keyToolColors
import kotlin.test.Test
import kotlin.test.assertEquals

/** The named corner roles, pinned at the values the app was drawn with while [ROUNDNESS] is 1. */
class AppShapesRolesTest {

    private val shapes = DefaultAppShapes

    @Test
    fun `each surface role is the corner its written radius drew`() {
        val roles = listOf(
            shapes.hairline, shapes.mark, shapes.badge, shapes.tag, shapes.swatch, shapes.chip, shapes.tile,
            shapes.control, shapes.row, shapes.card, shapes.section, shapes.panel, shapes.well, shapes.feature,
            shapes.dialog, shapes.popover, shapes.hero,
        )
        val written = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 18)

        assertEquals(written.map { AppShape(it.dp) }, roles)
    }

    @Test
    fun `the components' steps and the named outlines are drawn as written`() {
        assertEquals(
            listOf(4.dp, 6.dp, 8.dp, 12.dp, 16.dp),
            listOf(AppRadius.XS, AppRadius.S, AppRadius.M, AppRadius.L, AppRadius.XL),
        )
        assertEquals(
            listOf(3.dp, 10.dp, 11.dp, 14.dp),
            listOf(
                AppRadius.TabIndicator,
                AppRadius.FileDropOutline,
                AppRadius.AddStepOutline,
                AppRadius.DevBoxOutline,
            ),
        )
    }

    @Test
    fun `a track around square segments is square`() {
        assertEquals(0.dp, AppRadius.nested(0.dp, 3.dp))
        assertEquals(11.dp, AppRadius.nested(8.dp, 3.dp))
    }

    @Test
    fun `one edge of a role can be rounded alone`() {
        val card = shapes.card

        assertEquals(card.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize), card.top())
        assertEquals(card.copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize), card.bottom())
    }

    @Test
    fun `a proportional corner grows with what it rounds`() {
        assertEquals(RoundedCornerShape(CornerSize(26.dp * 0.31f)), shapes.liveTool(26.dp))
        assertEquals(RoundedCornerShape(CornerSize(40.dp * 0.27f)), shapes.kindTile(40.dp))
        assertEquals(AppShape(30.dp * 0.3f), shapes.iconChip(30.dp))
    }

    @Test
    fun `a tool key is filled only while it is the selected one`() = runComposeUiTest {
        var read = emptyList<Any>()
        setContent {
            ChurchPresenterTheme(themeMode = ThemeMode.LIGHT) {
                read = listOf(
                    keyToolColors(selected = true).containerColor == MaterialTheme.colorScheme.primaryContainer,
                    keyToolColors(selected = false).containerColor.alpha,
                )
            }
        }
        waitForIdle()
        assertEquals(listOf<Any>(true, 0f), read)
    }

    @Test
    fun `the standalone Converter is the Dark theme's color in the app's type`() = runComposeUiTest {
        var read = emptyList<Any?>()
        setContent {
            ConverterTheme {
                read = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.typography, MaterialTheme.shapes.medium)
            }
        }
        waitForIdle()
        assertEquals(listOf(colorSchemeFor(ThemeMode.DARK).primary, AppTypography, shapes.control), read)
    }
}
