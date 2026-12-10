package org.churchpresenter.app.churchpresenter

import org.churchpresenter.app.churchpresenter.remote.SlideCommand
import org.churchpresenter.app.churchpresenter.remote.SlideshowSettings
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Presenting
import org.churchpresenter.sharedui.models.Tabs
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Carries out what a show-control step asks of the Pictures or Presentation tab -- the same calls
 * the remote's own picture and slide commands make. One of MainDesktop's wiring pieces, under the
 * standing exception AGENT.md records for them.
 */
internal suspend fun MainDesktopScope.runSlideCommand(command: SlideCommand) {
    when (command) {
        is SlideCommand.ShowFolder -> {
            picturesViewModel.selectFolder(File(command.path))
            val picked = command.file?.let { name -> picturesViewModel.images.indexOfFirst { it.name == name } }
            val index = picked?.takeIf { it >= 0 } ?: picturesViewModel.selectedImageIndex
            showPictureAt(picturesViewModel, presenterManager, index)
        }
        is SlideCommand.ShowDeck -> showDeck(command.path)
        is SlideCommand.ShowPicture -> showPictureAt(picturesViewModel, presenterManager, command.index)
        is SlideCommand.StepPicture -> {
            if (command.forward) picturesViewModel.nextImage() else picturesViewModel.previousImage()
            picturesViewModel.syncWithPresenter(presenterManager.slidesOutput)
        }
        is SlideCommand.Advance -> advanceSlides(command.forward)
        is SlideCommand.Slideshow -> when {
            command.play != false && !picturesViewModel.isPlaying -> playSlideshow()
            command.play != true && picturesViewModel.isPlaying -> picturesViewModel.togglePlayPause()
        }
        is SlideCommand.PlaySlideshow -> {
            applySlideshowSettings(command.settings)
            playSlideshow()
        }
        is SlideCommand.GoToSlide -> showSlideAt(presentationViewModel, presenterManager, command.index)
        is SlideCommand.StepSlide -> {
            if (command.forward) presentationViewModel.nextSlide() else presentationViewModel.previousSlide()
            pushCurrentSlideIfLive()
        }
        is SlideCommand.Play -> when {
            command.play != false && !presentationViewModel.isPlaying -> playDeck()
            command.play != true && presentationViewModel.isPlaying -> presentationViewModel.togglePlayPause()
        }
        is SlideCommand.PlayDeck -> {
            applyDeckSettings(command.settings)
            playDeck()
        }
        SlideCommand.ClearPresentation -> {
            presentationViewModel.clearPresentations()
            web.onClearPresentation()
        }
        is SlideCommand.Loop -> {
            val on = command.on ?: !presentationViewModel.isLooping
            presentationViewModel.isLooping = on
            onSettingsChange { s: AppSettings ->
                s.copy(presentationSettings = s.presentationSettings.copy(isLooping = on))
            }
        }
    }
}

/**
 * Steps the pictures or the deck that is on air one on or back; at its end -- the index did not move --
 * the schedule goes on instead. A looping deck wraps, so it never reaches the end.
 */
private suspend fun MainDesktopScope.advanceSlides(forward: Boolean) {
    when {
        presenterManager.isLive(Presenting.PICTURES) -> {
            val before = picturesViewModel.selectedImageIndex
            if (forward) picturesViewModel.nextImage() else picturesViewModel.previousImage()
            if (picturesViewModel.selectedImageIndex == before) {
                live.onAdvancePastEnd(forward)
            } else {
                picturesViewModel.syncWithPresenter(presenterManager.slidesOutput)
            }
        }
        presenterManager.isLive(Presenting.PRESENTATION) -> {
            val before = presentationViewModel.selectedSlideIndex
            if (forward) presentationViewModel.nextSlide() else presentationViewModel.previousSlide()
            if (presentationViewModel.selectedSlideIndex == before) {
                live.onAdvancePastEnd(forward)
            } else {
                pushCurrentSlideIfLive()
            }
        }
        else -> live.onAdvancePastEnd(forward)
    }
}

/** Sets what [settings] names on the Pictures tab, and saves it, as the tab's own controls do. */
private fun MainDesktopScope.applySlideshowSettings(settings: SlideshowSettings) {
    settings.loop?.let { picturesViewModel.isLooping = it }
    settings.interval?.let { picturesViewModel.autoScrollInterval = it }
    settings.transitionMs?.let { picturesViewModel.transitionDuration = it }
    settings.animation?.let { picturesViewModel.animationType = it }
    onSettingsChange { s: AppSettings ->
        val pictures = s.pictureSettings
        s.copy(
            pictureSettings = pictures.copy(
                isLooping = settings.loop ?: pictures.isLooping,
                autoScrollInterval = settings.interval ?: pictures.autoScrollInterval,
                transitionDuration = settings.transitionMs ?: pictures.transitionDuration,
                animationType = settings.animation?.name ?: pictures.animationType,
            ),
        )
    }
}

/**
 * Plays the open folder's slideshow from its first picture, looping or not as the tab is set. Asked
 * for as a cue asks, not by setting it playing: the Pictures tab, opened here because it times the
 * slideshow, opens its folder again as it comes on screen -- which stops whatever was playing -- and
 * a request stays armed for its folder until then.
 */
private fun MainDesktopScope.playSlideshow() {
    val plays = if (picturesViewModel.isLooping) 0 else 1
    picturesViewModel.requestPlayback(plays, picturesViewModel.selectedFolder?.absolutePath)
    selectTab(Tabs.PICTURES)
}

/** Plays the open deck from its first slide, asked for as a cue asks -- see [playSlideshow]. */
private fun MainDesktopScope.playDeck() {
    val plays = if (presentationViewModel.isLooping) 0 else 1
    presentationViewModel.requestPlayback(plays, presentationViewModel.selectedPresentation?.absolutePath)
    selectTab(Tabs.PRESENTATION)
}

/** Sets what [settings] names on the Presentation tab, and saves it, as the tab's own controls do. */
private fun MainDesktopScope.applyDeckSettings(settings: SlideshowSettings) {
    settings.loop?.let { presentationViewModel.isLooping = it }
    settings.interval?.let { presentationViewModel.autoScrollInterval = it }
    settings.transitionMs?.let { presentationViewModel.transitionDuration = it }
    settings.animation?.let { presentationViewModel.animationType = it }
    onSettingsChange { s: AppSettings ->
        val deck = s.presentationSettings
        s.copy(
            presentationSettings = deck.copy(
                isLooping = settings.loop ?: deck.isLooping,
                autoScrollInterval = settings.interval ?: deck.autoScrollInterval,
                transitionDuration = settings.transitionMs ?: deck.transitionDuration,
                animationType = settings.animation?.name ?: deck.animationType,
            ),
        )
    }
}

/**
 * Opens the deck at [path] and, once its slides have been made, puts the first one live -- as the
 * Presentation tab's Go Live does. A deck still not ready after [DECK_LOAD_WAIT_MS] is left open.
 */
private suspend fun MainDesktopScope.showDeck(path: String) {
    val file = File(path)
    presentationViewModel.addPresentation(file)
    val ready = withTimeoutOrNull(DECK_LOAD_WAIT_MS) {
        snapshotFlow {
            presentationViewModel.selectedPresentation?.absolutePath == file.absolutePath &&
                presentationViewModel.slideFiles.isNotEmpty()
        }.first { it }
    }
    if (ready != null) showSlideAt(presentationViewModel, presenterManager, 0)
}

/** How long Show presentation waits for a deck's slides before giving up on putting it live. */
private const val DECK_LOAD_WAIT_MS = 30_000L
