package org.churchpresenter.app.churchpresenter

import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StartupArchiveTest {
    private lateinit var root: File
    private lateinit var programData: File
    private lateinit var userDir: File
    private lateinit var jar: File
    private lateinit var java: File
    private lateinit var classList: File
    private var clock = 1_000_000L
    private val alive = mutableSetOf<Long>()

    /** A trust that vouches for any folder and makes one as a plain directory, for the decisions around it. */
    private val trusting = object : ArchiveTrust {
        override fun problem(folder: File): String? = null
        override fun create(folder: File): Boolean = folder.mkdirs()
    }

    @BeforeTest
    fun setUp() {
        root = createTempDirectory("startup-archive").toFile()
        programData = File(root, "ProgramData/ChurchPresenter").apply { mkdirs() }
        userDir = File(root, "user").apply { mkdirs() }
        jar = File(root, "app/a.jar").apply {
            parentFile.mkdirs()
            writeText("jar")
        }
        java = File(root, "runtime/bin/java.exe").apply {
            parentFile.mkdirs()
            writeText("x")
        }
        classList = File(root, "app.classlist").apply { writeText("java/lang/Object") }
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun archiveFile(version: String = "26.1.2") = File(programData, "app-$version.jsa")

    private fun subject(
        version: String = "26.1.2",
        classpath: List<File> = listOf(jar),
        javaExe: File = java,
        list: File = classList,
        command: (DumpJob) -> String = ::dumpCommand,
        trust: ArchiveTrust = trusting,
    ) = StartupArchive(
        archive = archiveFile(version), userDir = userDir, classpath = classpath, vmVersion = "21.0.10+7",
        java = javaExe, classList = list, now = { clock }, isAlive = { it in alive }, command = command,
        trust = trust,
    )

    /** Makes the archive and its stamp as a finished dump leaves them. */
    private fun finishedDump(version: String = "26.1.2", classpath: List<File> = listOf(jar)) {
        archiveFile(version).writeText("archive")
        File(programData, "app-$version.stamp").writeText("${fingerprint(classpath, "21.0.10+7")}\n")
    }

    // ── the launch options ─────────────────────────────────────────────────────────────────

    @Test
    fun `the archive is the one the launcher names, when it is ours`() {
        val options = listOf("-Xmx3g", "-XX:SharedArchiveFile=/ProgramData/ChurchPresenter/app-26.19.47.jsa")

        assertEquals("app-26.19.47.jsa", namedArchive(options)?.name)
        assertEquals("26.19.47", archiveVersion(namedArchive(options)!!))
    }

    @Test
    fun `no archive is named when the option is missing or names some other file`() {
        assertNull(namedArchive(listOf("-Xmx3g")))
        assertNull(namedArchive(listOf("-XX:SharedArchiveFile=/x/other.jsa")))
        assertNull(archiveVersion(File("other.jsa")))
    }

    @Test
    fun `the dump waits out what is left of the minute`() {
        assertEquals(40_000, delayBeforeDumpMs(20_000))
        assertEquals(0, delayBeforeDumpMs(90_000))
    }

    // ── the fingerprint ────────────────────────────────────────────────────────────────────

    @Test
    fun `the fingerprint changes with a jar's size, its time, the JVM or the jar list`() {
        val base = fingerprint(listOf(jar), "21.0.10+7")
        assertEquals(base, fingerprint(listOf(jar), "21.0.10+7"))
        assertNotEquals(base, fingerprint(listOf(jar), "21.0.11+9"))
        assertNotEquals(base, fingerprint(listOf(jar, File(root, "app/b.jar")), "21.0.10+7"))

        jar.setLastModified(jar.lastModified() + 5_000)
        assertNotEquals(base, fingerprint(listOf(jar), "21.0.10+7"))
        val touched = fingerprint(listOf(jar), "21.0.10+7")
        jar.writeText("a longer jar")
        jar.setLastModified(jar.lastModified() - 5_000)
        assertNotEquals(touched, fingerprint(listOf(jar), "21.0.10+7"))
    }

    @Test
    fun `the classpath argument file quotes the entries and escapes the slashes`() {
        val text = classpathArgFile(listOf(File("C:\\A B\\a.jar"), File("C:\\A B\\b.jar")))

        assertEquals("-cp\n\"C:\\\\A B\\\\a.jar${File.pathSeparator}C:\\\\A B\\\\b.jar\"\n", text)
    }

    // ── the state ──────────────────────────────────────────────────────────────────────────

    @Test
    fun `with nothing on disk the archive is absent`() {
        assertEquals(ArchiveInspection(ArchiveState.ABSENT), subject().inspect())
        assertEquals("absent", subject().inspect().reportLine)
    }

    @Test
    fun `an archive with a matching stamp is ready, and a stamp for other jars is not`() {
        finishedDump()
        assertEquals(ArchiveState.READY, subject().inspect().state)

        jar.setLastModified(jar.lastModified() + 10_000)
        assertEquals(ArchiveState.ABSENT, subject().inspect().state)
    }

    @Test
    fun `an archive without a stamp is not ready`() {
        archiveFile().writeText("archive")

        assertEquals(ArchiveState.ABSENT, subject().inspect().state)
    }

    @Test
    fun `a live lock says building, a dead one or an old one is cleared`() {
        val lock = File(programData, "app-26.1.2.lock")
        alive += 4242
        lock.writeText("4242 $clock\n")
        assertEquals(ArchiveState.BUILDING, subject().inspect().state)

        alive.clear()
        assertEquals(ArchiveState.ABSENT, subject().inspect().state)
        assertFalse(lock.exists())

        alive += 4242
        lock.writeText("4242 ${clock - DUMP_STALE_MS - 1}\n")
        assertEquals(ArchiveState.ABSENT, subject().inspect().state)
        assertFalse(lock.exists())
    }

    @Test
    fun `a lock with no pid yet is held for two minutes and then goes stale`() {
        val lock = File(programData, "app-26.1.2.lock")
        lock.writeText("")
        lock.setLastModified(clock)
        assertEquals(ArchiveState.BUILDING, subject().inspect().state)

        clock += LOCK_NO_PID_STALE_MS + 1
        assertEquals(ArchiveState.ABSENT, subject().inspect().state)
    }

    @Test
    fun `a failed marker for these jars says failed with its reason, one for other jars does not`() {
        val marker = File(userDir, "startup-archive-26.1.2.failed")
        marker.writeText("${fingerprint(listOf(jar), "21.0.10+7")}\nexit 1\n")
        assertEquals(ArchiveInspection(ArchiveState.FAILED, "dump ended with exit 1"), subject().inspect())
        assertEquals("failed (dump ended with exit 1)", subject().inspect().reportLine)

        marker.writeText("someotherfingerprint\nexit 1\n")
        assertEquals(ArchiveState.ABSENT, subject().inspect().state)

        marker.writeText("${fingerprint(listOf(jar), "21.0.10+7")}\n")
        assertEquals("dump ended with an error", subject().inspect().detail)
    }

    @Test
    fun `a folder nothing can be written to is failed, not absent`() {
        val blocker = File(root, "blocker").apply { writeText("a file where the folder should be") }
        val archive = StartupArchive(
            archive = File(blocker, "ChurchPresenter/app-26.1.2.jsa"), userDir = userDir, classpath = listOf(jar),
            vmVersion = "21.0.10+7", java = java, classList = classList, now = { clock }, isAlive = { false },
            trust = trusting,
        )

        assertEquals(ArchiveInspection(ArchiveState.FAILED, "archive folder not writable"), archive.inspect())
        assertEquals(DumpOutcome.Skipped(DumpSkip.NOT_ABSENT), archive.start { error("must not launch") })
    }

    // ── the folder's trust ─────────────────────────────────────────────────────────────────

    /** A trust that answers [problem] and counts what it is asked to make. */
    private class ScriptedTrust(var problem: String? = null, var creates: Boolean = true) : ArchiveTrust {
        var created = 0
        override fun problem(folder: File): String? = problem
        override fun create(folder: File): Boolean {
            created++
            if (creates) folder.mkdirs()
            return creates
        }
    }

    @Test
    fun `an untrusted folder is failed, even with a ready archive in it, and nothing is dumped`() {
        finishedDump()
        val trust = ScriptedTrust(problem = "owned by S-1-5-21-1")
        val subject = subject(trust = trust)

        assertEquals(ArchiveInspection(ArchiveState.FAILED, "archive folder not trusted"), subject.inspect())
        assertEquals("failed (archive folder not trusted)", subject.inspect().reportLine)
        assertEquals(DumpOutcome.Skipped(DumpSkip.NOT_ABSENT), subject.start { error("must not launch") })
    }

    @Test
    fun `a folder that is not there is made through the trust, and the dump then starts`() {
        programData.deleteRecursively()
        val trust = ScriptedTrust()

        val outcome = subject(trust = trust).start { 5L }

        assertEquals(DumpOutcome.Started, outcome)
        assertEquals(1, trust.created)
        assertTrue(programData.isDirectory)
    }

    @Test
    fun `a folder that cannot be made, or that is untrusted once made, starts no dump`() {
        programData.deleteRecursively()
        val cannot = ScriptedTrust(creates = false)
        assertEquals(DumpOutcome.Skipped(DumpSkip.FOLDER_NOT_WRITABLE), subject(trust = cannot).start { error("no") })

        val foreign = ScriptedTrust()
        val subject = subject(trust = foreign)
        // The trust vouches for an absent folder, and finds fault only once it was made.
        val made = object : ArchiveTrust by foreign {
            override fun problem(folder: File): String? = if (folder.exists()) "writable by others" else null
        }
        assertEquals(
            DumpOutcome.Skipped(DumpSkip.FOLDER_NOT_TRUSTED),
            subject(trust = made).start { error("no") },
        )
        assertFalse(File(programData, "app-26.1.2.lock").exists())
        assertTrue(subject.inspect().state == ArchiveState.ABSENT)
    }

    @Test
    fun `the runner says why the folder stopped the dump`() {
        val env = FakeEnvironment()
        programData.deleteRecursively()

        runDump(subject(trust = ScriptedTrust(creates = false)), env)

        assertEquals("report failed (archive folder not writable)", env.events.last())
        val untrusted = FakeEnvironment()
        programData.mkdirs()
        runDump(subject(trust = ScriptedTrust(problem = "owned by S-1-5-21-1")), untrusted)

        assertEquals("report failed (archive folder not trusted)", untrusted.events.first())
        assertFalse(untrusted.events.contains("launch"))
    }

    @Test
    fun `clean-up removes what an earlier build left in the shared folder above`() {
        val shared = programData.parentFile
        listOf("app-26.1.1.jsa", "app-26.1.1.stamp", "app-26.1.1.jsa.tmp", "app-26.1.1.lock").forEach {
            File(shared, it).writeText("old")
        }
        val keep = File(shared, "app-notes.txt").apply { writeText("not ours") }

        subject().cleanUp()

        assertEquals(listOf("app-notes.txt"), shared.listFiles()!!.filter { it.isFile }.map { it.name })
        assertTrue(keep.exists())
    }

    // ── starting a dump ────────────────────────────────────────────────────────────────────

    @Test
    fun `a dump writes its files, takes the lock and records the process`() {
        var launched: File? = null
        val subject = subject()

        val outcome = subject.start { script ->
            launched = script
            777L
        }

        assertEquals(DumpOutcome.Started, outcome)
        assertEquals(subject.script, launched)
        assertTrue(subject.script.readText().contains("-Xshare:dump"))
        assertTrue(File(userDir, "startup-archive-26.1.2.args").readText().startsWith("-cp\n"))
        val expectedStamp = "${fingerprint(listOf(jar), "21.0.10+7")}\n"
        assertEquals(expectedStamp, File(userDir, "startup-archive-26.1.2.stamp").readText())
        assertEquals("777 $clock\n", File(programData, "app-26.1.2.lock").readText())
        assertEquals(777L, subject.dumpPid())
        alive += 777
        assertEquals(ArchiveState.BUILDING, subject().inspect().state)
    }

    @Test
    fun `no second dump starts while one is running`() {
        alive += 5
        File(programData, "app-26.1.2.lock").writeText("5 $clock\n")

        assertEquals(DumpOutcome.Skipped(DumpSkip.NOT_ABSENT), subject().start { error("must not launch") })
    }

    @Test
    fun `no dump starts for a ready archive`() {
        finishedDump()
        assertEquals(DumpOutcome.Skipped(DumpSkip.NOT_ABSENT), subject().start { error("must not launch") })
    }

    @Test
    fun `no dump starts without the class list or the java launcher`() {
        assertEquals(
            DumpOutcome.Skipped(DumpSkip.NO_CLASS_LIST),
            subject(list = File(root, "missing.classlist")).start { error("must not launch") },
        )
        assertEquals(
            DumpOutcome.Skipped(DumpSkip.NO_JAVA),
            subject(javaExe = File(root, "missing.exe")).start { error("must not launch") },
        )
        assertFalse(File(programData, "app-26.1.2.lock").exists())
    }

    @Test
    fun `a launch that fails or throws leaves no lock`() {
        assertEquals(DumpOutcome.Skipped(DumpSkip.LAUNCH_FAILED), subject().start { null })
        assertFalse(File(programData, "app-26.1.2.lock").exists())

        assertEquals(DumpOutcome.Skipped(DumpSkip.LAUNCH_FAILED), subject().start { error("no cmd") })
        assertFalse(File(programData, "app-26.1.2.lock").exists())
    }

    @Test
    fun `a fresh lock with no pid yet blocks a start`() {
        File(programData, "app-26.1.2.lock").writeText("")
        File(programData, "app-26.1.2.lock").setLastModified(clock)
        val racing = subject()

        assertEquals(DumpOutcome.Skipped(DumpSkip.NOT_ABSENT), racing.start { error("must not launch") })
    }

    // ── clean-up ───────────────────────────────────────────────────────────────────────────

    @Test
    fun `clean-up removes other versions' archives, stamps, locks and temporary files, even read-only ones`() {
        val old = File(programData, "app-26.1.1.jsa").apply {
            writeText("old")
            setReadOnly()
        }
        val oldStamp = File(programData, "app-26.1.1.stamp").apply { writeText("x") }
        val oldTemp = File(programData, "app-26.1.1.jsa.tmp").apply { writeText("x") }
        val oldMarker = File(userDir, "startup-archive-26.1.1.failed").apply { writeText("x") }
        val jcef = File(programData, "jcef").apply { mkdirs() }
        val other = File(programData, "app-notes.txt").apply { writeText("not ours") }
        finishedDump()

        val removed = subject().cleanUp()

        assertEquals(setOf(old.name, oldStamp.name, oldTemp.name, oldMarker.name), removed.toSet())
        assertTrue(archiveFile().exists() && File(programData, "app-26.1.2.stamp").exists())
        assertTrue(jcef.isDirectory && other.exists())
    }

    @Test
    fun `clean-up removes this version's temporary file when no dump runs, and keeps it while one does`() {
        val temp = File(programData, "app-26.1.2.jsa.tmp").apply { writeText("half") }
        val lock = File(programData, "app-26.1.2.lock").apply { writeText("9 $clock\n") }
        alive += 9

        assertTrue(subject().cleanUp().isEmpty())
        assertTrue(temp.exists())

        alive.clear()
        assertEquals(listOf("app-26.1.2.jsa.tmp"), subject().cleanUp())
        assertFalse(lock.exists())
    }

    @Test
    fun `clean-up drops a stamp whose archive is gone`() {
        File(programData, "app-26.1.2.stamp").writeText("x")

        assertEquals(listOf("app-26.1.2.stamp"), subject().cleanUp())
    }

    @Test
    fun `clean-up in a folder that is not there does nothing`() {
        val archive = StartupArchive(
            archive = File(root, "nowhere/app-26.1.2.jsa"),
            userDir = File(root, "none"),
            classpath = listOf(jar),
            vmVersion = "v",
            java = java,
            classList = classList,
            trust = trusting,
        )

        assertTrue(archive.cleanUp().isEmpty())
    }

    // ── the script, run for real ───────────────────────────────────────────────────────────

    private val isWindows = System.getProperty("os.name", "").startsWith("Windows")

    private fun runScript(fakeJava: String): Pair<Int, StartupArchive> {
        val java = File(root, "fakejava.cmd").apply { writeText(fakeJava) }
        // `call`, not `start /WAIT`: a batch file's exit code does not come back through start.
        val subject = subject(javaExe = java, command = { "call \"${java.path}\" -Xshare:dump" })
        var exit = -1
        val outcome = subject.start { script ->
            val process = ProcessBuilder("cmd.exe", "/d", "/c", script.path).redirectErrorStream(true).start()
            process.outputStream.close()
            process.inputStream.readBytes()
            exit = process.waitFor()
            process.pid()
        }
        assertEquals(DumpOutcome.Started, outcome)
        return exit to subject
    }

    @Test
    fun `a dump that succeeds leaves the archive and its stamp and no temporary file or lock`() {
        assumeTrue(isWindows)
        val (exit, subject) = runScript(
            "@echo off\r\necho dump> \"${File(programData, "app-26.1.2.jsa.tmp").path}\"\r\nexit /b 0\r\n",
        )

        assertEquals(0, exit)
        assertTrue(archiveFile().isFile)
        assertEquals(ArchiveState.READY, subject.inspect().state)
        assertFalse(File(programData, "app-26.1.2.jsa.tmp").exists())
    }

    @Test
    fun `a dump replaces a stale archive from another install, though the JVM wrote it read-only`() {
        assumeTrue(isWindows)
        archiveFile().apply {
            writeText("stale")
            setReadOnly()
        }
        File(programData, "app-26.1.2.stamp").writeText("another install\n")
        val temp = File(programData, "app-26.1.2.jsa.tmp").path
        val (exit, subject) = runScript("@echo off\r\necho fresh> \"$temp\"\r\nattrib +R \"$temp\"\r\nexit /b 0\r\n")

        assertEquals(0, exit)
        assertEquals("fresh", archiveFile().readText().trim())
        assertEquals(ArchiveState.READY, subject.inspect().state)
        assertFalse(File(programData, "app-26.1.2.jsa.tmp").exists())
    }

    @Test
    fun `a failed dump removes its read-only temporary file`() {
        assumeTrue(isWindows)
        val temp = File(programData, "app-26.1.2.jsa.tmp").path
        val (exit, _) = runScript("@echo off\r\necho half> \"$temp\"\r\nattrib +R \"$temp\"\r\nexit /b 3\r\n")

        assertEquals(1, exit)
        assertFalse(File(temp).exists())
    }

    @Test
    fun `a dump that exits non-zero leaves a failed marker and no archive, temporary file or lock`() {
        assumeTrue(isWindows)
        val (exit, subject) = runScript("@echo off\r\nexit /b 3\r\n")

        assertEquals(1, exit)
        assertFalse(archiveFile().exists())
        assertEquals(ArchiveInspection(ArchiveState.FAILED, "dump ended with exit 3"), subject.inspect())
        assertFalse(File(programData, "app-26.1.2.lock").exists())
        assertFalse(File(programData, "app-26.1.2.stamp").exists())
    }

    @Test
    fun `a dump that exits zero but wrote nothing is a failure too`() {
        assumeTrue(isWindows)
        val (exit, subject) = runScript("@echo off\r\nexit /b 0\r\n")

        assertEquals(1, exit)
        assertEquals(ArchiveInspection(ArchiveState.FAILED, "dump ended with exit no-file"), subject.inspect())
    }

    @Test
    fun `the script's paths carry percent signs and spaces through`() {
        val job = DumpJob(
            java = File("C:\\Program Files\\100%\\java.exe"), classList = File("C:\\a b\\app.classlist"),
            argFile = File("C:\\u\\a.args"), temp = File("C:\\p\\t.tmp"), archive = File("C:\\p\\a.jsa"),
            stamp = File("C:\\p\\a.stamp"), stampSource = File("C:\\u\\s"), lock = File("C:\\p\\l"),
            failedMarker = File("C:\\u\\f"), fingerprint = "abc",
        )

        val script = dumpScript(job)

        assertTrue(script.contains("\"C:\\Program Files\\100%%\\java.exe\""))
        assertTrue(script.contains("/BELOWNORMAL"))
        assertTrue(script.contains("-XX:SharedArchiveFile=\"C:\\p\\t.tmp\""))
        assertTrue(script.contains("\"@C:\\u\\a.args\""))
        assertTrue(script.endsWith("\r\n"))
    }

    // ── the runner ─────────────────────────────────────────────────────────────────────────

    private class FakeEnvironment(var uptime: Long = 5_000, var pid: Long? = 31) : DumpEnvironment {
        val events = mutableListOf<String>()
        var ended: (() -> Unit)? = null

        override fun awaitFirstFrame() { events += "frame" }
        override fun pause(ms: Long) { events += "pause $ms" }
        override fun uptimeMs() = uptime
        override fun launch(script: File): Long? {
            events += "launch"
            return pid
        }
        override fun report(inspection: ArchiveInspection) { events += "report ${inspection.reportLine}" }
        override fun onProcessEnd(pid: Long, then: () -> Unit) {
            events += "watch $pid"
            ended = then
        }
    }

    @Test
    fun `the runner reports, waits for the frame and the minute, starts the dump and reports again when it ends`() {
        val env = FakeEnvironment()
        val subject = subject()
        alive += 31

        runDump(subject, env)

        assertEquals(
            listOf("report absent", "frame", "pause 55000", "launch", "report building", "watch 31"),
            env.events,
        )
        alive += 31
        finishedDump()
        File(programData, "app-26.1.2.lock").delete()
        env.ended!!.invoke()
        assertEquals("report ready", env.events.last())
    }

    @Test
    fun `the runner starts nothing for a ready archive and says so`() {
        finishedDump()
        val env = FakeEnvironment()

        runDump(subject(), env)

        assertEquals(listOf("report ready", "frame", "pause 55000"), env.events)
    }

    @Test
    fun `the runner copes with a launch that did not start`() {
        val env = FakeEnvironment(pid = null)

        runDump(subject(), env)

        assertFalse(env.events.contains("watch 31"))
        assertTrue(env.events.contains("launch"))
    }

    @Test
    fun `the runner cleans up what other versions left`() {
        File(programData, "app-26.1.1.jsa").writeText("old")

        runDump(subject(), FakeEnvironment())

        assertFalse(File(programData, "app-26.1.1.jsa").exists())
    }

    @Test
    fun `the runner is idle off Windows, without a named archive, and in a Store package`() {
        val named = listOf("-XX:SharedArchiveFile=/ProgramData/ChurchPresenter/app-26.1.2.jsa")
        val facts = mutableListOf<String>()

        assertFalse(StartupArchiveRunner.shouldRun(named, "Linux", storeInstalled = false, say = { facts += it }))
        val none = emptyList<String>()
        assertFalse(StartupArchiveRunner.shouldRun(none, "Windows 11", storeInstalled = false, say = { facts += it }))
        assertTrue(facts.isEmpty())

        assertFalse(StartupArchiveRunner.shouldRun(named, "Windows 11", storeInstalled = true, say = { facts += it }))
        assertEquals(listOf("absent (Microsoft Store package: not built)"), facts)

        assertTrue(StartupArchiveRunner.shouldRun(named, "Windows 11", storeInstalled = false, say = { facts += it }))
        assertEquals(1, facts.size)
    }

    // ── the wiring ─────────────────────────────────────────────────────────────────────────

    @Test
    fun `the wiring answers from the JVM and the latch, and begin does nothing without a named archive`() {
        StartupArchiveRunner.begin()
        StartupArchiveRunner.firstFrameDrawn()
        StartupArchiveRunner.awaitFirstFrame()
        runBlocking { StartupArchiveRunner.awaitFirstFrameDrawn() }
        StartupArchiveRunner.pause(0)
        StartupArchiveRunner.report(ArchiveInspection(ArchiveState.ABSENT))
        StartupArchiveRunner.onProcessEnd(Long.MAX_VALUE) { error("no such process") }

        assertTrue(StartupArchiveRunner.uptimeMs() >= 0)
    }

    @Test
    fun `the wiring starts a script and hands back its process id, and tells when it ends`() {
        assumeTrue(isWindows)
        val script = File(userDir, "run.cmd").apply { writeText("@exit /b 0\r\n") }

        val pid = StartupArchiveRunner.launch(script)

        assertTrue(pid != null && pid > 0)
        val ended = CountDownLatch(1)
        StartupArchiveRunner.onProcessEnd(pid) { ended.countDown() }
        ProcessHandle.of(pid).ifPresent { it.onExit().join() }
        assertTrue(ended.await(30, TimeUnit.SECONDS))
    }
}
