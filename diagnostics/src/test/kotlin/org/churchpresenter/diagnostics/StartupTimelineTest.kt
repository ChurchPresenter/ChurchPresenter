package org.churchpresenter.diagnostics

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StartupTimelineTest {

    private lateinit var dir: File
    private var clock = 1_000L

    private val machine = StartupMachine(
        version = "1.2.3",
        os = "Windows 11 amd64",
        java = "Test 21",
        cpus = 4,
        ramGb = 7.9,
        maxHeapMb = 2048,
        launcherMs = 850,
    )

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("startup-timeline").toFile()
        clock = 1_000L
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun recorder(threads: Map<Thread, Array<StackTraceElement>> = emptyMap()) =
        StartupTimelineRecorder(jvmStartMs = { 1_000L }, now = { clock }, threads = { threads })

    @Test
    fun `nothing is written or returned before start`() {
        val recorder = recorder()
        recorder.mark("early")
        assertNull(recorder.text())
    }

    @Test
    fun `marks made before start are kept and each later mark rewrites the file`() {
        val recorder = recorder()
        clock = 1_200L
        recorder.mark("early")
        val file = File(dir, "nested/startup-report.txt")
        recorder.start(file, machine)
        assertTrue(file.readText().contains("early"))
        clock = 4_200L
        recorder.mark("settings loaded")
        recorder.finish("drawn")
        val text = file.readText()
        assertTrue(text.contains("version: 1.2.3"))
        assertTrue(text.contains("process start to JVM start: 850 ms"))
        assertTrue(text.contains("cpus: 4, ram: 7.9 GB, max heap: 2048 MB"))
        assertTrue(text.contains("     200 |      200 | early"))
        assertTrue(text.contains("    3200 |     3000 | settings loaded"))
        assertEquals(text, recorder.text())
    }

    @Test
    fun `unknown memory and launcher time are said so`() {
        val text = report(machine.copy(ramGb = null, launcherMs = null), emptyList(), emptyList())
        assertTrue(text.contains("ram: unknown"))
        assertTrue(text.contains("process start to JVM start: unknown"))
    }

    @Test
    fun `a sample notes the main and event threads and no others`() {
        val frame = StackTraceElement("a.B", "run", "B.kt", 7)
        val threads = mapOf(
            Thread(null, null, "main") to arrayOf(frame),
            Thread(null, null, "AWT-EventQueue-0") to arrayOf(frame),
            Thread(null, null, "other") to arrayOf(frame),
        )
        val recorder = recorder(threads)
        recorder.start(File(dir, "r.txt"), machine)
        clock = 6_000L
        recorder.sample()
        val text = recorder.text().orEmpty()
        assertTrue(text.contains("at 5000 ms, main:"))
        assertTrue(text.contains("at 5000 ms, AWT-EventQueue-0:"))
        assertTrue(text.contains("a.B.run(B.kt:7)"))
        assertTrue(!text.contains("other"))
    }

    @Test
    fun `an idle event thread is not sampled and samples are capped`() {
        val idle = arrayOf(StackTraceElement("java.awt.EventQueue", "getNextEvent", "EventQueue.java", 573))
        val busy = arrayOf(StackTraceElement("a.B", "run", "B.kt", 7))
        val recorder = recorder(mapOf(Thread(null, null, "AWT-EventQueue-0") to idle))
        recorder.start(File(dir, "r.txt"), machine)
        recorder.sample()
        assertTrue(!recorder.text().orEmpty().contains("Where the app was"))
        val working = recorder(mapOf(Thread(null, null, "main") to busy))
        working.start(File(dir, "w.txt"), machine)
        repeat(100) { working.sample() }
        assertEquals(40, working.text().orEmpty().lines().count { it.startsWith("at ") })
    }

    @Test
    fun `sampling stops once the window has drawn`() {
        val frame = StackTraceElement("a.B", "run", "B.kt", 7)
        val recorder = recorder(mapOf(Thread(null, null, "main") to arrayOf(frame)))
        recorder.start(File(dir, "r.txt"), machine)
        recorder.finish("drawn")
        recorder.sample()
        assertTrue(!recorder.text().orEmpty().contains("Where the app was"))
    }

    @Test
    fun `the machine describes this JVM`() {
        val info = StartupTimeline.machine("9.9")
        assertEquals("9.9", info.version)
        assertTrue(info.cpus >= 1)
        assertTrue(info.maxHeapMb > 0)
    }
}
