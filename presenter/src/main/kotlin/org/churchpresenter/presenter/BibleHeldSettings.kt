package org.churchpresenter.presenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.churchpresenter.core.models.bible.SelectedVerse
import org.churchpresenter.settings.AppSettings

/**
 * The settings [verses] are drawn with: [appSettings], except while the translation stack has been
 * swapped or changed and the verses have not yet followed it. Until they do they keep the settings
 * they were drawn with, rather than being restyled by the place or file that is about to replace
 * them. A change that leaves the stack alone applies at once.
 */
@Composable
internal fun rememberSettingsForVerses(verses: List<SelectedVerse>, appSettings: AppSettings): AppSettings {
    val held = remember { HeldSettings(verses, appSettings) }
    return held.settingsFor(verses, appSettings)
}

/** What [rememberSettingsForVerses] keeps between compositions. */
internal class HeldSettings(private var verses: List<SelectedVerse>, private var settings: AppSettings) {
    fun settingsFor(next: List<SelectedVerse>, current: AppSettings): AppSettings {
        val sameStack = current.bibleSettings.translationSelectionKey() ==
            settings.bibleSettings.translationSelectionKey()
        if (sameStack || next != verses) {
            verses = next
            settings = current
        }
        return settings
    }
}
