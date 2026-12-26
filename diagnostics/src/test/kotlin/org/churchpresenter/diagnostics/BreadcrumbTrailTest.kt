package org.churchpresenter.diagnostics

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BreadcrumbTrailTest {
    private val root: File = Files.createTempDirectory("breadcrumb-trail").toFile()
    private val file = File(root, "nested/breadcrumbs.trail")

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun `the next run takes the newest breadcrumbs, once`() {
        val trail = BreadcrumbTrail(file)
        repeat(BreadcrumbTrail.KEPT + 2) { trail.add("action $it") }
        trail.await()

        val next = BreadcrumbTrail(file)
        val lines = next.takePrevious().lines()

        assertEquals(BreadcrumbTrail.KEPT, lines.size)
        assertTrue(lines.first().endsWith("action 2"), lines.first())
        assertTrue(lines.last().endsWith("action ${BreadcrumbTrail.KEPT + 1}"), lines.last())
        assertEquals("", next.takePrevious())
    }

    @Test
    fun `a long breadcrumb is cut, and a file that cannot be written loses only the trail`() {
        val trail = BreadcrumbTrail(file)
        trail.add("x".repeat(BreadcrumbTrail.MOST_CHARS * 2))
        trail.await()
        assertEquals(BreadcrumbTrail.MOST_CHARS, file.readText().count { it == 'x' })

        val blocked = BreadcrumbTrail(File(file, "under-a-file"))
        blocked.add("action")
        blocked.await()
        assertEquals("", blocked.takePrevious())
    }
}
