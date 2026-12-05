@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.lottiegen.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.lottiegen.ui.Hosted
import org.churchpresenter.lottiegen.ui.click
import org.churchpresenter.lottiegen.ui.clickDescription
import org.churchpresenter.lottiegen.ui.hasNode
import org.churchpresenter.lottiegen.ui.node
import org.churchpresenter.lottiegen.ui.settle
import org.churchpresenter.lottiegen.ui.showDark
import org.churchpresenter.lottiegen.ui.tapBelow
import org.churchpresenter.lottiegen.ui.typeLast
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ComponentsTest {

    @Test
    fun `a stepped slider snaps, a disabled one ignores the pointer`() = runDesktopComposeUiTest(600, 300) {
        var stepped by mutableStateOf(0f)
        var locked by mutableStateOf(0.5f)
        var flat by mutableStateOf(1f)
        showDark(600.dp, 300.dp) {
            Column {
                Text("stepped")
                Hosted(stepped, { stepped = it }) { v, set ->
                    LottieSlider(v, set, 0f..1f, "stepped", Modifier.width(400.dp), steps = 3)
                }
                Text("locked")
                LottieSlider(locked, { locked = it }, 0f..1f, "locked", Modifier.width(400.dp), enabled = false)
                Text("flat")
                LottieSlider(flat, { flat = it }, 1f..1f, "flat", Modifier.width(400.dp))
            }
        }
        tapBelow("stepped", 10.dp, 0.0f)
        node("stepped").performTouchInput {
            val touch = this
            touch.swipe(Offset(10f, height + 10.dp.toPx()), Offset(300.dp.toPx(), height + 10.dp.toPx()))
        }
        settle()
        assertTrue(stepped in listOf(0.25f, 0.5f, 0.75f, 1f), "snapped to $stepped")
        tapBelow("locked", 10.dp, 0.0f)
        assertEquals(0.5f, locked)
        tapBelow("flat", 10.dp, 0.5f)
        assertEquals(1f, flat)
    }

    @Test
    fun `text fields show their states, and widgets answer clicks`() = runDesktopComposeUiTest(600, 600) {
        var edits = 0
        var text by mutableStateOf("")
        showDark(600.dp, 600.dp) {
            Column {
                EditIconButton({ edits += 10 })
                LottieTextField("off", {}, label = "Disabled", enabled = false, readOnly = true)
                LottieTextField("bad", {}, label = "Broken", isError = true, singleLine = false)
                LottieTextField(
                    text, { text = it; edits++ }, singleLine = false,
                    placeholder = "type here", trailingIcon = { Text("end") },
                )
            }
        }
        assertTrue(hasNode("DISABLED") && hasNode("BROKEN") && hasNode("type here") && hasNode("end"))
        typeLast("", "typed")
        assertEquals("typed", text)
        assertFalse(hasNode("type here"))
        clickDescription("Edit")
        click("Two")
        assertEquals(111, edits)
    }
}
