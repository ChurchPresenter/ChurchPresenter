@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.flow.MutableSharedFlow
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.churchpresenter.bible.SpbFixture
import org.churchpresenter.companionsurface.CompanionSatelliteViewModel
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.media.viewmodel.LocalMediaViewModel
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import org.churchpresenter.settings.BibleTranslationSettings
import org.churchpresenter.settings.swapBibleTranslations
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.utils.LocalShortcuts
import org.churchpresenter.sharedui.utils.ShortcutMap
import java.awt.Rectangle
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Two pieces of the root's wiring that only run with real content in place: a deck published to
 * the phones once remote control is switched on ([ContentPublishWiring]), and a schedule verse put
 * live while the Bible tab is hidden, which the root resolves in the tab's place ([BibleWiring]).
 */
class MainDesktopPublishAndVerseWiringTest : MainDesktopComposeHarness() {

    private class Published {
        /** Deck id and how many slides it had loaded when the change was reported. */
        val slideChanges = mutableListOf<Pair<String, Int>>()
        val slidesLoaded = mutableListOf<Pair<String, Int>>()
        val versesLive = mutableListOf<List<SelectedVerse>>()
        val presented = mutableListOf<Presenting>()
    }

    private fun ComposeUiTest.compose(
        settings: MutableState<AppSettings>,
        published: Published,
        upload: MutableSharedFlow<File> = MutableSharedFlow(extraBufferCapacity = 4),
        onActions: (ScheduleActions) -> Unit = {},
        presenter: PresenterManager = PresenterManager(),
    ) {
        setContent {
            CompositionLocalProvider(
                LocalShortcuts provides ShortcutMap.from(settings.value.keyboardShortcutSettings),
                LocalMediaViewModel provides null,
            ) {
                MaterialTheme {
                    MainDesktop(
                        appSettings = settings.value,
                        presenterManager = presenter,
                        companionSatelliteViewModel = CompanionSatelliteViewModel(),
                        live = LiveOutputCallbacks(
                            presenting = { published.presented += it },
                            onVerseSelected = { published.versesLive += it },
                            onSongItemSelected = {},
                            devMode = false,
                        ),
                        publish = MainDesktopPublishers(
                            onScheduleActionsReady = onActions,
                            onSlideChanged = { id, _, total, _ -> published.slideChanges += id to total },
                            onPresentationSlidesLoaded = { id, _, _, _, slides, _ ->
                                published.slidesLoaded += id to slides.size
                            },
                        ),
                        flows = RemoteControlFlows(uploadPresentationFlow = upload),
                    )
                }
            }
        }
        waitForIdle()
    }

    private fun deck(slides: Int): File {
        val file = File(dir, "Sermon.pptx")
        XMLSlideShow().use { ppt ->
            repeat(slides) { index ->
                ppt.createSlide().createTextBox().apply {
                    anchor = Rectangle(50, 50, 500, 120)
                    text = "Slide ${index + 1}"
                }
            }
            file.outputStream().use { ppt.write(it) }
        }
        return file
    }

    @Test
    fun `an uploaded deck loads without opening the Presentation tab unless the setting says so`() =
        runComposeUiTest {
            val settings = mutableStateOf(settings())
            val published = Published()
            val upload = MutableSharedFlow<File>(extraBufferCapacity = 4)
            compose(settings, published, upload)

            val file = deck(slides = 2)
            upload.tryEmit(file)
            waitUntil(timeoutMillis = 10_000) { stableFileId(file) to 2 in published.slideChanges }
            waitForIdle()
            assertEquals(
                emptyList(),
                published.slidesLoaded,
                "the tab, which reports a loaded deck, was never opened",
            )
        }

    @Test
    fun `a loaded deck reports its slide, and is handed to the phones once remote control is on`() =
        runComposeUiTest {
            // Opening the Presentation tab is what loads the deck here, and it is off by default
            val settings = mutableStateOf(
                settings().let { it.copy(serverSettings = it.serverSettings.copy(openTabOnDeckUpload = true)) },
            )
            val published = Published()
            val upload = MutableSharedFlow<File>(extraBufferCapacity = 4)
            compose(settings, published, upload)

            val file = deck(slides = 2)
            upload.tryEmit(file)
            // The slides load one by one, each reported as it lands; wait for the whole deck.
            waitUntil(timeoutMillis = 10_000) { stableFileId(file) to 2 in published.slideChanges }
            // An upload opens the Presentation tab, which reports the finished deck itself; wait for
            // that, so what follows is the root's own publish and not the tab's arriving late.
            waitUntil(timeoutMillis = 10_000) { stableFileId(file) to 2 in published.slidesLoaded }
            val before = published.slidesLoaded.size

            val remote = settings.value.presentationRemoteSettings.copy(remoteControlEnabled = true)
            settings.value = settings.value.copy(presentationRemoteSettings = remote)
            waitUntil(timeoutMillis = 10_000) { published.slidesLoaded.size > before }
            assertEquals(
                stableFileId(file) to 2,
                published.slidesLoaded.last(),
                "switching remote control on hands the deck over",
            )
        }

    private fun bibleSettings(): AppSettings {
        SpbFixture.spbFile(
            dir,
            name = "test.spb",
            content = SpbFixture.buildContent(
                title = "Test Bible",
                books = listOf(SpbFixture.Book(1, "Genesis", 1)),
                verses = (1..3).map { SpbFixture.Verse(1, 1, it, "Genesis one verse $it") },
            ),
        )
        return settings().copy(
            bibleSettings = BibleSettings(
                storageDirectory = dir.absolutePath,
                primaryBible = "test.spb",
                translations = listOf(BibleTranslationSettings(fileName = "test.spb")),
            ),
            hiddenTabs = setOf(Tabs.BIBLE.name),
        )
    }

    @Test
    fun `a schedule verse put live with the Bible tab hidden is resolved by the root`() = runComposeUiTest {
        val settings = mutableStateOf(bibleSettings())
        val published = Published()
        var actions = ScheduleActions()
        compose(settings, published, onActions = { actions = it })

        actions.addBibleVerse("Genesis", 1, 2, "Genesis one verse 2", "", 1)
        waitForIdle()
        takeLive("Genesis")
        waitUntil(timeoutMillis = 10_000) { published.versesLive.isNotEmpty() }
        assertEquals(2, published.versesLive.last().first().verseNumber)
        assertEquals(listOf(Presenting.BIBLE), published.presented, "and the output switched to it, once")
    }

    @Test
    fun `a swap made while the Bible tab is hidden puts the verse on air in the new order`() = runComposeUiTest {
        listOf("test.spb" to "first", "second.spb" to "second").forEach { (name, text) ->
            SpbFixture.spbFile(
                dir,
                name = name,
                content = SpbFixture.buildContent(
                    title = text,
                    books = listOf(SpbFixture.Book(1, "Genesis", 1)),
                    verses = (1..3).map { SpbFixture.Verse(1, 1, it, "$text verse $it") },
                ),
            )
        }
        val settings = mutableStateOf(
            settings().copy(
                bibleSettings = BibleSettings(storageDirectory = dir.absolutePath)
                    .withTranslations(listOf("test.spb", "second.spb").map { BibleTranslationSettings(fileName = it) }),
                hiddenTabs = setOf(Tabs.BIBLE.name),
            ),
        )
        val published = Published()
        val presenter = PresenterManager()
        var actions = ScheduleActions()
        compose(settings, published, onActions = { actions = it }, presenter = presenter)

        // Genesis 1:2 on air: resolved by the root, which also waits for the Bibles to be read
        actions.addBibleVerse("Genesis", 1, 2, "first verse 2", "", 1)
        waitForIdle()
        takeLive("Genesis")
        waitUntil(timeoutMillis = 10_000) { published.versesLive.isNotEmpty() }
        val onAir = published.versesLive.last()
        presenter.setSelectedVerses(onAir)
        presenter.setDisplayedVerses(onAir)
        presenter.setPresentingMode(Presenting.BIBLE)
        waitForIdle()
        val before = published.versesLive.size

        settings.value = settings.value.swapBibleTranslations()
        waitUntil(timeoutMillis = 10_000) { published.versesLive.size > before }

        val sent = published.versesLive.last()
        assertEquals(listOf("second.spb", "test.spb"), sent.map { it.translationFileName })
        assertEquals(setOf(2), sent.map { it.verseNumber }.toSet(), "the verse that was on air, and no other")
        assertEquals(listOf("second verse 2", "first verse 2"), sent.map { it.verseText })
    }

    @Test
    fun `a schedule verse that resolves to nothing is dropped rather than sent live`() = runComposeUiTest {
        val settings = mutableStateOf(settings().copy(hiddenTabs = setOf(Tabs.BIBLE.name)))
        val published = Published()
        var actions = ScheduleActions()
        compose(settings, published, onActions = { actions = it })

        actions.addBibleVerse("Genesis", 1, 2, "Genesis one verse 2", "", 1)
        waitForIdle()
        takeLive("Genesis")
        waitForIdle()
        assertTrue(published.versesLive.isEmpty(), "no Bible is loaded, so there is nothing to put live")
    }
}
