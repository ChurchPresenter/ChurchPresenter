@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package org.churchpresenter.bibletab

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeUiTest
import kotlinx.coroutines.Dispatchers
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.BibleSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The view model keeps a copy of the settings and reads it later, when a search runs. The copy has
 * to be the settings the app holds, whichever field changed and whichever tab is open: a field the
 * copy missed was a Search in choice that never reached the search, and `italicBrackets` that never
 * reached it either.
 *
 * Each change is made from outside the tab, as a Settings page or a macro makes it, and what is
 * asserted is the copy itself, so a setting nobody thought to test is covered by the same rule.
 */
class BibleViewModelFollowsSettingsTest {

    private fun bible(change: (BibleSettings) -> BibleSettings): (AppSettings) -> AppSettings =
        { it.copy(bibleSettings = change(it.bibleSettings)) }

    /** Changes that reload nothing: a folder or a stack change is the reload path, tested on its own. */
    private val changes: Map<String, (AppSettings) -> AppSettings> = mapOf(
        "italic brackets" to bible { it.copy(italicBrackets = !it.italicBrackets) },
        "Search in on" to bible { it.copy(searchInEnabled = !it.searchInEnabled) },
        "Search in translation" to bible { it.copy(searchTranslationFile = "other.spb") },
        "match only" to bible { it.copy(searchResultsShowMatchOnly = !it.searchResultsShowMatchOnly) },
        "something outside the Bible settings" to {
            it.copy(
                keyboardShortcutSettings = it.keyboardShortcutSettings.copy(
                    focusSearchOnTabOpen = !it.keyboardShortcutSettings.focusSearchOnTabOpen,
                ),
            )
        },
    )

    private fun ComposeUiTest.followsEveryChange(
        vm: BibleViewModel,
        edit: MutableState<((AppSettings) -> AppSettings)?>,
    ) {
        waitForIdle()
        changes.forEach { (name, change) ->
            val expected = change(vm.appSettings)
            edit.value = change
            waitForIdle()
            assertEquals(expected, vm.appSettings, "the view model's settings after changing: $name")
        }
    }

    @Test
    fun `the view model holds the settings the app holds while the tab is open`() {
        val edit = mutableStateOf<((AppSettings) -> AppSettings)?>(null)
        bibleTab(settingsEdit = edit) { vm, _ -> followsEveryChange(vm, edit) }
    }

    @Test
    fun `the view model holds the settings the app holds while another tab is open`() {
        val edit = mutableStateOf<((AppSettings) -> AppSettings)?>(null)
        bibleTab(
            settingsEdit = edit,
            presenter = FakeBibleOutput(),
            followStack = true,
            tabShown = mutableStateOf(false),
        ) { vm, _ -> followsEveryChange(vm, edit) }
    }

    @Test
    fun `a view model on the app's own settings reads them as they are, with no copy to go stale`() {
        val app = mutableStateOf(AppSettings())
        val vm = BibleViewModel(app, dispatcher = Dispatchers.Unconfined)

        app.value = bible { it.copy(italicBrackets = true) }(app.value)

        assertEquals(true, vm.appSettings.bibleSettings.italicBrackets)
    }
}
