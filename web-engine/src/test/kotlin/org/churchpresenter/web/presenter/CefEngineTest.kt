package org.churchpresenter.web.presenter

import io.mockk.mockk
import io.mockk.verify
import org.cef.CefClient
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The web engine's state and the decisions behind it, on an engine of the test's own: whether an
 * install is attempted at all, what each outcome leaves the session with, which failures are
 * reported, and recovering from an engine whose clients cannot be made.
 *
 * The install itself and the native client are what cannot run here, so they arrive as an outcome
 * and a client source; everything [CefManager.init] and [CefManager.createClient] decide is here.
 */
class CefEngineTest {

    private val root: File = Files.createTempDirectory("cef-engine").toFile()
    private val cleanedUp = mutableListOf<File>()
    private val failures = mutableListOf<Throwable>()
    private val warnings = mutableListOf<Pair<Throwable, Map<String, String>>>()
    private val tags = mutableMapOf<String, String>()
    private var installs = 0

    private val engine = CefEngine(
        cleanupLegacy = { cleanedUp += it },
        reportFailure = { failures += it },
        reportWarning = { _, t, tags -> warnings += t to tags },
        setTag = { key, value -> tags[key] = value },
    )

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    private fun install(outcome: JcefInstall.Outcome): () -> JcefInstall.Outcome = {
        installs++
        outcome
    }

    // ── Whether to install ──────────────────────────────────────────────────────────────────────

    @Test
    fun `an unsupported macOS is flagged and nothing is installed`() {
        engine.init(unsupportedMacOS = true, unsupportedWindows = false, install(JcefInstall.Outcome.Installed(root)))

        assertTrue(engine.macOsUnsupported)
        assertFalse(engine.initialized)
        assertEquals(0, installs)
    }

    @Test
    fun `an unsupported Windows is flagged and nothing is installed`() {
        engine.init(unsupportedMacOS = false, unsupportedWindows = true, install(JcefInstall.Outcome.Installed(root)))

        assertTrue(engine.windowsUnsupported)
        assertFalse(engine.macOsUnsupported)
        assertEquals(0, installs)
    }

    @Test
    fun `once installed, a second init installs nothing`() {
        engine.init(unsupportedMacOS = false, unsupportedWindows = false, install(JcefInstall.Outcome.Installed(root)))
        engine.init(unsupportedMacOS = false, unsupportedWindows = false, install(JcefInstall.Outcome.Installed(root)))

        assertEquals(1, installs)
    }

    // ── What an outcome leaves ──────────────────────────────────────────────────────────────────

    @Test
    fun `an install records its root and reclaims the old footprint`() {
        engine.init(unsupportedMacOS = false, unsupportedWindows = false, install(JcefInstall.Outcome.Installed(root)))

        assertTrue(engine.initialized)
        assertEquals(root, engine.installRoot)
        assertEquals(listOf(root), cleanedUp)
    }

    @Test
    fun `a blocked install leaves the engine off and reports nothing`() {
        engine.applyInstallOutcome(JcefInstall.Outcome.Blocked("disk_space"))

        assertFalse(engine.initialized)
        assertNull(engine.installRoot)
        assertEquals(emptyList(), failures)
    }

    @Test
    fun `a failed install is reported as ours`() {
        val cause = UnsatisfiedLinkError("libcef: The specified procedure could not be found")
        engine.applyInstallOutcome(JcefInstall.Outcome.Failed(root, cause))

        assertFalse(engine.initialized)
        assertFalse(engine.blockedByPolicy)
        assertEquals(listOf<Throwable>(cause), failures)
    }

    @Test
    fun `a failure the machine's policy caused is flagged instead of reported`() {
        val cause = UnsatisfiedLinkError("jcef.dll: An Application Control policy has blocked this file")
        engine.applyInstallOutcome(JcefInstall.Outcome.Failed(File(root, "Ünïcode"), cause))

        assertTrue(engine.blockedByPolicy)
        assertEquals(emptyList(), failures)
    }

    @Test
    fun `a library the Linux system lacks is named for the operator instead of reported`() {
        // CHURCH-PRESENTER-DESKTOP-9P: the distribution's NSPR was not installed.
        val cause = UnsatisfiedLinkError(
            "/home/u/.churchpresenter/jcef/libjcef.so: libnspr4.so: " +
                "cannot open shared object file: No such file or directory",
        )
        engine.applyInstallOutcome(JcefInstall.Outcome.Failed(root, cause))

        assertEquals("libnspr4.so", engine.missingLibrary)
        assertFalse(engine.initialized)
        assertEquals(emptyList(), failures)
    }

    @Test
    fun `a file of the install held open during extraction is tagged as in use instead of reported`() {
        // CHURCH-PRESENTER-DESKTOP-BN, on a Spanish Windows: the reason is localised, the path is not.
        val cause = FileNotFoundException("${root.absolutePath}\\jcef\\chrome_elf.dll (Acceso denegado)")
        engine.applyInstallOutcome(JcefInstall.Outcome.Failed(root, cause))

        assertEquals("install_in_use", tags["jcef.blocked"])
        assertFalse(engine.initialized)
        assertEquals(emptyList(), failures)
    }

    @Test
    fun `a denied file under the install is in use however it is wrapped`() {
        val denied = AccessDeniedException(File(root, "jcef/libcef.dll").absolutePath)
        engine.applyInstallOutcome(JcefInstall.Outcome.Failed(root, IOException("extraction failed", denied)))

        assertEquals("install_in_use", tags["jcef.blocked"])
        assertEquals(emptyList(), failures)
    }

    @Test
    fun `a file that will not open outside the install is still reported`() {
        val elsewhere = FileNotFoundException("${File(root, "webview-cache").absolutePath}\\Cookies (Acceso denegado)")
        val sibling = FileNotFoundException("${root.absolutePath}\\jcef-old\\chrome_elf.dll (Access is denied)")

        engine.applyInstallOutcome(JcefInstall.Outcome.Failed(root, elsewhere))
        engine.applyInstallOutcome(JcefInstall.Outcome.Failed(root, sibling))

        assertEquals(listOf<Throwable>(elsewhere, sibling), failures)
        assertNull(tags["jcef.blocked"])
    }

    @Test
    fun `an install that fails after one that worked takes its clients away`() {
        engine.applyInstallOutcome(JcefInstall.Outcome.Installed(root))
        engine.clientSource = { mockk<CefClient>() }

        engine.applyInstallOutcome(JcefInstall.Outcome.Blocked("permission_denied"))

        assertFalse(engine.initialized)
        assertNull(engine.createClient())
    }

    // ── Clients ─────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `with no engine there is no client, and nothing is reported`() {
        assertNull(engine.createClient())
        assertEquals(emptyList(), warnings)
    }

    @Test
    fun `a working engine hands out the client it makes`() {
        val client = mockk<CefClient>()
        engine.applyInstallOutcome(JcefInstall.Outcome.Installed(root))
        engine.clientSource = { client }

        assertSame(client, engine.createClient())
        assertTrue(engine.initialized)
    }

    @Test
    fun `an engine that cannot make a client is switched off, warned about once, and not asked again`() {
        var asked = 0
        engine.applyInstallOutcome(JcefInstall.Outcome.Installed(root))
        engine.clientSource = {
            asked++
            error("CefApp INITIALIZATION_FAILED")
        }

        assertNull(engine.createClient())
        assertNull(engine.createClient())

        assertFalse(engine.initialized, "the tab falls back to its explanatory panel")
        assertEquals(1, asked)
        assertEquals("true", warnings.single().second["jcef.recovered"])
    }

    // ── The defaults the app runs with ──────────────────────────────────────────────────────────

    @Test
    fun `on its own defaults a failed install lands in the crash log, and a client failure only warns`() {
        // The app makes this at startup; the reporter writes into it but does not make it.
        val crashDir = File(System.getProperty("user.home"), ".churchpresenter/crash-reports").apply { mkdirs() }
        val before = crashDir.listFiles()?.size ?: 0
        val defaults = CefEngine()

        defaults.applyInstallOutcome(JcefInstall.Outcome.Failed(root, UnsatisfiedLinkError("chrome_elf.dll")))
        defaults.applyInstallOutcome(JcefInstall.Outcome.Installed(root))
        defaults.clientSource = { error("INITIALIZATION_FAILED") }
        assertNull(defaults.createClient())

        val logs = crashDir.listFiles().orEmpty()
        assertEquals(before + 1, logs.size, "the install failure, and only it, was written")
        assertTrue(logs.any { "chrome_elf.dll" in it.readText() })
        assertNull(defaults.clientSource, "the failed source is dropped")
    }

    // ── Starting early ──────────────────────────────────────────────────────────────────────────

    @Test
    fun `with no engine nothing is started early`() {
        val work = mutableListOf<() -> Unit>()
        engine.startEarly { work += it }
        assertEquals(0, work.size)
    }

    @Test
    fun `an engine starts early once, off the caller's thread, with a client it disposes`() {
        val client = mockk<CefClient>(relaxed = true)
        var made = 0
        engine.applyInstallOutcome(JcefInstall.Outcome.Installed(root))
        engine.clientSource = {
            made++
            client
        }
        val work = mutableListOf<() -> Unit>()

        engine.startEarly { work += it }
        engine.startEarly { work += it }
        assertEquals(0, made, "nothing is made on the caller's thread")
        assertEquals(1, work.size, "a second request starts nothing")

        work.single()()
        assertEquals(1, made)
        verify(exactly = 1) { client.dispose() }
    }

    @Test
    fun `the first client the engine makes says that web is in use, once`() {
        val client = mockk<CefClient>(relaxed = true)
        engine.applyInstallOutcome(JcefInstall.Outcome.Installed(root))
        engine.clientSource = { client }
        var told = 0
        engine.onClientCreated = { told++ }

        engine.createClient()
        engine.createClient()

        assertEquals(1, told, "web is in use from the first client, and the second adds nothing")
    }

    @Test
    fun `on its own default the early start runs on a daemon thread`() {
        val made = CountDownLatch(1)
        var thread: Thread? = null
        engine.applyInstallOutcome(JcefInstall.Outcome.Installed(root))
        engine.clientSource = {
            thread = Thread.currentThread()
            made.countDown()
            mockk(relaxed = true)
        }

        engine.startEarly()
        assertTrue(made.await(10, TimeUnit.SECONDS))
        assertTrue(thread?.isDaemon == true)
        assertFalse(thread === Thread.currentThread())
    }
}
