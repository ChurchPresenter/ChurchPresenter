package org.churchpresenter.bibleengine.version

import org.churchpresenter.bibleengine.Config
import org.churchpresenter.bibleengine.bible.Script
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Versions worded too alike to tell apart: named together, ranked, and shared out. */
class VersionDetectorGroupTest {

    // Two near-twins (KJ and its update differ in one word) and one unrelated rendering.
    private val shared = "shepherd pasture water valley table cup"
    private val twins = "verily thee thou hath saith behold wherefore unto"
    private val old = "$shared $twins leadeth"
    private val updated = "$shared $twins leads"
    private val modern = "$shared truly yourself yours possesses declares look therefore toward"

    private val codes = (1..12).map { "B019C023V%03d".format(it) }
    private val corpus = MapVersionCorpus(
        codes.associateWith { listOf(candidate("KJV", old), candidate("UKJV", updated), candidate("NASB", modern)) },
    )

    /** Both twins' wording, none of what tells them apart. */
    private val either = "$shared $twins"

    private val changes = mutableListOf<String?>()
    private var next = 0
    private val savedMaxNamed = Config.versionMaxNamed

    @BeforeTest fun reset() {
        next = 0
        changes.clear()
    }

    @AfterTest fun restore() {
        Config.versionMaxNamed = savedMaxNamed
    }

    private fun detector(from: VersionCorpus = corpus) = VersionDetector(
        corpus = { from },
        clock = { 1_000L },
        onVerdictChanged = { changes.add(it?.label) },
        scoringExecutor = { it.run() },
    )

    private fun VersionDetector.read(spoken: String, times: Int = 2) = repeat(times) {
        observe(codes[next++], anchorText = old, spoken = spoken, script = Script.LATIN)
    }

    @Test fun `versions the reading cannot separate are named together`() {
        val d = detector()
        d.read(either)

        val verdict = assertNotNull(d.verdict())
        assertEquals("KJV / UKJV", verdict.label)
        assertEquals(listOf("ENG_KJV", "ENG_UKJV"), verdict.ids)
        assertEquals("ENG_KJV", verdict.id)
    }

    @Test fun `each name carries its share of the evidence, strongest first`() {
        val d = detector()
        d.read(either)
        d.read("$either leadeth", times = 1)

        val verdict = assertNotNull(d.verdict())
        assertEquals(verdict.ids.size, verdict.shares.size)
        assertEquals(verdict.shares.sortedDescending(), verdict.shares)
        assertTrue(verdict.shares.sum() <= 100, verdict.shares.toString())
        assertTrue(verdict.shares.first() > verdict.shares.last(), verdict.shares.toString())
    }

    @Test fun `more versions than may be named is no answer`() {
        Config.versionMaxNamed = 1
        val d = detector()
        d.read(either)

        assertNull(d.verdict())
    }

    @Test fun `an answer narrows once the reading separates the names`() {
        val d = detector()
        d.read(either)
        d.read(old, times = 3)

        assertEquals("KJV", assertNotNull(d.verdict()).label)
        assertEquals(listOf<String?>("KJV / UKJV", "KJV"), changes)
    }

    @Test fun `weaker evidence never adds a name back, but does move the shares`() {
        val d = detector()
        d.read(old, times = 3)
        val before = assertNotNull(d.verdict())
        assertEquals("KJV", before.label)

        d.read(either, times = 6)

        val after = assertNotNull(d.verdict())
        assertEquals("KJV", after.label)
        assertTrue(after.shares.single() < before.shares.single(), "${before.shares} to ${after.shares}")
        assertEquals(listOf<String?>("KJV"), changes)
    }

    @Test fun `another version replaces the names once it clearly leads`() {
        val d = detector()
        d.read(either)
        d.read(modern, times = 6)

        assertEquals("NASB", assertNotNull(d.verdict()).label)
    }

    @Test fun `the only installed version has no share to report`() {
        val sole = MapVersionCorpus(codes.associateWith { listOf(candidate("KJV", old)) })
        val d = detector(sole)
        d.read(old, times = 4)

        assertEquals(emptyList(), assertNotNull(d.verdict()).shares)
    }
}
