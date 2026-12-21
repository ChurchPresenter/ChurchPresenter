package org.churchpresenter.app.churchpresenter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting

/** An announcement that has run its course: its text comes down, and the output clears if set to. */
internal fun finishAnnouncement(presenterManager: PresenterManager, appSettings: AppSettings) {
    presenterManager.setAnnouncementText("")
    presenterManager.setDisplayedAnnouncementText("")
    presenterManager.overlayFinished(
        Presenting.ANNOUNCEMENTS,
        appSettings.projectionSettings.overlayEndClearsDisplay,
    )
}
