package org.churchpresenter.showcontrol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.schedule.TimerModes

/**
 * One thing that changes the show (`docs/SHOW_CONTROL.md`, Actions): the vocabulary cue actions,
 * macros, keys, the remote API and MIDI/OSC all speak.
 *
 * Stored by the explicit name each type carries in `@SerialName`, never by class name, so moving
 * this module orphans no one's schedule -- see [ActionSerializer]. A layer is named as the live
 * show spells it (`SLIDE`, `MESSAGES`).
 */
@Serializable(with = ActionSerializer::class)
sealed interface Action {

    /** Puts a schedule row, or an item carried here, on air -- played [plays] times, 0 for a loop. */
    @Serializable
    @SerialName("set")
    data class GoLive(val rowId: String = "", val item: ScheduleItem? = null, val plays: Int = 1) : Action

    /** Cues a schedule row, or an item carried here, on Preview. */
    @Serializable
    @SerialName("preview")
    data class ToPreview(val rowId: String = "", val item: ScheduleItem? = null) : Action

    /** Takes what is cued to air: one [layer], or every layer when it is blank. */
    @Serializable
    @SerialName("take")
    data class Take(val layer: String = "") : Action

    /** Takes one [layer] off air and leaves the rest up. */
    @Serializable
    @SerialName("clear")
    data class Clear(val layer: String) : Action

    /** Takes everything off air, as the Clear button does. */
    @Serializable
    @SerialName("clearAll")
    data object ClearAll : Action

    /**
     * Holds a screen back from what goes live, or releases it. [screen] is the screen's number (from 1) or
     * `all`; [mode] is `hold` (freeze the last frame) or `blank` (black); [on] absent toggles.
     */
    @Serializable
    @SerialName("holdScreen")
    data class HoldScreen(val screen: String = "all", val mode: String = "hold", val on: Boolean? = null) : Action

    /** Clears an operator's clear group, named by its id or its name. */
    @Serializable
    @SerialName("clearGroup")
    data class ClearGroup(val group: String) : Action

    /** Puts a message up: [text], or a saved [template] filled with [tokens]. */
    @Serializable
    @SerialName("message")
    data class Message(
        val text: String = "",
        val template: String = "",
        val tokens: Map<String, String> = emptyMap(),
        val durationSeconds: Int? = null,
    ) : Action

    /** Switches a prop, named by its id or its name: on, off, or with [on] null the other way. */
    @Serializable
    @SerialName("prop")
    data class Prop(val prop: String, val on: Boolean? = null) : Action

    /** Runs a lower-third preset, named by its name. */
    @Serializable
    @SerialName("lowerThird")
    data class LowerThird(val preset: String) : Action

    /**
     * Starts an announcement timer: in [TimerModes.DURATION] a countdown of [seconds], in
     * [TimerModes.CLOCK] one to the time of day [until] ("HH:mm"), in [TimerModes.COUNT_UP] a count up.
     */
    @Serializable
    @SerialName("timer")
    data class Timer(val mode: String = TimerModes.DURATION, val seconds: Int = 0, val until: String = "") : Action

    /** Plays, pauses or stops the media that is loaded. */
    @Serializable
    @SerialName("media")
    data class Media(val command: MediaCommand) : Action

    /** Switches OBS's program scene. */
    @Serializable
    @SerialName("obsScene")
    data class ObsScene(val scene: String) : Action

    /** Puts an ATEM keyer on air or takes it off: a downstream key, or an upstream one on a mix effect. */
    @Serializable
    @SerialName("atemKey")
    data class AtemKey(
        val downstream: Boolean = false,
        val mixEffect: Int = 0,
        val keyer: Int = 0,
        val on: Boolean = true,
    ) : Action

    /** Runs the ATEM macro in slot [index], counted from zero as the switcher does. */
    @Serializable
    @SerialName("atemMacro")
    data class AtemMacro(val index: Int) : Action

    /**
     * Steps the Bible a verse or a chapter on or back: `NEXT_VERSE`, `PREVIOUS_VERSE`, `NEXT_CHAPTER`,
     * `PREVIOUS_CHAPTER`.
     */
    @Serializable
    @SerialName("bibleStep")
    data class StepBible(val step: String = "NEXT_VERSE") : Action

    /** Moves the chords the Browser Source outputs show by [steps] semitones, up or -- negative -- down. */
    @Serializable
    @SerialName("transpose")
    data class TransposeChords(val steps: Int = 1) : Action

    /** Puts the next song row of the schedule live, or the previous one, passing over the other rows. */
    @Serializable
    @SerialName("songRow")
    data class StepSongRow(val forward: Boolean = true) : Action

    /**
     * Adds a row to the schedule without putting it live: a [kind] -- `song`, `file`, `web`, `label` --
     * named by [value].
     */
    @Serializable
    @SerialName("scheduleAdd")
    data class AddToSchedule(val kind: String = "song", val value: String = "") : Action

    /** Opens the schedule saved at [file] in place of the one loaded. */
    @Serializable
    @SerialName("scheduleLoad")
    data class LoadSchedule(val file: String = "") : Action

    /** Puts the picture [file] live on its own -- a logo or holding screen. */
    @Serializable
    @SerialName("pictureFile")
    data class ShowPictureFile(val file: String = "") : Action

    /**
     * Waits until [event] happens: `row` (the schedule moves on), `live` (something goes live), `clear`
     * (the output is cleared).
     */
    @Serializable
    @SerialName("waitEvent")
    data class WaitForEvent(val event: String = "row") : Action

    /** Plays the sound [file] -- a WAV, AIFF or AU -- at [volume] percent, without waiting for it. */
    @Serializable
    @SerialName("sound")
    data class PlaySound(val file: String = "", val volume: Int = 100) : Action

    /** Calls the vMix [function] at [host], on [input] and with [value] when set. */
    @Serializable
    @SerialName("vmix")
    data class VmixFunction(
        val host: String = "localhost:8088",
        val function: String = "Cut",
        val input: String = "",
        val value: String = "",
    ) : Action

    /** Sends the ATEM's input [input] -- its own number -- to aux output [aux], counted from zero. */
    @Serializable
    @SerialName("atemAux")
    data class AtemAux(val aux: Int = 0, val input: Int = 1) : Action

    /** Sets the transition an ATEM auto runs on M/E [mixEffect]: `MIX`, `DIP`, `WIPE`, `DVE` or `STING`. */
    @Serializable
    @SerialName("atemTransition")
    data class AtemTransition(val mixEffect: Int = 0, val style: String = "MIX") : Action

    /** Moves to the next tab of the main window, or the previous one, round from the end. */
    @Serializable
    @SerialName("tabStep")
    data class StepTab(val forward: Boolean = true) : Action

    /** Opens the window [window] names: `SETTINGS`, `SONG_LIBRARY`, `CALENDAR`, `STATISTICS`, `SHORTCUTS`. */
    @Serializable
    @SerialName("openWindow")
    data class OpenWindow(val window: String = "SETTINGS") : Action

    /** Puts the web page at [url] live. */
    @Serializable
    @SerialName("web")
    data class ShowWebPage(val url: String = "") : Action

    /** Puts the saved Canvas scene called [name] live. */
    @Serializable
    @SerialName("scene")
    data class ShowScene(val name: String = "") : Action

    /** Puts the next approved Q&A question live -- the first when none is up. */
    @Serializable
    @SerialName("qaNext")
    data object NextQuestion : Action

    /** Takes the Q&A question off the output. */
    @Serializable
    @SerialName("qaClear")
    data object ClearQuestion : Action

    /** Puts the live captions up, takes them down, or -- null -- the other way. */
    @Serializable
    @SerialName("captions")
    data class Captions(val on: Boolean? = null) : Action

    /** Fades the media's volume to [percent] over [seconds]. */
    @Serializable
    @SerialName("mediaFade")
    data class FadeVolume(val percent: Int = 0, val seconds: Double = 3.0) : Action

    /** Gives output [screen] -- its number, or `all` -- the output profile called [profile]. */
    @Serializable
    @SerialName("outputProfile")
    data class SwitchOutputProfile(val screen: String = "all", val profile: String = "") : Action

    /**
     * Turns the [kind] outputs -- `ndi`, `omt` or `browser` -- called [name] (blank for every one) on,
     * off, or -- null -- the other way.
     */
    @Serializable
    @SerialName("outputSwitch")
    data class SwitchOutput(val kind: String = "ndi", val name: String = "", val on: Boolean? = null) : Action

    /** Cuts preview to program on the ATEM's M/E [mixEffect], counted from zero. */
    @Serializable
    @SerialName("atemCut")
    data class AtemCut(val mixEffect: Int = 0) : Action

    /** Takes preview to program with the ATEM's set transition on M/E [mixEffect], counted from zero. */
    @Serializable
    @SerialName("atemAuto")
    data class AtemAuto(val mixEffect: Int = 0) : Action

    /** Puts the ATEM's input [input] -- its own number, 1 for Camera 1 -- on preview on M/E [mixEffect]. */
    @Serializable
    @SerialName("atemPreview")
    data class AtemPreview(val mixEffect: Int = 0, val input: Int = 1) : Action

    /** Starts OBS streaming, stops it, or -- null -- toggles it. */
    @Serializable
    @SerialName("obsStream")
    data class ObsStream(val on: Boolean? = null) : Action

    /** Starts OBS recording, stops it, or -- null -- toggles it. */
    @Serializable
    @SerialName("obsRecord")
    data class ObsRecord(val on: Boolean? = null) : Action

    /** Sends an HTTP [method] request to [url], with [body] when there is one; an error status fails it. */
    @Serializable
    @SerialName("http")
    data class HttpRequest(val url: String = "", val method: String = "GET", val body: String = "") : Action

    /** Sends the OSC message [address], with [argument] when there is one, on the OSC output port. */
    @Serializable
    @SerialName("oscSend")
    data class SendOsc(val address: String = "", val argument: String = "") : Action

    /** Sends a MIDI note -- or, [controlChange], a control change -- on the MIDI output port; channel from 1. */
    @Serializable
    @SerialName("midiSend")
    data class SendMidi(
        val controlChange: Boolean = false,
        val channel: Int = 1,
        val number: Int = 0,
        val value: Int = MIDI_MAX,
    ) : Action

    /**
     * Presses [button] on a Companion Satellite surface: the one [connection] (its id in the
     * settings) shows at [placement] (`TAB`, `LEFT_SIDEBAR`, `RIGHT_SIDEBAR`), or at any placement
     * when that is blank.
     */
    @Serializable
    @SerialName("companion")
    data class CompanionPress(val connection: String, val button: Int, val placement: String = "") : Action

    /** Goes live with the next schedule row. */
    @Serializable
    @SerialName("next")
    data object NextItem : Action

    /** Goes live with the previous schedule row. */
    @Serializable
    @SerialName("previous")
    data object PreviousItem : Action

    /**
     * Steps on: the next section, picture or slide of the song, pictures or deck on air, and -- at its
     * end, or for anything else -- goes live with the next schedule row.
     */
    @Serializable
    @SerialName("advance")
    data object Advance : Action

    /** Steps back: the previous section, picture or slide, then the previous schedule row, entered at its last step. */
    @Serializable
    @SerialName("retreat")
    data object Retreat : Action

    /** Shows the main window's [tab], named as the app's tabs are (`BIBLE`, `SONGS`). */
    @Serializable
    @SerialName("tab")
    data class SelectTab(val tab: String) : Action

    /** Sets the Bible stack to [translations], file names in the order they are shown. */
    @Serializable
    @SerialName("bibleOrder")
    data class BibleOrder(val translations: List<String> = emptyList()) : Action

    /** Turns the Bible stack a place: the next translation on top, or the previous one. */
    @Serializable
    @SerialName("bibleCycle")
    data class CycleBible(val forward: Boolean = true) : Action

    /** Swaps the top two translations of the Bible stack. */
    @Serializable
    @SerialName("bibleSwap")
    data object SwapBibles : Action

    /** Searches the Bible tab for [query]: a reference goes there, words list what matches. */
    @Serializable
    @SerialName("bibleSearch")
    data class SearchBible(val query: String = "") : Action

    /** Puts the passage [reference] -- `Psalm 23:1-6` -- live from the Bible tab. */
    @Serializable
    @SerialName("passage")
    data class ShowPassage(val reference: String = "") : Action

    /** Puts a song live, found by [query]: its number or its title, as the helper finds one. */
    @Serializable
    @SerialName("song")
    data class ShowSong(val query: String = "") : Action

    /** Searches the Songs tab for [query], as if typed in its search box; nothing goes live. */
    @Serializable
    @SerialName("songSearch")
    data class SearchSongs(val query: String = "") : Action

    /** Steps the Songs tab to the next section of its song, or the previous one, as its keys do. */
    @Serializable
    @SerialName("songSection")
    data class SongSection(val forward: Boolean = true) : Action

    /** Puts the selected song's title slide live. */
    @Serializable
    @SerialName("songTitle")
    data object SongTitle : Action

    /** Sets the order a song's languages are shown in, by slot -- `0` the primary. */
    @Serializable
    @SerialName("songLanguageOrder")
    data class SongLanguageOrder(val languages: List<Int> = emptyList()) : Action

    /** Turns the selected song's languages a place: the next one first, or the previous one. */
    @Serializable
    @SerialName("songLanguageCycle")
    data class CycleSongLanguage(val forward: Boolean = true) : Action

    /** Shows only [songbook] in the Songs tab's list; blank shows every songbook. */
    @Serializable
    @SerialName("songbook")
    data class FilterSongbook(val songbook: String = "") : Action

    /** Opens the picture [folder] in the Pictures tab, as a schedule row does; nothing goes live. */
    @Serializable
    @SerialName("pictures")
    data class OpenPictures(val folder: String = "") : Action

    /** Puts the picture [folder] live from its first picture, as a schedule row does. */
    @Serializable
    @SerialName("showPictures")
    data class ShowPictures(val folder: String = "") : Action

    /** Puts picture [index] (from 0) of the folder open in the Pictures tab live. */
    @Serializable
    @SerialName("picture")
    data class ShowPicture(val index: Int = 0) : Action

    /** Steps the Pictures tab to the next picture, or the previous one. */
    @Serializable
    @SerialName("pictureStep")
    data class StepPicture(val forward: Boolean = true) : Action

    /**
     * Plays the picture slideshow: looping or not, [interval] seconds a picture, [transitionMs] from
     * one to the next with [animation] (an `AnimationType` name). Each one left null keeps what the
     * Pictures tab has.
     */
    @Serializable
    @SerialName("slideshowPlay")
    data class PlaySlideshow(
        val loop: Boolean? = null,
        val interval: Double? = null,
        val transitionMs: Int? = null,
        val animation: String? = null,
    ) : Action

    /** Pauses the picture slideshow. */
    @Serializable
    @SerialName("slideshowPause")
    data object PauseSlideshow : Action

    /** Plays the picture slideshow when it is paused, and pauses it when it is playing. */
    @Serializable
    @SerialName("slideshowToggle")
    data object ToggleSlideshow : Action

    /** Opens the deck [file] in the Presentation tab, as a schedule row does; nothing goes live. */
    @Serializable
    @SerialName("presentation")
    data class OpenPresentation(val file: String = "") : Action

    /** Puts the deck [file] live from its first slide, as a schedule row does. */
    @Serializable
    @SerialName("showPresentation")
    data class ShowPresentation(val file: String = "") : Action

    /** Puts slide [index] (from 0) of the deck open in the Presentation tab live. */
    @Serializable
    @SerialName("slide")
    data class GoToSlide(val index: Int = 0) : Action

    /** Steps the deck to the next slide, or the previous one, as the clicker does. */
    @Serializable
    @SerialName("slideStep")
    data class StepSlide(val forward: Boolean = true) : Action

    /**
     * Plays the open deck through its slides: looping or not, [interval] seconds a slide, [transitionMs]
     * from one to the next with [animation] (an `AnimationType` name). Each left null keeps the tab's.
     */
    @Serializable
    @SerialName("deckPlay")
    data class PlayPresentation(
        val loop: Boolean? = null,
        val interval: Double? = null,
        val transitionMs: Int? = null,
        val animation: String? = null,
    ) : Action

    /** Pauses the deck. */
    @Serializable
    @SerialName("deckPause")
    data object PausePresentation : Action

    /** Plays the deck when it is paused, and pauses it when it is playing. */
    @Serializable
    @SerialName("deckToggle")
    data object TogglePresentation : Action

    /** Blanks the presentation's output to black, brings it back, or -- null -- the other way. */
    @Serializable
    @SerialName("presentationBlank")
    data class PresentationBlank(val on: Boolean? = null) : Action

    /** Closes the deck and clears it from the output, as the Presentation tab's Clear does. */
    @Serializable
    @SerialName("presentationClear")
    data object ClearPresentation : Action

    /** Turns the deck's loop on, off, or -- null -- the other way. */
    @Serializable
    @SerialName("presentationLoop")
    data class PresentationLoop(val on: Boolean? = null) : Action

    /** Waits before the next action in the list. */
    @Serializable
    @SerialName("wait")
    data class Wait(val seconds: Double) : Action

    /** Opens the media [file] in the Media tab, as a schedule row does; nothing goes live. */
    @Serializable
    @SerialName("mediaOpen")
    data class OpenMedia(val file: String = "") : Action

    /** Puts the media [file] live and plays it, as a schedule row does. */
    @Serializable
    @SerialName("mediaShow")
    data class ShowMedia(val file: String = "") : Action

    /** Sets the media's volume to [percent], 0 to 100. */
    @Serializable
    @SerialName("mediaVolume")
    data class MediaVolume(val percent: Int = 100) : Action

    /** Mutes the media, unmutes it, or -- null -- the other way. */
    @Serializable
    @SerialName("mediaMute")
    data class MediaMute(val on: Boolean? = null) : Action

    /** Shows the media's subtitles, hides them, or -- null -- the other way. */
    @Serializable
    @SerialName("mediaSubtitles")
    data class MediaSubtitles(val on: Boolean? = null) : Action

    /** How media meets every output: `FIT`, `FILL` or `STRETCH`, as the Media tab's scale sets it. */
    @Serializable
    @SerialName("mediaScale")
    data class MediaScale(val mode: String = "FIT") : Action

    /** Turns the media's loop on, off, or -- null -- the other way. */
    @Serializable
    @SerialName("mediaLoop")
    data class MediaLoop(val on: Boolean? = null) : Action

    /** Moves the media to [seconds] in, or -- when [relative] -- that many on (or back, when negative). */
    @Serializable
    @SerialName("mediaSeek")
    data class MediaSeek(val seconds: Double = 0.0, val relative: Boolean = false) : Action

    /** Puts the announcement live, with [text] in it -- or, blank, the text it has. */
    @Serializable
    @SerialName("announcement")
    data class ShowAnnouncement(val text: String = "") : Action

    /** Sets the announcement's text color, `#RRGGBB`. */
    @Serializable
    @SerialName("announcementColor")
    data class AnnouncementTextColor(val color: String = "#FFFFFF") : Action

    /** Sets the announcement's background color, `#RRGGBB`, or `#AARRGGBB` -- `#00000000` for none. */
    @Serializable
    @SerialName("announcementBackground")
    data class AnnouncementBackground(val color: String = "#00000000") : Action

    /** Sets where the announcement sits on screen: `Top Left` ... `Bottom Right`, as the tab names them. */
    @Serializable
    @SerialName("announcementPosition")
    data class AnnouncementPosition(val position: String = "Center") : Action

    /** Sets how the announcement's lines line up: `Left`, `Center` or `Right`. */
    @Serializable
    @SerialName("announcementAlign")
    data class AnnouncementAlignment(val alignment: String = "Center") : Action

    /** Sets how the announcement comes on: a slide from an edge, a fade, or none, as the tab names them. */
    @Serializable
    @SerialName("announcementAnimation")
    data class AnnouncementAnimation(val animation: String = "SLIDE_FROM_BOTTOM") : Action

    /** Sets how many times a moving announcement goes across; 0 goes on until it is cleared. */
    @Serializable
    @SerialName("announcementLoops")
    data class AnnouncementLoops(val loops: Int = 0) : Action

    /** Sets how long the announcement stays up before it comes down, in seconds; 0 stays until cleared. */
    @Serializable
    @SerialName("announcementShowFor")
    data class AnnouncementShowFor(val seconds: Int = 0) : Action

    /** Sets how long one pass of the announcement's animation takes, in seconds: longer is slower. */
    @Serializable
    @SerialName("announcementSpeed")
    data class AnnouncementSpeed(val seconds: Double = 12.0) : Action

    /** Sets the announcement's font; each value left null keeps the tab's. */
    @Serializable
    @SerialName("announcementFont")
    data class AnnouncementFont(
        val font: String? = null,
        val size: Int? = null,
        val bold: Boolean? = null,
        val italic: Boolean? = null,
        val underline: Boolean? = null,
        val shadow: Boolean? = null,
    ) : Action

    /** Sets the announcement timer back to its start, as the tab's Reset does; it stays paused. */
    @Serializable
    @SerialName("announcementTimerReset")
    data object ResetAnnouncementTimer : Action

    /** Puts the section of the live song labelled [label] -- `Chorus`, `Verse 2`, `Bridge` -- up. */
    @Serializable
    @SerialName("songGoTo")
    data class GoToSection(val label: String = "Chorus") : Action

    /** Steps the song to its next line, or its previous one, for songs shown a line at a time. */
    @Serializable
    @SerialName("songLine")
    data class SongLine(val forward: Boolean = true) : Action

    /** Clears the text from the output and leaves its background up. */
    @Serializable
    @SerialName("clearText")
    data object ClearText : Action

    /** Turns every screen black, brings them back, or -- null -- the other way. */
    @Serializable
    @SerialName("blackout")
    data class Blackout(val on: Boolean? = null) : Action

    /** Lets go of every screen that is held or black. */
    @Serializable
    @SerialName("releaseScreens")
    data object ReleaseScreens : Action

    /** Selects the schedule row [rowId] without putting it live. */
    @Serializable
    @SerialName("selectRow")
    data class SelectRow(val rowId: String = "") : Action

    /** Takes the lower third off the output. */
    @Serializable
    @SerialName("lowerThirdHide")
    data object HideLowerThird : Action

    /** Waits until the clock reads [time] -- `10:29:30` or `10:30` -- and runs on at once once it is past. */
    @Serializable
    @SerialName("waitUntil")
    data class WaitUntil(val time: String = "") : Action

    /** Waits for the playing media to stop -- its end, or a pause or stop -- once it has started. */
    @Serializable
    @SerialName("waitMedia")
    data object WaitForMediaEnd : Action

    /** Waits for the operator to press Continue, showing them [prompt]. */
    @Serializable
    @SerialName("waitOperator")
    data class WaitForOperator(val prompt: String = "") : Action

    /** Runs the actions after it [times] times; 0 runs them until the run is stopped. */
    @Serializable
    @SerialName("repeat")
    data class Repeat(val times: Int = 2) : Action

    /** Stops every other run going on -- other macros and schedule rows' actions -- and runs on. */
    @Serializable
    @SerialName("stopOthers")
    data object StopOtherMacros : Action

    /** Starts the macro called [name] and runs on at once, without waiting for it to finish. */
    @Serializable
    @SerialName("macroBackground")
    data class RunMacroInBackground(val name: String = "") : Action

    /** Shows the operator [text] in the Macros strip; nothing goes on the output. */
    @Serializable
    @SerialName("note")
    data class OperatorNote(val text: String = "") : Action

    /**
     * Runs the next step only when [content] -- `ANY`, `NOTHING`, or what is live as the app names it
     * (`BIBLE`, `LYRICS`, `MEDIA` ...) -- is live, or, when [live] is false, when it is not.
     */
    @Serializable
    @SerialName("ifLive")
    data class IfLive(val content: String = "ANY", val live: Boolean = true) : Action

    /** Runs the macro called [name]. */
    @Serializable
    @SerialName("macro")
    data class RunMacro(val name: String) : Action

    /** An action from a newer build, kept as it was written and skipped. */
    data class Unknown(val json: JsonObject) : Action
}

/** What a [Action.Media] does to the loaded media. */
@Serializable
enum class MediaCommand {
    @SerialName("play")
    PLAY,

    @SerialName("pause")
    PAUSE,

    @SerialName("stop")
    STOP,

    /** Plays when paused, pauses when playing. */
    @SerialName("toggle")
    TOGGLE,
}

/** The highest MIDI data value: a full-velocity note. */
const val MIDI_MAX = 127
