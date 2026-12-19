package org.churchpresenter.profiles

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.OutputProfile

/** A page's edit to [resolved]: the profile's own styling to it, anything global to the document. */
internal fun draftSettingsChange(
    resolved: AppSettings,
    profile: OutputProfile,
    onProfileChange: (OutputProfile) -> Unit,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
): ((AppSettings) -> AppSettings) -> Unit = { transform ->
    val updated = transform(resolved)
    onProfileChange(profile.withStylingFrom(updated))
    // Anything the page touched outside the profile-owned fields is genuinely global and goes to
    // the real document -- as a delta, never as a snapshot: `resolved` is stale the instant
    // `onProfileChange` above has run, so handing any of it back wholesale reverts that write.
    if (updated.stockPhotoSettings != resolved.stockPhotoSettings) {
        onSettingsChange { real -> real.copy(stockPhotoSettings = updated.stockPhotoSettings) }
    }
}
