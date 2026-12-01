@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.macros

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.churchpresenter.settings.Macro
import org.churchpresenter.settings.macrosFromJson
import org.churchpresenter.settings.macrosToJson
import org.churchpresenter.sharedui.filechooser.FileChooser
import org.churchpresenter.sharedui.utils.ShortcutMap
import org.churchpresenter.showcontrol.Action
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.io.path.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Import and Export, through a chooser that answers with a file instead of opening a window. */
class MacroBuilderFileTest {

    private val dir: File = Files.createTempDirectory("cp-macros-file").toFile()

    @AfterTest
    fun cleanUp() {
        dir.deleteRecursively()
    }

    private class AnsweringChooser(private val answer: File?) : FileChooser() {
        var asked = 0
            private set

        override suspend fun chooseImpl(
            path: Path,
            filters: List<FileNameExtensionFilter>,
            title: String,
            selectDirectory: Boolean,
            multiple: Boolean,
        ): List<Path>? = answer?.let { listOf(Path(it.absolutePath)) }.also { asked++ }

        override suspend fun saveImpl(
            location: Path,
            suggestedName: String,
            filters: List<FileNameExtensionFilter>,
            title: String,
        ): Path? = answer?.let { Path(it.absolutePath) }.also { asked++ }
    }

    private val walkIn = Macro("m1", "Walk in", listOf(Action.ClearAll))

    private fun builder(chooser: FileChooser, block: ComposeUiTest.(MacroBuilderModel) -> Unit) =
        runDesktopComposeUiTest(WIDTH, HEIGHT) {
            val model = MacroBuilderModel(listOf(walkIn), startNew = false)
            setContent {
                MaterialTheme {
                    Box(Modifier.fillMaxSize()) {
                        MacroBuilderContent(
                            model,
                            MacroBuilderContext(emptyList(), ShortcutMap.DEFAULT, "", null) {},
                            onSave = {},
                            onDismiss = {},
                            fileChooser = chooser,
                        )
                    }
                }
            }
            block(model)
        }

    @Test
    fun `importing a macros file adds its macros, each with an id of its own`() {
        val file = File(dir, "in.macros").apply {
            writeText(macrosToJson(listOf(Macro("m1", "Benediction", listOf(Action.NextItem)))))
        }
        builder(AnsweringChooser(file)) { model ->
            onNodeWithText("Import").performClick()
            // The import adds and then selects on the builder's own thread: wait for both.
            waitUntil { model.drafts.size == 2 && model.selectedId == model.drafts.last().id }
            assertEquals(listOf("Walk in", "Benediction"), model.drafts.map { it.name })
            assertEquals(2, model.drafts.map { it.id }.toSet().size)
            assertEquals(model.drafts.last().id, model.selectedId)
        }
    }

    @Test
    fun `a file that is not macros says so, and nothing is added`() {
        val file = File(dir, "bad.macros").apply { writeText("not macros") }
        builder(AnsweringChooser(file)) { model ->
            onNodeWithText("Import").performClick()
            waitUntil { onAllNodes(hasText("Those macros could not be read.")).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(1, model.drafts.size)
        }
    }

    @Test
    fun `a file that cannot be read says so too`() {
        builder(AnsweringChooser(File(dir, "gone.macros"))) { model ->
            onNodeWithText("Import").performClick()
            waitUntil { onAllNodes(hasText("Those macros could not be read.")).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(1, model.drafts.size)
        }
    }

    @Test
    fun `cancelling the chooser leaves the macros as they are, and writes nothing`() {
        val chooser = AnsweringChooser(null)
        builder(chooser) { model ->
            onNodeWithText("Import").performClick()
            onNodeWithText("Export").performClick()
            waitUntil { chooser.asked == 2 }
            assertEquals(1, model.drafts.size)
            assertEquals(emptyList(), dir.listFiles().orEmpty().toList())
        }
    }

    @Test
    fun `exporting writes the macros as they would be saved, and reads back the same`() {
        val file = File(dir, "out.macros")
        builder(AnsweringChooser(file)) { model ->
            onNodeWithText("Export").performClick()
            waitUntil { file.isFile && file.length() > 0 }
            assertEquals(model.saved(), macrosFromJson(file.readText()))
        }
    }

    private companion object {
        const val WIDTH = 1280
        const val HEIGHT = 820
    }
}
