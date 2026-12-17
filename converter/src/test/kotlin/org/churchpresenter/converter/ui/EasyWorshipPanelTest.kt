@file:OptIn(ExperimentalTestApi::class)

package org.churchpresenter.converter.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.converter.song.EasyWorshipSong
import org.churchpresenter.converter.song.SongSection
import java.io.File
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The EasyWorship import panel: open a library, pick songs, choose a folder, import. */
class EasyWorshipPanelTest {

    private fun rtf(text: String) = "{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Arial;}}$text}"

    /** An EasyWorship 7 library of [titles], each with one verse. */
    private fun library(dir: File, vararg titles: String): File {
        val songsDb = File(dir, "Songs.db")
        DriverManager.getConnection("jdbc:sqlite:${songsDb.absolutePath}").use { c ->
            c.createStatement().use {
                it.executeUpdate(
                    "CREATE TABLE song (rowid INTEGER PRIMARY KEY, title TEXT, author TEXT, copyright TEXT, " +
                        "reference_number TEXT, vendor_id INTEGER)",
                )
            }
            c.prepareStatement(
                "INSERT INTO song (rowid, title, author, copyright, reference_number, vendor_id) " +
                    "VALUES (?, ?, ?, 'PD', '123', 0)",
            ).use { st ->
                titles.forEachIndexed { i, title ->
                    st.setInt(1, i + 1); st.setString(2, title); st.setString(3, "Author ${i + 1}")
                    st.executeUpdate()
                }
            }
        }
        DriverManager.getConnection("jdbc:sqlite:${File(dir, "SongWords.db").absolutePath}").use { c ->
            c.createStatement().use {
                it.executeUpdate("CREATE TABLE word (rowid INTEGER PRIMARY KEY, song_id INTEGER, words TEXT)")
            }
            c.prepareStatement("INSERT INTO word (song_id, words) VALUES (?, ?)").use { st ->
                titles.indices.forEach { i ->
                    st.setInt(1, i + 1)
                    st.setString(2, rtf("Verse 1\\par Line of song ${i + 1}\\par"))
                    st.executeUpdate()
                }
            }
        }
        return songsDb
    }

    private val source = SongSources.all.first { it.id == SongSources.EASYWORSHIP }

    @Test
    fun `filterSongs keeps the songs whose title or author holds the query, in any case`() {
        val songs = listOf(
            EasyWorshipSong("Amazing Grace", "Newton", "", "", emptyList<SongSection>()),
            EasyWorshipSong("How Great", "Hine", "", "", emptyList()),
        )
        assertEquals(listOf(0, 1), filterSongs(songs, "  "))
        assertEquals(listOf(0), filterSongs(songs, "grace"))
        assertEquals(listOf(1), filterSongs(songs, "HINE"))
        assertEquals(emptyList(), filterSongs(songs, "zzz"))
    }

    @Test
    fun `a library is read, its songs listed and picked, and the import writes them to the folder chosen`() =
        withTempDir("ew-panel") { dir ->
            val songsDb = library(dir, "Amazing Grace", "How Great Thou Art", "Be Thou My Vision")
            val destination = File(dir, "out").apply { mkdirs() }
            val pickers = FakePickers(files = listOf(songsDb), directory = destination)
            val converted = mutableListOf<String>()
            runComposeUiTest {
                setConverterContent(pickers) {
                    EasyWorshipPanel(source) { converted += it }
                }
                click(Strings.ewChooseFile)
                awaitShowing("Amazing Grace")
                assertTrue(isShowing(Strings.ewSelectedCount(3, 3)))

                click(Strings.ewSelectNone)
                assertTrue(isShowing(Strings.ewSelectedCount(0, 3)))
                click(Strings.ewSelectAll)
                assertTrue(isShowing(Strings.ewSelectedCount(3, 3)))

                click("Be Thou My Vision")
                assertTrue(isShowing(Strings.ewSelectedCount(2, 3)))
                click("Be Thou My Vision")
                assertTrue(isShowing(Strings.ewSelectedCount(3, 3)))

                onNodeWithText(Strings.ewSearch).performTextReplacement("grace")
                waitForIdle()
                assertTrue(!isShowing("How Great Thou Art"))
                click(Strings.ewSelectNone)
                onNodeWithText("grace").performTextReplacement("")
                waitForIdle()
                assertTrue(isShowing(Strings.ewSelectedCount(2, 3)))

                click(Strings.browse)
                click(Strings.ewImport(2))
                awaitShowing(Strings.ewImported(2, destination.absolutePath))
                assertEquals(listOf(SongSources.EASYWORSHIP), converted)
                assertEquals(2, destination.listFiles { f -> f.extension == "song" }?.size)
            }
        }

    @Test
    fun `a library with no songs says so`() = withTempDir("ew-panel-empty") { dir ->
        val songsDb = library(dir)
        runComposeUiTest {
            setConverterContent(FakePickers(files = listOf(songsDb))) { EasyWorshipPanel(source) {} }
            click(Strings.ewChooseFile)
            awaitShowing(Strings.ewNoSongs(songsDb.name))
        }
    }

    @Test
    fun `a file that is not a library shows why it could not be read`() = withTempDir("ew-panel-bad") { dir ->
        val bad = File(dir, "Songs.db").apply { writeText("not a database") }
        runComposeUiTest {
            setConverterContent(FakePickers(files = listOf(bad))) { EasyWorshipPanel(source) {} }
            click(Strings.ewChooseFile)
            waitUntil(timeoutMillis = UI_TIMEOUT_MS) { !isShowing(Strings.ewLoading) }
            assertTrue(!isShowing(Strings.ewSelectAll), "no song list for a file that could not be read")
        }
    }

    @Test
    fun `a folder can be chosen as the library, and the app's library is the destination when it has one`() =
        withTempDir("ew-panel-folder") { dir ->
            library(dir, "Only Song")
            val appSongs = File(dir, "appsongs")
            runComposeUiTest {
                setConverterContent(FakePickers(directory = dir)) {
                    CompositionLocalProvider(LocalSongLibraryDirectory provides appSongs.absolutePath) {
                        EasyWorshipPanel(source) {}
                    }
                }
                click(Strings.ewChooseFolder)
                awaitShowing("Only Song")
                assertTrue(isShowing(File(appSongs, "EasyWorship").absolutePath))
                click(Strings.ewImport(1))
                awaitShowing(Strings.ewImported(1, File(appSongs, "EasyWorship").absolutePath))
            }
        }
}
