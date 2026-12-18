@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.window.FrameWindowScope
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.churchpresenter.sharedui.language.Language
import org.churchpresenter.theme.ThemeMode
import javax.swing.AbstractButton
import javax.swing.JCheckBoxMenuItem
import javax.swing.JMenu
import javax.swing.JMenuBar
import javax.swing.JRadioButtonMenuItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.awt.event.KeyEvent

private fun navigationTopBar(
    theme: (ThemeMode) -> Unit = {},
    currentTheme: ThemeMode = ThemeMode.SYSTEM,
    onLanguageChange: (Language) -> Unit = {},
    onNewSchedule: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onSaveSchedule: () -> Unit = {},
    onSaveScheduleAs: () -> Unit = {},
    onCloseSchedule: () -> Unit = {},
    onExit: () -> Unit = {},
    onAddToSchedule: () -> Unit = {},
    onRemoveFromSchedule: () -> Unit = {},
    onClearSchedule: () -> Unit = {},
    onSettings: () -> Unit = {},
    onStatistics: () -> Unit = {},
    onConnectToInstance: () -> Unit = {},
    onDisconnectInstance: () -> Unit = {},
    isInstanceLinkConnected: Boolean = false,
    onAbout: () -> Unit = {},
    onHelp: () -> Unit = {},
    onHowToBlog: () -> Unit = {},
    onTutorialVideos: () -> Unit = {},
    onGettingStarted: () -> Unit = {},
    onShowHelper: () -> Unit = {},
    onConverter: () -> Unit = {},
    onSongLibrary: () -> Unit = {},
    onCalendar: () -> Unit = {},
    onKeyboardShortcuts: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onContactUs: () -> Unit = {},
    showDeveloperMenu: Boolean = false,
    isPresenterWindowVisible: Boolean = true,
    onSetPresenterWindowVisible: (Boolean) -> Unit = {},
    isDevWindowAlwaysOnTop: Boolean = false,
    onSetDevWindowAlwaysOnTop: (Boolean) -> Unit = {},
    isSimulatingMissingOutputs: Boolean = false,
    onSetSimulatingMissingOutputs: (Boolean) -> Unit = {},
    onOpenStyleEditor: () -> Unit = {},
    onOpenMemoryMonitor: () -> Unit = {},
    onOpenStoryPrompt: () -> Unit = {},
    onOpenWickIntro: () -> Unit = {},
    onOpenBibleEditor: () -> Unit = {},
    onOpenLogRetention: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onActualSize: () -> Unit = {},
    layout: MainLayoutMenu? = null,
    block: JMenuBar.() -> Unit,
) = runComposeUiTest {
    val window = mockk<ComposeWindow>(relaxed = true)
    val menuBarSlot = slot<JMenuBar>()
    every { window.jMenuBar = capture(menuBarSlot) } returns Unit
    val scope = object : FrameWindowScope {
        override val window: ComposeWindow = window
    }

    setContent {
        with(scope) {
            NavigationTopBar(
                theme = theme,
                currentTheme = currentTheme,
                onLanguageChange = onLanguageChange,
                onNewSchedule = onNewSchedule,
                onOpenSchedule = onOpenSchedule,
                onSaveSchedule = onSaveSchedule,
                onSaveScheduleAs = onSaveScheduleAs,
                onCloseSchedule = onCloseSchedule,
                onExit = onExit,
                onAddToSchedule = onAddToSchedule,
                onRemoveFromSchedule = onRemoveFromSchedule,
                onClearSchedule = onClearSchedule,
                onSettings = onSettings,
                onStatistics = onStatistics,
                onConnectToInstance = onConnectToInstance,
                onDisconnectInstance = onDisconnectInstance,
                isInstanceLinkConnected = isInstanceLinkConnected,
                onAbout = onAbout,
                onHelp = onHelp,
                onHowToBlog = onHowToBlog,
                onTutorialVideos = onTutorialVideos,
                onGettingStarted = onGettingStarted,
                onShowHelper = onShowHelper,
                onConverter = onConverter,
                onSongLibrary = onSongLibrary,
                onCalendar = onCalendar,
                onKeyboardShortcuts = onKeyboardShortcuts,
                onCheckForUpdates = onCheckForUpdates,
                onContactUs = onContactUs,
                showDeveloperMenu = showDeveloperMenu,
                isPresenterWindowVisible = isPresenterWindowVisible,
                onSetPresenterWindowVisible = onSetPresenterWindowVisible,
                isDevWindowAlwaysOnTop = isDevWindowAlwaysOnTop,
                onSetDevWindowAlwaysOnTop = onSetDevWindowAlwaysOnTop,
                isSimulatingMissingOutputs = isSimulatingMissingOutputs,
                onSetSimulatingMissingOutputs = onSetSimulatingMissingOutputs,
                onOpenStyleEditor = onOpenStyleEditor,
                onOpenMemoryMonitor = onOpenMemoryMonitor,
                onOpenStoryPrompt = onOpenStoryPrompt,
                onOpenWickIntro = onOpenWickIntro,
                onOpenBibleEditor = onOpenBibleEditor,
                onOpenLogRetention = onOpenLogRetention,
                onZoomIn = onZoomIn,
                onZoomOut = onZoomOut,
                onActualSize = onActualSize,
                layout = layout,
            )
        }
    }

    waitForIdle()
    menuBarSlot.captured.block()
}

class NavigationTopBarTest {

    @Test
    fun `renders with only the required parameter, exercising every default value`() = runComposeUiTest {
        val window = mockk<ComposeWindow>(relaxed = true)
        val menuBarSlot = slot<JMenuBar>()
        every { window.jMenuBar = capture(menuBarSlot) } returns Unit
        val scope = object : FrameWindowScope {
            override val window: ComposeWindow = window
        }

        setContent {
            with(scope) {
                NavigationTopBar(theme = {})
            }
        }
        waitForIdle()

        val menuBar = menuBarSlot.captured
        assertEquals(5, menuBar.menuCount)
        val view = menuBar.getMenu(2)
        assertTrue((view.getItem(2) as JRadioButtonMenuItem).isSelected)
        val tools = menuBar.getMenu(1)
        assertFalse(tools.getItem(TOOLS_DISCONNECT).isEnabled)
    }

    @Test
    fun `every no-op default callback can be invoked without throwing`() = runComposeUiTest {
        val window = mockk<ComposeWindow>(relaxed = true)
        val menuBarSlot = slot<JMenuBar>()
        every { window.jMenuBar = capture(menuBarSlot) } returns Unit
        val scope = object : FrameWindowScope {
            override val window: ComposeWindow = window
        }

        setContent {
            with(scope) {
                NavigationTopBar(theme = {}, isInstanceLinkConnected = true)
            }
        }
        waitForIdle()

        val menuBar = menuBarSlot.captured
        // doClick(0), not doClick(): the no-argument form holds each press for 68 ms of real sleep.
        for (menuIndex in 0 until menuBar.menuCount) {
            val menu = menuBar.getMenu(menuIndex)
            if (menu.text == "Language") {
                menu.getItem(0).doClick(0)
                continue
            }
            for (itemIndex in 0 until menu.itemCount) {
                // A separator is a null item in a JMenu.
                menu.getItem(itemIndex)?.doClick(0)
            }
        }
    }

    @Test
    fun `every no-op developer default callback can be invoked without throwing`() = runComposeUiTest {
        val window = mockk<ComposeWindow>(relaxed = true)
        val menuBarSlot = slot<JMenuBar>()
        every { window.jMenuBar = capture(menuBarSlot) } returns Unit
        val scope = object : FrameWindowScope {
            override val window: ComposeWindow = window
        }

        setContent {
            with(scope) {
                NavigationTopBar(theme = {}, showDeveloperMenu = true)
            }
        }
        waitForIdle()

        val developer = menuBarSlot.captured.getMenu(5)
        val display = developer.getItem(0) as JMenu
        for (itemIndex in 0 until display.itemCount) display.getItem(itemIndex).doClick(0)
        developer.getItem(1).doClick(0)
        developer.getItem(2).doClick(0)
        developer.getItem(3).doClick(0)
        developer.getItem(4).doClick(0)
    }

    @Test
    fun `file menu shows all items and wires callbacks`() {
        var newSchedule = 0
        var open = 0
        var save = 0
        var saveAs = 0
        var close = 0
        var add = 0
        var remove = 0
        var clear = 0
        var settings = 0
        var exit = 0
        navigationTopBar(
            onNewSchedule = { newSchedule++ },
            onOpenSchedule = { open++ },
            onSaveSchedule = { save++ },
            onSaveScheduleAs = { saveAs++ },
            onCloseSchedule = { close++ },
            onAddToSchedule = { add++ },
            onRemoveFromSchedule = { remove++ },
            onClearSchedule = { clear++ },
            onSettings = { settings++ },
            onExit = { exit++ },
        ) {
            val file = getMenu(0)
            assertEquals("File", file.text)
            // Separators: schedule files, then adding to the schedule, then Settings, then Exit.
            assertEquals(13, file.itemCount)
            assertEquals("New Schedule", file.getItem(0).text)
            assertEquals("Open Schedule", file.getItem(1).text)
            assertEquals("Save Schedule", file.getItem(2).text)
            assertEquals("Save Schedule As...", file.getItem(3).text)
            assertEquals("Close Schedule", file.getItem(4).text)
            assertEquals("Add to Schedule", file.getItem(6).text)
            assertEquals("Remove from Schedule", file.getItem(7).text)
            assertEquals("Clear Schedule", file.getItem(8).text)
            assertEquals("Settings", file.getItem(10).text)
            assertEquals("Exit", file.getItem(12).text)
            for (i in 0 until file.itemCount) file.getItem(i)?.doClick(0)
        }
        assertEquals(1, newSchedule)
        assertEquals(1, open)
        assertEquals(1, save)
        assertEquals(1, saveAs)
        assertEquals(1, close)
        assertEquals(1, add)
        assertEquals(1, remove)
        assertEquals(1, clear)
        assertEquals(1, settings)
        assertEquals(1, exit)
    }

    @Test
    fun `tools menu shows all items and wires callbacks`() {
        var converter = 0
        var songLibrary = 0
        var calendar = 0
        var bibleEditor = 0
        var statistics = 0
        var connect = 0
        navigationTopBar(
            onConverter = { converter++ },
            onSongLibrary = { songLibrary++ },
            onCalendar = { calendar++ },
            onOpenBibleEditor = { bibleEditor++ },
            onStatistics = { statistics++ },
            onConnectToInstance = { connect++ },
        ) {
            val tools = getMenu(1)
            assertEquals("Tools", tools.text)
            assertEquals(9, tools.itemCount)
            assertEquals("Song and Bible Converter", tools.getItem(0).text)
            assertEquals("Song Library Manager", tools.getItem(1).text)
            assertEquals("Calendar Manager", tools.getItem(2).text)
            assertEquals("Bible Editor", tools.getItem(3).text)
            assertEquals("CCLI Reports", tools.getItem(5).text)
            assertEquals("Connect to Instance…", tools.getItem(7).text)
            assertEquals("Disconnect", tools.getItem(TOOLS_DISCONNECT).text)
            assertNotNull(tools.getItem(0).accelerator, "the converter has a shortcut")
            assertNotNull(tools.getItem(1).accelerator, "the song library has a shortcut")
            assertNotNull(tools.getItem(2).accelerator, "the calendar has a shortcut")
            assertEquals(KeyEvent.VK_K, tools.getItem(0).accelerator.keyCode)
            assertEquals(KeyEvent.VK_L, tools.getItem(1).accelerator.keyCode)
            assertEquals(KeyEvent.VK_D, tools.getItem(2).accelerator.keyCode)
            for (i in 0 until tools.itemCount) tools.getItem(i)?.doClick(0)
        }
        assertEquals(1, converter)
        assertEquals(1, songLibrary)
        assertEquals(1, calendar)
        assertEquals(1, bibleEditor)
        assertEquals(1, statistics)
        assertEquals(1, connect)
    }

    @Test
    fun `tools menu disables disconnect when not connected`() {
        var disconnect = 0
        navigationTopBar(
            onDisconnectInstance = { disconnect++ },
            isInstanceLinkConnected = false,
        ) {
            val tools = getMenu(1)
            assertTrue(tools.getItem(TOOLS_DISCONNECT - 1).isEnabled)
            assertFalse(tools.getItem(TOOLS_DISCONNECT).isEnabled)
        }
        assertEquals(0, disconnect)
    }

    @Test
    fun `tools menu enables disconnect when connected`() {
        var disconnect = 0
        navigationTopBar(
            onDisconnectInstance = { disconnect++ },
            isInstanceLinkConnected = true,
        ) {
            val tools = getMenu(1)
            assertTrue(tools.getItem(TOOLS_DISCONNECT).isEnabled)
            tools.getItem(TOOLS_DISCONNECT).doClick(0)
        }
        assertEquals(1, disconnect)
    }

    @Test
    fun `view menu selects the radio button matching the current theme`() {
        // From the enum, not a copy of it. The menu itself used to be ten rows written out by
        // hand; a test that lists them again would go stale the same way and for the same reason.
        // The presets come first; then a separator and Customize Theme…, with Custom's own radio row
        // between them only while it is the theme in use (or once one has been saved).
        val presets = ThemeMode.entries.filter { it != ThemeMode.CUSTOM }
        for ((selectedIndex, selectedTheme) in presets.withIndex()) {
            navigationTopBar(currentTheme = selectedTheme) {
                val view = getMenu(2)
                assertEquals("View", view.text)
                assertEquals(presets.size + 2 + ZOOM_ITEMS, view.itemCount)
                for (i in presets.indices) {
                    val item = view.getItem(i) as JRadioButtonMenuItem
                    assertEquals(i == selectedIndex, item.isSelected, "theme=$selectedTheme index=$i")
                }
            }
        }
        navigationTopBar(currentTheme = ThemeMode.CUSTOM) {
            val view = getMenu(2)
            assertEquals(presets.size + 3 + ZOOM_ITEMS, view.itemCount)
            presets.indices.forEach { i -> assertFalse((view.getItem(i) as JRadioButtonMenuItem).isSelected) }
            assertTrue((view.getItem(presets.size + 1) as JRadioButtonMenuItem).isSelected, "Custom is ticked")
        }
    }

    @Test
    fun `view menu zooms in, out and back to actual size`() {
        val fired = mutableListOf<String>()
        navigationTopBar(
            onZoomIn = { fired += "in" },
            onZoomOut = { fired += "out" },
            onActualSize = { fired += "actual" },
        ) {
            val view = getMenu(2)
            val zoom = (view.itemCount - ZOOM_ITEMS + 1 until view.itemCount).map { view.getItem(it) }
            assertEquals(listOf("Zoom In", "Zoom Out", "Actual Size"), zoom.map { it.text })
            zoom.forEach { it.doClick(0) }
            assertEquals(KeyEvent.VK_EQUALS, zoom[0].accelerator.keyCode, "Ctrl = zooms in")
            assertEquals(KeyEvent.VK_MINUS, zoom[1].accelerator.keyCode, "Ctrl - zooms out")
            assertNull(zoom[2].accelerator, "Ctrl 0 is the quick background's reset, so Actual Size has no key")
        }
        assertEquals(listOf("in", "out", "actual"), fired)
    }

    @Test
    fun `view menu invokes theme callback for every radio button`() {
        // The order is the enum's; the labels are asserted to be non-blank and distinct rather
        // than re-listed here, which would be a third copy of the same table.
        val presets = ThemeMode.entries.filter { it != ThemeMode.CUSTOM }
        val invoked = mutableListOf<ThemeMode>()
        navigationTopBar(theme = { invoked.add(it) }) {
            val view = getMenu(2)
            val labels = mutableListOf<String>()
            for (index in presets.indices) {
                val item = view.getItem(index)
                assertTrue(item.text.isNotBlank(), "every theme row must be labelled")
                labels.add(item.text)
                item.doClick(0)
            }
            assertEquals(labels.size, labels.toSet().size, "two rows sharing a label: $labels")
        }
        assertEquals(presets, invoked, "every row must report its own theme")
    }

    @Test
    fun `language menu shows every language and invokes callback with the matching enum`() {
        val expected = listOf(
            "Russian" to Language.RUSSIAN,
            "English" to Language.ENGLISH,
            "Ukrainian" to Language.UKRAINIAN,
            "Kazakh" to Language.KAZAKH,
            "German" to Language.GERMAN,
            "Polish" to Language.POLISH,
            "Belarusian" to Language.BELARUSIAN,
            "Czech" to Language.CZECH,
            "Spanish" to Language.SPANISH,
            "French" to Language.FRENCH,
            "Dutch" to Language.DUTCH,
            "Portuguese" to Language.PORTUGUESE,
            "Romanian" to Language.ROMANIAN,
            "Slovak" to Language.SLOVAK,
            "Estonian" to Language.ESTONIAN,
            "Latvian" to Language.LATVIAN,
            "Croatian" to Language.CROATIAN,
            "Swedish" to Language.SWEDISH,
            "Norwegian" to Language.NORWEGIAN,
            "Finnish" to Language.FINNISH,
            "Turkish" to Language.TURKISH,
            "Uzbek" to Language.UZBEK,
            "Arabic" to Language.ARABIC,
            "Persian" to Language.PERSIAN,
            "Hindi" to Language.HINDI,
            "Nepali" to Language.NEPALI,
            "Thai" to Language.THAI,
            "Lao" to Language.LAO,
            "Japanese" to Language.JAPANESE,
            "Chinese (Simplified)" to Language.CHINESE,
            "Indonesian" to Language.INDONESIAN,
            "Malay" to Language.MALAY,
            "Tamil" to Language.TAMIL,
            "Tagalog" to Language.TAGALOG,
            "Swahili" to Language.SWAHILI,
            "Tahitian" to Language.TAHITIAN,
        )
        val invoked = mutableListOf<Language>()
        navigationTopBar(onLanguageChange = { invoked.add(it) }) {
            val language = getMenu(3)
            assertEquals("Language", language.text)
            assertEquals(expected.size, language.itemCount)
            for ((index, expectedEntry) in expected.withIndex()) {
                val item = language.getItem(index)
                assertTrue(
                    item.text.endsWith(expectedEntry.first),
                    "item $index was '${item.text}', expected to end with '${expectedEntry.first}'",
                )
                item.doClick(0)
            }
        }
        assertEquals(expected.map { it.second }, invoked)
    }

    @Test
    fun `help menu shows all items and wires callbacks`() {
        var gettingStarted = 0
        var showHelper = 0
        var keyboardShortcuts = 0
        var howToBlog = 0
        var tutorialVideos = 0
        var about = 0
        var help = 0
        var contactUs = 0
        var checkForUpdates = 0
        navigationTopBar(
            onGettingStarted = { gettingStarted++ },
            onShowHelper = { showHelper++ },
            onKeyboardShortcuts = { keyboardShortcuts++ },
            onHowToBlog = { howToBlog++ },
            onTutorialVideos = { tutorialVideos++ },
            onAbout = { about++ },
            onHelp = { help++ },
            onContactUs = { contactUs++ },
            onCheckForUpdates = { checkForUpdates++ },
        ) {
            val helpMenu = getMenu(4)
            assertEquals("Help", helpMenu.text)
            assertEquals(9, helpMenu.itemCount)
            assertEquals("Getting Started…", helpMenu.getItem(0).text)
            assertEquals("Show Helper", helpMenu.getItem(1).text)
            assertEquals("Keyboard Shortcuts", helpMenu.getItem(2).text)
            assertEquals("How To Blog", helpMenu.getItem(3).text)
            assertEquals("Tutorial Videos", helpMenu.getItem(4).text)
            assertEquals("About", helpMenu.getItem(5).text)
            assertEquals("Help", helpMenu.getItem(6).text)
            assertEquals("Contact", helpMenu.getItem(7).text)
            assertEquals("Check for Updates…", helpMenu.getItem(8).text)
            for (i in 0 until helpMenu.itemCount) helpMenu.getItem(i).doClick(0)
        }
        assertEquals(1, gettingStarted)
        assertEquals(1, showHelper)
        assertEquals(1, keyboardShortcuts)
        assertEquals(1, howToBlog)
        assertEquals(1, tutorialVideos)
        assertEquals(1, about)
        assertEquals(1, help)
        assertEquals(1, contactUs)
        assertEquals(1, checkForUpdates)
    }

    @Test
    fun `tutorial videos follows the blog item and fires only its own callback`() {
        var tutorialVideos = 0
        var howToBlog = 0
        var help = 0
        navigationTopBar(
            onTutorialVideos = { tutorialVideos++ },
            onHowToBlog = { howToBlog++ },
            onHelp = { help++ },
        ) {
            val helpMenu = getMenu(4)
            val items = (0 until helpMenu.itemCount).map { helpMenu.getItem(it) }
            val blogIndex = items.indexOfFirst { it.text == "How To Blog" }
            val tutorials = items[blogIndex + 1]
            assertEquals("Tutorial Videos", tutorials.text)
            tutorials.doClick(0)
        }
        assertEquals(1, tutorialVideos)
        assertEquals(0, howToBlog)
        assertEquals(0, help)
    }

    @Test
    fun `developer menu is absent by default`() {
        navigationTopBar {
            assertEquals(5, menuCount)
            for (i in 0 until menuCount) assertFalse(getMenu(i).text == "Developer")
        }
    }

    @Test
    fun `developer menu display submenu toggles checkboxes`() {
        var visibleCalls = mutableListOf<Boolean>()
        var alwaysOnTopCalls = mutableListOf<Boolean>()
        val simulateCalls = mutableListOf<Boolean>()
        navigationTopBar(
            showDeveloperMenu = true,
            isPresenterWindowVisible = true,
            onSetPresenterWindowVisible = { visibleCalls.add(it) },
            isDevWindowAlwaysOnTop = false,
            onSetDevWindowAlwaysOnTop = { alwaysOnTopCalls.add(it) },
            isSimulatingMissingOutputs = false,
            onSetSimulatingMissingOutputs = { simulateCalls.add(it) },
        ) {
            assertEquals(6, menuCount)
            val developer = getMenu(5)
            assertEquals("Developer", developer.text)
            assertEquals(6, developer.itemCount)

            val display = developer.getItem(0) as JMenu
            assertEquals("Display", display.text)
            assertEquals(3, display.itemCount)

            val showWindow = display.getItem(0) as JCheckBoxMenuItem
            assertEquals("Show Window", showWindow.text)
            assertTrue(showWindow.isSelected)
            showWindow.doClick(0)

            val alwaysOnTop = display.getItem(1) as JCheckBoxMenuItem
            assertEquals("Always on Top", alwaysOnTop.text)
            assertFalse(alwaysOnTop.isSelected)
            alwaysOnTop.doClick(0)

            val simulate = display.getItem(2) as JCheckBoxMenuItem
            assertEquals("Simulate Missing Outputs", simulate.text)
            assertFalse(simulate.isSelected)
            simulate.doClick(0)
        }
        assertEquals(listOf(false), visibleCalls)
        assertEquals(listOf(true), alwaysOnTopCalls)
        assertEquals(listOf(true), simulateCalls)
    }

    @Test
    fun `developer menu style editor and memory monitor items invoke callbacks`() {
        var styleEditor = 0
        var memoryMonitor = 0
        navigationTopBar(
            showDeveloperMenu = true,
            onOpenStyleEditor = { styleEditor++ },
            onOpenMemoryMonitor = { memoryMonitor++ },
        ) {
            val developer = getMenu(5)
            assertEquals("Animation Style Editor…", developer.getItem(1).text)
            assertEquals("Memory Monitor…", developer.getItem(2).text)
            developer.getItem(1).doClick(0)
            developer.getItem(2).doClick(0)
        }
        assertEquals(1, styleEditor)
        assertEquals(1, memoryMonitor)
    }

    @Test
    fun `developer menu story prompt item invokes its callback`() {
        var storyPrompt = 0
        navigationTopBar(
            showDeveloperMenu = true,
            onOpenStoryPrompt = { storyPrompt++ },
        ) {
            val developer = getMenu(5)
            assertEquals("Share Your Story Dialog", developer.getItem(3).text)
            developer.getItem(3).doClick(0)
        }
        assertEquals(1, storyPrompt)
    }

    @Test
    fun `developer menu wick intro item invokes its callback`() {
        var wickIntro = 0
        navigationTopBar(
            showDeveloperMenu = true,
            onOpenWickIntro = { wickIntro++ },
        ) {
            val developer = getMenu(5)
            assertEquals("Wick Intro Dialog", developer.getItem(4).text)
            developer.getItem(4).doClick(0)
        }
        assertEquals(1, wickIntro)
    }

    @Test
    fun `developer menu log retention item invokes its callback`() {
        var logRetention = 0
        navigationTopBar(
            showDeveloperMenu = true,
            onOpenLogRetention = { logRetention++ },
        ) {
            val developer = getMenu(5)
            assertEquals("Log Retention…", developer.getItem(5).text)
            developer.getItem(5).doClick(0)
        }
        assertEquals(1, logRetention)
    }

    @Test
    fun `top level menu mnemonics match their first letter`() {
        navigationTopBar {
            assertEquals('F'.code, getMenu(0).mnemonic)
            assertEquals('T'.code, getMenu(1).mnemonic)
            assertEquals('V'.code, getMenu(2).mnemonic)
            assertEquals('L'.code, getMenu(3).mnemonic)
            assertEquals('H'.code, getMenu(4).mnemonic)
        }
    }

    private fun JMenuBar.layoutSubmenu(): JMenu =
        (0 until getMenu(2).itemCount).mapNotNull { getMenu(2).getItem(it) as? JMenu }.single { it.text == "Layout" }

    private val arranged = MainLayoutState(
        stacked = false,
        swapped = false,
        scheduleShown = true,
        previewShown = true,
    )

    @Test
    fun `view menu has no Layout submenu unless it is handed one`() {
        navigationTopBar {
            val view = getMenu(2)
            assertTrue((0 until view.itemCount).none { (view.getItem(it) as? JMenu)?.text == "Layout" })
        }
    }

    @Test
    fun `layout submenu ticks the arrangement it was given`() {
        val state = MainLayoutState(
            stacked = true,
            swapped = true,
            scheduleShown = false,
            previewShown = true,
            scheduleDetached = true,
            previewDetached = false,
        )
        navigationTopBar(layout = MainLayoutMenu(state) {}) {
            val items = layoutSubmenu().menuComponents.filterIsInstance<AbstractButton>()
            assertEquals(
                listOf(false, true, true, false, true, true, false),
                items.map { it.isSelected },
                "columns, stacked, swap, show schedule, show preview, pop out schedule, pop out preview",
            )
            assertEquals("Schedule and live on top", items[1].text)
        }
    }

    @Test
    fun `every layout row hands back the arrangement with just its own choice changed`() {
        val picked = mutableListOf<MainLayoutState>()
        val start = arranged.copy(stacked = false)
        navigationTopBar(layout = MainLayoutMenu(start) { picked += it }) {
            layoutSubmenu().menuComponents.filterIsInstance<AbstractButton>().forEach { it.doClick(0) }
        }
        assertEquals(
            listOf(
                start.copy(stacked = false),
                start.copy(stacked = true),
                start.copy(swapped = true),
                start.copy(scheduleShown = false),
                start.copy(previewShown = false),
                start.copy(scheduleDetached = true),
                start.copy(previewDetached = true),
            ),
            picked,
        )
    }
}

/** Where Disconnect sits in the Tools menu: after the converter, song library, calendar, Bible editor,
 * a separator, CCLI Reports, a separator and Connect to Instance. */
private const val TOOLS_DISCONNECT = 8

/** The View menu's separator, Zoom In, Zoom Out and Actual Size, after Customize Theme. */
private const val ZOOM_ITEMS = 4
