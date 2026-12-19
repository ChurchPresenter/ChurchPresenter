@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.text

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import org.churchpresenter.hosanna.composables.surface.LocalContentColor
import org.churchpresenter.hosanna.composables.testing.HosannaSurface
import kotlin.test.Test
import kotlin.test.assertEquals

class TextTest {

    private val layouts = mutableMapOf<String, TextLayoutResult>()
    private fun style(name: String) = layouts.getValue(name).layoutInput.style

    @Test
    fun `the color is the one given, else the style's, else the content's`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                CompositionLocalProvider(LocalContentColor provides Color.Green) {
                    Text(
                        "given",
                        color = Color.Red,
                        style = TextStyle(color = Color.Blue),
                        onTextLayout = { layouts["given"] = it },
                    )
                    Text("styled", style = TextStyle(color = Color.Blue), onTextLayout = { layouts["styled"] = it })
                    Text("inherited", onTextLayout = { layouts["inherited"] = it })
                    Text(AnnotatedString("spans"), onTextLayout = { layouts["spans"] = it })
                }
            }
        }
        waitForIdle()
        assertEquals(Color.Red, style("given").color)
        assertEquals(Color.Blue, style("styled").color)
        assertEquals(Color.Green, style("inherited").color)
        assertEquals(Color.Green, style("spans").color)
    }

    @Test
    fun `parameters override the parts of the style, which is the provided one by default`() = runComposeUiTest {
        setContent {
            HosannaSurface {
                CompositionLocalProvider(LocalTextStyle provides TextStyle(fontSize = 20.sp)) {
                    Text("plain", onTextLayout = { layouts["plain"] = it })
                    Text(
                        "dressed",
                        fontSize = 11.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        textDecoration = TextDecoration.Underline,
                        textAlign = TextAlign.End,
                        lineHeight = 30.sp,
                        onTextLayout = { layouts["dressed"] = it },
                    )
                    Text(AnnotatedString("two\nlines"), maxLines = 1, onTextLayout = { layouts["cut"] = it })
                }
            }
        }
        waitForIdle()
        assertEquals(20.sp, style("plain").fontSize)
        with(style("dressed")) {
            assertEquals(11.sp, fontSize)
            assertEquals(FontStyle.Italic, fontStyle)
            assertEquals(FontWeight.Bold, fontWeight)
            assertEquals(1.sp, letterSpacing)
            assertEquals(TextDecoration.Underline, textDecoration)
            assertEquals(TextAlign.End, textAlign)
            assertEquals(30.sp, lineHeight)
        }
        assertEquals(1, layouts.getValue("cut").lineCount)
        onNodeWithText("dressed").assertExists()
    }
}
