@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.appsettings.screenshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.churchpresenter.appsettings.AutoStartChange
import org.churchpresenter.appsettings.AutoStartManager
import org.churchpresenter.appsettings.AutoStartSwitch
import org.churchpresenter.appsettings.CHIPS_TOGGLE_TAG
import org.churchpresenter.appsettings.LocalAutoStart
import org.churchpresenter.appsettings.LocalDefaultCalendarFolder
import org.churchpresenter.appsettings.SystemSettingsTab
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.HelperSettings
import org.churchpresenter.settings.TabLabelMargin
import org.churchpresenter.settings.TabLabelStyle
import org.churchpresenter.sharedui.screenshot.PinnedFonts
import org.churchpresenter.sharedui.screenshot.bothThemes
import org.churchpresenter.sharedui.screenshot.captureTo
import org.churchpresenter.theme.ChurchPresenterTheme
import org.churchpresenter.theme.ThemeMode
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * The System tab of the settings dialog, in both themes.
 *
 * **Shot at the size the dialog actually opens at.** The tab lays its three cards out in two
 * columns once there is room for them — storage on the left, the switches and the settings-file
 * buttons on the right — and stacks them below that, so a capture at the test window's default size
 * would only ever show the layout nobody with a normal display sees. The wide shots are 1400x900,
 * the dialog's own size; the narrow pair pins the stacked fallback.
 *
 * Directories are real temp folders holding real files: the tab scans whatever path it is given and
 * draws what it finds, so a made-up path would only ever show the empty state.
 */
class SystemSettingsTabScreenshotTest {

    private val dirs = mutableListOf<File>()

    @AfterTest
    fun cleanUp() {
        dirs.forEach { it.deleteRecursively() }
        dirs.clear()
    }

    /**
     * The tab as it opens, at the top of its scroll.
     *
     * The window a capture comes from is a fixed size, so "the fold" here is that window's rather
     * than the options dialog's 1400x900 — the sections below it are reached by scrolling, exactly
     * as an operator reaches them.
     */
    private fun shoot(
        name: String,
        settings: AppSettings = AppSettings(),
        width: Int = WIDE_WIDTH,
        height: Int = WIDE_HEIGHT,
        autoStart: AutoStartSwitch = AutoStartManager,
        drive: ComposeUiTest.() -> Unit = {},
    ) = bothThemes(SECTION, name) { mode, file ->
        systemSettingsTab(settings, mode, width, height, autoStart) {
            drive()
            waitForIdle()
            captureTo(file)
        }
    }

    /** Shoots the stacked fallback, scrolling [label] into view first when it is below the fold. */
    private fun narrow(name: String, label: String? = null, settings: AppSettings = filledSettings()) =
        shoot(name, settings = settings, width = NARROW_WIDTH, height = NARROW_HEIGHT) {
            if (label != null) {
                onAllNodesWithText(label)[0].performScrollTo()
                waitForIdle()
            }
        }

    // ── What opens ──────────────────────────────────────────────────────────────────────────────

    @Test
    fun `as it opens, with nothing configured`() = shoot("top_empty")

    @Test
    fun `as it opens, with folders already set`() = shoot("top_filled", settings = filledSettings())

    /** A big library: the detected files fold to one line, and the old song files to three rows. */
    @Test
    fun `with many Bibles, songbooks and old song files`() = shoot("top_many_files", settings = manyFilesSettings()) {
        waitUntil(timeoutMillis = WAIT_MS) { onAllNodesWithTag(CHIPS_TOGGLE_TAG).fetchSemanticsNodes().size == 3 }
    }

    /** The same library with every folded list opened. */
    @Test
    fun `with many files, every list opened`() = shoot("top_many_files_open", settings = manyFilesSettings()) {
        waitUntil(timeoutMillis = WAIT_MS) { onAllNodesWithTag(CHIPS_TOGGLE_TAG).fetchSemanticsNodes().size == 3 }
        // Last first, so opening one list does not move the toggles still to press.
        for (i in 2 downTo 0) {
            onAllNodesWithTag(CHIPS_TOGGLE_TAG)[i].performClick()
            waitForIdle()
        }
    }

    /** Wick started from Help → Show Helper: its card joins the switches, as it does outside dev mode. */
    @Test
    fun `with Wick started from the Help menu`() =
        shoot("helper_card", settings = AppSettings(helper = HelperSettings(startedByUser = true)))

    // ── The stacked fallback ────────────────────────────────────────────────────────────────────
    // Everything fits one screen in two columns, so there is nothing below the fold to scroll to
    // there. Narrow is the layout that still scrolls: storage fills the window and the switches and
    // the settings-file buttons follow underneath it.

    @Test
    fun `stacked, as it opens`() = narrow("narrow_top")

    @Test
    fun `stacked, scrolled to the bottom`() = narrow("narrow_bottom", RESET)

    // ── Tab labels ──────────────────────────────────────────────────────────────────────────────

    /** The style button showing a non-default style. */
    @Test
    fun `with the tabs set to icons only`() =
        shoot("tab_labels_icons", settings = AppSettings(tabLabelStyle = TabLabelStyle.ICONS))

    /** The spacing button showing the longest of its names, which sets the pair's width. */
    @Test
    fun `with the tab spacing set to medium-large`() =
        shoot("tab_spacing_medium_large", settings = AppSettings(tabLabelMargin = TabLabelMargin.NORMAL_LARGE))

    // ── Launch at login ─────────────────────────────────────────────────────────────────────────

    /** Windows refused the change: the switch stays off and the row says why. */
    @Test
    fun `launch at login refused by Windows`() = shoot("launch_at_login_refused", autoStart = Refusing) {
        onNodeWithText("Launch at login").performClick()
        waitUntil(timeoutMillis = WAIT_MS) {
            onAllNodesWithText("Windows blocked this change", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** The OS stand-in for the refused shot: unregistered, and every change refused. */
    private object Refusing : AutoStartSwitch {
        override fun isEnabled() = false
        override fun setEnabled(enabled: Boolean) = AutoStartChange.REFUSED
    }

    // ── Folder states ───────────────────────────────────────────────────────────────────────────

    /** A folder with nothing in it: the picker is set, the detected list says so. */
    @Test
    fun `a folder with no files in it`() = shoot("folder_empty", settings = AppSettings().withBibleDir(emptyDir()))

    /** A path that is not there any more — the status pill turns red. */
    @Test
    fun `a folder that has gone`() = shoot(
        "folder_missing",
        settings = AppSettings().withBibleDir(File(emptyDir(), "gone")),
    )

    // Not shot: the chosen theme. `SystemSettingsTab` takes `currentTheme` and `onThemeChange` and
    // reads neither — the theme picker is on the Appearance tab — so passing Studio or Warm produces
    // a picture identical to the default. The two parameters look live from the call site but are not.

    // ── Fixtures ────────────────────────────────────────────────────────────────────────────────

    /** Every folder pointed at a real directory holding real files, so each scan finds something. */
    private fun filledSettings(): AppSettings {
        val bibles = dirWith("bibles", "kjv.spb", "rst.spb", "nkjv.spb")
        val songs = dirWith("songs", "001 Amazing Grace.sps", "002 It Is Well.sps")
        val pictures = dirWith("pictures", "01 Welcome.png", "02 Sunrise.jpg")
        val lowerThirds = dirWith("lower-thirds", "Welcome.json", "Speaker Name.json")
        val decks = dirWith("decks", "Sermon.pptx", "Notices.pdf")
        val media = dirWith("media", "Welcome Loop.mp4")
        val schedules = dirWith("schedules", "2026-10-18-schedule.cps")
        return AppSettings().let { s ->
            s.copy(
                bibleSettings = s.bibleSettings.copy(storageDirectory = bibles.absolutePath),
                songSettings = s.songSettings.copy(storageDirectory = songs.absolutePath),
                pictureSettings = s.pictureSettings.copy(storageDirectory = pictures.absolutePath),
                streamingSettings = s.streamingSettings.copy(lowerThirdFolder = lowerThirds.absolutePath),
                presentationStorageDirectory = decks.absolutePath,
                mediaStorageDirectory = media.absolutePath,
                scheduleStorageDirectory = schedules.absolutePath,
            )
        }
    }

    private fun manyFilesSettings(): AppSettings {
        val bibles = dirWith(
            "many-bibles",
            *listOf(
                "ara", "asv", "bbe", "bg1940", "csb", "cuv", "darby", "esv", "geneva1599", "kjv", "kor-krv",
                "lsg", "lut1912", "nasb", "niv", "nkjv", "nvi", "rst", "rv1960", "ukr-ogienko", "web", "ylt",
            ).map { "$it.spb" }.toTypedArray(),
        )
        val songs = dirWith(
            "many-songs",
            "001 Amazing Grace.sps",
            "002 It Is Well.sps",
            "003 How Great Thou Art.sps",
            "004 Be Thou My Vision.sps",
            "005 Rock of Ages.sps",
        )
        listOf(
            "Baptism", "Choir", "Christmas", "Communion", "Easter", "Hymns of Faith", "Kids Church",
            "Russian Hymnal", "Spanish Coros", "Ukrainian Hymnal", "Worship Together", "Youth Camp",
        ).forEachIndexed { i, name ->
            val book = File(songs, name).apply { mkdirs() }
            repeat(i + 2) { File(book, "$it.song").writeText("fixture") }
        }
        return AppSettings().let { s ->
            s.copy(
                bibleSettings = s.bibleSettings.copy(storageDirectory = bibles.absolutePath),
                songSettings = s.songSettings.copy(storageDirectory = songs.absolutePath),
            )
        }
    }

    private fun AppSettings.withBibleDir(dir: File) =
        copy(bibleSettings = bibleSettings.copy(storageDirectory = dir.absolutePath))

    private fun emptyDir(): File = dirWith("empty")

    /**
     * A fixed directory under a neutral root.
     *
     * The tab prints each folder's **absolute** path into the image, which constrains it twice. It
     * has to be stable — a `createTempDirectory` name carries a random suffix, so every recording
     * would rewrite every one of these images. And it must carry nothing personal: a repo-relative
     * `build/` fixture resolves through the developer's home directory, which on most machines is
     * their name, and that would be committed into the PNGs for ever.
     */
    private fun dirWith(name: String, vararg files: String): File {
        val dir = File(FIXTURES, name).absoluteFile
        dir.deleteRecursively()
        dir.mkdirs()
        dirs += dir
        files.forEach { File(dir, it).writeText("fixture") }
        return dir
    }

    /** Composes the tab in a [width] by [height] window on the dialog's own ground, then runs [block]. */
    private fun systemSettingsTab(
        settings: AppSettings,
        themeMode: ThemeMode,
        width: Int = WIDE_WIDTH,
        height: Int = WIDE_HEIGHT,
        autoStart: AutoStartSwitch = AutoStartManager,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            PinnedFonts {
                // The Storage card prints the calendar's folder, and with none configured that is the
                // machine's app data folder — which under test lands inside the working copy, so the
                // committed images carried the absolute path of whichever checkout recorded them and
                // failed everywhere else. See `LocalDefaultCalendarFolder` (issue #617).
                CompositionLocalProvider(
                    LocalDefaultCalendarFolder provides PINNED_CALENDAR_FOLDER,
                    LocalAutoStart provides autoStart,
                ) {
                    ChurchPresenterTheme(themeMode = themeMode) {
                        Surface(color = MaterialTheme.colorScheme.background) {
                            Box(Modifier.fillMaxSize()) {
                                SystemSettingsTab(
                                    settings = settings,
                                    onSettingsChange = {},
                                )
                            }
                        }
                    }
                }
            }
        }
        block()
    }

    private companion object {
        const val SECTION = "systemSettingsTab"

        /** Only fails a capture whose state never arrives. */
        const val WAIT_MS = 5_000L

        /**
         * Stands in for the machine's app data folder, which the Calendar row prints.
         *
         * A plausible-looking absolute path rather than a temp directory: the row only draws it, and
         * the point is that every machine draws the *same* one.
         */
        const val PINNED_CALENDAR_FOLDER = "/Users/church/Library/Application Support/ChurchPresenter"

        /** The options dialog's own size, where the cards sit side by side. */
        const val WIDE_WIDTH = 1400
        const val WIDE_HEIGHT = 900

        /** Under the two-column threshold, where they stack instead. */
        const val NARROW_WIDTH = 1000
        const val NARROW_HEIGHT = 800

        /**
         * `/tmp` where there is one, the JVM's temp directory otherwise (Windows).
         *
         * Both are free of anything identifying; `/tmp` is preferred because it also renders short
         * enough to read in the image.
         */
        val FIXTURES: File = File("/tmp")
            .takeIf { it.isDirectory }
            ?.let { File(it, "churchpresenter-screenshots/system") }
            ?: File(System.getProperty("java.io.tmpdir"), "churchpresenter-screenshots/system")

        /** As the tab renders them — the scroll targets for each section below the fold. */
        const val RESET = "Reset All Settings"
    }
}
