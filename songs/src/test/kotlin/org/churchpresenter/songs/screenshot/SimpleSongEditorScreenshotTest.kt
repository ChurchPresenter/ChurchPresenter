@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.songs.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.SongItem
import org.churchpresenter.core.models.songs.SongTextOverrides
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.sharedui.screenshot.bothThemes
import org.churchpresenter.sharedui.screenshot.captureTo
import org.churchpresenter.songs.SLIDE_CARD_TAG
import org.churchpresenter.songs.SimpleSongEditorContent
import org.churchpresenter.songs.SongsFolderPrompt
import org.churchpresenter.songs.SongsFolderPromptDialog
import org.churchpresenter.theme.ChurchPresenterTheme
import kotlin.test.Test

class SimpleSongEditorScreenshotTest {

    private fun shoot(
        name: String,
        song: SongItem = amazingGrace(),
        existingSongs: List<SongItem> = emptyList(),
        isNewSong: Boolean = false,
        saveError: String? = null,
        appSettings: AppSettings? = OUTPUTS,
        folderPrompt: SongsFolderPrompt? = null,
        rootIndex: Int = 0,
        keepHover: Boolean = false,
        drive: ComposeUiTest.() -> Unit = {},
    ) = bothThemes(SECTION, name) { mode, file ->
        runComposeUiTest {
            setContent {
                PinnedFonts {
                    ChurchPresenterTheme(themeMode = mode) {
                        Box(Modifier.size(1280.dp, 820.dp)) {
                            SimpleSongEditorContent(
                                song = song,
                                songbooks = listOf("Hymnal", "Chorus Book", "Christmas"),
                                existingSongs = existingSongs,
                                isNewSong = isNewSong,
                                theme = mode,
                                onDismiss = {},
                                onSave = {},
                                onUseFullEditor = {},
                                saveError = saveError,
                                appSettings = appSettings,
                            )
                            SongsFolderPromptDialog(folderPrompt)
                        }
                    }
                }
            }
            drive()
            waitForIdle()
            captureTo(file, rootIndex, keepHover)
        }
    }

    @Test
    fun `editing a song`() = shoot("editing")

    @Test
    fun `a brand new song`() = shoot("new_song", song = blankSong(), isNewSong = true)

    @Test
    fun `the Slides tab with its second slide picked`() = shoot("slides_tab") {
        onNodeWithText("Slides").performClick()
        waitForIdle()
        onNodeWithTag(SLIDE_CARD_TAG + 1).performClick()
    }

    @Test
    fun `a slide card under the pointer`() = shoot("slide_hovered", keepHover = true) {
        onNodeWithText("Slides").performClick()
        waitForIdle()
        onNodeWithTag(SLIDE_CARD_TAG + 2).performMouseInput { moveTo(center) }
        waitForIdle()
    }

    @Test
    fun `a song with its own look`() = shoot(
        "own_look",
        song = amazingGrace().copy(
            textOverrides = SongTextOverrides(
                color = "#FFD54F",
                sizePercent = 80,
                bold = true,
                italic = true,
                underline = true,
                shadow = true,
                outline = true,
                alignment = SongTextOverrides.ALIGN_LEFT,
                autoSize = true,
            ),
        ),
    )

    @Test
    fun `the color picker open`() = shoot("color_picker", rootIndex = 1) {
        onAllNodesWithContentDescription("Choose Color").onFirst().performClick()
        waitForIdle()
    }

    @Test
    fun `a number already taken in the songbook`() = shoot(
        "duplicate_number",
        song = amazingGrace().copy(sourceFile = ""),
        isNewSong = true,
        existingSongs = listOf(amazingGrace()),
    )

    @Test
    fun `a save that failed`() = shoot("save_error", saveError = "The song could not be saved: the disk is full")

    @Test
    fun `no output to preview on`() = shoot("no_preview", appSettings = null)

    @Test
    fun `asked for a songs folder`() =
        shoot("folder_prompt", folderPrompt = SongsFolderPrompt({}, {}), rootIndex = 1)

    private fun amazingGrace() = SongItem(
        number = "42",
        title = "Amazing Grace",
        songbook = "Hymnal",
        author = "John Newton",
        ccliNumber = "22025",
        lyrics = listOf(
            "[Verse 1]",
            "Amazing grace how sweet the sound",
            "That saved a wretch like me",
            "[---]",
            "I once was lost but now am found",
            "Was blind but now I see",
            "{Chorus}",
            "Praise the Lord, praise the Lord",
            "Let the earth hear His voice",
            "[Verse 2]",
            "'Twas grace that taught my heart to fear",
            "And grace my fears relieved",
        ),
        sourceFile = "/songs/hymnal/42.sps",
    )

    private fun blankSong() =
        SongItem(number = "", title = "", songbook = "", lyrics = emptyList(), sourceFile = "")

    private companion object {
        const val SECTION = "simpleSongEditor"

        val OUTPUTS = AppSettings(
            projectionSettings = ProjectionSettings(
                outputProfiles = listOf(OutputProfile(id = "main", name = "Main")),
                screenAssignments = listOf(ScreenAssignment(activeProfileId = "main")),
            ),
        )
    }
}
