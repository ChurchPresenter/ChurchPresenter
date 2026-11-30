package org.churchpresenter.app.churchpresenter.remote

/** What a show-control step asks of the Pictures or Presentation tab, carried out by the main screen. */
sealed interface SlideCommand {
    data class ShowPicture(val index: Int) : SlideCommand
    data class StepPicture(val forward: Boolean) : SlideCommand

    /** Plays, pauses, or -- null -- toggles the picture slideshow. */
    data class Slideshow(val play: Boolean?) : SlideCommand
    data class GoToSlide(val index: Int) : SlideCommand
    data class StepSlide(val forward: Boolean) : SlideCommand

    /** Plays, pauses, or -- null -- toggles the deck's own timing. */
    data class Play(val play: Boolean?) : SlideCommand

    /** Turns the deck's loop on, off, or -- null -- the other way. */
    data class Loop(val on: Boolean?) : SlideCommand
}
