package org.churchpresenter.app.churchpresenter

import org.churchpresenter.app.churchpresenter.remote.SlideCommand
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
        // The slideshow is timed by the Pictures tab, so it is opened for it to run.
        is SlideCommand.Slideshow -> {
            selectTab(Tabs.PICTURES)
            if (command.play == null || command.play != picturesViewModel.isPlaying) picturesViewModel.togglePlayPause()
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
