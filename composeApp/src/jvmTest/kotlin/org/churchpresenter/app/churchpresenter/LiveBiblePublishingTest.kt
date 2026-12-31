@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.companionsurface.CompanionSatelliteViewModel
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.media.viewmodel.LocalMediaViewModel
import org.churchpresenter.server.LiveBibleText
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.ShortcutMap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class LiveBiblePublishingTest : MainDesktopComposeHarness() {

    private val verse = SelectedVerse(
        translationFileName = "test.spb",
        bookName = "Genesis",
        chapter = 1,
        verseNumber = 2,
        verseText = "And the earth was without form",
        bookId = 1,
    )
    private val next = verse.copy(verseNumber = 3, verseText = "And God said", bookId = 0)

    private fun PresenterManager.show(verse: SelectedVerse) {
        setSelectedVerses(listOf(verse))
        setDisplayedVerses(listOf(verse))
        setPresentingMode(Presenting.BIBLE)
    }

    @Test
    fun `a verse counts as on screen only while the Bible is live`() {
        val presenter = PresenterManager()
        presenter.setSelectedVerses(listOf(verse))
        presenter.setDisplayedVerses(listOf(verse))
        assertEquals(emptyList(), presenter.versesOnScreen())

        presenter.setPresentingMode(Presenting.BIBLE)
        assertEquals(listOf(verse), presenter.versesOnScreen())

        presenter.setPresentingMode(Presenting.NONE)
        assertEquals(emptyList(), presenter.versesOnScreen())
    }

    @Test
    fun `a verse still on its way to the output is not on screen yet`() {
        val presenter = PresenterManager().apply { show(verse) }

        presenter.setSelectedVerses(listOf(next))
        assertEquals(emptyList(), presenter.versesOnScreen())

        presenter.setDisplayedVerses(listOf(next))
        assertEquals(listOf(next), presenter.versesOnScreen())
    }

    @Test
    fun `on hold the verse the audience sees stays, not the one staged`() {
        val presenter = PresenterManager().apply { show(verse) }

        presenter.setBibleHold(true)
        presenter.setSelectedVerses(listOf(next))

        assertEquals(listOf(verse), presenter.versesOnScreen())
    }

    @Test
    fun `a translation without the verse is left out`() {
        val presenter = PresenterManager()
        val both = listOf(verse, verse.copy(translationFileName = "other.spb", verseText = ""))
        presenter.setSelectedVerses(both)
        presenter.setDisplayedVerses(both)
        presenter.setPresentingMode(Presenting.BIBLE)

        assertEquals(listOf(verse), presenter.versesOnScreen())
    }

    @Test
    fun `the copyright is the file header's, and blank without one or without a file`() {
        val bible = SpbFixture.spbFile(dir)
        val plain = File(dir, "plain.spb").apply { writeText("##Title: Plain\n1 Genesis 1\n-----\n") }

        assertEquals("public domain", bibleCopyright(bible))
        assertEquals("", bibleCopyright(plain))
        assertEquals("", bibleCopyright(File(dir, "missing.spb")))
    }

    @Test
    fun `each verse shown is published with its book's short name and copyright, and a clear keeps it`() =
        runComposeUiTest {
            SpbFixture.spbFile(dir)
            val settings = settings().copy(
                bibleSettings = BibleSettings(storageDirectory = dir.absolutePath)
                    .withTranslations(listOf(BibleTranslationSettings(fileName = "test.spb"))),
            )
            val presenter = PresenterManager()
            val published = mutableListOf<List<LiveBibleText>>()
            var loaded = 0
            setContent {
                CompositionLocalProvider(
                    LocalShortcuts provides ShortcutMap.from(settings.keyboardShortcutSettings),
                    LocalMediaViewModel provides null,
                ) {
                    MaterialTheme {
                        MainDesktop(
                            appSettings = settings,
                            presenterManager = presenter,
                            companionSatelliteViewModel = CompanionSatelliteViewModel(),
                            live = LiveOutputCallbacks(
                                presenting = {},
                                onVerseSelected = {},
                                onSongItemSelected = {},
                                devMode = false,
                            ),
                            publish = MainDesktopPublishers(
                                onBibleTranslationsLoaded = { loaded = it },
                                onLiveBibleChanged = { published += it },
                            ),
                        )
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) { loaded == 1 }

            presenter.show(verse)
            waitUntil(timeoutMillis = 10_000) { published.isNotEmpty() }
            assertEquals(listOf(LiveBibleText(verse, "Gen", "public domain")), published.last())

            presenter.setPresentingMode(Presenting.NONE)
            waitForIdle()
            assertEquals(1, published.size)

            // Sent by a remote, which names the book but not its number.
            presenter.show(next)
            waitUntil(timeoutMillis = 10_000) { published.size == 2 }
            assertEquals(listOf(LiveBibleText(next, "Gen", "public domain")), published.last())
        }
}
