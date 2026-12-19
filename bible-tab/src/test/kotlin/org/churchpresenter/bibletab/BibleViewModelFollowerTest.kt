package org.churchpresenter.bibletab

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleSyncMode
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Instance Link follower mode for the Bible, plus the bilingual look-ahead.
 *
 * A follower can either mirror the primary's translation byte-for-byte (`FULL_REPLICA`, which
 * downloads the `.spb` and caches it) or keep its own (`REFERENCE_ONLY`, where only references
 * cross the wire). Getting this wrong means a second campus showing a different translation than
 * the one being read from the platform.
 *
 * The cache lives under the app data directory; the test task points `user.home` at
 * `build/test-home`, and each test clears the cache so a download actually happens.
 */
class BibleViewModelFollowerTest {

    private lateinit var dir: File
    private lateinit var testHome: File
    private var realHome: String? = null
    private lateinit var localBible: File
    private lateinit var remoteBible: File

    /** Must match BibleViewModel's own path — note the plural "bibles". */
    private val cacheDir: File
        get() = File(System.getProperty("user.home"), ".churchpresenter/instance-link/cache/bibles")

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("cp-bible-follower-test").toFile()

        // Each test gets its own home, so the replica cache is genuinely empty AND a coroutine
        // still finishing from a previous test cannot write into this one's cache directory.
        // BibleViewModel resolves the cache path once, at construction, so this must be set before
        // any view model is built.
        realHome = System.getProperty("user.home")
        testHome = Files.createTempDirectory("cp-bible-follower-home").toFile()
        System.setProperty("user.home", testHome.absolutePath)

        // The follower's own translation.
        localBible = SpbFixture.spbFile(
            dir, name = "local.spb",
            content = SpbFixture.buildContent(
                title = "Local Translation",
                books = listOf(SpbFixture.Book(43, "John", 3)),
                verses = listOf(SpbFixture.Verse(43, 3, 16, "LOCAL wording of the verse")),
            ),
        )
        // What the primary would send down the wire.
        remoteBible = SpbFixture.spbFile(
            dir, name = "remote.spb",
            content = SpbFixture.buildContent(
                title = "Primary Translation",
                books = listOf(SpbFixture.Book(43, "John", 3)),
                verses = listOf(SpbFixture.Verse(43, 3, 16, "PRIMARY wording of the verse")),
            ),
        )
    }

    /** Every view model a test built, so teardown can wait out what each is still writing. */
    private val models = mutableListOf<BibleViewModel>()

    @AfterTest
    fun tearDown() {
        // Joined, not only cancelled: a replica download still writing its cache file finishes the
        // write before it notices, and a write into a home already deleted below fails in some
        // later test's runTest as an exception from before it started.
        runBlocking { models.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        realHome?.let { System.setProperty("user.home", it) }
        dir.deleteRecursively()
        testHome.deleteRecursively()
    }

    private fun follower(): BibleViewModel {
        val model = BibleViewModel(
            AppSettings(
                bibleSettings = BibleSettings(storageDirectory = dir.absolutePath, primaryBible = "local.spb"),
            ),
        )
        models += model
        awaitUntil("local bible") { model.books.value.isNotEmpty() && model.isFullyLoaded }
        return model
    }

    private fun awaitUntil(what: String, timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("timed out after ${timeoutMs}ms waiting for $what")
    }

    /**
     * The first verse of a chapter, or `""` while the chapter has none.
     *
     * Every caller below polls this inside [awaitUntil] until the expected wording appears, and a
     * replica swap moves the loaded Bible out from under it: `loadChapter` bumps the selection
     * token to say "the selection changed", which during the swap it has — to nothing, because the
     * Bible being read is mid-replacement. Taking `first()` there threw out of the *condition*, and
     * since [awaitUntil] does not catch, the whole test died on a transient state it was in the
     * middle of waiting out.
     *
     * Empty is the honest answer for that window, and it keeps the wait ending on a positive
     * signal — the wording the caller asked for — rather than on an exception or a timeout.
     */
    private fun BibleViewModel.verseTextAt(bookIndex: Int, chapter: Int): String {
        val token = verseSelectionToken.value
        loadChapter(bookIndex, chapter)
        awaitUntil("chapter load") { verseSelectionToken.value > token }
        return verses.value.firstOrNull().orEmpty()
    }

    // ── Reference-only mode ─────────────────────────────────────────────────────

    @Test
    fun `reference-only mode keeps the follower's own translation`() {
        val vm = follower()
        var fetched = false

        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.REFERENCE_ONLY,
            fetchBibleFile = {
                fetched = true
                remoteBible.readBytes()
            },
            fetchSecondaryBibleFile = null,
        )
        awaitUntil("reload") { vm.isFullyLoaded }

        assertTrue(vm.verseTextAt(0, 3).contains("LOCAL"), "reference-only must not replace the translation")
        assertTrue(!fetched, "nothing should be downloaded in reference-only mode")
    }

    // ── Full replica ────────────────────────────────────────────────────────────

    @Test
    fun `full replica downloads and uses the primary's translation`() {
        val vm = follower()
        assertTrue(vm.verseTextAt(0, 3).contains("LOCAL"), "starts on the local translation")

        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = { remoteBible.readBytes() },
            fetchSecondaryBibleFile = null,
        )
        awaitUntil("the replica to load") { vm.verses.value.isEmpty() || vm.isFullyLoaded }
        awaitUntil("the primary's wording") { vm.verseTextAt(0, 3).contains("PRIMARY") }
    }

    @Test
    fun `a cached replica is reused rather than downloaded again`() {
        val vm = follower()
        var downloads = 0
        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = {
                downloads++
                remoteBible.readBytes()
            },
            fetchSecondaryBibleFile = null,
        )
        awaitUntil("first download") { downloads == 1 }
        awaitUntil("replica loaded") { vm.verseTextAt(0, 3).contains("PRIMARY") }

        val second = follower()
        second.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = {
                downloads++
                remoteBible.readBytes()
            },
            fetchSecondaryBibleFile = null,
        )
        // Wait for proof the replica was actually applied, rather than sleeping and hoping:
        // once the primary's wording is on screen, the sync has run to completion.
        awaitUntil("the cached replica to load") { second.verseTextAt(0, 3).contains("PRIMARY") }
        assertEquals(1, downloads, "a cached bible must not be re-fetched on every reconnect")
    }

    @Test
    fun `a failed download leaves the follower on its own translation`() {
        val vm = follower()
        var attempted = false
        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = {
                attempted = true
                null
            }, // the primary is unreachable
            fetchSecondaryBibleFile = null,
        )
        // Wait for the fetch itself rather than a fixed delay — the sync gives up as soon as it
        // returns null, so once this is true the outcome is settled.
        awaitUntil("the failed fetch") { attempted }
        assertTrue(vm.verseTextAt(0, 3).contains("LOCAL"), "a failed sync must not blank the Bible")
    }

    @Test
    fun `a replica with a secondary translation downloads both`() {
        val vm = follower()
        var secondaryFetched = false
        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = { remoteBible.readBytes() },
            fetchSecondaryBibleFile = {
                secondaryFetched = true
                remoteBible.readBytes()
            },
        )
        awaitUntil("both downloads") { secondaryFetched }
        awaitUntil("replica loaded") { vm.verseTextAt(0, 3).contains("PRIMARY") }
    }

    @Test
    fun `a missing secondary on the primary is not an error`() {
        val vm = follower()
        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = { remoteBible.readBytes() },
            fetchSecondaryBibleFile = { null }, // the primary has no second translation
        )
        awaitUntil("replica loaded") { vm.verseTextAt(0, 3).contains("PRIMARY") }
    }

    // ── Disconnecting ───────────────────────────────────────────────────────────

    @Test
    fun `disconnecting restores the follower's own translation`() {
        val vm = follower()
        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = { remoteBible.readBytes() },
            fetchSecondaryBibleFile = null,
        )
        awaitUntil("replica loaded") { vm.verseTextAt(0, 3).contains("PRIMARY") }

        vm.setInstanceLinkSource(active = false, mode = BibleSyncMode.FULL_REPLICA, null, null)
        awaitUntil("local bible restored") { vm.verseTextAt(0, 3).contains("LOCAL") }
    }

    @Test
    fun `disconnecting when never connected is a no-op`() {
        val vm = follower()
        vm.setInstanceLinkSource(active = false, mode = BibleSyncMode.FULL_REPLICA, null, null)
        assertTrue(vm.verseTextAt(0, 3).contains("LOCAL"))
    }

    @Test
    fun `invalidating the cache forces a fresh download`() {
        val vm = follower()
        var downloads = 0
        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = {
                downloads++
                remoteBible.readBytes()
            },
            fetchSecondaryBibleFile = null,
        )
        // Wait for the bytes to actually land on disk: the counter increments inside the fetch
        // lambda, before the file is written, so invalidating on the counter alone races the write.
        awaitUntil("the cache file to be written") { File(cacheDir, "primary.spb").exists() }
        assertEquals(1, downloads)

        vm.invalidateInstanceLinkBibleCache()
        vm.setInstanceLinkSource(
            active = true,
            mode = BibleSyncMode.FULL_REPLICA,
            fetchBibleFile = {
                downloads++
                remoteBible.readBytes()
            },
            fetchSecondaryBibleFile = null,
        )
        awaitUntil("re-download after invalidation") { downloads == 2 }
    }

    // ── Bilingual look-ahead ────────────────────────────────────────────────────

    @Test
    fun `the look-ahead includes the secondary translation`() {
        val bilingualDir = Files.createTempDirectory("cp-bible-lookahead-test").toFile()
        try {
            SpbFixture.spbFile(
                bilingualDir,
                name = "p.spb",
                content = SpbFixture.buildContent(
                    title = "Primary",
                    books = listOf(SpbFixture.Book(43, "John", 3)),
                    verses = (1..3).map { SpbFixture.Verse(43, 3, it, "English $it") },
                ),
            )
            SpbFixture.spbFile(
                bilingualDir,
                name = "s.spb",
                content = SpbFixture.buildContent(
                    title = "Secondary",
                    books = listOf(SpbFixture.Book(43, "Иоанна", 3)),
                    verses = (1..3).map { SpbFixture.Verse(43, 3, it, "Русский $it") },
                ),
            )
            val vm = BibleViewModel(
                AppSettings(
                    bibleSettings = BibleSettings(
                        storageDirectory = bilingualDir.absolutePath,
                        primaryBible = "p.spb",
                        secondaryBible = "s.spb",
                    ),
                ),
            )
            models += vm
            awaitUntil("bilingual load") { vm.books.value.isNotEmpty() && vm.isFullyLoaded }

            val token = vm.verseSelectionToken.value
            vm.loadChapter(0, 3)
            awaitUntil("chapter") { vm.verseSelectionToken.value > token }
            vm.selectVerse(0)

            val next = vm.getNextVerses()
            assertEquals(2, next.size, "the stage monitor shows both languages ahead")
            assertTrue(next[0].verseText.contains("English 2"))
            assertTrue(next[1].verseText.contains("Русский 2"))
        } finally {
            bilingualDir.deleteRecursively()
        }
    }

    // ── Verse-range parsing via navigation ──────────────────────────────────────

    @Test
    fun `mixed range formats all restore a multi-selection`() {
        val rangeDir = Files.createTempDirectory("cp-bible-range-test").toFile()
        try {
            SpbFixture.spbFile(
                rangeDir,
                name = "r.spb",
                content = SpbFixture.buildContent(
                    title = "Range",
                    books = listOf(SpbFixture.Book(43, "John", 3)),
                    verses = (1..10).map { SpbFixture.Verse(43, 3, it, "verse $it") },
                ),
            )
            val vm = BibleViewModel(
                AppSettings(
                    bibleSettings = BibleSettings(
                        storageDirectory = rangeDir.absolutePath,
                        primaryBible = "r.spb",
                    ),
                ),
            )
            models += vm
            awaitUntil("load") { vm.books.value.isNotEmpty() && vm.isFullyLoaded }

            fun numbersFor(range: String): List<Int> {
                val token = vm.verseSelectionToken.value
                vm.selectVerseByDetails("John", 3, 1, verseRange = range)
                awaitUntil("range $range") { vm.verseSelectionToken.value > token }
                return vm.getSelectedVerseNumbers()
            }

            assertEquals(listOf(1, 2, 3), numbersFor("1-3"), "a plain range")
            assertEquals(listOf(2, 4), numbersFor("2,4"), "a comma list")
            assertEquals(listOf(1, 2, 3, 5), numbersFor("1-3,5"), "mixed forms")
            assertEquals(listOf(2, 4), numbersFor(" 2 , 4 "), "whitespace is tolerated")
            assertEquals(listOf(1, 2), numbersFor("1-2,nonsense"), "an unparseable part is skipped")
        } finally {
            rangeDir.deleteRecursively()
        }
    }
}
