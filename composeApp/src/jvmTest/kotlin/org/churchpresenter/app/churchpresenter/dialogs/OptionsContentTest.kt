@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.app.churchpresenter.dialogs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.churchpresenter.app.churchpresenter.TestSingletons
import org.churchpresenter.app.churchpresenter.composables.TAB_STRIP_ARROW_BACK_TAG
import org.churchpresenter.app.churchpresenter.composables.TAB_STRIP_ARROW_FORWARD_TAG
import org.churchpresenter.obs.OBSWebSocketManager
import org.churchpresenter.server.CompanionServer
import org.churchpresenter.serverui.RemoteClientManager
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.SettingsManager
import org.churchpresenter.settings.TabLabelMargin
import org.churchpresenter.settings.TabLabelStyle
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.theme.ThemeMode
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OptionsContentTest {

    private lateinit var home: File
    private var realHome: String? = null

    @BeforeTest
    fun isolateHome() {
        // Pin the JVM-wide log path to the real test home before swapping user.home below: this test
        // builds a CompanionServer, whose Instance Link paths log, and InstanceLinkLogger keeps
        // whatever user.home pointed at the first time anything logged.
        TestSingletons.latchToTestHome()
        realHome = System.getProperty("user.home")
        home = Files.createTempDirectory("cp-options-test").toFile()
        System.setProperty("user.home", home.absolutePath)
    }

    @AfterTest
    fun restoreHome() {
        realHome?.let { System.setProperty("user.home", it) }
        home.deleteRecursively()
    }

    private val SETTINGS_PAGES = 10

    /** Narrow enough that the tab strip always overflows, whatever the tab count. */
    private val OVERFLOWING_STRIP_WIDTH = 500.dp

    private class Result {
        var dismissed = 0
        var saved: AppSettings? = null
    }

    private fun dialog(
        initialTab: Int = 0,
        obsManager: OBSWebSocketManager? = null,
        // Pinned only by the overflow-arrows test, so that it stays a test of the arrows rather
        // than of how many tabs happen to exist: removing a tab must not silently make it vacuous.
        width: Dp = Dp.Unspecified,
        initialSettings: AppSettings? = null,
        block: ComposeUiTest.(Result) -> Unit,
    ) {
        val result = Result()
        runComposeUiTest {
            setContent {
                Box(modifier = if (width == Dp.Unspecified) Modifier else Modifier.width(width)) {
                    OptionsDialogContent(
                        theme = ThemeMode.LIGHT,
                        settingsManager = SettingsManager(),
                        companionServer = CompanionServer(shutdownGraceMs = 0),
                        remoteClientManager = RemoteClientManager(),
                        onDismiss = { result.dismissed++ },
                        onSave = { result.saved = it },
                        obsManager = obsManager,
                        initialTab = initialTab,
                        initialSettings = initialSettings,
                        detectScreens = { emptyList() },
                    )
                }
            }
            block(result)
        }
    }

    /**
     * The tab named [label], rather than any text on the tab it opens.
     *
     * The open tab's own content names the same things its tabs do — the System tab lists a Bible
     * folder, a Song folder — so a bare text match finds two nodes and fails on the ambiguity.
     * Only the tab itself is selectable.
     */
    private fun ComposeUiTest.tab(label: String) = onNode(hasText(label) and isSelectable())

    /** One per page: a screen reader has to be able to name and describe what the mouse can press. */
    @Test
    fun `every control on every settings page is named and described`() {
        val problems = mutableListOf<String>()
        // With OBS connected the strip has its most pages, the last of them Companion Satellite.
        repeat(SETTINGS_PAGES) { page ->
            dialog(initialTab = page, obsManager = OBSWebSocketManager()) {
                waitForIdle()
                val found = onAllNodes(hasClickAction()).fetchSemanticsNodes()
                assertTrue(found.isNotEmpty(), "page $page showed nothing to check")
                problems += found.mapNotNull { it.accessibilityProblem() }.map { "page $page: $it" }
            }
        }
        assertTrue(problems.isEmpty(), "${problems.size} problems:\n${problems.distinct().joinToString("\n")}")
    }

    @Test
    fun `every settings tab is shown without an OBS connection`() = dialog {
        listOf(
            "System",
            "Bible",
            "Profiles",
            "Background",
            "Projection",
            "Server",
            "ATEM",
            "Companion Satellite",
        ).forEach { tab(it).assertExists() }
        onNodeWithText("OBS").assertDoesNotExist()
    }

    @Test
    fun `the System tab is selected by default`() = dialog {
        tab("System").assertIsSelected()
    }

    @Test
    fun `clicking a different tab switches the selection`() = dialog {
        tab("Bible").performClick()
        tab("Bible").assertIsSelected()
        tab("System").assertIsNotSelected()
    }

    /** The icon-only tab named [label]: the icon carries the name, and only the tab is selectable. */
    private fun ComposeUiTest.iconTab(label: String) = onNode(hasContentDescription(label) and isSelectable())

    @Test
    fun `icons-only tabs are opened by their icon`() = dialog(
        initialSettings = AppSettings(tabLabelStyle = TabLabelStyle.ICONS),
    ) {
        tab("Bible").assertDoesNotExist()
        iconTab("Bible").performClick()
        iconTab("Bible").assertIsSelected()
        iconTab("System").assertIsNotSelected()
        onNodeWithText("Bible Storage Directory", substring = true).assertDoesNotExist()
    }

    @Test
    fun `icons and text tabs still answer to their label`() = dialog(
        initialSettings = AppSettings(tabLabelStyle = TabLabelStyle.ICONS_AND_TEXT),
    ) {
        tab("Bible").performClick()
        tab("Bible").assertIsSelected()
    }

    @Test
    fun `picking a label style on the System tab restyles the dialog's own tabs before Apply`() = dialog { result ->
        // The style button steps Text only -> Icons and text -> Icons only, one press at a time.
        onNode(hasText("Text only") and hasClickAction()).performScrollTo().performClick()
        waitForIdle()
        onNode(hasTextExactly("Icons and text") and hasClickAction()).performClick()
        waitForIdle()

        iconTab("Bible").assertExists()
        tab("Bible").assertDoesNotExist()
        assertNull(result.saved, "the dialog previews the style; only Apply or OK stores it")

        onNodeWithText("Apply").performClick()
        assertEquals(TabLabelStyle.ICONS, result.saved?.tabLabelStyle)
    }

    @Test
    fun `pressing the spacing button widens the dialog's own tabs before Apply`() = dialog { result ->
        val before = tab("Bible").fetchSemanticsNode().boundsInRoot.width

        onNodeWithTag("tab_spacing_button").performScrollTo().performClick()
        waitForIdle()

        assertTrue(tab("Bible").fetchSemanticsNode().boundsInRoot.width > before, "Normal -> Medium-large is roomier")
        assertNull(result.saved, "the dialog previews the spacing; only Apply or OK stores it")
        onNodeWithText("Apply").performClick()
        assertEquals(TabLabelMargin.NORMAL_LARGE, result.saved?.tabLabelMargin)
    }

    // Three: Songs sits at 2, right after Bible, so Background follows it.
    @Test
    fun `initialTab opens directly on that tab`() = dialog(initialTab = 3) {
        tab("Background").assertIsSelected()
    }

    @Test
    fun `an out-of-range initialTab is coerced onto the last real tab`() = dialog(initialTab = 999) {
        tab("Companion Satellite").assertIsSelected()
    }

    /** With the OBS tab present Companion Satellite is one place further along, and still the last. */
    @Test
    fun `with an obs manager the last tab is still Companion Satellite`() =
        dialog(initialTab = 999, obsManager = OBSWebSocketManager()) {
            tab("Companion Satellite").assertIsSelected()
        }

    @Test
    fun `Cancel dismisses without saving`() = dialog { result ->
        onNodeWithText("Cancel", substring = true).performClick()

        assertEquals(1, result.dismissed)
        assertNull(result.saved)
    }

    @Test
    fun `Apply saves without dismissing`() = dialog { result ->
        onNodeWithText("Apply").performClick()

        assertEquals(0, result.dismissed)
        assertEquals(ThemeMode.SYSTEM.name, result.saved?.theme)
        assertEquals(ThemeMode.SYSTEM.name, SettingsManager().loadSettings().theme)
    }

    @Test
    fun `OK saves and dismisses`() = dialog { result ->
        onNodeWithText("OK", substring = true).performClick()

        assertEquals(1, result.dismissed)
        assertEquals(ThemeMode.SYSTEM.name, result.saved?.theme)
        assertEquals(ThemeMode.SYSTEM.name, SettingsManager().loadSettings().theme)
    }

    @Test
    fun `every tab renders its own settings content when selected`() = dialog {
        listOf(
            "System",
            "Background",
            "Projection",
            "Server",
            "ATEM",
        ).forEach { label ->
            onNode(hasText(label) and hasClickAction()).performClick()
            onNode(hasText(label) and hasClickAction()).assertIsSelected()
        }
    }

    @Test
    fun `toggling analytics reporting on the System tab feeds back into saved settings`() = dialog { result ->
        // Ordinal 0 is check-shared-folders. Ordinal 1 is Launch at Login, which registers a real OS
        // autostart entry — never touch it. 2 is start-hidden, 3 is hide-cursor, 4 is smooth web
        // output, 5 is overlay-end-clears, 6 is focus-search-on-open; analytics is ordinal 7.
        onAllNodes(isToggleable())[7].performScrollTo().performClick()
        onNodeWithText("Apply").performClick()

        assertEquals(!AppSettings().analyticsReportingEnabled, result.saved?.analyticsReportingEnabled)
    }

    @Test
    fun `the Songs tab sits after Bible and its simple editor switch feeds back into saved settings`() =
        dialog(initialTab = 2) { result ->
            tab("Songs").assertIsSelected()
            onNode(isToggleable() and hasText("Simplified song editor")).performScrollTo().performClick()
            onNodeWithText("Apply").performClick()

            assertEquals(false, result.saved?.simpleSongEditor)
        }

    @Test
    fun `toggling a checkbox on the Bible tab feeds back into saved settings`() = dialog(initialTab = 1) { result ->
        // The checkbox and its label are siblings, so the label is not clickable -- the toggleable
        // node is what has to be pressed. Index 0 is split browse mode, the first of the tab's two
        // remaining content flags.
        onAllNodes(isToggleable())[0].performScrollTo().performClick()
        onNodeWithText("Apply").performClick()

        assertEquals(
            !AppSettings().bibleSettings.splitBrowseMode,
            result.saved?.bibleSettings?.splitBrowseMode,
        )
    }

    @Test
    fun `changing the background type dropdown on the Background tab feeds back into saved settings`() =
        dialog(initialTab = 3) { result ->
            // The tab opens on the Default surface, whose type segments sit in the editor beside the
            // rail. "Image" names exactly one of them; the rail rows carry their own type as a meta
            // line, so the segment is the only *clickable* node reading it on its own.
            onNode(hasTextExactly("Image") and hasClickAction()).performScrollTo().performClick()
            waitForIdle()
            onNodeWithText("Apply").performClick()

            assertEquals(Constants.BACKGROUND_IMAGE, result.saved?.backgroundSettings?.defaultBackgroundType)
        }

    // The Lower Third tab's window-left field was exercised here, as this suite's proof that a tab
    // with only number fields feeds Apply. The insets went first -- a Lottie file is self-contained
    // -- and then the tab itself, which duplicated the Lower Third content tab. The Background tab
    // above and the Server tab below carry the same proof for their own control types.

    @Test
    fun `toggling API Key Protection on the Server tab feeds back into saved settings`() =
        dialog(initialTab = 6) { result ->
            // Ordinal 0 is Enable Server, which starts a real server on a real port — never touch it.
            onAllNodes(isToggleable())[1].performScrollTo().performClick()
            onNodeWithText("Apply").performClick()

            assertEquals(true, result.saved?.serverSettings?.apiKeyEnabled)
        }

    @Test
    fun `editing the host field on the ATEM tab feeds back into saved settings`() = dialog(initialTab = 7) { result ->
        onAllNodes(hasSetTextAction())[0].performScrollTo().performTextReplacement("test-atem-host")
        onNodeWithText("Apply").performClick()

        assertEquals("test-atem-host", result.saved?.atemSettings?.host)
    }

    @Test
    fun `adding a Companion Satellite connection without OBS feeds back into saved settings`() =
        dialog(initialTab = 8) { result ->
            onNodeWithText("+ Add Connection").performScrollTo().performClick()
            onNodeWithText("Apply").performClick()

            assertEquals(2, result.saved?.companionSatelliteConnections?.size)
        }

    @Test
    fun `the OBS and Companion Satellite tabs feed control changes back into saved settings`() = dialog(
        initialTab = 8,
        obsManager = OBSWebSocketManager(),
    ) { result ->
        onAllNodes(isToggleable())[0].performScrollTo().performClick() // OBS tab: "Connect to OBS Studio"

        onNodeWithText("Companion Satellite").performClick()
        onNodeWithText("+ Add Connection").performScrollTo().performClick()

        onNodeWithText("Apply").performClick()

        assertEquals(true, result.saved?.obsSettings?.enabled)
        assertEquals(2, result.saved?.companionSatelliteConnections?.size)
    }

    @Test
    fun `the tab strip's overflow arrows appear with the overflow and scroll it`() =
        dialog(width = OVERFLOWING_STRIP_WIDTH) {
            // The tabs do not fit this width, which is the whole reason the arrows exist: there is
            // somewhere to go forward to, and nowhere to go back to until we have.
            onNodeWithTag(TAB_STRIP_ARROW_BACK_TAG).assertDoesNotExist()
            onNodeWithTag(TAB_STRIP_ARROW_FORWARD_TAG).assertExists()

            onNodeWithTag(TAB_STRIP_ARROW_FORWARD_TAG).performClick()
            // The strip moved: there is now a way back, which there was not a moment ago.
            waitUntilAtLeastOneExists(hasTestTag(TAB_STRIP_ARROW_BACK_TAG))

            // And back again returns the first tab to view.
            onNodeWithTag(TAB_STRIP_ARROW_BACK_TAG).performClick()
            waitUntilAtLeastOneExists(hasText("System") and hasClickAction())
            onNodeWithText("System").assertIsDisplayed()
        }

    @Test
    fun `an OBS connection adds an OBS tab ahead of Companion Satellite`() = dialog(
        obsManager = OBSWebSocketManager(),
    ) {
        onNodeWithText("OBS").assertExists()

        // The last two tabs sit past the right edge of the strip at this window width — which is
        // what the strip's own overflow arrows are for, so scroll them in the way a user would.
        onNodeWithText("OBS").performScrollTo().performClick()
        onNodeWithText("OBS").assertIsSelected()

        onNodeWithText("Companion Satellite").performScrollTo().performClick()
        onNodeWithText("Companion Satellite").assertIsSelected()
    }

    @Test
    fun `OptionsDialog renders nothing when not visible, using only its required parameters`() = runComposeUiTest {
        setContent {
            OptionsDialog(
                isVisible = false,
                theme = ThemeMode.LIGHT,
                settingsManager = SettingsManager(),
                companionServer = CompanionServer(shutdownGraceMs = 0),
                remoteClientManager = RemoteClientManager(),
                onDismiss = {},
            )
        }
        onNodeWithText("Apply").assertDoesNotExist()
    }

    @Test
    fun `OptionsDialog renders nothing when not visible, with every optional parameter supplied`() = runComposeUiTest {
        setContent {
            OptionsDialog(
                isVisible = false,
                theme = ThemeMode.LIGHT,
                settingsManager = SettingsManager(),
                companionServer = CompanionServer(shutdownGraceMs = 0),
                remoteClientManager = RemoteClientManager(),
                onDismiss = {},
                calendarSync = null,
                onSave = {},
                onIdentifyScreen = {},
                onIdentifyBrowserSource = {},
                onIdentifyNdi = {},
                onIdentifyOmt = {},
                scenes = emptyList(),
                obsManager = null,
                companionSatelliteViewModel = null,
                initialTab = 0,
                initialSettings = AppSettings(),
            )
        }
        onNodeWithText("Apply").assertDoesNotExist()
    }

    @Test
    fun `every optional callback can be supplied explicitly instead of defaulted`() = runComposeUiTest {
        setContent {
            OptionsDialogContent(
                theme = ThemeMode.LIGHT,
                settingsManager = SettingsManager(),
                companionServer = CompanionServer(shutdownGraceMs = 0),
                remoteClientManager = RemoteClientManager(),
                onDismiss = {},
                calendarSync = null,
                onSave = {},
                onIdentifyScreen = {},
                onIdentifyBrowserSource = {},
                onIdentifyNdi = {},
                onIdentifyOmt = {},
                scenes = emptyList(),
                obsManager = null,
                companionSatelliteViewModel = null,
                initialTab = 0,
                initialSettings = AppSettings(),
                detectScreens = { emptyList() },
            )
        }
        onNodeWithText("System").assertIsSelected()
    }
}
