@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.core.models.songs.SongFileParser
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The tab given nothing but what it cannot do without: the library and the title slide. Every other
 * parameter has a do-nothing default -- no editor, no schedule, no output callbacks -- and a host that
 * leaves them out (a preview, a second window) must still get a tab whose list, lyrics and Go Live
 * work, rather than one that fails on the first click for want of a callback.
 */
class SongsTabDefaultsTest {

    @Test
    fun `a tab given only its library lists, selects and goes live without any callbacks`() = runComposeUiTest {
        val dir = Files.createTempDirectory("cp-songs-defaults").toFile()
        val vm: SongsViewModel
        try {
            val book = File(dir, "Hymnal").apply { mkdirs() }
            SongFileParser().writeSongFile(
                SongItem(
                    number = "1",
                    title = "Plain Song",
                    songbook = "Hymnal",
                    lyrics = listOf("[Verse 1]", "a plain line to sing"),
                ),
                File(book, "1 - Plain Song.song").absolutePath,
            )
            val settings = AppSettings().withSongsEverywhere(SongSettings(storageDirectory = dir.absolutePath))
            vm = SongsViewModel(
                settings,
                dispatcher = Dispatchers.Unconfined,
                ioDispatcher = Dispatchers.Unconfined,
                enableFolderWatcher = false,
            )
            setContent {
                PinnedFonts {
                    MaterialTheme {
                        SongsTab(
                            viewModel = vm,
                            appSettings = settings,
                            onSongItemSelected = {},
                            titleSlideFor = ::fakeTitleSlide,
                        )
                    }
                }
            }
            waitForIdle()

            assertTrue(shows("Plain Song"), rendered().toString())
            onAllNodes(hasText("Plain Song"))[0].performClick()
            waitForIdle()
            onAllNodes(hasContentDescription("Go Live"))[0].performClick()
            waitForIdle()

            assertEquals(1, vm.filteredSongItems.value.size)
            assertTrue(rendered().any { "a plain line to sing" in it }, "the lyrics are shown: ${rendered()}")
        } finally {
            dir.deleteRecursively()
        }
    }
}
