package org.churchpresenter.app.churchpresenter

import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What [WindowsArchiveTrust] and the archive's wiring do on any machine: the tool that closes a folder to
 * other users is a parameter (here the JVM itself, which succeeds or fails on demand), and what needs real
 * Windows access rules is in [ArchiveTrustTest].
 */
class ArchiveTrustAnywhereTest {
    private lateinit var root: File
    private val me = "S-1-5-21-1-2-3-1001"
    private val isWindows = System.getProperty("os.name", "").startsWith("Windows")
    private val java = File(System.getProperty("java.home"), "bin/java${if (isWindows) ".exe" else ""}").path

    @BeforeTest
    fun setUp() {
        root = createTempDirectory("archive-trust-anywhere").toRealPath().toFile()
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `the account is a security identifier where Windows says, and unknown where it does not`() {
        val sid = currentUserSid()

        assertTrue(sid == null || sid.startsWith("S-1-"), "$sid")
    }

    @Test
    fun `a folder is made when the tool that closes it to others succeeds`() {
        val folder = File(root, "a/b")

        assertTrue(WindowsArchiveTrust(me = { me }, icacls = listOf(java, "-version")).create(folder))
        assertTrue(folder.isDirectory)
    }

    @Test
    fun `a folder is not trusted as made when the tool fails, cannot start, or the account is unknown`() {
        val failing = WindowsArchiveTrust(me = { me }, icacls = listOf(java, "-Xnot-an-option"))
        assertFalse(failing.create(File(root, "failing")))

        val missing = WindowsArchiveTrust(me = { me }, icacls = listOf(File(root, "no-such-tool").path))
        assertFalse(missing.create(File(root, "missing")))

        val unknown = WindowsArchiveTrust(me = { null }, icacls = listOf(java, "-version"))
        assertFalse(unknown.create(File(root, "unknown")))
        assertFalse(File(root, "unknown").exists())
    }

    @Test
    fun `a folder that cannot be made is not made`() {
        val file = File(root, "file").apply { writeText("x") }

        assertFalse(WindowsArchiveTrust(me = { me }, icacls = listOf(java, "-version")).create(File(file, "sub")))
    }

    @Test
    fun `a folder that is not there has no problem, and one with an unknown account has`() {
        val trust = WindowsArchiveTrust(me = { null })

        assertNull(trust.problem(File(root, "absent")))
        assertEquals("current account unknown", trust.problem(root))
    }

    @Test
    fun `where Windows cannot be asked a folder's rules are unreadable, and a link is not a folder`() {
        assumeTrue(!isWindows)
        val trust = WindowsArchiveTrust(me = { me })
        val folder = File(root, "plain").apply { mkdirs() }
        assertEquals("access rules unreadable", trust.problem(folder))

        val link = File(root, "link")
        Files.createSymbolicLink(link.toPath(), folder.toPath())
        assertEquals("not a plain folder (link or junction)", trust.problem(link))
    }

    @Test
    fun `an archive with the default checks keeps a temporary file while a live process holds its lock`() {
        val folder = File(root, "ProgramData/ChurchPresenter").apply { mkdirs() }
        val user = File(root, "user").apply { mkdirs() }
        val archive = StartupArchive(
            archive = File(folder, "app-1.2.3.jsa"),
            userDir = user,
            classpath = emptyList(),
            vmVersion = "21",
            java = File(root, "java.exe"),
            classList = File(root, "app.classlist"),
        )
        val temp = File(folder, "app-1.2.3.jsa.tmp").apply { writeText("x") }
        File(folder, "app-1.2.3.lock").writeText("${ProcessHandle.current().pid()} ${System.currentTimeMillis()}\n")

        archive.cleanUp()

        assertTrue(temp.exists())
        assertEquals(ProcessHandle.current().pid(), archive.dumpPid())
        assertEquals("startup-archive.log", archive.log.name)
    }

    @Test
    fun `the runner without a say-so reports a Store package itself and starts nothing`() {
        val named = listOf("-XX:SharedArchiveFile=/ProgramData/ChurchPresenter/app-1.2.3.jsa")

        assertFalse(StartupArchiveRunner.shouldRun(named, "Windows 11", storeInstalled = true))
    }

    @Test
    fun `the runner tells when a process it was given ends`() {
        val sleeper = if (isWindows) listOf("cmd.exe", "/c", "ping -n 2 127.0.0.1 >nul") else listOf("sleep", "0.5")
        val process = ProcessBuilder(sleeper).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
        val ended = CountDownLatch(1)

        StartupArchiveRunner.onProcessEnd(process.pid()) { ended.countDown() }

        assertTrue(ended.await(30, TimeUnit.SECONDS))
    }

    @Test
    fun `the runner builds the archive over this running app, and a lock that is a folder is no lock to take`() {
        val folder = File(root, "ProgramData/ChurchPresenter").apply { mkdirs() }
        val built = StartupArchiveRunner.archiveFor(File(folder, "app-1.2.3.jsa"))
        assertEquals("startup-archive-1.2.3.cmd", built.script.name)

        val subject = StartupArchive(
            archive = File(folder, "app-1.2.3.jsa"),
            userDir = File(root, "user"),
            classpath = emptyList(),
            vmVersion = "21",
            java = File(root, "java.exe").apply { writeText("x") },
            classList = File(root, "app.classlist").apply { writeText("x") },
            trust = object : ArchiveTrust {
                override fun problem(folder: File): String? = null
                override fun create(folder: File): Boolean = true
            },
        )
        File(folder, "app-1.2.3.lock").mkdirs()

        assertEquals(DumpOutcome.Skipped(DumpSkip.LOCK_TAKEN), subject.start { error("must not launch") })
    }

    @Test
    fun `only the access-allowed entries count, and a kind not read further counts as open`() {
        val entries = allowEntriesOf(
            listOf(
                RawAce(type = 0, sid = "S-1-1-0", mask = 0x2, flags = 0),
                RawAce(type = 0, sid = "S-1-1-0", mask = 0x2, flags = 0x08),
                RawAce(type = 4, sid = null, mask = 0, flags = 0),
                RawAce(type = 1, sid = "S-1-1-0", mask = 0x2, flags = 0),
                RawAce(type = 0, sid = null, mask = 0x2, flags = 0),
            ),
        )

        assertEquals(
            listOf(
                AllowEntry("S-1-1-0", 0x2, inheritOnly = false),
                AllowEntry("S-1-1-0", 0x2, inheritOnly = true),
                AllowEntry("an unreadable entry", 0x10000000, inheritOnly = false),
            ),
            entries,
        )
    }

    @Test
    fun `the folder and what is in it are trusted only when each is owned and closed as the rule asks`() {
        val folder = File(root, "startup").apply { mkdirs() }
        val inner = File(folder, "app-1.2.3.stamp").apply { writeText("x") }
        val closed = listOf(AllowEntry(me, 0x1f01ff, inheritOnly = false))
        var made: (File) -> FileRules = { FileRules(me, closed) }
        val trust = WindowsArchiveTrust(me = { me }, rules = { made(it) })

        assertNull(trust.problem(folder))

        made = { file -> if (file == inner) FileRules("S-1-5-21-9", closed) else FileRules(me, closed) }
        assertEquals("app-1.2.3.stamp: owned by S-1-5-21-9", trust.problem(folder))

        made = { file -> if (file == folder) FileRules(me, null) else FileRules(me, closed) }
        assertEquals("startup: open to everyone (no access list)", trust.problem(folder))

        made = { FileRules(me, listOf(AllowEntry(Sids.USERS, 0x2, inheritOnly = false))) }
        assertEquals("startup: ${Sids.USERS} may write", trust.problem(folder))
    }
}
