package org.churchpresenter.hosanna.composables.icon

import org.churchpresenter.hosanna.composables.surface.Panel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import org.churchpresenter.hosanna.composables.testing.testIcon
import org.churchpresenter.theme.AppTheme
import kotlin.test.Test

class IconScreenshotTest {

    @Test
    fun tints() = hosannaComponent("icon/icon", "tints") {
        Panel {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(testIcon(), null)
                Icon(testIcon(), null, tint = AppTheme.colors.primary)
                Icon(testIcon(), null, tint = AppTheme.colors.error)
                Icon(testIcon(), null, Modifier.size(32.dp))
            }
        }
    }
}
