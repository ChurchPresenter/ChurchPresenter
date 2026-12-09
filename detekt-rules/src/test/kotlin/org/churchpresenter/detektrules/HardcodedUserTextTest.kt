package org.churchpresenter.detektrules

import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HardcodedUserTextTest {

    private fun messages(code: String) = HardcodedUserText().lint(code.trimIndent()).map { it.message }

    @Test
    fun `a literal handed to Text is reported`() {
        val found = messages(
            """
            fun a() {
                Text("Save")
                Text(text = "Cancel", color = c)
                OutlinedText("Verse", modifier = m)
            }
            """,
        )
        assertEquals(3, found.size, found.toString())
        assertTrue(found.any { "\"Save\"" in it })
    }

    @Test
    fun `a spoken or hint literal is reported on any call`() {
        val found = messages(
            """
            fun a() {
                IconButton(icon = i, contentDescription = "Compare", onClick = {})
                Field(placeholder = "Search", supportingText = "Required", tooltip = "Hint")
            }
            """,
        )
        assertEquals(4, found.size, found.toString())
    }

    @Test
    fun `a string resource, a template, a symbol and a number are not reported`() {
        val found = messages(
            """
            fun a() {
                Text(stringResource(Res.string.save))
                Text("Hello ${'$'}name")
                Text("×")
                Text("1:1")
                Text("%")
                IconButton(contentDescription = null, onClick = {})
            }
            """,
        )
        assertEquals(0, found.size, found.toString())
    }

    @Test
    fun `a literal in an argument that is not shown is not reported`() {
        val found = messages(
            """
            fun a() {
                Log.info("Loading songs")
                Row(modifier = m, key = "songs list")
                Other("Save")
                send(Frame.Text("pong"))
            }
            """,
        )
        assertEquals(0, found.size, found.toString())
    }
}
