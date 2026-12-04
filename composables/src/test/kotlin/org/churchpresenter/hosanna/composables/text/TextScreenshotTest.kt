package org.churchpresenter.hosanna.composables.text

import org.churchpresenter.hosanna.composables.surface.Panel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.churchpresenter.hosanna.composables.testing.hosannaComponent
import org.churchpresenter.theme.AppTheme
import kotlin.test.Test

class TextScreenshotTest {

    @Test
    fun styles() = hosannaComponent("text/text", "styles") {
        Panel {
            Column(Modifier.width(220.dp)) {
                Text("Headline", style = AppTheme.typography.headline)
                Text("Body text", style = AppTheme.typography.body)
                Text("In the accent", color = AppTheme.colors.primary)
                Text("A line too long to fit is cut with an ellipsis", maxLines = 1, overflow = TextOverflow.Ellipsis)
                val spans: AnnotatedString = buildAnnotatedString {
                    append("One ")
                    withStyle(SpanStyle(color = AppTheme.colors.error)) { append("marked") }
                    append(" word")
                }
                Text(spans)
            }
        }
    }
}
