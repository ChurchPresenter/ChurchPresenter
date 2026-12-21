package org.churchpresenter.bibletab

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.bible.SpbFixture.Book
import org.churchpresenter.bible.SpbFixture.Verse
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.sharedui.utils.TrainingDataLogger
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Suggestions listed while one Bible is primary stay the same references after a swap to a Bible with
 * another book order and Psalm numbering. TRACE: 2026-12-09 — 1 Peter 5:8, detected under KJV, was
 * logged as 2 Thessalonians 5:8 once the Synodal Bible was primary.
 */
class BibleDetectionBibleSwapTest {

    private lateinit var dir: File
    private lateinit var vm: BibleViewModel

    // Canonical order, and the Synodal order that puts the general letters before Romans. The Synodal
    // module also numbers Psalm 23 as 22.
    private val english = SpbFixture.buildContent(
        title = "English",
        books = listOf(Book(19, "Psalms", 150), Book(45, "Romans", 16), Book(60, "1 Peter", 5)),
        verses = listOf(
            Verse(19, 23, 1, "The LORD is my shepherd."),
            Verse(45, 8, 28, "All things work together for good."),
            Verse(45, 8, 29, "For whom he did foreknow."),
            Verse(60, 5, 8, "Be sober, be vigilant."),
        ),
    )
    private val synodal = SpbFixture.buildContent(
        title = "Synodal",
        books = listOf(Book(19, "Псалтирь", 150), Book(60, "1-е Петра", 5), Book(45, "Римлянам", 16)),
        verses = listOf(
            Verse(19, 22, 1, "Господь — Пастырь мой.", codeChapter = 23),
            Verse(60, 5, 8, "Трезвитесь, бодрствуйте."),
            Verse(45, 8, 28, "Любящим Бога все содействует ко благу."),
            Verse(45, 8, 29, "Ибо кого Он предузнал."),
        ),
    )

    private fun settings(primary: String) =
        AppSettings(bibleSettings = BibleSettings(storageDirectory = dir.absolutePath, primaryBible = primary))

    private val logDir = File(System.getProperty("user.home"), ".churchpresenter/bible-stt-logs")

    @BeforeTest
    fun setUp() {
        TrainingDataLogger.flush()
        logDir.listFiles()?.forEach { it.delete() }
        dir = Files.createTempDirectory("cp-bible-swap").toFile()
        SpbFixture.spbFile(dir, name = "english.spb", content = english)
        SpbFixture.spbFile(dir, name = "synodal.spb", content = synodal)
        vm = BibleViewModel(settings("english.spb"))
        awaitUntil { vm.books.value.firstOrNull() == "Psalms" && vm.isFullyLoaded }
    }

    @AfterTest
    fun tearDown() {
        TrainingDataLogger.sessionId = null
        dir.deleteRecursively()
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("timed out")
            Thread.sleep(10)
        }
    }

    private fun detect(book: Int, chapter: Int, verse: Int) = vm.onEngineScripture(
        EngineScripture(
            book,
            chapter,
            verse,
            null,
            "",
            "reverse",
            canonicalCodeStart = "B%03dC%03dV%03d".format(book, chapter, verse),
        ),
    )

    private fun listed() =
        vm.detectedReferences.value.map { vm.books.value[it.bookIndex] to (it.chapter to it.verseStart) }

    @Test
    fun `suggestions follow a swap to a Bible with another book order`() {
        detect(60, 5, 8)
        detect(45, 8, 28)
        detect(19, 23, 1)
        assertEquals(
            listOf("Psalms" to (23 to 1), "Romans" to (8 to 28), "1 Peter" to (5 to 8)),
            listed(),
        )

        vm.updateSettings(settings("synodal.spb"))
        awaitUntil { vm.books.value.firstOrNull() == "Псалтирь" && vm.isFullyLoaded }

        assertEquals(
            listOf("Псалтирь" to (22 to 1), "Римлянам" to (8 to 28), "1-е Петра" to (5 to 8)),
            listed(),
        )
        assertEquals(
            listOf("Псалтирь 22:1", "Римлянам 8:28", "1-е Петра 5:8"),
            vm.detectedReferences.value.map { it.label },
        )
    }

    @Test
    fun `a suggestion dismissed after a swap is logged as the verse the engine sent`() {
        TrainingDataLogger.sessionId = "swap-outcome"
        detect(60, 5, 8)
        vm.updateSettings(settings("synodal.spb"))
        awaitUntil { vm.books.value.firstOrNull() == "Псалтирь" && vm.isFullyLoaded }

        vm.clearDetectedReferences()

        TrainingDataLogger.flush()
        val file = logDir.listFiles()?.firstOrNull { it.name.startsWith("suggestion-outcomes-") }
            ?: throw AssertionError("no suggestion-outcomes log in $logDir")
        val row = file.readLines().filter { it.isNotBlank() }
            .map { Json.parseToJsonElement(it) as JsonObject }
            .last { it["suggestedBook"] != null }
        val logged = Triple(row.str("suggestedBook"), row.str("suggestedChapter"), row.str("suggestedVerse"))
        assertEquals(Triple("60", "5", "8"), logged)
    }

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.content

    @Test
    fun `the rest of the list survives a swap`() {
        // No canonical code: placed from the numbers the engine sent.
        vm.onEngineScripture(EngineScripture(60, 5, 8, null, "", "reverse"))
        // A range keeps its end verse.
        vm.onEngineScripture(
            EngineScripture(
                45,
                8,
                28,
                29,
                "",
                "reverse",
                canonicalCodeStart = "B045C008V028",
                canonicalCodeEnd = "B045C008V029",
            ),
        )
        detect(19, 23, 1)
        val accepted = vm.detectedReferences.value.first()
        vm.applyDetectedReference(accepted)
        // Made by hand, with no engine reference: kept as it is.
        vm.addDetection(DetectedReference(0, 1, 1, null, label = "kept", key = "kept"))

        vm.updateSettings(settings("synodal.spb"))
        awaitUntil { vm.books.value.firstOrNull() == "Псалтирь" && vm.isFullyLoaded }

        val refs = vm.detectedReferences.value
        assertEquals(listOf("kept", "Псалтирь 22:1", "Римлянам 8:28-29", "1-е Петра 5:8"), refs.map { it.label })
        // The accepted suggestion is still the one acted on, under its new key.
        assertEquals(setOf(refs[1].key), vm.actedDetectionKeys.toSet())

        // Placing an unchanged list again changes nothing.
        vm.placeDetectionsIn(vm.primaryBible.value!!)
        assertEquals(refs, vm.detectedReferences.value)
    }

    @Test
    fun `a suggestion the new Bible has no book for is dropped`() {
        File(dir, "synodal.spb").writeText(
            SpbFixture.buildContent(
                title = "Synodal",
                books = listOf(Book(19, "Псалтирь", 150)),
                verses = listOf(Verse(19, 22, 1, "Господь — Пастырь мой.", codeChapter = 23)),
            ),
        )
        detect(60, 5, 8)
        detect(19, 23, 1)

        vm.updateSettings(settings("synodal.spb"))
        awaitUntil { vm.books.value.firstOrNull() == "Псалтирь" && vm.isFullyLoaded }

        assertEquals(listOf("Псалтирь" to (22 to 1)), listed())
    }
}
