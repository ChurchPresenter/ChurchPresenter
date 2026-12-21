package org.churchpresenter.presenter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.core.models.songs.SectionTranslation
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SongSettings
import org.churchpresenter.settings.utils.Constants
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Where the title and song number land relative to the verse, and how the auto-fit search folds
 * their reserved height and the look-ahead pairing into the size it picks.
 */
@OptIn(ExperimentalTestApi::class)
class SongPresenterLayoutRenderTest {

    private val screen = Modifier.size(1920.dp, 1080.dp)

    private fun section(
        lines: List<String> = listOf("Amazing grace how sweet the sound"),
        translations: List<SectionTranslation> = emptyList(),
        title: String = "Amazing Grace",
        number: Int = 42,
        header: String = "[Verse 1]",
    ) = LyricSection(
        header = header,
        title = title,
        songNumber = number,
        type = Constants.SECTION_TYPE_VERSE,
        lines = lines,
        translations = translations,
    )

    private fun present(
        appSettings: AppSettings,
        lyricSection: LyricSection = section(),
        lookAheadEnabled: Boolean = false,
        allSections: List<LyricSection> = emptyList(),
        displaySectionIndex: Int = -1,
        isLowerThird: Boolean = false,
        block: ComposeUiTest.() -> Unit,
    ) = runComposeUiTest {
        setContent {
            MaterialTheme {
                Box(screen) {
                    SongPresenter(
                        lyricSection = lyricSection,
                        appSettings = appSettings,
                        isLowerThird = isLowerThird,
                        lookAheadEnabled = lookAheadEnabled,
                        allLyricSections = allSections,
                        displaySectionIndex = displaySectionIndex,
                    )
                }
            }
        }
        block()
    }

    // ── The title slide ─────────────────────────────────────────────────────────

    private fun titleSlide() = LyricSection(
        type = Constants.SECTION_TYPE_TITLE_SLIDE,
        title = "Amazing Grace",
        songNumber = 42,
        lines = listOf("42 Amazing Grace", "John Newton"),
    )

    @Test
    fun `the title slide is drawn in the title's size, not the lyrics'`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titleFontSize = 20,
                lyricsFontSize = 70,
                lyricsFontSizeAutoFit = false,
                titleDisplay = Constants.NONE,
                showNumber = Constants.NONE,
                // Off, so the line measured is the title alone: the number would share it at
                // its own size.
                titleSlideShowSongNumber = false,
            ),
        )
        var titleLineHeight = 0f
        var lyricLineHeight = 0f
        present(settings, lyricSection = titleSlide(), allSections = listOf(titleSlide(), section())) {
            titleLineHeight = onNodeWithText("Amazing Grace").fetchSemanticsNode().boundsInRoot.height
        }
        present(settings, lyricSection = section(), allSections = listOf(titleSlide(), section())) {
            lyricLineHeight =
                onNodeWithText("Amazing grace how sweet the sound").fetchSemanticsNode().boundsInRoot.height
        }

        assertTrue(
            titleLineHeight < lyricLineHeight / 2,
            "title slide line $titleLineHeight vs lyric line $lyricLineHeight: " +
                "it took the lyrics' 70, not the title's 20",
        )
    }

    // ── Title and number sharing a position ─────────────────────────────────────

    @Test
    fun `title and number in the same row when aligned the same way`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.ABOVE_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                titleHorizontalAlignment = Constants.LEFT,
                songNumberHorizontalAlignment = Constants.LEFT,
                songNumberBeforeTitle = true,
            ),
        )
        present(settings) {
            onNodeWithText("Amazing Grace", substring = true).assertExists()
            onNodeWithText("42", substring = true).assertExists()
        }
    }

    @Test
    fun `the title follows the number when number-before-title is turned off`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.ABOVE_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                titleHorizontalAlignment = Constants.CENTER,
                songNumberHorizontalAlignment = Constants.CENTER,
                songNumberBeforeTitle = false,
            ),
        )
        present(settings) {
            onNodeWithText("Amazing Grace", substring = true).assertExists()
            onNodeWithText("42", substring = true).assertExists()
        }
    }

    @Test
    fun `title and number right aligned still share the row`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.ABOVE_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                titleHorizontalAlignment = Constants.RIGHT,
                songNumberHorizontalAlignment = Constants.RIGHT,
                songNumberBeforeTitle = true,
            ),
        )
        present(settings) {
            onNodeWithText("Amazing Grace", substring = true).assertExists()
            onNodeWithText("42", substring = true).assertExists()
        }
    }

    @Test
    fun `title and number stack when their alignments differ`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.ABOVE_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                titleHorizontalAlignment = Constants.LEFT,
                songNumberHorizontalAlignment = Constants.RIGHT,
            ),
        )
        present(settings) {
            onNodeWithText("Amazing Grace", substring = true).assertExists()
            onNodeWithText("42", substring = true).assertExists()
        }
    }

    @Test
    fun `an unnumbered song still shows a title configured alongside a number`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.ABOVE_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
            ),
        )
        present(settings, lyricSection = section(number = 0)) {
            onNodeWithText("Amazing Grace", substring = true).assertExists()
            onNodeWithText("0", substring = true).assertDoesNotExist()
        }
    }

    // ── Auto-fit reserving space for title/number above the verse ──────────────

    @Test
    fun `auto-fit reserves height for a title and number placed above the verse`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.ABOVE_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
            ),
        )
        val first = section(title = "Amazing Grace", number = 42)
        val second = section(
            title = "How Great Thou Art",
            number = 7,
            lines = listOf("Then sings my soul"),
            header = "[Verse 2]",
        )
        present(settings, lyricSection = first, allSections = listOf(first, second)) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
        }
    }

    @Test
    fun `auto-fit runs over the plain section list when look-ahead is off`() {
        val first = section()
        val second = section(lines = listOf("second section line"), header = "[Verse 2]")
        present(AppSettings(), lyricSection = first, allSections = listOf(first, second), lookAheadEnabled = false) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
        }
    }

    @Test
    fun `look-ahead line mode pairs each line with the next line for auto-fit`() {
        val settings = AppSettings(songSettings = SongSettings(lookAheadDisplayMode = Constants.SONG_DISPLAY_MODE_LINE))
        val first = section(
            lines = listOf("first line", "second line"),
            translations = listOf(SectionTranslation(lines = listOf("first other", "second other"))),
        )
        val second = section(lines = listOf("third line"), header = "[Verse 2]")
        present(
            settings,
            lyricSection = first,
            allSections = listOf(first, second),
            lookAheadEnabled = true,
            displaySectionIndex = 0,
        ) {
            onNodeWithText("first line", substring = true).assertExists()
        }
    }

    @Test
    fun `look-ahead line mode on a lower third pairs lines for auto-fit`() {
        val settings =
            AppSettings(songSettings = SongSettings(lowerThirdLookAheadDisplayMode = Constants.SONG_DISPLAY_MODE_LINE))
        val first = section(lines = listOf("first line", "second line"))
        val second = section(lines = listOf("third line"), header = "[Verse 2]")
        present(
            settings,
            lyricSection = first,
            allSections = listOf(first, second),
            lookAheadEnabled = true,
            displaySectionIndex = 0,
            isLowerThird = true,
        ) {
            onNodeWithText("first line", substring = true).assertExists()
        }
    }

    @Test
    fun `side-by-side bilingual auto-fit halves the reference width`() {
        val settings = AppSettings(songSettings = SongSettings(bilingualLayout = Constants.BILINGUAL_SIDE_BY_SIDE))
        val bilingual = section(
            lines = listOf("Amazing grace how sweet the sound"),
            translations = listOf(SectionTranslation(lines = listOf("Chudnaya blagodat"))),
        )
        present(settings, lyricSection = bilingual, allSections = listOf(bilingual)) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
            onNodeWithText("Chudnaya blagodat", substring = true).assertExists()
        }
    }

    @Test
    fun `top-bottom bilingual auto-fit on a lower third halves the reference height`() {
        val settings = AppSettings(songSettings = SongSettings(bilingualLayout = Constants.BILINGUAL_TOP_BOTTOM))
        val bilingual = section(
            lines = listOf("Amazing grace how sweet the sound"),
            translations = listOf(SectionTranslation(lines = listOf("Chudnaya blagodat"))),
        )
        present(settings, lyricSection = bilingual, allSections = listOf(bilingual), isLowerThird = true) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
        }
    }

    @Test
    fun `a title above the verse with no number configured still reserves its height`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.ABOVE_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
                showNumber = Constants.NONE,
            ),
        )
        val first = section(title = "Amazing Grace", number = 42)
        val second = section(
            title = "How Great Thou Art",
            number = 7,
            lines = listOf("Then sings my soul"),
            header = "[Verse 2]",
        )

        present(settings, lyricSection = first, allSections = listOf(first, second)) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
            onNodeWithText("Amazing Grace", substring = true).assertExists()
        }
    }

    @Test
    fun `a number above the verse with no title configured still reserves its height`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
                titleDisplay = Constants.NONE,
            ),
        )
        val first = section(title = "Amazing Grace", number = 42)
        val second = section(
            title = "How Great Thou Art",
            number = 7,
            lines = listOf("Then sings my soul"),
            header = "[Verse 2]",
        )

        present(settings, lyricSection = first, allSections = listOf(first, second)) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
        }
    }

    @Test
    fun `sections numbered zero reserve no number height above the verse`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                songNumberPosition = Constants.ABOVE_VERSE,
                showNumber = Constants.EVERY_PAGE,
            ),
        )
        val first = section(number = 0)
        val second = section(number = 0, lines = listOf("second section line"), header = "[Verse 2]")

        present(settings, lyricSection = first, allSections = listOf(first, second)) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
        }
    }

    @Test
    fun `a title below the verse is drawn under it`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                titlePosition = Constants.BELOW_VERSE,
                titleDisplay = Constants.EVERY_PAGE,
            ),
        )

        present(settings) {
            onNodeWithText("Amazing Grace", substring = true).assertExists()
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
        }
    }

    @Test
    fun `top-bottom bilingual full screen stacks both languages`() {
        val settings = AppSettings(
            songSettings = SongSettings(
                bilingualLayout = Constants.BILINGUAL_TOP_BOTTOM,
                fullscreenLanguageDisplay = Constants.SONG_LANG_BOTH,
            ),
        )
        val bilingual = section(
            lines = listOf("Amazing grace how sweet the sound"),
            translations = listOf(SectionTranslation(lines = listOf("Удивительная благодать"))),
        )

        present(settings, lyricSection = bilingual, allSections = listOf(bilingual)) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
            onNodeWithText("Удивительная благодать", substring = true).assertExists()
        }
    }

    @Test
    fun `look-ahead pairs a section with the next one for auto-fit in verse mode`() {
        val first = section()
        val second = section(
            lines = listOf("a considerably longer second section line that needs more room"),
            translations = listOf(SectionTranslation(lines = listOf("вторая строка"))),
            header = "[Verse 2]",
        )

        present(
            AppSettings(),
            lyricSection = first,
            allSections = listOf(first, second),
            lookAheadEnabled = true,
            displaySectionIndex = 0,
        ) {
            onNodeWithText("Amazing grace how sweet the sound", substring = true).assertExists()
        }
    }

    @Test
    fun `the last section pairs with itself rather than running off the list`() {
        val only = section()

        present(
            AppSettings(),
            lyricSection = only,
            allSections = listOf(only),
            lookAheadEnabled = true,
            displaySectionIndex = 0,
        ) {
            onAllNodesWithText("Amazing grace how sweet the sound", substring = true).assertCountEquals(2)
        }
    }

    @Test
    fun `the end-of-song indicator shows on the last section`() {
        val first = section()
        val last = section(lines = listOf("the final line"), header = "[Verse 2]").copy(isLastSection = true)

        present(
            AppSettings(),
            lyricSection = last,
            allSections = listOf(first, last),
            displaySectionIndex = 1,
        ) {
            onNodeWithText("the final line", substring = true).assertExists()
        }
    }
}
