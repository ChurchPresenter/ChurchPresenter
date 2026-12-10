package org.churchpresenter.showcontrol

/**
 * What runs an [Action]: the app's live output, schedule and integrations, one call per action.
 * Flow -- waits and macros -- is the [ActionRunner]'s, so a host only ever does one thing at a time.
 */
@Suppress("TooManyFunctions") // One call per action, by design.
interface ShowHost {
    suspend fun goLive(action: Action.GoLive)
    suspend fun toPreview(action: Action.ToPreview)
    suspend fun take(layer: String)
    suspend fun clear(layer: String)
    suspend fun clearAll()
    suspend fun clearGroup(group: String)
    suspend fun holdScreen(action: Action.HoldScreen)
    suspend fun message(action: Action.Message)
    suspend fun prop(action: Action.Prop)
    suspend fun lowerThird(preset: String)
    suspend fun timer(action: Action.Timer)
    suspend fun media(command: MediaCommand)
    suspend fun obsScene(scene: String)
    suspend fun atemKey(action: Action.AtemKey)
    suspend fun atemMacro(index: Int)
    suspend fun atemCut(mixEffect: Int)
    suspend fun stepTab(forward: Boolean)
    suspend fun stepBible(step: String)
    suspend fun transposeChords(steps: Int)
    suspend fun stepSongRow(forward: Boolean)
    suspend fun addToSchedule(kind: String, value: String)
    suspend fun loadSchedule(file: String)
    suspend fun showPictureFile(file: String)
    suspend fun playSound(file: String, volume: Int)
    suspend fun vmix(action: Action.VmixFunction)
    suspend fun atemAux(aux: Int, input: Int)
    suspend fun atemTransition(mixEffect: Int, style: String)

    /** Returns once [event] -- `row`, `live` or `clear` -- has happened. */
    suspend fun awaitEvent(event: String)
    suspend fun openWindow(window: String)
    suspend fun showWebPage(url: String)
    suspend fun showScene(name: String)
    suspend fun nextQuestion()
    suspend fun clearQuestion()
    suspend fun captions(on: Boolean?)
    suspend fun fadeVolume(percent: Int, seconds: Double)
    suspend fun switchOutputProfile(screen: String, profile: String)
    suspend fun switchOutput(action: Action.SwitchOutput)
    suspend fun atemAuto(mixEffect: Int)
    suspend fun atemPreview(mixEffect: Int, input: Int)
    suspend fun obsOutput(stream: Boolean, on: Boolean?)
    suspend fun httpRequest(action: Action.HttpRequest)
    suspend fun sendOsc(action: Action.SendOsc)
    suspend fun sendMidi(action: Action.SendMidi)
    suspend fun companion(action: Action.CompanionPress)
    suspend fun next()
    suspend fun previous()

    /**
     * Steps within what is on air -- a song's sections, a folder's pictures, a deck's slides -- and goes
     * live with the next schedule row ([forward]) or the previous one when it is at its end, or is
     * something that has no steps.
     */
    suspend fun advance(forward: Boolean)
    suspend fun selectTab(tab: String)
    suspend fun bibleOrder(translations: List<String>)
    suspend fun cycleBible(forward: Boolean)
    suspend fun swapBibles()
    suspend fun searchBible(query: String)
    suspend fun showPassage(reference: String)
    suspend fun showSong(query: String)
    suspend fun searchSongs(query: String)
    suspend fun songSection(forward: Boolean)
    suspend fun songTitle()
    suspend fun songLanguageOrder(languages: List<Int>)
    suspend fun cycleSongLanguage(forward: Boolean)
    suspend fun filterSongbook(songbook: String)
    suspend fun openPictures(folder: String)
    suspend fun showPictures(folder: String)
    suspend fun showPicture(index: Int)
    suspend fun stepPicture(forward: Boolean)
    suspend fun playSlideshow(action: Action.PlaySlideshow)
    suspend fun pauseSlideshow()
    suspend fun toggleSlideshow()
    suspend fun openPresentation(file: String)
    suspend fun showPresentation(file: String)
    suspend fun goToSlide(index: Int)
    suspend fun stepSlide(forward: Boolean)
    suspend fun playPresentation(action: Action.PlayPresentation)
    suspend fun pausePresentation()
    suspend fun togglePresentation()
    suspend fun presentationBlank(on: Boolean?)
    suspend fun clearPresentation()
    suspend fun openMedia(file: String)
    suspend fun showMedia(file: String)
    suspend fun mediaVolume(percent: Int)
    suspend fun mediaMute(on: Boolean?)
    suspend fun mediaSubtitles(on: Boolean?)
    suspend fun mediaScale(mode: String)
    suspend fun mediaLoop(on: Boolean?)
    suspend fun mediaSeek(seconds: Double, relative: Boolean)
    suspend fun showAnnouncement(text: String)

    /** Changes how the announcement looks or moves: one of the announcement style actions. */
    suspend fun styleAnnouncement(action: Action)
    suspend fun resetAnnouncementTimer()

    suspend fun showNote(text: String)
    suspend fun goToSection(label: String)
    suspend fun songLine(forward: Boolean)
    suspend fun clearText()
    suspend fun blackout(on: Boolean?)
    suspend fun releaseScreens()
    suspend fun selectRow(rowId: String)
    suspend fun hideLowerThird()

    /** Whether [content] -- `ANY`, `NOTHING`, or a live content's name -- is what the output shows now. */
    fun isLive(content: String): Boolean

    /** Returns once the playing media has stopped; at once when none starts playing. */
    suspend fun awaitMediaEnd()

    /** Returns once the operator presses Continue, having been shown [prompt]. */
    suspend fun awaitOperator(prompt: String)
    suspend fun presentationLoop(on: Boolean?)

    /** The actions of the macro called [name], or null when there is none. */
    fun macro(name: String): List<Action>?

    /** [action] failed, or could not be run; the rest of its list runs on. */
    fun reportError(action: Action, error: Throwable)
}
