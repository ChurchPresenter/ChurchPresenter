package org.churchpresenter.hosanna.composables.surface

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.theme.AppTheme
import kotlin.test.Test

class PanelScreenshotTest {

    @Test
    fun fills() = hosannaComponent("surface/panel", "fills") {
        val pad = Modifier.padding(12.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel(color = AppTheme.colors.surfaceContainer) { Text("Container", pad) }
            Panel(color = AppTheme.colors.primary, shape = AppTheme.shapes.m) { Text("Accent", pad) }
            Panel(border = BorderStroke(1.dp, AppTheme.colors.outline), shape = AppTheme.shapes.l) {
                Text("Edged", pad)
            }
            Panel(tonalElevation = 6.dp, shadowElevation = 6.dp, shape = AppTheme.shapes.m) { Text("Raised", pad) }
            Panel(onClick = {}, color = AppTheme.colors.secondaryContainer, shape = AppTheme.shapes.m) {
                Text("Pressable", pad)
            }
        }
    }

    @Test
    fun dividers() = hosannaComponent("surface/divider", "both_ways") {
        Panel {
            Column(Modifier.width(160.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Above")
                HorizontalDivider()
                Row(Modifier.height(24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Left")
                    VerticalDivider()
                    Text("Right")
                }
                HorizontalDivider(thickness = 3.dp, color = AppTheme.colors.primary)
            }
        }
    }
}
