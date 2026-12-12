package org.churchpresenter.app.churchpresenter

import org.churchpresenter.liveoutput.clearFromOperator
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.liveoutput.cueOrSetAnnouncementText
import org.churchpresenter.liveoutput.showLowerThird
import org.churchpresenter.presentationengine.model.Deck
import org.churchpresenter.settings.stageMonitorScreenIndices
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.ProjectionSettings
import org.churchpresenter.sharedui.models.Presenting
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * What the main window's output actions do, over only the collaborators each one uses -- so they can
 * be driven without building the whole main window. The `MainDesktopScope` members and extensions
 * of the same purpose delegate here.
 */

/**
 * Pushes the presentation's current slide to the presenter — shared by the clicker keys and the
 * next/previous slide Instance Link commands. Only pushes when Presentation is actually the live
 * content, same gate PresentationTab's own slide-push effect uses.
 */
internal suspend fun pushPresentationSlideIfLive(
    presentation: PresentationSlideCursor,
    presenterManager: PresenterManager,
) {
    val index = presentation.selectedSlideIndex
    val slideCount = presentation.slideFiles.size
    if (!shouldPushSlide(presenterManager.slideContent.value, index, slideCount)) return
    val (bitmap, nextBitmap) = decodeSlideBitmaps(
        presentation.slideFiles,
        index,
        presentation.nextShownSlideIndex(index),
    )
    // The slide's file is gone from the cache: leave what is on the output alone.
    if (bitmap == null) return
    presenterManager.setSelectedSlide(bitmap)
    presenterManager.setLiveSlide(presentation.presentationName, index)
    presenterManager.setNextSlide(nextBitmap)
    presenterManager.setPresenterNotes(presenterNotesAt(presentation.slideNotes, index))
    // Keep animated playback in sync (or cleared) so a stale animated frame from a
    // previous slide can never override the freshly pushed static slide.
    presentation.deck?.let { presenterManager.presentationShowSlide(it, index) }
        ?: presenterManager.clearPresentationPlayback()
}

/**
 * One clicker press: the deck's next or previous animation step, else the next or previous slide.
 *
 * [deck] is the selected presentation's parsed deck, read as the press arrives; a parameter only so a
 * test can hand in an animated one, which no file a test can cheaply load would parse into.
 */
internal suspend fun clickPresentationSlide(
    forward: Boolean,
    presentation: PresentationSlideCursor,
    presenterManager: PresenterManager,
    deck: Deck? = presentation.deck,
) {
    val index = presentation.selectedSlideIndex
    val stepped = deck != null && if (forward) {
        presenterManager.advancePresentationStep(deck, index)
    } else {
        presenterManager.rewindPresentationStep(deck, index)
    }
    if (!stepped) {
        if (forward) presentation.nextSlide() else presentation.previousSlide()
        pushPresentationSlideIfLive(presentation, presenterManager)
    }
}

/**
 * Clears every output, including a "Send to Stage Monitor" lock, from the Clear shortcut.
 * [pauseMedia] is the Media tab's pause, null when there is no media player.
 */
internal fun clearAllOutputs(
    presenterManager: PresenterManager,
    projectionSettings: ProjectionSettings,
    link: InstanceLinkBridge,
    pauseMedia: (() -> Unit)?,
) {
    pauseMedia?.invoke()
    presenterManager.clearFromOperator()
    link.sendClear?.invoke()
    // Also release any "Send to Stage Monitor" lock (e.g. from Announcements)
    // so the stage monitor goes back to following the main presenting mode.
    stageMonitorScreenIndices(projectionSettings)
        .forEach { presenterManager.setScreenLock(it, null) }
}

/**
 * Puts a Schedule announcement row on screen. [timerExpiredDefaultLabel] is what a timer row with no
 * expiry text of its own shows when it runs out; [presenting] takes announcements live.
 */
internal fun presentAnnouncementItem(
    item: ScheduleItem.AnnouncementItem,
    timerExpiredDefaultLabel: String,
    presenterManager: PresenterManager,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    presenting: (Presenting) -> Unit,
) {
    onSettingsChange { settings ->
        withAnnouncementFrom(settings, item)
    }
    if (item.isTimer) {
        presenterManager.goLiveAnnouncementTimer(
            item,
            timerExpiredText = item.timerExpiredText.ifBlank { timerExpiredDefaultLabel },
        )
    } else {
        cueOrSetAnnouncementText(presenterManager, item.text)
    }
    presenting(Presenting.ANNOUNCEMENTS)
}

/**
 * Puts a Schedule lower-third row up from the preset of that name in [lowerThirdFolder], if there is
 * one. The folder is listed and the preset read on [io], since it may be on a network share; only
 * the hand-off to the output happens on the caller's thread.
 */
internal suspend fun presentLowerThirdItem(
    item: ScheduleItem.LowerThirdItem,
    lowerThirdFolder: String,
    presenterManager: PresenterManager,
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    val preset = withContext(io) {
        val lottieFolder = File(lowerThirdFolder)
        findLottiePresetFile(lottieFolder.listFiles()?.toList(), item.presetLabel, item.presetId)
            ?.takeIf { it.exists() }
            ?.let { it.nameWithoutExtension to it.readText() }
    } ?: return
    val (name, json) = preset
    presenterManager.previewBus.showLowerThird(json, item.pauseAtFrame, -1f, item.pauseDurationMs, name)
}
