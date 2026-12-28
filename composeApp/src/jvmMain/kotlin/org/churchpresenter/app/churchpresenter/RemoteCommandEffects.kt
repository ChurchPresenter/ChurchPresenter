package org.churchpresenter.app.churchpresenter

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.Flow
import org.churchpresenter.app.churchpresenter.remote.RemoteSongSelection
import org.churchpresenter.bibletab.BibleViewModel
import org.churchpresenter.bibletab.LiveReference
import org.churchpresenter.bibletab.followRemoteVerse
import org.churchpresenter.bibletab.getWholeVerses
import org.churchpresenter.bibletab.logLiveReference
import org.churchpresenter.bibletab.resolveBookIndex
import org.churchpresenter.bibletab.versePageOf
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.liveoutput.PresenterManager
import org.churchpresenter.server.SelectBibleVerseRequest
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.slides.data.RecentPresentationFiles
import org.churchpresenter.slides.viewmodel.PicturesViewModel
import org.churchpresenter.slides.viewmodel.PresentationViewModel
import org.churchpresenter.statistics.StatisticsManager
import java.io.File

/**
 * Everything the app does because a *remote* asked it to — a Companion button, a phone, a linked
 * instance — collected out of `MainDesktop`'s body.
 *
 * Each block is one command flow and what it drives. They are wiring by nature: the bodies are
 * calls onto the view models that own the state, so this takes those rather than a callback per
 * command, which would only move the same lines to the call site. `MainDesktop` is the documented
 * place where view models are wired top-down; this stays inside that, and no other file should
 * take one.
 */
@Composable
internal fun RemoteCommandEffects(
    appSettings: AppSettings,
    picturesViewModel: PicturesViewModel,
    presentationViewModel: PresentationViewModel,
    bibleViewModel: BibleViewModel,
    presenterManager: PresenterManager,
    resolveImageFile: ((folderId: String, index: Int) -> File?)?,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onSongItemSelected: (RemoteSongSelection) -> Unit,
    onPictureItemSelected: (ScheduleItem.PictureItem) -> Unit,
    onPresentationItemSelected: (ScheduleItem.PresentationItem) -> Unit,
    onMediaItemSelected: (ScheduleItem.MediaItem) -> Unit,
    onSelectTab: (Tabs) -> Unit,
    pushCurrentSlideIfLive: suspend () -> Unit,
    remotePresentationPlayPauseFlow: Flow<Unit>? = null,
    remotePresentationLoopToggleFlow: Flow<Unit>? = null,
    remotePresentationGotoFlow: Flow<Int>? = null,
    selectPictureImageFlow: Flow<Pair<String, Int>>? = null,
    nextPictureFlow: Flow<Unit>? = null,
    previousPictureFlow: Flow<Unit>? = null,
    nextSlideFlow: Flow<Unit>? = null,
    previousSlideFlow: Flow<Unit>? = null,
    selectSlideFlow: Flow<Pair<String, Int>>? = null,
    selectBibleVerseFlow: Flow<SelectBibleVerseRequest>? = null,
    remoteSelectSongFlow: Flow<RemoteSongSelection>? = null,
    remoteSelectPictureFlow: Flow<ScheduleItem.PictureItem>? = null,
    remoteSelectPresentationFlow: Flow<ScheduleItem.PresentationItem>? = null,
    remoteSelectMediaFlow: Flow<ScheduleItem.MediaItem>? = null,
    uploadPresentationFlow: Flow<File>? = null,
    statisticsManager: StatisticsManager? = null,
) {
    val openTabOnDeckUpload by rememberUpdatedState(appSettings.serverSettings.openTabOnDeckUpload)
    RemotePresentationEffects(
        presentationViewModel = presentationViewModel,
        presenterManager = presenterManager,
        onSettingsChange = onSettingsChange,
        // A deck a phone uploads is added without moving the operator, unless Server settings say so
        onSelectTab = { tab -> if (openTabOnDeckUpload) onSelectTab(tab) },
        pushCurrentSlideIfLive = pushCurrentSlideIfLive,
        remotePresentationPlayPauseFlow = remotePresentationPlayPauseFlow,
        remotePresentationLoopToggleFlow = remotePresentationLoopToggleFlow,
        remotePresentationGotoFlow = remotePresentationGotoFlow,
        nextSlideFlow = nextSlideFlow,
        previousSlideFlow = previousSlideFlow,
        selectSlideFlow = selectSlideFlow,
        uploadPresentationFlow = uploadPresentationFlow,
    )
    RemotePictureEffects(
        picturesViewModel = picturesViewModel,
        presenterManager = presenterManager,
        resolveImageFile = resolveImageFile,
        selectPictureImageFlow = selectPictureImageFlow,
        nextPictureFlow = nextPictureFlow,
        previousPictureFlow = previousPictureFlow,
    )
    RemoteBibleEffects(
        appSettings = appSettings,
        bibleViewModel = bibleViewModel,
        presenterManager = presenterManager,
        onSelectTab = onSelectTab,
        selectBibleVerseFlow = selectBibleVerseFlow,
        statisticsManager = statisticsManager,
    )
    RemoteTabSelectionEffects(
        onSongItemSelected = onSongItemSelected,
        onPictureItemSelected = onPictureItemSelected,
        onPresentationItemSelected = onPresentationItemSelected,
        onMediaItemSelected = onMediaItemSelected,
        onSelectTab = onSelectTab,
        remoteSelectSongFlow = remoteSelectSongFlow,
        remoteSelectPictureFlow = remoteSelectPictureFlow,
        remoteSelectPresentationFlow = remoteSelectPresentationFlow,
        remoteSelectMediaFlow = remoteSelectMediaFlow,
    )
}

/**
 * The deck: play/pause, loop, go to a slide, step through, and a deck uploaded from a phone.
 *
 * Every one of these ends at [PresentationViewModel] or at the presenter, and `pushCurrentSlideIfLive`
 * is what tells the clients where the deck ended up.
 */
@Composable
private fun RemotePresentationEffects(
    presentationViewModel: PresentationViewModel,
    presenterManager: PresenterManager,
    onSettingsChange: ((AppSettings) -> AppSettings) -> Unit,
    onSelectTab: (Tabs) -> Unit,
    pushCurrentSlideIfLive: suspend () -> Unit,
    remotePresentationPlayPauseFlow: Flow<Unit>?,
    remotePresentationLoopToggleFlow: Flow<Unit>?,
    remotePresentationGotoFlow: Flow<Int>?,
    nextSlideFlow: Flow<Unit>?,
    previousSlideFlow: Flow<Unit>?,
    selectSlideFlow: Flow<Pair<String, Int>>?,
    uploadPresentationFlow: Flow<File>?,
) {
    LaunchedEffect(remotePresentationPlayPauseFlow) {
        remotePresentationPlayPauseFlow?.collect { presentationViewModel.togglePlayPause() }
    }
    LaunchedEffect(remotePresentationLoopToggleFlow) {
        remotePresentationLoopToggleFlow?.collect {
            presentationViewModel.isLooping = !presentationViewModel.isLooping
            onSettingsChange { s ->
                s.copy(presentationSettings = s.presentationSettings.copy(isLooping = presentationViewModel.isLooping))
            }
        }
    }
    LaunchedEffect(remotePresentationGotoFlow) {
        remotePresentationGotoFlow?.collect { index ->
            if (isValidSlideIndex(index, presentationViewModel.slideFiles.size)) {
                presentationViewModel.selectSlide(index)
            }
        }
    }
    LaunchedEffect(nextSlideFlow) {
        nextSlideFlow?.collect {
            presentationViewModel.nextSlide()
            pushCurrentSlideIfLive()
        }
    }
    LaunchedEffect(previousSlideFlow) {
        previousSlideFlow?.collect {
            presentationViewModel.previousSlide()
            pushCurrentSlideIfLive()
        }
    }
    LaunchedEffect(selectSlideFlow) {
        selectSlideFlow?.collect { (_, index) -> showSlideAt(presentationViewModel, presenterManager, index) }
    }
    LaunchedEffect(uploadPresentationFlow) {
        uploadPresentationFlow?.collect { file ->
            presentationViewModel.addPresentation(file)
            RecentPresentationFiles.add(file.absolutePath)
            // Switch to the Presentations tab so the user can see the newly loaded file
            onSelectTab(Tabs.PRESENTATION)
        }
    }
}

/**
 * The slideshow: one image chosen by id, and stepping through the folder.
 *
 * The chosen-image path is the long one because a phone can pick from a folder this machine is not
 * showing — see the comments inside it.
 */
@Composable
private fun RemotePictureEffects(
    picturesViewModel: PicturesViewModel,
    presenterManager: PresenterManager,
    resolveImageFile: ((folderId: String, index: Int) -> File?)?,
    selectPictureImageFlow: Flow<Pair<String, Int>>?,
    nextPictureFlow: Flow<Unit>?,
    previousPictureFlow: Flow<Unit>?,
) {
    LaunchedEffect(selectPictureImageFlow) {
        selectPictureImageFlow?.collect { (folderId, index) ->
            // Derive the folderId of the currently loaded Pictures-tab folder (same hash as
            // CompanionServer.updatePictures and the LaunchedEffect(pictureFolder, …) above).
            val activeFolderId = picturesViewModel.selectedFolder?.let { stableFileId(it) }

            // Resolve the file from the server's file map so selections from any folder
            // (including session-only device_uploads) go to the correct image.
            val imageFile = resolveImageFile?.invoke(folderId, index)
            if (isUsableImageFile(imageFile) && imageFile != null) {
                // When the selection is from a DIFFERENT folder (e.g. device_uploads), load
                // that folder into picturesViewModel NOW, before changing the presenting mode.
                // This prevents PicturesTab's syncWithPresenter LaunchedEffect from firing with
                // stale files and overwriting the correct image path in the presenter.
                if (shouldSwitchPictureFolder(folderId, activeFolderId)) {
                    picturesViewModel.openFolder(imageFile.parentFile)
                }
                // Set the selected index (images are populated once openFolder returns).
                if (index in picturesViewModel.images.indices) {
                    picturesViewModel.selectedImageIndex = index
                }
                // Now syncWithPresenter will read the correct file via getCurrentImageFile().
                presenterManager.setSelectedImagePath(imageFile.absolutePath)
                val nextIdx = nextImageIndex(index, picturesViewModel.images.size)
                presenterManager.setNextImagePath(picturesViewModel.images.getOrNull(nextIdx)?.absolutePath)
                presenterManager.setPresentingMode(Presenting.PICTURES)
                presenterManager.setShowPresenterWindow(true)
            } else {
                // Fallback: resolveImageFile not wired or file not found — use VM directly.
                showPictureAt(picturesViewModel, presenterManager, index)
            }
        }
    }
    LaunchedEffect(nextPictureFlow) {
        nextPictureFlow?.collect {
            picturesViewModel.nextImage()
            picturesViewModel.syncWithPresenter(presenterManager.slidesOutput)
        }
    }
    LaunchedEffect(previousPictureFlow) {
        previousPictureFlow?.collect {
            picturesViewModel.previousImage()
            picturesViewModel.syncWithPresenter(presenterManager.slidesOutput)
        }
    }
}

/**
 * A verse put on screen by a remote, and the reference logged as having gone live.
 *
 * Each verse shown is recorded for the usage statistics and CCLI report, exactly as the Bible
 * tab records its own go-lives — a verse a phone projects is just as much in front of the
 * congregation. It is recorded under the translation that was shown: the phone's own when it
 * sent its text, this machine's otherwise.
 */
@Composable
private fun RemoteBibleEffects(
    appSettings: AppSettings,
    bibleViewModel: BibleViewModel,
    presenterManager: PresenterManager,
    onSelectTab: (Tabs) -> Unit,
    selectBibleVerseFlow: Flow<SelectBibleVerseRequest>?,
    statisticsManager: StatisticsManager?,
) {
    LaunchedEffect(selectBibleVerseFlow) {
        selectBibleVerseFlow?.collect { req ->
            val primaryBible = bibleViewModel.primaryBible.value

            // By the canonical book number where the client sends one, else by name: a phone reading
            // an Arabic Bible names the book in Arabic, which this machine's list cannot match.
            val bookIndex = bibleViewModel.resolveBookIndex(req.bookName, req.bookId)
            // This machine's own name for the book, so the lookup below works in any language.
            val localBookName = bibleViewModel.books.value.getOrNull(bookIndex) ?: req.bookName

            val resolved = bibleViewModel.getWholeVerses(localBookName, req.chapter, req.verseNumber)
            val whole = remoteSelectedVerses(
                resolved = resolved,
                request = req,
                translationFileName = appSettings.bibleSettings.translationList().firstOrNull()?.fileName.orEmpty(),
                bibleAbbreviation = primaryBible?.getBibleAbbreviation() ?: "",
                bibleName = primaryBible?.getBibleTitle() ?: "",
            )
            // A remote that names no page has no way to ask for the next one, so it gets the whole verse.
            val verses = req.page?.let { bibleViewModel.versePageOf(whole, it) } ?: whole

            presenterManager.setSelectedVerses(verses)
            presenterManager.setPresentingMode(Presenting.BIBLE)
            presenterManager.setShowPresenterWindow(true)
            // The tab goes to the verse too, unless this machine's Bible does not have it.
            if (bookIndex >= 0 && resolved.isNotEmpty()) {
                bibleViewModel.followRemoteVerse(
                    bookIndex,
                    req.chapter,
                    req.verseNumber,
                    req.verseRange,
                    page = req.page ?: 0,
                )
            }
            onSelectTab(Tabs.BIBLE)
            verses.firstOrNull()?.let { shown ->
                for (number in remoteVerseNumbers(req)) {
                    statisticsManager?.recordVerseDisplay(shown.bibleName, shown.bookName, shown.chapter, number)
                }
            }
            if (bookIndex >= 0) {
                // Capture the full span the client asked for: parse req.verseRange ("1-3", "2,4,5")
                // and take its max as the end, rather than hardcoding null (which dropped the range).
                val verseEnd = parseVerseRangeEnd(req.verseRange, req.verseNumber)
                bibleViewModel.logLiveReference(
                    LiveReference(
                        displayBookIndex = bookIndex,
                        chapter = req.chapter,
                        verseStart = req.verseNumber,
                        verseEnd = verseEnd,
                        source = "remote",
                        autoFollow = bibleViewModel.autoFollowEnabled.value,
                    ),
                )
            }
        }
    }
}

/**
 * The four content types a remote can hand to a tab.
 *
 * Each is the same shape — take the item, then bring its tab forward — and each exists because a
 * remote go-live only flips the presenting mode; the tab still has to load the real content.
 */
@Composable
private fun RemoteTabSelectionEffects(
    onSongItemSelected: (RemoteSongSelection) -> Unit,
    onPictureItemSelected: (ScheduleItem.PictureItem) -> Unit,
    onPresentationItemSelected: (ScheduleItem.PresentationItem) -> Unit,
    onMediaItemSelected: (ScheduleItem.MediaItem) -> Unit,
    onSelectTab: (Tabs) -> Unit,
    remoteSelectSongFlow: Flow<RemoteSongSelection>?,
    remoteSelectPictureFlow: Flow<ScheduleItem.PictureItem>?,
    remoteSelectPresentationFlow: Flow<ScheduleItem.PresentationItem>?,
    remoteSelectMediaFlow: Flow<ScheduleItem.MediaItem>?,
) {
    LaunchedEffect(remoteSelectSongFlow) {
        remoteSelectSongFlow?.collect { selection ->
            onSongItemSelected(selection)
            // A song only added to the schedule from a phone is not on the output: leave the
            // operator on the tab they are working in.
            if (selection.goLive) onSelectTab(Tabs.SONGS)
        }
    }
    LaunchedEffect(remoteSelectPictureFlow) {
        remoteSelectPictureFlow?.collect { pictureItem ->
            onPictureItemSelected(pictureItem)
            onSelectTab(Tabs.PICTURES)
        }
    }
    LaunchedEffect(remoteSelectPresentationFlow) {
        remoteSelectPresentationFlow?.collect { presentationItem ->
            onPresentationItemSelected(presentationItem)
            onSelectTab(Tabs.PRESENTATION)
        }
    }
    LaunchedEffect(remoteSelectMediaFlow) {
        remoteSelectMediaFlow?.collect { mediaItem ->
            onMediaItemSelected(mediaItem)
            onSelectTab(Tabs.MEDIA)
        }
    }
}

/** Puts picture [index] of the folder open in [picturesViewModel] live; false when the folder has none there. */
internal fun showPictureAt(
    picturesViewModel: PicturesViewModel,
    presenterManager: PresenterManager,
    index: Int,
): Boolean {
    val images = picturesViewModel.images
    if (index !in images.indices) return false
    picturesViewModel.selectedImageIndex = index
    val currentImage = picturesViewModel.getCurrentImageFile() ?: return false
    presenterManager.setSelectedImagePath(currentImage.absolutePath)
    presenterManager.setNextImagePath(images.getOrNull(nextImageIndex(index, images.size))?.absolutePath)
    presenterManager.setPresentingMode(Presenting.PICTURES)
    presenterManager.setShowPresenterWindow(true)
    return true
}

/**
 * Puts slide [index] of the deck open in [presentationViewModel] live; false when the deck has no
 * such slide, or its file is gone from the cache -- then what is on the output is left alone.
 */
internal suspend fun showSlideAt(
    presentationViewModel: PresentationViewModel,
    presenterManager: PresenterManager,
    index: Int,
): Boolean {
    if (index !in presentationViewModel.slideFiles.indices) return false
    presentationViewModel.selectSlide(index)
    val (bitmap, nextBitmap) = decodeSlideBitmaps(
        presentationViewModel.slideFiles,
        index,
        presentationViewModel.nextShownSlideIndex(index),
    )
    if (bitmap == null) return false
    presenterManager.setSelectedSlide(bitmap)
    presenterManager.setLiveSlide(presentationViewModel.selectedPresentation?.name, index)
    presenterManager.setNextSlide(nextBitmap)
    presenterManager.setPresenterNotes(presenterNotesAt(presentationViewModel.slideNotes, index))
    if (shouldTakePresentationLive(presenterManager.slideContent.value)) {
        presenterManager.setPresentingMode(Presenting.PRESENTATION)
        presenterManager.setShowPresenterWindow(true)
    }
    presentationViewModel.deck?.let { presenterManager.presentationShowSlide(it, index) }
        ?: presenterManager.clearPresentationPlayback()
    return true
}
