@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.schedule

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.churchpresenter.sharedui.filechooser.FileChooser
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ScheduleAddFilesTest {

    private val chooser = mockk<FileChooser>()
    private lateinit var folder: File

    @BeforeTest
    fun setUp() {
        folder = Files.createTempDirectory("cp-schedule-add-files").toFile()
        mockkObject(FileChooser.Companion)
        coEvery { FileChooser.platformInstance } returns chooser
    }

    @AfterTest
    fun tearDown() {
        unmockkObject(FileChooser.Companion)
        folder.deleteRecursively()
    }

    @Test
    fun `files picked with Add Files are added, what cannot be used is named, and a cancel adds nothing`() {
        val clip = File(folder, "clip.mp4").apply { writeText("x") }
        val odd = File(folder, "notes.xyz").apply { writeText("x") }
        coEvery { chooser.chooseMultiple(any(), any(), any(), any()) } returnsMany
            listOf(listOf(clip.toPath(), odd.toPath()), null)
        scheduleTab { vm, _ ->
            onNodeWithText("Add Files…").performClick()
            waitUntil(timeoutMillis = WAIT_MS) { vm.scheduleItems.size == 1 }
            waitUntil(timeoutMillis = WAIT_MS) {
                onAllNodes(hasText("notes.xyz", substring = true))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Add Files…").performClick()
            waitForIdle()
            assertEquals(1, vm.scheduleItems.size, "a cancelled pick adds nothing")
        }
    }

    private companion object {
        const val WAIT_MS = 5_000L
    }
}
