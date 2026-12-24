package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.bibletab.goLiveWithReference
import org.churchpresenter.bibletab.searchFor
import org.churchpresenter.diagnostics.CrashReporter
import org.churchpresenter.diagnostics.UiActivity
import org.churchpresenter.media.composables.SoftwareVideoPlayer
import org.churchpresenter.media.composables.VideoPlayer
import org.churchpresenter.media.composables.isVlcAvailable
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.songs.ScheduleSongAction
import java.awt.GraphicsEnvironment

/**
 * The effects that come first on the main screen: the tab clamp, the STT address it remembers, and
 * the hidden players that keep media running while the Media tab is not showing.
 */
@Composable
internal fun MainDesktopScope.LeadingEffects() {
    // A pictures folder changed in Settings opens at once, not at the next start.
    LaunchedEffect(appSettings) { picturesViewModel.updateSettings(appSettings) }
    // The picture slideshow's audio: its output device, and fading when the screen moves on (#1175).
    SoundtrackEffects()

    // The Bible editor saved: load the Bibles again with its corrections.
    val verseEditsKey = live.bibleEditsRevision
    val loadedVerseEditsKey = remember { mutableStateOf(verseEditsKey) }
    LaunchedEffect(verseEditsKey) {
        if (verseEditsKey != loadedVerseEditsKey.value) {
            loadedVerseEditsKey.value = verseEditsKey
            bibleViewModel.reloadForVerseEdits()
        }
    }

    // Persist the clamped value back into state after composition.
    LaunchedEffect(effectiveTabIndex) {
        if (state.selectedTabIndex != effectiveTabIndex) state.selectedTabIndex = effectiveTabIndex
    }

    // Remember the URL of the first successful STT connection so the Bible-tab connect
    // button stays visible across restarts (and hides again if the URL later changes).
    val sttConnected = sttManager?.connected?.value == true
    LaunchedEffect(sttConnected) {
        val urlToPersist = sttUrlToPersist(appSettings, sttConnected)
        if (urlToPersist != null) {
            onSettingsChange { s -> withSttLastConnectedUrl(s, urlToPersist) }
        }
    }

    // Hidden VLCJ player for audio: keeps audio playing when user switches away from Media tab.
    // Only composed when NOT on the Media tab (the tab has its own VideoPlayer).
    if (mediaViewModel != null &&
        shouldHostBackgroundAudio(mediaViewModel.isAudioFile, mediaViewModel.isPlaying, currentTab)
    ) {
        VideoPlayer(
            viewModel = mediaViewModel,
            modifier = Modifier.size(0.dp),
        )
    }
    // Master video decoder for video files when away from Media tab.
    // When on Media tab, MediaTab hosts its own SoftwareVideoPlayer (the master decoder).
    // Both are mutually exclusive so only one decoder runs at a time.
    if (mediaViewModel != null &&
        shouldHostBackgroundVideo(mediaViewModel.isAudioFile, mediaViewModel.isLoaded, currentTab)
    ) {
        SoftwareVideoPlayer(
            viewModel = mediaViewModel,
            modifier = Modifier.size(0.dp),
            // Off the Media tab this is the only decoder, so it carries the sound. Its audio is
            // always on: VLC takes it when the clip opens, and a clip opened paused can still be
            // played from here -- by a macro, a remote or a cue -- which with it off was silent.
            audioEnabled = true,
        )
    }
}

/** What is asked for from outside the tabs: a reference to show, a slide command, a Bible search. */
@Composable
private fun MainDesktopScope.AskedForEffects() {
    // The helper's "show John 3:16": the Bible tab's own way in, so the verse is found in any language
    // and shown with every Bible setting, as if typed in its search box and sent live.
    // Only the Bible tab puts a verse up from it unless Bible is already live, so it is opened first and
    // given its frames to come on screen before the reference reaches it.
    LaunchedEffect(flows.showReferenceFlow) {
        flows.showReferenceFlow?.collect { reference ->
            selectTab(Tabs.BIBLE)
            repeat(BIBLE_TAB_FRAMES) { withFrameNanos { } }
            bibleViewModel.goLiveWithReference(reference)
        }
    }

    // A Search Bible action: the tab is opened first and given its frames, as for the helper's verse.
    LaunchedEffect(flows.slideCommandFlow) {
        flows.slideCommandFlow?.collect { command -> runSlideCommand(command) }
    }

    LaunchedEffect(flows.bibleSearchFlow) {
        flows.bibleSearchFlow?.collect { query ->
            selectTab(Tabs.BIBLE)
            repeat(BIBLE_TAB_FRAMES) { withFrameNanos { } }
            bibleViewModel.searchFor(query)
        }
    }
}

/**
 * The effects that come last: the schedule and media hooks, the remote commands, and the focus and
 * diagnostics work that follows a tab change or a closed dialog.
 */
@Composable
internal fun MainDesktopScope.TrailingEffects() {
    // The translations the Bible tab actually loaded, a follower's copies of the primary's
    // included, for the launch ping's count.
    LaunchedEffect(bibleViewModel) {
        snapshotFlow { bibleViewModel.loadedTranslations.value.size }
            .collect { publish.onBibleTranslationsLoaded?.invoke(it) }
    }
    LaunchedEffect(scheduleViewModel) {
        scheduleViewModel.onItemPresented = live.onRowWentLive
        scheduleViewModel.onRowActions = live.onRowActions
    }

    // A clip a cue started belongs on the live output: being handed the row cleared it, and
    // nothing else will push it back. See MediaViewModel.onCuePlaybackStarted.
    LaunchedEffect(mediaViewModel, presenterManager) {
        mediaViewModel?.onCuePlaybackStarted = { url, type ->
            presenterManager.setCurrentMedia(url, type)
            presenterManager.setPresentingMode(Presenting.MEDIA)
            presenterManager.setShowPresenterWindow(true)
        }
    }

    RemoteCommandEffects(
        appSettings = appSettings,
        picturesViewModel = picturesViewModel,
        presentationViewModel = presentationViewModel,
        bibleViewModel = bibleViewModel,
        presenterManager = presenterManager,
        resolveImageFile = flows.resolveImageFile,
        onSettingsChange = onSettingsChange,
        onSongItemSelected = { selection ->
            val action = if (selection.goLive) ScheduleSongAction.GO_LIVE else ScheduleSongAction.OPEN
            state.select(selection.item, action, songSource = selection.source)
        },
        onPictureItemSelected = { state.select(it) },
        onPresentationItemSelected = { state.select(it) },
        onMediaItemSelected = { state.select(it) },
        onSelectTab = this::selectTab,
        pushCurrentSlideIfLive = this::pushCurrentSlideIfLive,
        remotePresentationPlayPauseFlow = flows.remotePresentationPlayPauseFlow,
        remotePresentationLoopToggleFlow = flows.remotePresentationLoopToggleFlow,
        remotePresentationGotoFlow = flows.remotePresentationGotoFlow,
        selectPictureImageFlow = flows.selectPictureImageFlow,
        nextPictureFlow = flows.nextPictureFlow,
        previousPictureFlow = flows.previousPictureFlow,
        nextSlideFlow = flows.nextSlideFlow,
        previousSlideFlow = flows.previousSlideFlow,
        selectSlideFlow = flows.selectSlideFlow,
        selectBibleVerseFlow = flows.selectBibleVerseFlow,
        remoteSelectSongFlow = flows.remoteSelectSongFlow,
        remoteSelectPictureFlow = flows.remoteSelectPictureFlow,
        remoteSelectPresentationFlow = flows.remoteSelectPresentationFlow,
        remoteSelectMediaFlow = flows.remoteSelectMediaFlow,
        uploadPresentationFlow = flows.uploadPresentationFlow,
        statisticsManager = statisticsManager,
    )

    LaunchedEffect(flows.selectTabFlow) {
        flows.selectTabFlow?.collect { tab -> selectTab(tab) }
    }

    AskedForEffects()

    LaunchedEffect(state.selectedTabIndex) {
        publish.onTabChange(state.selectedTabIndex)
        visibleTabs.getOrNull(effectiveTabIndex)?.let(publish.onCurrentTabChange)
        visibleTabs.getOrNull(effectiveTabIndex)?.name?.let { tabName ->
            CrashReporter.setTag("active_tab", tabName)
            UiActivity.shared.note("tab", tabName)
        }
        // Re-request focus so F-key shortcuts keep working after the new tab's children steal focus
        mainFocusRequester.requestFocus()
    }
    // Restore focus whenever a dialog closes (DialogWindow steals OS focus; without this, arrow
    // keys and other shortcuts stop working until the user clicks back on the main window).
    LaunchedEffect(dialogDismissSignal) {
        if (dialogDismissSignal > 0) mainFocusRequester.requestFocus()
    }

    // One-time startup snapshot of the configuration as searchable Sentry tags, so errors can
    // be filtered by setup (screen/output count, integrations, VLC availability). Off the main
    // thread because the VLC probe can block.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val screenCount = try {
                GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.size
            } catch (_: Exception) { 0 }
            CrashReporter.setConfigTags(
                mapOf(
                    "vlc.available" to isVlcAvailable.toString(),
                    "screen.count" to screenCount.toString(),
                    "output.count" to appSettings.projectionSettings.screenAssignments.size.toString(),
                    "atem.enabled" to appSettings.atemSettings.host.isNotBlank().toString(),
                    "obs.enabled" to appSettings.obsSettings.enabled.toString(),
                    "server.enabled" to appSettings.serverSettings.enabled.toString(),
                ),
            )
        }
    }
}

/** Frames given to the Bible tab to come on screen before the helper's reference reaches it. */
private const val BIBLE_TAB_FRAMES = 2
