package org.churchpresenter.app.churchpresenter

import org.churchpresenter.app.churchpresenter.remote.SlideCommand
import org.churchpresenter.app.churchpresenter.remote.SlideshowSettings
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.models.Tabs

/**
 * Carries out what a show-control step asks of the Pictures or Presentation tab -- the same calls
 * the remote's own picture and slide commands make. One of MainDesktop's wiring pieces, under the
 * standing exception AGENT.md records for them.
 */
internal suspend fun MainDesktopScope.runSlideCommand(command: SlideCommand) {
    when (command) {
        is SlideCommand.ShowPicture -> showPictureAt(picturesViewModel, presenterManager, command.index)
        is SlideCommand.StepPicture -> {
            if (command.forward) picturesViewModel.nextImage() else picturesViewModel.previousImage()
            picturesViewModel.syncWithPresenter(presenterManager.slidesOutput)
        }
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
        is SlideCommand.Play ->
            if (command.play == null || command.play != presentationViewModel.isPlaying) {
                presentationViewModel.togglePlayPause()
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
