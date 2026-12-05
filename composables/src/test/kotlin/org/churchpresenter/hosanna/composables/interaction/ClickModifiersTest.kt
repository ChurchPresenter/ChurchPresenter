@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.hosanna.composables.interaction

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.churchpresenter.hosanna.composables.testing.HosannaSurface

class ClickModifiersTest {

    private fun role(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun cell(tag: String) = Modifier.testTag(tag).size(20.dp)

    private val plain: Map<String, Modifier.(Boolean, Boolean, () -> Unit) -> Modifier> = mapOf(
        "row" to { on, wash, click -> rowClick(on, "open", Role.Button, null, wash, click) },
        "chip" to { on, wash, click -> chipClick(on, "open", Role.Button, null, wash, click) },
        "button" to { on, wash, click -> buttonClick(on, "open", Role.Button, null, wash, click) },
        "icon" to { on, wash, click -> iconClick(on, "open", Role.Button, null, wash, click) },
        "link" to { on, wash, click -> linkClick(on, "open", Role.Button, null, wash, click) },
        "menu" to { on, wash, click -> menuItemClick(on, "open", Role.Button, null, wash, click) },
        "switchRow" to { on, wash, click -> toggleRowClick(on, "open", Role.Button, null, wash, click) },
        "tab" to { on, wash, click -> tabClick(on, "open", Role.Button, null, wash, click) },
    )

    @Test
    fun `each click modifier presses, names its action and carries its role`() = runComposeUiTest {
        val clicks = mutableListOf<String>()
        setContent {
            HosannaSurface {
                Column {
                    plain.forEach { (name, press) ->
                        listOf(true, false).forEach { wash ->
                            Box(cell("$name-$wash").press(true, wash) { clicks += "$name-$wash" })
                        }
                    }
                }
            }
        }
        val tags = plain.keys.flatMap { listOf("$it-true", "$it-false") }
        tags.forEach { tag ->
            val node = onNodeWithTag(tag)
            node.assert(role(Role.Button))
            assertEquals("open", node.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
            node.performClick()
        }
        waitForIdle()
        assertEquals(tags, clicks)
    }

    @Test
    fun `a disabled one does nothing`() = runComposeUiTest {
        var clicks = 0
        setContent {
            HosannaSurface {
                Column { plain.forEach { (name, press) -> Box(cell(name).press(false, true) { clicks++ }) } }
            }
        }
        plain.keys.forEach { onNodeWithTag(it).assertIsNotEnabled().performClick() }
        assertEquals(0, clicks)
    }

    @Test
    fun `a toggle row and a menu toggle flip their state, washed or not`() = runComposeUiTest {
        var row by mutableStateOf(false)
        var item by mutableStateOf(false)
        setContent {
            HosannaSurface {
                Column {
                    Box(cell("row").toggleRow(row, role = Role.Switch) { row = it })
                    Box(cell("item").menuItemToggle(item, role = Role.Checkbox, wash = false) { item = it })
                }
            }
        }
        listOf("row" to Role.Switch, "item" to Role.Checkbox).forEach { (tag, expected) ->
            val node = onNodeWithTag(tag).assert(role(expected))
            node.assertIsOff().performClick()
            waitForIdle()
            node.assertIsOn()
        }
        assertTrue(row && item)
    }

    @Test
    fun `a tab says which one is chosen`() = runComposeUiTest {
        var chosen by mutableStateOf(0)
        setContent {
            HosannaSurface {
                Column {
                    Box(cell("first").tabSelect(chosen == 0, role = Role.Tab) { chosen = 0 })
                    Box(cell("second").tabSelect(chosen == 1, role = Role.Tab, wash = false) { chosen = 1 })
                }
            }
        }
        onNodeWithTag("first").assert(role(Role.Tab)).assertIsSelected()
        onNodeWithTag("second").assertIsNotSelected().performClick()
        waitForIdle()
        onNodeWithTag("second").assertIsSelected()
        onNodeWithTag("first").assertIsNotSelected().performClick()
        waitForIdle()
        assertEquals(0, chosen)
    }

    @Test
    fun `a press reaches the interaction source a caller draws from`() = runComposeUiTest {
        val source = MutableInteractionSource()
        val seen = mutableListOf<Interaction>()
        CoroutineScope(Dispatchers.Unconfined).launch { source.interactions.collect { seen += it } }
        setContent {
            HosannaSurface { Box(cell("own").rowClick(interactionSource = source, wash = false) {}) }
        }
        onNodeWithTag("own").performClick()
        waitForIdle()
        assertTrue(seen.any { it is PressInteraction.Press })
    }
}
