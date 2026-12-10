package org.churchpresenter.app.churchpresenter.remote

import org.churchpresenter.core.models.presentation.AnimationType

/** How a slideshow plays: loop, seconds a picture, transition time and animation; null keeps the tab's. */
data class SlideshowSettings(
    val loop: Boolean? = null,
    val interval: Float? = null,
    val transitionMs: Float? = null,
    val animation: AnimationType? = null,
)

/** What a show-control step asks of the Pictures or Presentation tab, carried out by the main screen. */
sealed interface SlideCommand {
    /** Opens the picture folder at [path] and puts its picture [file] live -- its first, when null. */
    data class ShowFolder(val path: String, val file: String? = null) : SlideCommand

    /** Opens the deck at [path] and puts its first slide live once it has loaded. */
    data class ShowDeck(val path: String) : SlideCommand

    data class ShowPicture(val index: Int) : SlideCommand
    data class StepPicture(val forward: Boolean) : SlideCommand

    /** Plays, pauses, or -- null -- toggles the picture slideshow. */
    data class Slideshow(val play: Boolean?) : SlideCommand

    /** Plays the picture slideshow with what [settings] sets; what it leaves null stays as the tab has it. */
    data class PlaySlideshow(val settings: SlideshowSettings) : SlideCommand
    data class GoToSlide(val index: Int) : SlideCommand
    data class StepSlide(val forward: Boolean) : SlideCommand

    /**
     * Steps the live pictures or deck a picture or slide on, or back, and -- when it is at its end --
     * hands over to the schedule's next or previous row.
     */
    data class Advance(val forward: Boolean) : SlideCommand

    /** Plays, pauses, or -- null -- toggles the deck. */
    data class Play(val play: Boolean?) : SlideCommand

    /** Plays the deck with what [settings] sets; what it leaves null stays as the tab has it. */
    data class PlayDeck(val settings: SlideshowSettings) : SlideCommand

    /** Closes the deck and clears it from the output, as the tab's Clear does. */
    data object ClearPresentation : SlideCommand

    /** Turns the deck's loop on, off, or -- null -- the other way. */
    data class Loop(val on: Boolean?) : SlideCommand
}
