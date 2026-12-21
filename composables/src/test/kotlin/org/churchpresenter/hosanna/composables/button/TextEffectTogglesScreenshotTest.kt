package org.churchpresenter.hosanna.composables.button

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import org.churchpresenter.theme.AppTheme
import kotlin.test.Test

class TextEffectTogglesScreenshotTest {

    private val section = "button/textEffects"

    @Composable
    private fun Pair(checked: Boolean, enabled: Boolean = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TextOutlineToggle(
                checked,
                {},
                {},
                "Outline",
                "Outline options",
                color = AppTheme.colors.star,
                enabled = enabled,
            )
            TextBackingToggle(
                checked,
                {},
                {},
                "Backing",
                "Backing options",
                color = AppTheme.colors.star,
                enabled = enabled,
            )
        }
    }

    @Test
    fun off() = hosannaComponent(section, "off") { Pair(checked = false) }

    @Test
    fun on() = hosannaComponent(section, "on") { Pair(checked = true) }

    @Test
    fun disabled() = hosannaComponent(section, "disabled") { Pair(checked = true, enabled = false) }
}
