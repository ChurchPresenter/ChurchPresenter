package org.churchpresenter.diagnostics

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogRetentionTest {

    private lateinit var dir: File
    private val saved = LogRetention.days
    private val day = 24L * 60 * 60 * 1000

    @BeforeTest fun setUp() {
        dir = Files.createTempDirectory("log-retention").toFile()
    }

    @AfterTest fun tearDown() {
        LogRetention.days = saved
        dir.deleteRecursively()
    }

    private fun file(name: String, daysOld: Long = 0): File = File(dir, name).apply {
        writeText(name)
        setLastModified(System.currentTimeMillis() - daysOld * day)
    }

    private fun names() = dir.list().orEmpty().sorted()

    @Test fun `logs are kept thirty days unless told otherwise`() {
        assertEquals(30L, LogRetention.DEFAULT_DAYS)
    }

    @Test fun `the cutoff is the chosen number of days back`() {
        LogRetention.days = 90
        assertEquals(1_000 * day - 90 * day, LogRetention.cutoff(1_000 * day))
    }

    @Test fun `nothing expires when logs are kept forever`() {
        for (forever in listOf(0L, -1L)) {
            LogRetention.days = forever
            assertNull(LogRetention.cutoff())
        }
    }

    @Test fun `at the default a per-run log is left to its caller`() {
        LogRetention.days = LogRetention.DEFAULT_DAYS
        val log = file("omt.log")

        assertFalse(LogRetention.archive(log))
        assertEquals(listOf("omt.log"), names())
    }

    @Test fun `kept longer, the last run's log moves aside under its date`() {
        for (days in listOf(365L, 0L)) {
            dir.listFiles()?.forEach { it.delete() }
            LogRetention.days = days

            assertTrue(LogRetention.archive(file("omt.log")))

            val kept = names().single()
            assertTrue(Regex("omt-\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}\\.log").matches(kept), kept)
            assertEquals("omt.log", File(dir, kept).readText())
        }
    }

    @Test fun `expired copies are deleted and nothing else is`() {
        LogRetention.days = 90
        file("omt-old.log", daysOld = 100)
        file("omt-recent.log", daysOld = 40)
        file("guard-old.log", daysOld = 100)
        file("omt-old.txt", daysOld = 100)

        LogRetention.archive(File(dir, "omt.log"))

        assertEquals(listOf("guard-old.log", "omt-old.txt", "omt-recent.log"), names())
    }

    @Test fun `going back to the default still clears the copies that have expired`() {
        LogRetention.days = LogRetention.DEFAULT_DAYS
        file("omt-old.log", daysOld = 40)

        assertFalse(LogRetention.archive(File(dir, "omt.log")))
        assertEquals(emptyList(), names())
    }

    @Test fun `there is nothing to move on a first run`() {
        LogRetention.days = 365
        assertFalse(LogRetention.archive(File(dir, "omt.log")))
        assertEquals(emptyList(), names())
    }
}
