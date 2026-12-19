package org.churchpresenter.app.churchpresenter

import org.junit.Assume.assumeTrue
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Who the startup archive's folder may be trusted to. The rule itself ([accessProblem]) runs anywhere; the
 * rest runs against real Windows access rules, set with icacls on folders made here, and is skipped elsewhere.
 */
class ArchiveTrustTest {
    private val me = "S-1-5-21-1-2-3-1001"
    private val trusted = setOf(me, Sids.SYSTEM, Sids.ADMINISTRATORS)

    private fun entry(sid: String, mask: Int, inheritOnly: Boolean = false) = AllowEntry(sid, mask, inheritOnly)

    // ── the rule ───────────────────────────────────────────────────────────────────────────

    @Test
    fun `an object owned by a trusted account that only trusted accounts can change is fine`() {
        val entries = listOf(entry(me, 0x1f01ff), entry(Sids.SYSTEM, 0x1f01ff), entry(Sids.USERS, 0x1200a9))

        assertNull(accessProblem(me, entries, trusted))
        assertNull(accessProblem(Sids.ADMINISTRATORS, entries, trusted))
        assertNull(accessProblem(Sids.SYSTEM, entries, trusted))
    }

    @Test
    fun `another owner, or no owner, is a problem`() {
        assertEquals("owned by S-1-5-21-9", accessProblem("S-1-5-21-9", emptyList(), trusted))
        assertEquals("owned by an unknown account", accessProblem(null, emptyList(), trusted))
    }

    @Test
    fun `no access list at all is a problem, as it lets everyone in`() {
        assertEquals("open to everyone (no access list)", accessProblem(me, null, trusted))
    }

    @Test
    fun `any right to add, delete or re-own for someone else is a problem, and reading is not`() {
        val rights = listOf(0x2, 0x4, 0x40, 0x10000, 0x40000, 0x80000, 0x10000000, 0x40000000)
        rights.forEach { mask ->
            assertEquals(
                "${Sids.USERS} may write",
                accessProblem(me, listOf(entry(Sids.USERS, mask or 0x1)), trusted),
                "mask 0x${mask.toString(16)}",
            )
        }
        assertNull(accessProblem(me, listOf(entry("S-1-1-0", 0x1200a9)), trusted))
    }

    @Test
    fun `an entry that only reaches what is made inside is no problem for the folder itself`() {
        assertNull(accessProblem(me, listOf(entry("S-1-3-0", 0x10000000, inheritOnly = true)), trusted))
    }

    // ── real access rules ──────────────────────────────────────────────────────────────────

    private val isWindows = System.getProperty("os.name", "").startsWith("Windows")
    private lateinit var root: File
    private val subject = WindowsArchiveTrust()

    @BeforeTest
    fun setUp() {
        root = createTempDirectory("archive-trust").toFile()
    }

    @AfterTest
    fun tearDown() {
        if (!::root.isInitialized) return
        // A test may have left rules that stop even its owner deleting; take them back first.
        if (isWindows) icacls(root.path, "/reset", "/T", "/C", "/Q")
        root.deleteRecursively()
    }

    /** Runs icacls on [args], returns its exit code. */
    private fun icacls(vararg args: String): Int {
        val exe = File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32/icacls.exe").path
        val process = ProcessBuilder(listOf(exe) + args).redirectErrorStream(true).start()
        process.outputStream.close()
        process.inputStream.readBytes()
        return if (process.waitFor(30, TimeUnit.SECONDS)) process.exitValue() else -1
    }

    private fun newFolder(): File = File(root, "startup")

    @Test
    fun `a folder the app makes is trusted, takes its own files, and is closed to other users`() {
        assumeTrue(isWindows)
        val folder = newFolder()

        assertTrue(subject.create(folder))

        assertNull(subject.problem(folder))
        File(folder, "app-1.jsa").writeText("archive")
        assertNull(subject.problem(folder))
        // Users may read and run what is in it, and may not add, delete or re-own anything.
        val rules = ProcessBuilder(
            File(System.getenv("SystemRoot"), "System32/icacls.exe").path,
            folder.path,
        ).redirectErrorStream(true).start().inputStream.bufferedReader().readText()
        assertTrue(rules.contains("(OI)(CI)(RX)"), rules)
        assertTrue(rules.lines().none { it.contains("BUILTIN\\Users") && it.contains("(M)") }, rules)
    }

    @Test
    fun `a folder that is not there has nothing to distrust`() {
        assumeTrue(isWindows)

        assertNull(subject.problem(newFolder()))
    }

    @Test
    fun `a folder this user made is untrusted once Users or Everyone may write in it`() {
        assumeTrue(isWindows)
        val folder = newFolder()
        assertTrue(subject.create(folder))

        assertEquals(0, icacls(folder.path, "/grant", "*S-1-5-32-545:(OI)(CI)M"))
        assertNotNull(subject.problem(folder))
        assertTrue(subject.problem(folder)!!.contains(Sids.USERS))

        assertEquals(0, icacls(folder.path, "/remove:g", "*S-1-5-32-545"))
        assertEquals(0, icacls(folder.path, "/grant", "*S-1-1-0:(OI)(CI)W"))
        assertTrue(subject.problem(folder)!!.contains("S-1-1-0"))
    }

    @Test
    fun `a folder that lets Users only create files is untrusted, since a file could be planted`() {
        assumeTrue(isWindows)
        val folder = newFolder()
        assertTrue(subject.create(folder))

        assertEquals(0, icacls(folder.path, "/grant", "*S-1-5-32-545:(WD)"))

        assertTrue(subject.problem(folder)!!.contains("may write"))
    }

    @Test
    fun `a folder owned by someone else is untrusted, and so is a file in it`() {
        assumeTrue(isWindows)
        val folder = newFolder()
        assertTrue(subject.create(folder))
        val file = File(folder, "app-1.jsa").apply { writeText("archive") }

        // The Users group stands in for another account: it is neither this user, an administrator nor SYSTEM.
        assumeTrue(icacls(file.path, "/setowner", "*S-1-5-32-545") == 0)
        assertTrue(subject.problem(folder)!!.startsWith("app-1.jsa: owned by"), subject.problem(folder))

        assertEquals(0, icacls(file.path, "/setowner", "*S-1-5-32-544"))
        assertNull(subject.problem(folder))
        assertEquals(0, icacls(folder.path, "/setowner", "*S-1-5-32-545"))
        assertTrue(subject.problem(folder)!!.startsWith("startup: owned by"), subject.problem(folder))
    }

    @Test
    fun `a file in the folder that Users may write is untrusted`() {
        assumeTrue(isWindows)
        val folder = newFolder()
        assertTrue(subject.create(folder))
        val file = File(folder, "app-1.jsa").apply { writeText("archive") }

        assertEquals(0, icacls(file.path, "/grant", "*S-1-5-32-545:M"))

        assertTrue(subject.problem(folder)!!.startsWith("app-1.jsa: "), subject.problem(folder))
    }

    @Test
    fun `a junction standing in for the folder is untrusted`() {
        assumeTrue(isWindows)
        val real = File(root, "real").apply { mkdirs() }
        val link = File(root, "link")
        val made = ProcessBuilder("cmd.exe", "/d", "/c", "mklink", "/J", link.path, real.path)
            .redirectErrorStream(true).start().apply {
                outputStream.close()
                inputStream.readBytes()
            }.waitFor()
        assumeTrue(made == 0)

        assertEquals("not a plain folder (link or junction)", subject.problem(link))
        link.delete()
    }

    @Test
    fun `an account that cannot be read, or a tool that fails, leaves nothing trusted or made`() {
        assumeTrue(isWindows)
        val unknown = WindowsArchiveTrust(me = { null })
        assertEquals("current account unknown", unknown.problem(root))
        assertEquals(false, unknown.create(newFolder()))

        val broken = WindowsArchiveTrust(icacls = listOf(File(root, "missing.exe").path))
        assertEquals(false, broken.create(newFolder()))
    }

    @Test
    fun `the current account is found`() {
        assumeTrue(isWindows)

        assertTrue(currentUserSid()!!.startsWith("S-1-5-"))
    }
}
