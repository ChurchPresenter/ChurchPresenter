@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.web.tabs

import androidx.compose.ui.test.hasContentDescription
import org.churchpresenter.settings.OutputLook
import org.churchpresenter.settings.SlideLook
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.settings.ScreenAssignment
import org.churchpresenter.settings.WebBookmark
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.models.Presenting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The toolbar's rules beyond what `WebTabTest` drives: where a website may go live, Go Live itself
 * once it may, the page's own title on what the operator saves, and keys the two text fields leave
 * alone.
 */
class WebToolbarTest {

    private fun projection(vararg assignments: ScreenAssignment, showWebsite: Boolean = true) = ProjectionSettings(
        screenAssignments = assignments.toList(),
        outputProfiles = listOf(
            OutputProfile(id = PROFILE, name = "Main", look = OutputLook(slide = SlideLook(web = showWebsite))),
        ),
    )

    private fun onDisplay(display: Int, type: String = "screen", profile: String? = PROFILE) =
        ScreenAssignment(targetDisplay = display, targetType = type, activeProfileId = profile)

    // ── Where a website may go live ─────────────────────────────────────────────────────────────

    @Test
    fun `a regular output on a display whose profile shows websites can take one`() {
        assertTrue(hasWebCapableOutput(projection(onDisplay(1))))
    }

    @Test
    fun `a DeckLink output, an output with no display, or a profile hiding websites cannot`() {
        assertFalse(hasWebCapableOutput(projection(onDisplay(1, type = Constants.TARGET_TYPE_DECKLINK))))
        assertFalse(hasWebCapableOutput(projection(onDisplay(-1))))
        assertFalse(hasWebCapableOutput(projection(onDisplay(1), showWebsite = false)))
        assertFalse(hasWebCapableOutput(projection()))
    }

    @Test
    fun `an output whose profile has gone cannot take one`() {
        assertFalse(hasWebCapableOutput(projection(onDisplay(1, profile = "deleted"))))
    }

    @Test
    fun `one capable output among others is enough`() {
        assertTrue(hasWebCapableOutput(projection(onDisplay(-2), onDisplay(2))))
    }

    private fun virtual(
        omt: Boolean? = null,
        ndi: Boolean? = null,
        source: Boolean? = null,
        showWebsite: Boolean = true,
    ): ProjectionSettings {
        fun one(enabled: Boolean?, build: (Boolean) -> ScreenAssignment) =
            listOfNotNull(enabled?.let(build))
        return ProjectionSettings(
            omtOutputs = one(omt) { ScreenAssignment(omtEnabled = it, activeProfileId = PROFILE) },
            ndiOutputs = one(ndi) { ScreenAssignment(ndiEnabled = it, activeProfileId = PROFILE) },
            browserSourceOutputs = one(source) {
                ScreenAssignment(browserSourceEnabled = it, activeProfileId = PROFILE)
            },
            outputProfiles = listOf(
                OutputProfile(id = PROFILE, name = "Main", look = OutputLook(slide = SlideLook(web = showWebsite))),
            ),
        )
    }

    @Test
    fun `an enabled OMT, NDI or Browser Source output whose profile shows websites can take one`() {
        assertTrue(hasWebCapableOutput(virtual(omt = true)))
        assertTrue(hasWebCapableOutput(virtual(ndi = true)))
        assertTrue(hasWebCapableOutput(virtual(source = true)))
    }

    @Test
    fun `a disabled OMT, NDI or Browser Source output cannot`() {
        assertFalse(hasWebCapableOutput(virtual(omt = false)))
        assertFalse(hasWebCapableOutput(virtual(ndi = false)))
        assertFalse(hasWebCapableOutput(virtual(source = false)))
    }

    @Test
    fun `an OMT, NDI or Browser Source output whose profile hides websites cannot`() {
        assertFalse(hasWebCapableOutput(virtual(omt = true, showWebsite = false)))
        assertFalse(hasWebCapableOutput(virtual(ndi = true, showWebsite = false)))
        assertFalse(hasWebCapableOutput(virtual(source = true, showWebsite = false)))
        assertFalse(hasWebCapableOutput(virtual()))
    }

    // ── Go Live ─────────────────────────────────────────────────────────────────────────────────

    private val liveCapable: (AppSettings) -> AppSettings =
        { it.copy(projectionSettings = projection(onDisplay(1))) }

    @Test
    fun `with a second screen and a capable output, Go Live puts the typed address on screen`() = webTab(
        settings = liveCapable,
        hasSecondaryDisplay = true,
    ) { presenter, _ ->
        onNodeWithText(WebLabel.URL_PLACEHOLDER_DEFAULT).performTextReplacement("example.com")
        webButton(WebLabel.GO_LIVE).assertIsEnabled().performClick()
        waitForIdle()

        assertEquals(Presenting.WEBSITE, presenter.onAir.value)
        assertEquals("https://example.com", presenter.websiteUrl.value)
    }

    @Test
    fun `dev output windows count as an assigned display, but a DeckLink output still does not`() {
        assertTrue(hasWebCapableOutput(projection(onDisplay(-2)), devOutputWindows = true))
        assertFalse(hasWebCapableOutput(projection(onDisplay(-2))))
        val deckLink = projection(onDisplay(-2, type = Constants.TARGET_TYPE_DECKLINK))
        assertFalse(hasWebCapableOutput(deckLink, devOutputWindows = true))
    }

    @Test
    fun `with only an OMT output showing websites and no second screen, Go Live puts the address on it`() = webTab(
        settings = { it.copy(projectionSettings = virtual(omt = true)) },
    ) { presenter, _ ->
        onNodeWithText(WebLabel.URL_PLACEHOLDER_DEFAULT).performTextReplacement("example.com")
        webButton(WebLabel.GO_LIVE).assertIsEnabled().performClick()
        waitForIdle()

        assertEquals(Presenting.WEBSITE, presenter.onAir.value)
    }

    @Test
    fun `with dev output windows and no second screen, Go Live puts the address on them`() = webTab(
        settings = { it.copy(projectionSettings = projection(onDisplay(-2))) },
        devOutputWindows = true,
    ) { presenter, _ ->
        onNodeWithText(WebLabel.URL_PLACEHOLDER_DEFAULT).performTextReplacement("example.com")
        webButton(WebLabel.GO_LIVE).assertIsEnabled().performClick()
        waitForIdle()

        assertEquals(Presenting.WEBSITE, presenter.onAir.value)
    }

    @Test
    fun `a second screen alone is not enough with no output that shows websites`() = webTab(
        hasSecondaryDisplay = true,
    ) { _, _ ->
        onNodeWithText(WebLabel.URL_PLACEHOLDER_DEFAULT).performTextReplacement("example.com")
        webButton(WebLabel.GO_LIVE).assertIsNotEnabled()
    }

    // ── The page's own title ────────────────────────────────────────────────────────────────────

    private val scheduled = ScheduleItem.WebsiteItem(id = "w", url = "https://s.example", title = "Sermon Notes")

    @Test
    fun `a bookmark is saved under the page's title once it has one`() = webTab(
        selectedWebsiteItem = scheduled,
    ) { _, reports ->
        waitForIdle()
        webButton(WebLabel.BOOKMARK_ADD).performClick()

        assertEquals(
            listOf(WebBookmark(url = "https://s.example", title = "Sermon Notes")),
            reports.settingsAfterChange?.webBookmarks,
        )
    }

    @Test
    fun `Add to Schedule carries the page's title once it has one`() = webTab(
        selectedWebsiteItem = scheduled,
    ) { _, reports ->
        waitForIdle()
        webButton(WebLabel.ADD_TO_SCHEDULE).performClick()

        assertEquals(listOf("https://s.example" to "Sermon Notes"), reports.scheduled)
    }

    @Test
    fun `removing one bookmark chip keeps the others`() = webTab(
        settings = {
            it.copy(
                webBookmarks = listOf(
                    WebBookmark(url = "https://a.example", title = "A Site"),
                    WebBookmark(url = "https://b.example", title = "B Site"),
                ),
            )
        },
    ) { _, reports ->
        onAllNodes(hasContentDescription("Remove"))[0].performClick()

        assertEquals(listOf("https://b.example"), reports.settingsAfterChange?.webBookmarks?.map { it.url })
    }

    @Test
    fun `a bookmark chip clicked while live with no live browser yet still moves the bar`() = webTab(
        settings = { it.copy(webBookmarks = listOf(WebBookmark(url = "https://a.example", title = "A Site"))) },
    ) { presenter, _ ->
        presenter.setPresentingMode(Presenting.WEBSITE)
        waitForIdle()

        onNodeWithText("A Site").performClick()
        waitForIdle()

        assertEquals("https://a.example", presenter.websiteUrl.value)
    }

    // ── Keys the fields leave alone ─────────────────────────────────────────────────────────────

    @Test
    fun `only Enter in the address bar navigates`() = webTab { presenter, _ ->
        onNodeWithText(WebLabel.URL_PLACEHOLDER_DEFAULT).performTextReplacement("example.com")
        onNodeWithText("example.com").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()

        assertEquals("", presenter.websiteUrl.value, "nothing was sent to the output")
    }

    @Test
    fun `Enter in type-to-page with no live browser just clears the field`() = webTab { presenter, _ ->
        presenter.setPresentingMode(Presenting.WEBSITE)
        waitForIdle()

        onNodeWithText(WebLabel.TYPE_TO_PAGE_PLACEHOLDER).performTextInput("x")
        onNodeWithText("x").performKeyInput { pressKey(Key.Tab) }
        onNodeWithText("x").assertExists()

        onNodeWithText("x").performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText(WebLabel.TYPE_TO_PAGE_PLACEHOLDER).assertExists()
    }

    // ── Defaults ────────────────────────────────────────────────────────────────────────────────

    @Test
    fun `the tab works on its own defaults once the engine is up`() = runComposeUiTest {
        setContent { MaterialTheme { WebTab(cefInitialized = true) } }

        onNodeWithText(WebLabel.PREVIEW_HINT).assertExists()
        webButton(WebLabel.GO_LIVE).assertIsNotEnabled()
    }

    @Test
    fun `the app's own extras reach the tab - its modifier, the item version, the output's shape and its picker`() =
        runComposeUiTest {
            var pickerDrawn = false
            setContent {
                MaterialTheme {
                    WebTab(
                        modifier = Modifier.testTag("web"),
                        selectedWebsiteItemVersion = 1,
                        cefInitialized = true,
                        cefMacOsUnsupported = false,
                        cefBlockedByPolicy = false,
                        hasSecondaryDisplay = false,
                        previewAspectRatio = 4f / 3f,
                        outputPicker = { pickerDrawn = true },
                    )
                }
            }

            onNodeWithTag("web").assertExists()
            assertTrue(pickerDrawn)
        }

    @Test
    fun `the unavailable panel works on its own defaults`() = runComposeUiTest {
        setContent { MaterialTheme { WebEngineUnavailable() } }

        onNodeWithText(WebLabel.ENGINE_UNAVAILABLE_TITLE).assertExists()
    }

    @Test
    fun `the unavailable panel takes every reason it is given`() = runComposeUiTest {
        setContent {
            MaterialTheme {
                WebEngineUnavailable(
                    modifier = Modifier.testTag("unavailable"),
                    macOsUnsupported = false,
                    blockedByPolicy = false,
                    windowsUnsupported = false,
                )
            }
        }

        onNodeWithTag("unavailable").assertExists()
        onNodeWithText(WebLabel.ENGINE_UNAVAILABLE_BODY).assertExists()
    }

    private companion object {
        const val PROFILE = "main"
    }
}
