package org.churchpresenter.diagnostics

import io.sentry.Breadcrumb
import io.sentry.SentryEvent
import io.sentry.SentryLevel
import io.sentry.protocol.Message
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * [CrashReporter] with Sentry never initialised — which is exactly the state of a user who opted
 * out of analytics, or any build without a DSN. Every telemetry entry point must degrade to a
 * silent no-op there, and the local crash file must still be written.
 *
 * [CrashReporter.initialize] is deliberately NOT called: it installs a global uncaught-exception
 * handler and a JVM shutdown hook, which would outlive the test. Tests create the crash directory
 * themselves, which is the only thing `initialize` does that the write path depends on.
 */
class CrashReporterTest {

    private val appDir = File(System.getProperty("user.home"), ".churchpresenter")
    private val crashDir = File(appDir, "crash-reports")
    private val installIdFile = File(appDir, ".install_id")
    private val crashCountFile = File(appDir, ".crash_count")

    @BeforeTest
    fun freshState() {
        crashDir.deleteRecursively()
        crashDir.mkdirs() // normally done by initialize()
        installIdFile.delete()
        crashCountFile.delete()
    }

    @AfterTest
    fun cleanup() {
        crashDir.deleteRecursively()
        CrashReporter.videoBackgroundsDisabled = false
    }

    private fun crashFiles() = crashDir.listFiles()?.filter { it.name.startsWith("crash_") }.orEmpty()

    /** [CrashReporter.scrubPii] is private but privacy-critical, so it is exercised directly. */
    private fun scrubPii(input: String?): String? {
        val method = CrashReporter::class.java
            .getDeclaredMethod("scrubPii", String::class.java)
            .apply { isAccessible = true }
        return method.invoke(CrashReporter, input) as String?
    }

    // ── Sentry-disabled degradation ─────────────────────────────────────────────

    @Test
    fun `isEnabled is false when Sentry was never initialised`() {
        assertFalse(CrashReporter.isEnabled())
    }

    @Test
    fun `every telemetry entry point is a silent no-op with Sentry disabled`() {
        // None of these may throw — they are called from UI and render paths.
        CrashReporter.breadcrumb("a breadcrumb")
        CrashReporter.breadcrumb("categorised", category = "test", level = SentryLevel.WARNING)
        CrashReporter.setTag("tab", "songs")
        CrashReporter.setConfigTags(mapOf("outputs" to "2", "vlc" to "true"))
        CrashReporter.setContext("jcef", mapOf("installDir" to "/tmp/jcef"))
        CrashReporter.setUser("some-install-id")
        CrashReporter.reportWarning(
            "a warning",
            RuntimeException("boom"),
            tags = mapOf("k" to "v"),
            extras = mapOf("detail" to "the long version"),
        )
        CrashReporter.reportInfo("a measurement", tags = mapOf("k" to "v"), extras = mapOf("n" to "1"))
        CrashReporter.sendUserFeedback("it broke", name = "Sam", email = "sam@example.org")
        assertFalse(CrashReporter.sendTestEvent(), "a test event cannot be sent while disabled")
    }

    /**
     * The masked DSN is shown in the settings UI, so it must never expose the secret key. Whether
     * a real `sentry.properties` is on the classpath depends on the checkout, so this reads the
     * same resource the reporter does and asserts against whichever case applies.
     */
    @Test
    fun `maskedDsn never reveals the secret key`() {
        val props = java.util.Properties().apply {
            CrashReporter::class.java.classLoader
                ?.getResourceAsStream("sentry.properties")?.use { load(it) }
        }
        val rawDsn = props.getProperty("dsn", "").trim()
        val masked = CrashReporter.maskedDsn()

        if (rawDsn.isBlank()) {
            assertEquals("", masked, "an unconfigured DSN masks to the empty string")
            return
        }

        assertTrue(masked.isNotBlank())
        assertFalse(masked == rawDsn, "the DSN must not be shown verbatim")
        assertTrue("•" in masked, "the key should be bulleted out: $masked")

        // Everything after '@' (host/project id) is not secret and is kept; the key before it
        // must be reduced to at most its first 6 characters.
        val at = rawDsn.indexOf('@')
        if (at >= 0) {
            val key = rawDsn.substring(rawDsn.indexOf("//") + 2, at)
            assertTrue(key.length > 6, "test needs a key longer than the 6 kept chars")
            assertFalse(key in masked, "the full key leaked into the masked form")
            assertTrue(rawDsn.substring(at) in masked, "the non-secret host part should be kept")
        }
    }

    // ── trace ───────────────────────────────────────────────────────────────────

    @Test
    fun `trace runs the block and returns its value when Sentry is disabled`() {
        var ran = false
        val result = CrashReporter.trace("op", "name") {
            ran = true
            42
        }
        assertTrue(ran, "the block must always run, instrumented or not")
        assertEquals(42, result)
    }

    @Test
    fun `trace propagates exceptions rather than swallowing them`() {
        try {
            CrashReporter.trace<Unit>("op", "name") { throw IllegalStateException("inner failure") }
            fail("exception should have propagated")
        } catch (e: IllegalStateException) {
            assertEquals("inner failure", e.message)
        }
    }

    // ── Local crash log ─────────────────────────────────────────────────────────

    @Test
    fun `reportException writes a local crash file with the stack trace`() {
        CrashReporter.reportException(IllegalStateException("kaboom"), context = "Loading song file")

        val file = assertNotNull(crashFiles().singleOrNull(), "expected exactly one crash file")
        assertTrue(file.name.startsWith("crash_"))
        assertTrue(file.name.endsWith("_error.txt"), "a reported exception is non-fatal: ${file.name}")

        val text = file.readText()
        assertTrue("=== ChurchPresenter Crash Report ===" in text)
        assertTrue("Fatal: false" in text)
        assertTrue("Context: Loading song file" in text)
        assertTrue("IllegalStateException" in text)
        assertTrue("kaboom" in text)
        assertTrue("at " in text, "the stack trace itself should be present")
        for (field in listOf("Timestamp:", "Version:", "OS:", "Java:")) {
            assertTrue(field in text, "missing $field")
        }
    }

    @Test
    fun `the context line is omitted when no context is given`() {
        CrashReporter.reportException(RuntimeException("no context"))
        assertFalse("Context:" in crashFiles().single().readText())
    }

    @Test
    fun `a nested cause is recorded`() {
        val cause = IllegalArgumentException("the real reason")
        CrashReporter.reportException(RuntimeException("wrapper", cause))
        val text = crashFiles().single().readText()
        assertTrue("wrapper" in text)
        assertTrue("the real reason" in text, "the root cause must survive into the report")
        assertTrue("Caused by" in text)
    }

    @Test
    fun `reporting never throws even when the crash directory is missing`() {
        // Simulates a user deleting ~/.churchpresenter while the app runs.
        crashDir.deleteRecursively()
        CrashReporter.reportException(RuntimeException("nowhere to write"))
        assertTrue(crashFiles().isEmpty())
    }

    // ── Install id ──────────────────────────────────────────────────────────────

    @Test
    fun `installId is created once and then stable`() {
        val first = CrashReporter.installId()
        assertTrue(first.isNotBlank())
        assertEquals(36, first.length, "expected a UUID: $first")
        assertEquals(first, CrashReporter.installId(), "the id must not change between calls")
        assertEquals(first, installIdFile.readText().trim(), "and must be the persisted value")
    }

    @Test
    fun `an existing install id is reused rather than regenerated`() {
        installIdFile.parentFile.mkdirs()
        installIdFile.writeText("  pre-existing-id  \n")
        assertEquals("pre-existing-id", CrashReporter.installId(), "should be read and trimmed")
    }

    // ── Video-background crash guard ────────────────────────────────────────────

    @Test
    fun `re-enabling video backgrounds clears the flag and resets the crash counter`() {
        crashCountFile.writeText("5")
        CrashReporter.videoBackgroundsDisabled = true

        CrashReporter.reEnableVideoBackgrounds()

        assertFalse(CrashReporter.videoBackgroundsDisabled)
        assertEquals("0", crashCountFile.readText().trim(), "the counter must reset, or it re-trips at once")
    }

    // ── PII scrubbing ───────────────────────────────────────────────────────────

    @Test
    fun `home directory paths are redacted on every platform layout`() {
        assertEquals("/Users/<user>/Documents/song.sps", scrubPii("/Users/alice/Documents/song.sps"))
        assertEquals("/home/<user>/songs", scrubPii("/home/bob/songs"))
        assertEquals("""C:\Users\<user>\AppData""", scrubPii("""C:\Users\carol\AppData"""))
    }

    @Test
    fun `redaction is case-insensitive and keeps the rest of the path`() {
        assertEquals("/USERS/<user>/x", scrubPii("/USERS/Dave/x"))
        assertEquals("/Users/<user>/deeply/nested/file.txt", scrubPii("/Users/erin/deeply/nested/file.txt"))
    }

    @Test
    fun `multiple paths in one string are all redacted`() {
        assertEquals(
            "copy /Users/<user>/a to /home/<user>/b",
            scrubPii("copy /Users/frank/a to /home/grace/b"),
        )
    }

    @Test
    fun `text with nothing to redact is returned unchanged`() {
        val safe = "java.lang.IllegalStateException: something broke in the renderer"
        assertEquals(safe, scrubPii(safe))
        assertEquals("", scrubPii(""))
        assertEquals(null, scrubPii(null))
        assertEquals("", scrubPii(""), "an empty body has nothing to scrub and must come back unchanged")
    }

    @Test
    fun `the current OS username is redacted wherever it appears`() {
        val user = System.getProperty("user.name", "")
        if (user.length < 3) return // the guard in scrubPii; nothing to assert on such a machine
        val scrubbed = assertNotNull(scrubPii("connection failed for account $user on host box"))
        assertFalse(user in scrubbed, "the bare username should not survive: $scrubbed")
        assertTrue("<user>" in scrubbed)
    }

    /**
     * Documents that the LOCAL crash file is deliberately NOT scrubbed — it stays on the user's
     * own machine and full paths make it more useful for support. Scrubbing applies only on the
     * way out to Sentry (`beforeSend` scrubs the event and attaches a scrubbed copy of this file).
     */
    @Test
    fun `the local crash file keeps full paths on purpose`() {
        val user = System.getProperty("user.name", "")
        if (user.length < 3) return
        CrashReporter.reportException(RuntimeException("failed reading /Users/$user/songs/a.sps"))
        val text = crashFiles().single().readText()
        assertTrue(user in text, "the local file is intentionally unscrubbed")
    }

    @Test
    fun `a clean previous run resets the crash count and leaves video backgrounds on`() {
        val (count, disable) =
            CrashReporter.evaluateCrashEscalation(crashedLastRun = false, previousCount = 5, lastCrashKind = null)
        assertEquals(0, count)
        assertFalse(disable)
    }

    @Test
    fun `a single crash increments the count but stays under the threshold`() {
        val (count, disable) =
            CrashReporter.evaluateCrashEscalation(crashedLastRun = true, previousCount = 0, lastCrashKind = null)
        assertEquals(1, count)
        assertFalse(disable, "one crash must not disable video backgrounds")
    }

    @Test
    fun `a second consecutive crash trips the video-background guard`() {
        val (count, disable) =
            CrashReporter.evaluateCrashEscalation(crashedLastRun = true, previousCount = 1, lastCrashKind = null)
        assertEquals(2, count)
        assertTrue(disable)
    }

    @Test
    fun `a renderer crash counts toward the total but never trips the video-background guard`() {
        val (count, disable) = CrashReporter.evaluateCrashEscalation(
            crashedLastRun = true,
            previousCount = 1,
            lastCrashKind = CrashKind.RENDERER,
        )
        assertEquals(2, count, "it was a crash and the count is what the banner and the report show")
        assertFalse(disable, "video backgrounds had nothing to do with a fault in the compositor")
    }

    @Test
    fun `the crash count persists and reads back`() {
        CrashReporter.writeCrashCount(4)
        assertEquals(4, CrashReporter.readCrashCount())
    }

    @Test
    fun `an absent count file reads as zero`() {
        crashCountFile.delete()
        assertEquals(0, CrashReporter.readCrashCount())
    }

    @Test
    fun `a corrupt count file reads as zero rather than throwing`() {
        crashCountFile.parentFile?.mkdirs()
        crashCountFile.writeText("not a number")
        assertEquals(0, CrashReporter.readCrashCount())
    }

    private fun crashFile(name: String, ageMs: Long): File =
        File(crashDir, name).apply {
            writeText("x")
            setLastModified(System.currentTimeMillis() - ageMs)
        }

    @Test
    fun `latestCrashFile returns the most recently modified crash file`() {
        crashFile("crash_1.txt", ageMs = 100_000)
        val newer = crashFile("crash_2.txt", ageMs = 0)
        assertEquals(newer, CrashReporter.latestCrashFile())
    }

    @Test
    fun `latestCrashFile ignores files that are not crash reports`() {
        File(crashDir, "notes.txt").writeText("x")
        assertNull(CrashReporter.latestCrashFile())
    }

    @Test
    fun `latestCrashFile is null when no crash reports exist`() {
        assertNull(CrashReporter.latestCrashFile())
    }

    // ── The report directory not being there ────────────────────────────────────
    //
    // Newly reachable, and deliberately so: the four paths now resolve from `user.home` on every
    // access rather than being cached in fields, so pointing the reporter at a home that has never
    // been written to is an ordinary state rather than an impossible one.

    @Test
    fun `latestCrashFile is null when the report directory does not exist`() {
        crashDir.deleteRecursively()

        assertNull(CrashReporter.latestCrashFile(), "listing a directory that is not there yields null, not a throw")
    }

    @Test
    fun `cleanOldLogs on a missing report directory does nothing and does not create it`() {
        // Runs at startup before anything has been written, on a fresh install.
        crashDir.deleteRecursively()

        CrashReporter.cleanOldLogs()

        assertFalse(crashDir.exists(), "a sweep must not conjure the directory it was asked to tidy")
    }

    /**
     * The paths follow `user.home`; they are not resolved once and kept.
     *
     * This is the regression guard for a bug that cost five full test runs. The four `File`s used
     * to be plain fields, built in the object's initialiser — which runs the first time *anything*
     * touches [CrashReporter]. Whatever `user.home` said at that instant was baked in for the life
     * of the JVM. Dozens of test classes redirect `user.home` to a temp dir and delete it in
     * teardown, and several reach code that breadcrumbs through here, so whichever won the race
     * pinned the reporter to a directory that no longer existed. This class then failed a dozen
     * assertions having done nothing wrong, and which class won moved every time a test was added
     * anywhere in the suite.
     *
     * Turning the fields into `get()` removed the whole failure mode. If they are ever turned back
     * into `val`s, this fails immediately and says why — rather than surfacing weeks later as a
     * dozen unexplained failures in an unrelated class.
     */
    @Test
    fun `the report paths follow a changed user home rather than being fixed at first touch`() {
        val realHome = System.getProperty("user.home")
        val otherHome = Files.createTempDirectory("cp-crash-home").toFile()
        try {
            System.setProperty("user.home", otherHome.absolutePath)

            CrashReporter.writeCrashCount(7)

            val landed = File(otherHome, ".churchpresenter/.crash_count")
            assertTrue(landed.isFile, "the count must be written under the home in force at the time")
            assertEquals("7", landed.readText().trim())
            assertEquals(7, CrashReporter.readCrashCount(), "and read back from the same place")
        } finally {
            System.setProperty("user.home", realHome)
            otherHome.deleteRecursively()
        }

        assertEquals(
            0,
            CrashReporter.readCrashCount(),
            "back under the original home, the count written elsewhere must not be visible",
        )
    }

    @Test
    fun `cleanOldLogs deletes aged crash reports but keeps recent ones and unrelated files`() {
        val oldMs = 400L * 24 * 60 * 60 * 1000
        val aged = crashFile("crash_old.txt", ageMs = oldMs)
        val recent = crashFile("crash_recent.txt", ageMs = 0)
        val unrelated = crashFile("keep.txt", ageMs = oldMs)

        CrashReporter.cleanOldLogs()

        assertFalse(aged.exists(), "a crash report past the retention age is swept")
        assertTrue(recent.exists(), "a fresh crash report survives")
        assertTrue(unrelated.exists(), "only crash_ files are subject to retention")
    }

    @Test
    fun `crash reports are kept as long as the retention says`() {
        val day = 24L * 60 * 60 * 1000
        val saved = LogRetention.days
        try {
            LogRetention.days = 90
            val within = crashFile("crash_within.txt", ageMs = 40 * day)
            val past = crashFile("crash_past.txt", ageMs = 100 * day)
            CrashReporter.cleanOldLogs()
            assertTrue(within.exists())
            assertFalse(past.exists())

            LogRetention.days = 0
            val ancient = crashFile("crash_ancient.txt", ageMs = 4_000 * day)
            CrashReporter.cleanOldLogs()
            assertTrue(ancient.exists(), "kept forever means nothing is swept")
        } finally {
            LogRetention.days = saved
        }
    }

    @Test
    fun `scrubEvent redacts a home path from the event message and formatted text`() {
        val event = SentryEvent()
        event.message = Message().apply {
            message = "/Users/johndoe/songs/a.sps failed to load"
            formatted = "/Users/johndoe/songs/a.sps failed to load"
        }

        CrashReporter.scrubEvent(event)

        val msg = assertNotNull(event.message)
        assertFalse("johndoe" in (msg.message ?: ""), "the username must not reach Sentry")
        assertTrue("<user>" in (msg.message ?: ""))
        assertFalse("johndoe" in (msg.formatted ?: ""))
    }

    @Test
    fun `scrubEvent redacts breadcrumb messages`() {
        val event = SentryEvent()
        event.breadcrumbs = mutableListOf(Breadcrumb().apply { message = "read /home/johndoe/bibles" })

        CrashReporter.scrubEvent(event)

        val crumb = event.breadcrumbs!!.single()
        assertFalse("johndoe" in (crumb.message ?: ""))
        assertTrue("<user>" in (crumb.message ?: ""))
    }

    @Test
    fun `scrubEvent redacts string values inside context maps but leaves other types`() {
        val event = SentryEvent()
        event.contexts["jcef"] = mapOf("installDir" to "/Users/johndoe/jcef", "downloaded" to true)

        CrashReporter.scrubEvent(event)

        @Suppress("UNCHECKED_CAST")
        val ctx = event.contexts["jcef"] as Map<String, Any?>
        assertFalse("johndoe" in (ctx["installDir"] as String))
        assertTrue("<user>" in (ctx["installDir"] as String))
        assertEquals(true, ctx["downloaded"], "non-string context values are left untouched")
    }

    @Test
    fun `scrubEvent redacts extras, which carry the detail a warning could not fit in a tag`() {
        val event = SentryEvent()
        event.setExtra("files", "/Users/johndoe/pictures/a.jpg could not be read")
        event.setExtra("count", 3)

        CrashReporter.scrubEvent(event)

        val files = event.getExtra("files") as String
        assertFalse("johndoe" in files, "an extra reaches Sentry like everything else and is scrubbed")
        assertTrue("<user>" in files)
        assertEquals(3, event.getExtra("count"), "non-string extras are left untouched")
    }

    @Test
    fun `scrubEvent on an empty event does not throw`() {
        CrashReporter.scrubEvent(SentryEvent())
    }

    @Test
    fun `a fatal crash log is tagged fatal in both its name and its body`() {
        CrashReporter.writeCrashLog(RuntimeException("hard down"), context = "startup", fatal = true)

        val file = crashFiles().single()
        assertTrue(file.name.endsWith("_fatal.txt"), "the filename marks it fatal: ${file.name}")
        val text = file.readText()
        assertTrue("Fatal: true" in text)
        assertTrue("Context: startup" in text)
        assertTrue("hard down" in text, "the stack trace is included")
    }

    @Test
    fun `a non-fatal crash log is tagged error`() {
        CrashReporter.writeCrashLog(RuntimeException("recoverable"), context = "", fatal = false)

        val file = crashFiles().single()
        assertTrue(file.name.endsWith("_error.txt"))
        val text = file.readText()
        assertTrue("Fatal: false" in text)
        assertFalse("Context:" in text, "an empty context is omitted")
    }

    @Test
    fun `a crash log on disk carries no api key`() {
        CrashReporter.writeCrashLog(
            RuntimeException("GET http://10.0.0.2:8765/api/media/file?apiKey=s3cret failed"),
            context = "Instance Link media",
            fatal = false,
        )

        val text = crashFiles().single().readText()
        assertFalse("s3cret" in text, text)
        assertTrue("apiKey=${Secrets.MASK}" in text, text)
    }
}
