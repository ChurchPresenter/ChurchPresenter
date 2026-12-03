package org.churchpresenter.diagnostics

import java.io.File
import java.nio.file.Files
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StartupTimelineTest {

    private lateinit var dir: File
    private var clock = 1_000L
    private var cpu: Long? = 0L
    private var classes: Int? = 0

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
        cpu = 0L
        classes = 0
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun recorder(threads: Map<Thread, Array<StackTraceElement>> = emptyMap(), jvmStart: Long = 1_000L) =
        StartupTimelineRecorder(
            jvmStartMs = { jvmStart },
            now = { clock },
            threads = { threads },
            cpuMs = { cpu },
            classCount = { classes },
            zone = ZoneOffset.UTC,
        )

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
        assertTrue(text.contains("     200 |      200 |        0 |        0 | early"))
        assertTrue(text.contains("    3200 |     3000 |        0 |        0 | settings loaded"))
        assertTrue(text.contains("launch started: 1970-01-01T00:00:01Z"))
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

    @Test
    fun `each mark says the cpu time since the previous mark and the classes loaded so far`() {
        val recorder = recorder()
        recorder.start(File(dir, "r.txt"), machine)
        clock = 2_000L
        cpu = 900L
        classes = 1_500
        recorder.mark("one")
        clock = 5_000L
        cpu = 1_000L
        classes = 4_200
        recorder.mark("two")
        val text = recorder.text().orEmpty()
        assertTrue(text.contains("cpu ms since previous | classes loaded"))
        assertTrue(text.contains("    1000 |     1000 |      900 |     1500 | one"))
        assertTrue(text.contains("    4000 |     3000 |      100 |     4200 | two"))
    }

    @Test
    fun `a mark with no cpu or class count is shown with a dash`() {
        val recorder = recorder()
        recorder.start(File(dir, "r.txt"), machine)
        cpu = null
        classes = null
        recorder.mark("unreadable")
        assertTrue(recorder.text().orEmpty().contains("|        - |        - | unreadable"))
    }

    @Test
    fun `facts are printed in the header and a later value replaces an earlier one`() {
        val recorder = recorder()
        recorder.fact("graphics card", "Test GPU (NVIDIA)")
        recorder.start(File(dir, "r.txt"), machine)
        recorder.fact("render api", "SOFTWARE_FAST")
        recorder.fact("render api", "DIRECT3D")
        val text = recorder.text().orEmpty()
        assertTrue(text.contains("graphics card: Test GPU (NVIDIA)"))
        assertTrue(text.contains("render api: DIRECT3D"))
        assertFalse(text.contains("SOFTWARE_FAST"))
        assertTrue(text.indexOf("graphics card") < text.indexOf("ms since JVM start"))
    }

    @Test
    fun `the header says whether an archive was named, found, and whether sharing is on`() {
        val used = machine.copy(archive = ArchiveStatus("~/app/app.jsa", 115_000_000L, true), jvmOptions = "-Xmx1g")
        val text = report(used, emptyList(), emptyList())
        assertTrue(text.contains("class sharing archive: ~/app/app.jsa (present, 109.7 MB)"))
        assertTrue(text.contains("class sharing active: yes"))
        assertTrue(text.contains("jvm options: -Xmx1g"))
        val missing = report(machine.copy(archive = ArchiveStatus("x.jsa", null, false)), emptyList(), emptyList())
        assertTrue(missing.contains("class sharing archive: x.jsa (named, file not found)"))
        assertTrue(missing.contains("class sharing active: no"))
        val none = report(machine.copy(archive = ArchiveStatus(null, null, null)), emptyList(), emptyList())
        assertTrue(none.contains("class sharing archive: none named"))
        assertTrue(none.contains("class sharing active: unknown"))
        assertFalse(report(machine, emptyList(), emptyList()).contains("class sharing"))
    }

    @Test
    fun `a named archive that is missing or not mapped is not in use`() {
        assertTrue(ArchiveStatus("a", null, true).notMapped)
        assertTrue(ArchiveStatus("a", 10L, false).notMapped)
        assertFalse(ArchiveStatus("a", 10L, true).notMapped)
        assertFalse(ArchiveStatus("a", 10L, null).notMapped)
        assertFalse(ArchiveStatus(null, null, false).notMapped)
    }

    @Test
    fun `the archive is read from the launch options and a path under home is shown as a tilde`() {
        val home = "/Users/Pat"
        val options = listOf("-Xmx1g", "-XX:SharedArchiveFile=/Users/Pat/app/app.jsa", "-Dx=1")
        val status = archiveStatus(options, home, true) { if (it.endsWith("app.jsa")) 42L else null }
        assertEquals(ArchiveStatus("~/app/app.jsa", 42L, true), status)
        assertEquals(ArchiveStatus(null, null, false), archiveStatus(listOf("-Xmx1g"), home, false) { 1L })
        assertEquals("~/docs and ~\\docs", redactHome("c:/users/pat/docs and C:\\Users\\Pat\\docs", "C:\\Users\\Pat"))
        assertEquals("unchanged", redactHome("unchanged", ""))
    }

    @Test
    fun `only a named archive that is not in use is warned about`() {
        val said = mutableListOf<String>()
        StartupTimeline.warnIfNotMapped(ArchiveStatus("a", null, true)) { said += it }
        StartupTimeline.warnIfNotMapped(ArchiveStatus("a", 1L, false)) { said += it }
        StartupTimeline.warnIfNotMapped(ArchiveStatus("a", 1L, true)) { said += it }
        StartupTimeline.warnIfNotMapped(ArchiveStatus(null, null, false)) { said += it }
        StartupTimeline.warnIfNotMapped(null) { said += it }
        assertEquals(2, said.size)
        StartupTimeline.warnIfNotMapped(ArchiveStatus("a", null, true))
    }

    @Test
    fun `the machine names its launch options and class sharing`() {
        val info = StartupTimeline.machine("9.9")
        assertNotNull(info.archive)
        assertTrue(report(info, emptyList(), emptyList()).contains("class sharing active: "))
    }

    private fun launch(started: Long, name: String, file: File): StartupTimelineRecorder {
        val recorder = recorder(jvmStart = started)
        recorder.start(file, machine)
        clock = started + 100
        recorder.mark(name)
        return recorder
    }

    @Test
    fun `the file keeps the last three launches, newest first, each with its start time`() {
        val file = File(dir, "r.txt")
        launch(1_000L, "first", file)
        launch(2_000L, "second", file)
        launch(3_000L, "third", file)
        val text = file.readText()
        assertEquals(2, text.lines().count { it == LAUNCH_SEPARATOR })
        assertEquals(3, text.lines().count { it.startsWith("launch started: ") })
        assertTrue(text.indexOf("third") < text.indexOf("second") && text.indexOf("second") < text.indexOf("first"))
        assertTrue(text.contains("launch started: 1970-01-01T00:00:03Z"))
        launch(4_000L, "fourth", file)
        val after = file.readText()
        assertFalse(after.contains("first"))
        assertTrue(after.indexOf("fourth") < after.indexOf("third") && after.indexOf("third") < after.indexOf("second"))
        assertEquals(2, after.lines().count { it == LAUNCH_SEPARATOR })
    }

    @Test
    fun `a file in an older format or unreadable is replaced, not carried`() {
        val file = File(dir, "r.txt")
        file.writeText("ChurchPresenter startup report\nversion: 0.1\nold launch with no start time\n")
        launch(1_000L, "now", file)
        assertFalse(file.readText().contains("old launch"))
        assertFalse(file.readText().contains(LAUNCH_SEPARATOR))
        val folder = File(dir, "a-folder")
        assertTrue(folder.mkdirs())
        launch(2_000L, "unwritable target", folder)
        val garbage = File(dir, "g.txt")
        garbage.writeBytes(byteArrayOf(0, -1, -2, 10, 13))
        launch(3_000L, "after garbage", garbage)
        assertTrue(garbage.readText().contains("after garbage"))
    }

    @Test
    fun `a launch that cannot write its file does not throw`() {
        val blocked = File(dir, "blocker").apply { writeText("a file where a folder is needed") }
        val recorder = recorder()
        recorder.start(File(blocked, "inside/r.txt"), machine)
        recorder.mark("still fine")
        recorder.fact("x", "y")
        recorder.finish("done")
        assertTrue(recorder.text().orEmpty().contains("still fine"))
    }

    @Test
    fun `a recorder with no fakes reads the real cpu time and class count`() {
        val recorder = StartupTimelineRecorder()
        recorder.start(File(dir, "r.txt"), machine)
        recorder.mark("real")
        val row = recorder.text().orEmpty().lines().single { it.endsWith("| real") }
        val columns = row.split("|").map { it.trim() }
        assertTrue(columns[2].toLong() >= 0, row)
        assertTrue(columns[3].toInt() > 0, row)
    }

    @Test
    fun `the sampler notes a busy thread on its own and stops once the window has drawn`() {
        val frame = StackTraceElement("a.B", "run", "B.kt", 7)
        val recorder = StartupTimelineRecorder(
            jvmStartMs = { 0L },
            now = { clock },
            threads = { mapOf(Thread(null, null, "main") to arrayOf(frame)) },
            sampleEveryMs = 1L,
        )
        recorder.start(File(dir, "r.txt"), machine)
        recorder.startSampling()
        val deadline = System.nanoTime() + 20_000_000_000L
        while (!recorder.text().orEmpty().contains("Where the app was") && System.nanoTime() < deadline) {
            Thread.yield()
        }
        recorder.finish("drawn")
        assertTrue(recorder.text().orEmpty().contains("a.B.run(B.kt:7)"))
    }

    @Test
    fun `the launch timeline writes marks, facts and the finish to the file it was started with`() {
        val file = File(dir, "timeline.txt")
        StartupTimeline.start(file, "7.7")
        StartupTimeline.mark("object mark")
        StartupTimeline.fact("object fact", "object value")
        StartupTimeline.finish()
        val text = file.readText()
        assertTrue(text.contains("version: 7.7"))
        assertTrue(text.contains("object mark"))
        assertTrue(text.contains("object fact: object value"))
        assertTrue(text.contains("main window drew its first frame"))
    }

    @Test
    fun `class sharing is read from what the JVM says about its archives`() {
        assertEquals(true, classSharingIn("a\nCDS archive(s) mapped at: [0x1-0x2-0x2), size 5\nCDS: on\n"))
        assertEquals(false, classSharingIn("a\nCDS archive(s) not mapped\nCDS: off\n"))
        assertEquals(true, classSharingIn("CDS: on"))
        assertEquals(false, classSharingIn("CDS: off"))
        assertNull(classSharingIn("nothing about it"))
        assertNotNull(classSharingActive())
    }

    @Test
    fun `the answer about class sharing is added to the header when it arrives`() {
        val recorder = recorder()
        recorder.start(File(dir, "r.txt"), machine.copy(archive = ArchiveStatus("x.jsa", 5L, null)))
        assertTrue(recorder.text().orEmpty().contains("class sharing active: unknown"))
        assertEquals(true, recorder.sharingKnown(false)?.notMapped)
        assertTrue(recorder.text().orEmpty().contains("class sharing active: no"))
        assertEquals(false, recorder.sharingKnown(true)?.notMapped)
        assertNull(recorder().sharingKnown(true))
    }
}
