package org.churchpresenter.app.churchpresenter

import org.churchpresenter.app.churchpresenter.remote.LiveSteps
import org.churchpresenter.liveoutput.shouldShowPresenterWindowFor
import org.churchpresenter.sharedui.models.Presenting

/** What the Web, Canvas, Q&A and captions steps put live, as those tabs do. */
internal fun AppRootState.liveSteps(): LiveSteps = LiveSteps(
    webPage = { url ->
        presenterManager.setWebsiteUrl(url)
        present(Presenting.WEBSITE)
    },
    scene = { name ->
        val scene = scenesForInstanceLink.firstOrNull { it.name.equals(name, ignoreCase = true) }
        scene?.let {
            presenterManager.setActiveScene(it)
            present(Presenting.CANVAS)
        }
        scene != null
    },
    nextQuestion = {
        val approved = qaManager.getApprovedQuestions()
        val at = approved.indexOfFirst { it.id == qaManager.displayedQuestion?.id }
        val next = approved.getOrNull(at + 1)
        next?.let { question ->
            qaManager.displayQuestion(question.id)
            presenterManager.setDisplayedQuestion(qaManager.findQuestion(question.id) ?: question)
            presenterManager.setShowQRCodeOnDisplay(false)
            present(Presenting.QA)
        }
        next != null
    },
    clearQuestion = {
        qaManager.clearDisplay()
        presenterManager.setDisplayedQuestion(null)
        // Clearing takes everything down, so it waits for Q&A to be what is on air, as the tab does.
        if (presenterManager.slideContent.value == Presenting.QA) present(Presenting.NONE)
    },
    captions = { present(Presenting.STT) },
)

/** Puts [mode] on air through the Preview bus, and the output window up, as a tab's Go Live does. */
private fun AppRootState.present(mode: Presenting) {
    presenterManager.previewBus.present(mode)
    if (shouldShowPresenterWindowFor(mode)) presenterManager.setShowPresenterWindow(true)
}

/** Opens the window an Open a window step names; false for one it does not know. */
internal fun AppRootState.openMacroWindow(window: String): Boolean {
    when (window.trim().uppercase()) {
        "SETTINGS" -> showOptionsDialog = true
        "SONG_LIBRARY" -> showSongLibraryWindow = true
        "CALENDAR" -> showCalendarWindow = true
        "STATISTICS" -> showStatisticsDialog = true
        "SHORTCUTS" -> showKeyboardShortcutsDialog = true
        else -> return false
    }
    return true
}
