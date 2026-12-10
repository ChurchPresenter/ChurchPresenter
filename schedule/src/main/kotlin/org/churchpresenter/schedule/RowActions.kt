package org.churchpresenter.schedule

import androidx.compose.runtime.Composable
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.churchpresenter.showcontrol.parseTimeOfDay
import org.churchpresenter.settings.utils.isSystemUsing24HourFormat
import androidx.compose.runtime.staticCompositionLocalOf
import org.churchpresenter.core.models.schedule.ScheduleItem
import org.churchpresenter.core.models.schedule.TimerModes
import org.churchpresenter.showcontrol.Action
import org.churchpresenter.showcontrol.MediaCommand
import org.churchpresenter.sharedui.models.Tabs
import org.churchpresenter.sharedui.models.labelRes
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_atem_key
import org.churchpresenter.strings.generated.resources.action_atem_macro
import org.churchpresenter.strings.generated.resources.action_clear
import org.churchpresenter.strings.generated.resources.action_clear_all
import org.churchpresenter.strings.generated.resources.action_clear_group
import org.churchpresenter.strings.generated.resources.action_companion
import org.churchpresenter.strings.generated.resources.action_go_live
import org.churchpresenter.strings.generated.resources.action_lower_third
import org.churchpresenter.strings.generated.resources.action_macro
import org.churchpresenter.strings.generated.resources.action_message
import org.churchpresenter.strings.generated.resources.action_advance
import org.churchpresenter.strings.generated.resources.action_next
import org.churchpresenter.strings.generated.resources.action_obs_scene
import org.churchpresenter.strings.generated.resources.action_preview
import org.churchpresenter.strings.generated.resources.action_previous
import org.churchpresenter.strings.generated.resources.action_retreat
import org.churchpresenter.strings.generated.resources.action_select_tab
import org.churchpresenter.strings.generated.resources.action_bible_order
import org.churchpresenter.strings.generated.resources.action_next_bible
import org.churchpresenter.strings.generated.resources.action_previous_bible
import org.churchpresenter.strings.generated.resources.action_swap_bibles
import org.churchpresenter.strings.generated.resources.action_search_bible
import org.churchpresenter.strings.generated.resources.action_show_passage
import org.churchpresenter.strings.generated.resources.action_show_song
import org.churchpresenter.strings.generated.resources.action_search_songs
import org.churchpresenter.strings.generated.resources.action_next_section
import org.churchpresenter.strings.generated.resources.action_previous_section
import org.churchpresenter.strings.generated.resources.action_song_title
import org.churchpresenter.strings.generated.resources.action_song_language_order
import org.churchpresenter.strings.generated.resources.action_next_song_language
import org.churchpresenter.strings.generated.resources.action_previous_song_language
import org.churchpresenter.strings.generated.resources.action_filter_songbook
import org.churchpresenter.strings.generated.resources.action_open_pictures
import org.churchpresenter.strings.generated.resources.action_show_pictures
import org.churchpresenter.strings.generated.resources.action_show_picture
import org.churchpresenter.strings.generated.resources.action_next_picture
import org.churchpresenter.strings.generated.resources.action_previous_picture
import org.churchpresenter.strings.generated.resources.action_slideshow_play
import org.churchpresenter.strings.generated.resources.action_slideshow_pause
import org.churchpresenter.strings.generated.resources.action_slideshow_toggle
import org.churchpresenter.strings.generated.resources.action_open_presentation
import org.churchpresenter.strings.generated.resources.action_show_presentation
import org.churchpresenter.strings.generated.resources.action_go_to_slide
import org.churchpresenter.strings.generated.resources.action_next_slide
import org.churchpresenter.strings.generated.resources.action_previous_slide
import org.churchpresenter.strings.generated.resources.action_presentation_play
import org.churchpresenter.strings.generated.resources.action_presentation_pause
import org.churchpresenter.strings.generated.resources.action_presentation_toggle
import org.churchpresenter.strings.generated.resources.action_presentation_blank
import org.churchpresenter.strings.generated.resources.action_presentation_clear
import org.churchpresenter.strings.generated.resources.action_presentation_loop
import org.churchpresenter.strings.generated.resources.action_field_all_songbooks
import org.churchpresenter.strings.generated.resources.action_prop
import org.churchpresenter.strings.generated.resources.action_take
import org.churchpresenter.strings.generated.resources.action_timer
import org.churchpresenter.strings.generated.resources.action_unknown
import org.churchpresenter.strings.generated.resources.action_wait
import org.churchpresenter.strings.generated.resources.action_wait_seconds
import org.churchpresenter.strings.generated.resources.action_media_open
import org.churchpresenter.strings.generated.resources.action_media_show
import org.churchpresenter.strings.generated.resources.action_media_play_step
import org.churchpresenter.strings.generated.resources.action_media_pause_step
import org.churchpresenter.strings.generated.resources.action_media_toggle
import org.churchpresenter.strings.generated.resources.action_media_stop_step
import org.churchpresenter.strings.generated.resources.action_media_seek
import org.churchpresenter.strings.generated.resources.action_media_skip
import org.churchpresenter.strings.generated.resources.action_media_volume
import org.churchpresenter.strings.generated.resources.action_media_mute
import org.churchpresenter.strings.generated.resources.action_media_subtitles
import org.churchpresenter.strings.generated.resources.action_media_scale
import org.churchpresenter.strings.generated.resources.action_media_loop
import org.churchpresenter.strings.generated.resources.action_announcement_show
import org.churchpresenter.strings.generated.resources.action_announcement_color
import org.churchpresenter.strings.generated.resources.action_announcement_background
import org.churchpresenter.strings.generated.resources.action_announcement_position
import org.churchpresenter.strings.generated.resources.action_announcement_alignment
import org.churchpresenter.strings.generated.resources.action_announcement_animation
import org.churchpresenter.strings.generated.resources.action_announcement_loops
import org.churchpresenter.strings.generated.resources.action_announcement_show_for
import org.churchpresenter.strings.generated.resources.action_announcement_speed
import org.churchpresenter.strings.generated.resources.action_announcement_font
import org.churchpresenter.strings.generated.resources.action_announcement_timer_reset
import org.churchpresenter.strings.generated.resources.action_stop_others
import org.churchpresenter.strings.generated.resources.action_macro_background
import org.churchpresenter.strings.generated.resources.action_operator_note
import org.churchpresenter.strings.generated.resources.action_if_live
import org.churchpresenter.strings.generated.resources.action_song_go_to
import org.churchpresenter.strings.generated.resources.action_next_line
import org.churchpresenter.strings.generated.resources.action_previous_line
import org.churchpresenter.strings.generated.resources.action_clear_text
import org.churchpresenter.strings.generated.resources.action_blackout
import org.churchpresenter.strings.generated.resources.action_release_screens
import org.churchpresenter.strings.generated.resources.action_select_row
import org.churchpresenter.strings.generated.resources.action_lower_third_hide
import org.churchpresenter.strings.generated.resources.action_atem_cut
import org.churchpresenter.strings.generated.resources.action_atem_auto
import org.churchpresenter.strings.generated.resources.action_atem_preview
import org.churchpresenter.strings.generated.resources.action_obs_stream
import org.churchpresenter.strings.generated.resources.action_obs_record
import org.churchpresenter.strings.generated.resources.action_http_request
import org.churchpresenter.strings.generated.resources.action_send_osc
import org.churchpresenter.strings.generated.resources.action_send_midi
import org.churchpresenter.strings.generated.resources.action_next_tab
import org.churchpresenter.strings.generated.resources.action_previous_tab
import org.churchpresenter.strings.generated.resources.action_open_window
import org.churchpresenter.strings.generated.resources.action_show_web_page
import org.churchpresenter.strings.generated.resources.action_show_scene
import org.churchpresenter.strings.generated.resources.action_next_question
import org.churchpresenter.strings.generated.resources.action_clear_question
import org.churchpresenter.strings.generated.resources.action_captions
import org.churchpresenter.strings.generated.resources.action_fade_volume
import org.churchpresenter.strings.generated.resources.action_output_profile
import org.churchpresenter.strings.generated.resources.action_output_switch
import org.churchpresenter.strings.generated.resources.action_next_verse
import org.churchpresenter.strings.generated.resources.action_previous_verse
import org.churchpresenter.strings.generated.resources.action_next_chapter
import org.churchpresenter.strings.generated.resources.action_previous_chapter
import org.churchpresenter.strings.generated.resources.action_transpose
import org.churchpresenter.strings.generated.resources.action_next_song_row
import org.churchpresenter.strings.generated.resources.action_previous_song_row
import org.churchpresenter.strings.generated.resources.action_add_to_schedule
import org.churchpresenter.strings.generated.resources.action_load_schedule
import org.churchpresenter.strings.generated.resources.action_show_picture_file
import org.churchpresenter.strings.generated.resources.action_wait_event
import org.churchpresenter.strings.generated.resources.action_play_sound
import org.churchpresenter.strings.generated.resources.action_vmix
import org.churchpresenter.strings.generated.resources.action_atem_aux
import org.churchpresenter.strings.generated.resources.action_atem_transition
import org.churchpresenter.strings.generated.resources.action_wait_until
import org.churchpresenter.strings.generated.resources.action_wait_media
import org.churchpresenter.strings.generated.resources.action_wait_operator
import org.churchpresenter.strings.generated.resources.action_repeat
import org.churchpresenter.strings.generated.resources.action_repeat_times
import org.churchpresenter.strings.generated.resources.action_repeat_forever
import org.churchpresenter.strings.generated.resources.action_hold_mode_black
import org.churchpresenter.strings.generated.resources.action_hold_mode_freeze
import org.churchpresenter.strings.generated.resources.action_hold_screen
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A saved message the editor offers, with the blanks its words leave to fill in. */
data class MessageChoice(val name: String, val tokens: List<String> = emptyList())

/** A Companion Satellite connection the editor offers: its id, which the action keeps, and its name. */
data class CompanionChoice(val id: String, val name: String)

/** A Bible translation the editor offers: its file name, which the action keeps, and its name. */
data class BibleChoice(val fileName: String, val name: String)

/** A book of the loaded Bible, by its name there, with how many verses each of its chapters has. */
data class PassageBook(val name: String, val verses: List<Int>)

/**
 * What the row-action editor offers to pick from: the app's saved clear groups, messages, props
 * and lower thirds, and what OBS and Companion have. The app provides it through
 * [LocalActionChoices]; [onOpen] is called when the editor opens, to ask OBS for its scenes.
 */
data class ActionChoices(
    val clearGroups: List<String> = emptyList(),
    val messages: List<MessageChoice> = emptyList(),
    val props: List<String> = emptyList(),
    val lowerThirds: List<String> = emptyList(),
    val obsScenes: List<String> = emptyList(),
    val companion: List<CompanionChoice> = emptyList(),
    val macros: List<String> = emptyList(),
    val bibles: List<BibleChoice> = emptyList(),
    val passageBooks: List<PassageBook> = emptyList(),
    val songbooks: List<String> = emptyList(),
    /** What each song language is called, by slot -- `0` the primary. */
    val songLanguages: List<String> = emptyList(),
    val scenes: List<String> = emptyList(),
    val profiles: List<String> = emptyList(),
    val onOpen: () -> Unit = {},
)

/** The choices the app offers the row-action editor -- none outside the app. */
val LocalActionChoices = staticCompositionLocalOf { ActionChoices() }

/**
 * Whether a row's cue actions are offered -- its Actions button and chip. They are dev mode only
 * (AGENT.md), so off unless the app says otherwise; what a row holds stays in its file either way.
 */
val LocalShowControlEnabled = staticCompositionLocalOf { false }

/**
 * Whether dev mode is on, for the steps that drive what is still dev mode only (AGENT.md) -- preview
 * mode, messages and props: outside it they are not offered.
 */
val LocalShowControlDevMode = staticCompositionLocalOf { false }

/** Whether [this] drives something still dev mode only -- preview mode, a message, a prop. */
val ActionKind.devOnly: Boolean
    get() = this == ActionKind.TAKE || this == ActionKind.PREVIEW || this == ActionKind.MESSAGE ||
        this == ActionKind.PROP

/** The tabs a Switch tab action can show -- the crossword is hidden until unlocked, so it is left out. */
val SWITCHABLE_TABS: List<Tabs> = Tabs.entries - Tabs.CROSSWORD

/** Each kind of action the editor can add, in the order its menu offers them. */
enum class ActionKind(val label: StringResource) {
    OBS_SCENE(Res.string.action_obs_scene),
    ATEM_KEY(Res.string.action_atem_key),
    ATEM_MACRO(Res.string.action_atem_macro),
    ATEM_CUT(Res.string.action_atem_cut),
    ATEM_AUTO(Res.string.action_atem_auto),
    ATEM_PREVIEW(Res.string.action_atem_preview),
    OBS_STREAM(Res.string.action_obs_stream),
    OBS_RECORD(Res.string.action_obs_record),
    HTTP_REQUEST(Res.string.action_http_request),
    SEND_OSC(Res.string.action_send_osc),
    SEND_MIDI(Res.string.action_send_midi),
    COMPANION(Res.string.action_companion),
    LOWER_THIRD(Res.string.action_lower_third),
    MESSAGE(Res.string.action_message),
    PROP(Res.string.action_prop),
    TIMER(Res.string.action_timer),
    MEDIA_OPEN(Res.string.action_media_open),
    MEDIA_SHOW(Res.string.action_media_show),
    MEDIA_PLAY(Res.string.action_media_play_step),
    MEDIA_PAUSE(Res.string.action_media_pause_step),
    MEDIA_TOGGLE(Res.string.action_media_toggle),
    MEDIA_STOP(Res.string.action_media_stop_step),
    MEDIA_SEEK(Res.string.action_media_seek),
    MEDIA_SKIP(Res.string.action_media_skip),
    MEDIA_VOLUME(Res.string.action_media_volume),
    MEDIA_MUTE(Res.string.action_media_mute),
    MEDIA_SUBTITLES(Res.string.action_media_subtitles),
    MEDIA_SCALE(Res.string.action_media_scale),
    MEDIA_LOOP(Res.string.action_media_loop),
    CLEAR(Res.string.action_clear),
    CLEAR_GROUP(Res.string.action_clear_group),
    CLEAR_ALL(Res.string.action_clear_all),
    HOLD_SCREEN(Res.string.action_hold_screen),
    GO_LIVE(Res.string.action_go_live),
    PREVIEW(Res.string.action_preview),
    TAKE(Res.string.action_take),
    NEXT(Res.string.action_next),
    PREVIOUS(Res.string.action_previous),
    ADVANCE(Res.string.action_advance),
    RETREAT(Res.string.action_retreat),
    SELECT_TAB(Res.string.action_select_tab),
    BIBLE_ORDER(Res.string.action_bible_order),
    NEXT_BIBLE(Res.string.action_next_bible),
    PREVIOUS_BIBLE(Res.string.action_previous_bible),
    SWAP_BIBLES(Res.string.action_swap_bibles),
    SEARCH_BIBLE(Res.string.action_search_bible),
    SHOW_PASSAGE(Res.string.action_show_passage),
    SHOW_SONG(Res.string.action_show_song),
    SEARCH_SONGS(Res.string.action_search_songs),
    NEXT_SECTION(Res.string.action_next_section),
    PREVIOUS_SECTION(Res.string.action_previous_section),
    SONG_TITLE(Res.string.action_song_title),
    SONG_LANGUAGE_ORDER(Res.string.action_song_language_order),
    NEXT_SONG_LANGUAGE(Res.string.action_next_song_language),
    PREVIOUS_SONG_LANGUAGE(Res.string.action_previous_song_language),
    FILTER_SONGBOOK(Res.string.action_filter_songbook),
    OPEN_PICTURES(Res.string.action_open_pictures),
    SHOW_PICTURES(Res.string.action_show_pictures),
    SHOW_PICTURE(Res.string.action_show_picture),
    NEXT_PICTURE(Res.string.action_next_picture),
    PREVIOUS_PICTURE(Res.string.action_previous_picture),
    SLIDESHOW_PLAY(Res.string.action_slideshow_play),
    SLIDESHOW_PAUSE(Res.string.action_slideshow_pause),
    SLIDESHOW_TOGGLE(Res.string.action_slideshow_toggle),
    OPEN_PRESENTATION(Res.string.action_open_presentation),
    SHOW_PRESENTATION(Res.string.action_show_presentation),
    GO_TO_SLIDE(Res.string.action_go_to_slide),
    NEXT_SLIDE(Res.string.action_next_slide),
    PREVIOUS_SLIDE(Res.string.action_previous_slide),
    PRESENTATION_PLAY(Res.string.action_presentation_play),
    PRESENTATION_PAUSE(Res.string.action_presentation_pause),
    PRESENTATION_TOGGLE(Res.string.action_presentation_toggle),
    PRESENTATION_BLANK(Res.string.action_presentation_blank),
    PRESENTATION_CLEAR(Res.string.action_presentation_clear),
    PRESENTATION_LOOP(Res.string.action_presentation_loop),
    WAIT(Res.string.action_wait),
    MACRO(Res.string.action_macro),
    ANNOUNCEMENT_SHOW(Res.string.action_announcement_show),
    ANNOUNCEMENT_TEXT_COLOR(Res.string.action_announcement_color),
    ANNOUNCEMENT_BACKGROUND(Res.string.action_announcement_background),
    ANNOUNCEMENT_POSITION(Res.string.action_announcement_position),
    ANNOUNCEMENT_ALIGNMENT(Res.string.action_announcement_alignment),
    ANNOUNCEMENT_ANIMATION(Res.string.action_announcement_animation),
    ANNOUNCEMENT_LOOPS(Res.string.action_announcement_loops),
    ANNOUNCEMENT_SHOW_FOR(Res.string.action_announcement_show_for),
    ANNOUNCEMENT_SPEED(Res.string.action_announcement_speed),
    ANNOUNCEMENT_FONT(Res.string.action_announcement_font),
    ANNOUNCEMENT_TIMER_RESET(Res.string.action_announcement_timer_reset),
    STOP_OTHERS(Res.string.action_stop_others),
    MACRO_BACKGROUND(Res.string.action_macro_background),
    OPERATOR_NOTE(Res.string.action_operator_note),
    IF_LIVE(Res.string.action_if_live),
    SONG_GO_TO(Res.string.action_song_go_to),
    NEXT_LINE(Res.string.action_next_line),
    PREVIOUS_LINE(Res.string.action_previous_line),
    CLEAR_TEXT(Res.string.action_clear_text),
    BLACKOUT(Res.string.action_blackout),
    RELEASE_SCREENS(Res.string.action_release_screens),
    SELECT_ROW(Res.string.action_select_row),
    LOWER_THIRD_HIDE(Res.string.action_lower_third_hide),
    NEXT_TAB(Res.string.action_next_tab),
    PREVIOUS_TAB(Res.string.action_previous_tab),
    OPEN_WINDOW(Res.string.action_open_window),
    SHOW_WEB_PAGE(Res.string.action_show_web_page),
    SHOW_SCENE(Res.string.action_show_scene),
    NEXT_QUESTION(Res.string.action_next_question),
    CLEAR_QUESTION(Res.string.action_clear_question),
    CAPTIONS(Res.string.action_captions),
    FADE_VOLUME(Res.string.action_fade_volume),
    OUTPUT_PROFILE(Res.string.action_output_profile),
    OUTPUT_SWITCH(Res.string.action_output_switch),
    NEXT_VERSE(Res.string.action_next_verse),
    PREVIOUS_VERSE(Res.string.action_previous_verse),
    NEXT_CHAPTER(Res.string.action_next_chapter),
    PREVIOUS_CHAPTER(Res.string.action_previous_chapter),
    TRANSPOSE(Res.string.action_transpose),
    NEXT_SONG_ROW(Res.string.action_next_song_row),
    PREVIOUS_SONG_ROW(Res.string.action_previous_song_row),
    ADD_TO_SCHEDULE(Res.string.action_add_to_schedule),
    LOAD_SCHEDULE(Res.string.action_load_schedule),
    SHOW_PICTURE_FILE(Res.string.action_show_picture_file),
    WAIT_EVENT(Res.string.action_wait_event),
    PLAY_SOUND(Res.string.action_play_sound),
    VMIX(Res.string.action_vmix),
    ATEM_AUX(Res.string.action_atem_aux),
    ATEM_TRANSITION(Res.string.action_atem_transition),
    WAIT_UNTIL(Res.string.action_wait_until),
    WAIT_MEDIA(Res.string.action_wait_media),
    WAIT_OPERATOR(Res.string.action_wait_operator),
    REPEAT(Res.string.action_repeat),
}

/** A new action of [kind], aimed at the first thing [choices] and [rows] offer for it. */
@Suppress("CyclomaticComplexMethod") // One branch per kind of action, by design.
fun newAction(kind: ActionKind, choices: ActionChoices, rows: List<ScheduleItem>): Action = when (kind) {
    ActionKind.OBS_SCENE -> Action.ObsScene(choices.obsScenes.firstOrNull().orEmpty())
    ActionKind.ATEM_KEY -> Action.AtemKey(downstream = true)
    ActionKind.ATEM_MACRO -> Action.AtemMacro(0)
    ActionKind.COMPANION -> Action.CompanionPress(choices.companion.firstOrNull()?.id.orEmpty(), button = 0)
    ActionKind.LOWER_THIRD -> Action.LowerThird(choices.lowerThirds.firstOrNull().orEmpty())
    ActionKind.MESSAGE -> Action.Message(template = choices.messages.firstOrNull()?.name.orEmpty())
    ActionKind.PROP -> Action.Prop(choices.props.firstOrNull().orEmpty(), on = true)
    ActionKind.TIMER -> Action.Timer(TimerModes.DURATION, seconds = DEFAULT_TIMER_SECONDS)
    ActionKind.MEDIA_OPEN -> Action.OpenMedia()
    ActionKind.MEDIA_SHOW -> Action.ShowMedia()
    ActionKind.MEDIA_PLAY -> Action.Media(MediaCommand.PLAY)
    ActionKind.MEDIA_PAUSE -> Action.Media(MediaCommand.PAUSE)
    ActionKind.MEDIA_TOGGLE -> Action.Media(MediaCommand.TOGGLE)
    ActionKind.MEDIA_STOP -> Action.Media(MediaCommand.STOP)
    ActionKind.MEDIA_SEEK -> Action.MediaSeek()
    ActionKind.MEDIA_SKIP -> Action.MediaSeek(seconds = DEFAULT_SKIP_SECONDS, relative = true)
    ActionKind.MEDIA_VOLUME -> Action.MediaVolume()
    ActionKind.MEDIA_MUTE -> Action.MediaMute(on = true)
    ActionKind.MEDIA_SUBTITLES -> Action.MediaSubtitles(on = true)
    ActionKind.MEDIA_SCALE -> Action.MediaScale()
    ActionKind.MEDIA_LOOP -> Action.MediaLoop(on = true)
    ActionKind.CLEAR -> Action.Clear(ROW_ACTION_LAYERS.first())
    ActionKind.CLEAR_GROUP -> Action.ClearGroup(choices.clearGroups.firstOrNull().orEmpty())
    ActionKind.CLEAR_ALL -> Action.ClearAll
    ActionKind.HOLD_SCREEN -> Action.HoldScreen(on = true)
    ActionKind.GO_LIVE -> Action.GoLive(rowId = rows.firstOrNull { it.isContent() }?.id.orEmpty())
    ActionKind.PREVIEW -> Action.ToPreview(rowId = rows.firstOrNull { it.isContent() }?.id.orEmpty())
    ActionKind.TAKE -> Action.Take()
    ActionKind.NEXT -> Action.NextItem
    ActionKind.PREVIOUS -> Action.PreviousItem
    ActionKind.ADVANCE -> Action.Advance
    ActionKind.RETREAT -> Action.Retreat
    ActionKind.SELECT_TAB -> Action.SelectTab(Tabs.BIBLE.name)
    ActionKind.BIBLE_ORDER -> Action.BibleOrder(choices.bibles.take(2).map { it.fileName })
    ActionKind.NEXT_BIBLE -> Action.CycleBible(forward = true)
    ActionKind.PREVIOUS_BIBLE -> Action.CycleBible(forward = false)
    ActionKind.SWAP_BIBLES -> Action.SwapBibles
    ActionKind.SEARCH_BIBLE -> Action.SearchBible()
    ActionKind.SHOW_PASSAGE -> Action.ShowPassage()
    ActionKind.SHOW_SONG -> Action.ShowSong()
    ActionKind.SEARCH_SONGS -> Action.SearchSongs()
    ActionKind.NEXT_SECTION -> Action.SongSection(forward = true)
    ActionKind.PREVIOUS_SECTION -> Action.SongSection(forward = false)
    ActionKind.SONG_TITLE -> Action.SongTitle
    ActionKind.SONG_LANGUAGE_ORDER -> Action.SongLanguageOrder(choices.songLanguages.indices.take(2).toList())
    ActionKind.NEXT_SONG_LANGUAGE -> Action.CycleSongLanguage(forward = true)
    ActionKind.PREVIOUS_SONG_LANGUAGE -> Action.CycleSongLanguage(forward = false)
    ActionKind.FILTER_SONGBOOK -> Action.FilterSongbook(choices.songbooks.firstOrNull().orEmpty())
    ActionKind.OPEN_PICTURES -> Action.OpenPictures()
    ActionKind.SHOW_PICTURES -> Action.ShowPictures()
    ActionKind.SHOW_PICTURE -> Action.ShowPicture()
    ActionKind.NEXT_PICTURE -> Action.StepPicture(forward = true)
    ActionKind.PREVIOUS_PICTURE -> Action.StepPicture(forward = false)
    ActionKind.SLIDESHOW_PLAY -> Action.PlaySlideshow()
    ActionKind.SLIDESHOW_PAUSE -> Action.PauseSlideshow
    ActionKind.SLIDESHOW_TOGGLE -> Action.ToggleSlideshow
    ActionKind.OPEN_PRESENTATION -> Action.OpenPresentation()
    ActionKind.SHOW_PRESENTATION -> Action.ShowPresentation()
    ActionKind.GO_TO_SLIDE -> Action.GoToSlide()
    ActionKind.NEXT_SLIDE -> Action.StepSlide(forward = true)
    ActionKind.PREVIOUS_SLIDE -> Action.StepSlide(forward = false)
    ActionKind.PRESENTATION_PLAY -> Action.PlayPresentation()
    ActionKind.PRESENTATION_PAUSE -> Action.PausePresentation
    ActionKind.PRESENTATION_TOGGLE -> Action.TogglePresentation
    ActionKind.PRESENTATION_BLANK -> Action.PresentationBlank(on = true)
    ActionKind.PRESENTATION_CLEAR -> Action.ClearPresentation
    ActionKind.PRESENTATION_LOOP -> Action.PresentationLoop(on = true)
    ActionKind.WAIT -> Action.Wait(1.0)
    ActionKind.MACRO -> Action.RunMacro(choices.macros.firstOrNull().orEmpty())
    ActionKind.ANNOUNCEMENT_SHOW -> Action.ShowAnnouncement()
    ActionKind.ANNOUNCEMENT_TEXT_COLOR -> Action.AnnouncementTextColor()
    ActionKind.ANNOUNCEMENT_BACKGROUND -> Action.AnnouncementBackground()
    ActionKind.ANNOUNCEMENT_POSITION -> Action.AnnouncementPosition()
    ActionKind.ANNOUNCEMENT_ALIGNMENT -> Action.AnnouncementAlignment()
    ActionKind.ANNOUNCEMENT_ANIMATION -> Action.AnnouncementAnimation()
    ActionKind.ANNOUNCEMENT_LOOPS -> Action.AnnouncementLoops()
    ActionKind.ANNOUNCEMENT_SHOW_FOR -> Action.AnnouncementShowFor()
    ActionKind.ANNOUNCEMENT_SPEED -> Action.AnnouncementSpeed()
    ActionKind.ANNOUNCEMENT_FONT -> Action.AnnouncementFont()
    ActionKind.ANNOUNCEMENT_TIMER_RESET -> Action.ResetAnnouncementTimer
    ActionKind.MACRO_BACKGROUND -> Action.RunMacroInBackground(choices.macros.firstOrNull().orEmpty())
    ActionKind.SELECT_ROW -> Action.SelectRow(rows.firstOrNull { it.isContent() }?.id.orEmpty())
    ActionKind.WAIT_UNTIL -> Action.WaitUntil()
    ActionKind.WAIT_MEDIA -> Action.WaitForMediaEnd
    ActionKind.WAIT_OPERATOR -> Action.WaitForOperator()
    ActionKind.REPEAT -> Action.Repeat()
    ActionKind.SHOW_SCENE -> Action.ShowScene(choices.scenes.firstOrNull().orEmpty())
    ActionKind.OUTPUT_PROFILE -> Action.SwitchOutputProfile(profile = choices.profiles.firstOrNull().orEmpty())
    else -> plainAction(kind)
}

/** A new action of [kind], for the kinds that need nothing [newAction]'s choices offer. */
private fun plainAction(kind: ActionKind): Action = when (kind) {
    ActionKind.NEXT_VERSE -> Action.StepBible("NEXT_VERSE")
    ActionKind.PREVIOUS_VERSE -> Action.StepBible("PREVIOUS_VERSE")
    ActionKind.NEXT_CHAPTER -> Action.StepBible("NEXT_CHAPTER")
    ActionKind.PREVIOUS_CHAPTER -> Action.StepBible("PREVIOUS_CHAPTER")
    ActionKind.TRANSPOSE -> Action.TransposeChords()
    ActionKind.NEXT_SONG_ROW -> Action.StepSongRow(forward = true)
    ActionKind.PREVIOUS_SONG_ROW -> Action.StepSongRow(forward = false)
    ActionKind.ADD_TO_SCHEDULE -> Action.AddToSchedule()
    ActionKind.LOAD_SCHEDULE -> Action.LoadSchedule()
    ActionKind.SHOW_PICTURE_FILE -> Action.ShowPictureFile()
    ActionKind.WAIT_EVENT -> Action.WaitForEvent()
    ActionKind.PLAY_SOUND -> Action.PlaySound()
    ActionKind.VMIX -> Action.VmixFunction()
    ActionKind.ATEM_AUX -> Action.AtemAux()
    ActionKind.ATEM_TRANSITION -> Action.AtemTransition()
    ActionKind.NEXT_TAB -> Action.StepTab(forward = true)
    ActionKind.PREVIOUS_TAB -> Action.StepTab(forward = false)
    ActionKind.OPEN_WINDOW -> Action.OpenWindow()
    ActionKind.SHOW_WEB_PAGE -> Action.ShowWebPage()
    ActionKind.NEXT_QUESTION -> Action.NextQuestion
    ActionKind.CLEAR_QUESTION -> Action.ClearQuestion
    ActionKind.CAPTIONS -> Action.Captions(on = true)
    ActionKind.FADE_VOLUME -> Action.FadeVolume()
    ActionKind.OUTPUT_SWITCH -> Action.SwitchOutput(on = true)
    ActionKind.ATEM_CUT -> Action.AtemCut()
    ActionKind.ATEM_AUTO -> Action.AtemAuto()
    ActionKind.ATEM_PREVIEW -> Action.AtemPreview()
    ActionKind.OBS_STREAM -> Action.ObsStream(on = true)
    ActionKind.OBS_RECORD -> Action.ObsRecord(on = true)
    ActionKind.HTTP_REQUEST -> Action.HttpRequest()
    ActionKind.SEND_OSC -> Action.SendOsc()
    ActionKind.SEND_MIDI -> Action.SendMidi()
    ActionKind.STOP_OTHERS -> Action.StopOtherMacros
    ActionKind.OPERATOR_NOTE -> Action.OperatorNote()
    ActionKind.IF_LIVE -> Action.IfLive()
    ActionKind.SONG_GO_TO -> Action.GoToSection()
    ActionKind.NEXT_LINE -> Action.SongLine(forward = true)
    ActionKind.PREVIOUS_LINE -> Action.SongLine(forward = false)
    ActionKind.CLEAR_TEXT -> Action.ClearText
    ActionKind.BLACKOUT -> Action.Blackout(on = true)
    ActionKind.RELEASE_SCREENS -> Action.ReleaseScreens
    ActionKind.LOWER_THIRD_HIDE -> Action.HideLowerThird
    else -> error("No new action for $kind")
}

/** The kind of [this], or null for one from a newer build. */
@Suppress("CyclomaticComplexMethod") // One branch per action, by design.
val Action.kind: ActionKind?
    get() = when (this) {
        is Action.ObsScene -> ActionKind.OBS_SCENE
        is Action.AtemKey -> ActionKind.ATEM_KEY
        is Action.AtemMacro -> ActionKind.ATEM_MACRO
        is Action.AtemCut -> ActionKind.ATEM_CUT
        is Action.StepBible -> when (step) {
            "PREVIOUS_VERSE" -> ActionKind.PREVIOUS_VERSE
            "NEXT_CHAPTER" -> ActionKind.NEXT_CHAPTER
            "PREVIOUS_CHAPTER" -> ActionKind.PREVIOUS_CHAPTER
            else -> ActionKind.NEXT_VERSE
        }
        is Action.TransposeChords -> ActionKind.TRANSPOSE
        is Action.StepSongRow -> if (forward) ActionKind.NEXT_SONG_ROW else ActionKind.PREVIOUS_SONG_ROW
        is Action.AddToSchedule -> ActionKind.ADD_TO_SCHEDULE
        is Action.LoadSchedule -> ActionKind.LOAD_SCHEDULE
        is Action.ShowPictureFile -> ActionKind.SHOW_PICTURE_FILE
        is Action.WaitForEvent -> ActionKind.WAIT_EVENT
        is Action.PlaySound -> ActionKind.PLAY_SOUND
        is Action.VmixFunction -> ActionKind.VMIX
        is Action.AtemAux -> ActionKind.ATEM_AUX
        is Action.AtemTransition -> ActionKind.ATEM_TRANSITION
        is Action.StepTab -> if (forward) ActionKind.NEXT_TAB else ActionKind.PREVIOUS_TAB
        is Action.OpenWindow -> ActionKind.OPEN_WINDOW
        is Action.ShowWebPage -> ActionKind.SHOW_WEB_PAGE
        is Action.ShowScene -> ActionKind.SHOW_SCENE
        Action.NextQuestion -> ActionKind.NEXT_QUESTION
        Action.ClearQuestion -> ActionKind.CLEAR_QUESTION
        is Action.Captions -> ActionKind.CAPTIONS
        is Action.FadeVolume -> ActionKind.FADE_VOLUME
        is Action.SwitchOutputProfile -> ActionKind.OUTPUT_PROFILE
        is Action.SwitchOutput -> ActionKind.OUTPUT_SWITCH
        is Action.AtemAuto -> ActionKind.ATEM_AUTO
        is Action.AtemPreview -> ActionKind.ATEM_PREVIEW
        is Action.ObsStream -> ActionKind.OBS_STREAM
        is Action.ObsRecord -> ActionKind.OBS_RECORD
        is Action.HttpRequest -> ActionKind.HTTP_REQUEST
        is Action.SendOsc -> ActionKind.SEND_OSC
        is Action.SendMidi -> ActionKind.SEND_MIDI
        is Action.CompanionPress -> ActionKind.COMPANION
        is Action.LowerThird -> ActionKind.LOWER_THIRD
        is Action.Message -> ActionKind.MESSAGE
        is Action.Prop -> ActionKind.PROP
        is Action.Timer -> ActionKind.TIMER
        is Action.Media -> when (command) {
            MediaCommand.PLAY -> ActionKind.MEDIA_PLAY
            MediaCommand.PAUSE -> ActionKind.MEDIA_PAUSE
            MediaCommand.TOGGLE -> ActionKind.MEDIA_TOGGLE
            MediaCommand.STOP -> ActionKind.MEDIA_STOP
        }
        is Action.OpenMedia -> ActionKind.MEDIA_OPEN
        is Action.ShowMedia -> ActionKind.MEDIA_SHOW
        is Action.MediaSeek -> if (relative) ActionKind.MEDIA_SKIP else ActionKind.MEDIA_SEEK
        is Action.MediaVolume -> ActionKind.MEDIA_VOLUME
        is Action.MediaMute -> ActionKind.MEDIA_MUTE
        is Action.MediaSubtitles -> ActionKind.MEDIA_SUBTITLES
        is Action.MediaScale -> ActionKind.MEDIA_SCALE
        is Action.MediaLoop -> ActionKind.MEDIA_LOOP
        is Action.Clear -> ActionKind.CLEAR
        is Action.ClearGroup -> ActionKind.CLEAR_GROUP
        Action.ClearAll -> ActionKind.CLEAR_ALL
        is Action.HoldScreen -> ActionKind.HOLD_SCREEN
        is Action.GoLive -> ActionKind.GO_LIVE
        is Action.ToPreview -> ActionKind.PREVIEW
        is Action.Take -> ActionKind.TAKE
        Action.NextItem -> ActionKind.NEXT
        Action.PreviousItem -> ActionKind.PREVIOUS
        Action.Advance -> ActionKind.ADVANCE
        Action.Retreat -> ActionKind.RETREAT
        is Action.SelectTab -> ActionKind.SELECT_TAB
        is Action.BibleOrder -> ActionKind.BIBLE_ORDER
        is Action.CycleBible -> if (forward) ActionKind.NEXT_BIBLE else ActionKind.PREVIOUS_BIBLE
        Action.SwapBibles -> ActionKind.SWAP_BIBLES
        is Action.SearchBible -> ActionKind.SEARCH_BIBLE
        is Action.ShowPassage -> ActionKind.SHOW_PASSAGE
        is Action.ShowSong -> ActionKind.SHOW_SONG
        is Action.SearchSongs -> ActionKind.SEARCH_SONGS
        is Action.SongSection -> if (forward) ActionKind.NEXT_SECTION else ActionKind.PREVIOUS_SECTION
        Action.SongTitle -> ActionKind.SONG_TITLE
        is Action.SongLanguageOrder -> ActionKind.SONG_LANGUAGE_ORDER
        is Action.CycleSongLanguage -> if (forward) ActionKind.NEXT_SONG_LANGUAGE else ActionKind.PREVIOUS_SONG_LANGUAGE
        is Action.FilterSongbook -> ActionKind.FILTER_SONGBOOK
        is Action.OpenPictures -> ActionKind.OPEN_PICTURES
        is Action.ShowPictures -> ActionKind.SHOW_PICTURES
        is Action.ShowPicture -> ActionKind.SHOW_PICTURE
        is Action.StepPicture -> if (forward) ActionKind.NEXT_PICTURE else ActionKind.PREVIOUS_PICTURE
        is Action.PlaySlideshow -> ActionKind.SLIDESHOW_PLAY
        Action.PauseSlideshow -> ActionKind.SLIDESHOW_PAUSE
        Action.ToggleSlideshow -> ActionKind.SLIDESHOW_TOGGLE
        is Action.OpenPresentation -> ActionKind.OPEN_PRESENTATION
        is Action.ShowPresentation -> ActionKind.SHOW_PRESENTATION
        is Action.GoToSlide -> ActionKind.GO_TO_SLIDE
        is Action.StepSlide -> if (forward) ActionKind.NEXT_SLIDE else ActionKind.PREVIOUS_SLIDE
        is Action.PlayPresentation -> ActionKind.PRESENTATION_PLAY
        Action.PausePresentation -> ActionKind.PRESENTATION_PAUSE
        Action.TogglePresentation -> ActionKind.PRESENTATION_TOGGLE
        is Action.PresentationBlank -> ActionKind.PRESENTATION_BLANK
        Action.ClearPresentation -> ActionKind.PRESENTATION_CLEAR
        is Action.PresentationLoop -> ActionKind.PRESENTATION_LOOP
        is Action.Wait -> ActionKind.WAIT
        is Action.RunMacro -> ActionKind.MACRO
        is Action.ShowAnnouncement -> ActionKind.ANNOUNCEMENT_SHOW
        is Action.AnnouncementTextColor -> ActionKind.ANNOUNCEMENT_TEXT_COLOR
        is Action.AnnouncementBackground -> ActionKind.ANNOUNCEMENT_BACKGROUND
        is Action.AnnouncementPosition -> ActionKind.ANNOUNCEMENT_POSITION
        is Action.AnnouncementAlignment -> ActionKind.ANNOUNCEMENT_ALIGNMENT
        is Action.AnnouncementAnimation -> ActionKind.ANNOUNCEMENT_ANIMATION
        is Action.AnnouncementLoops -> ActionKind.ANNOUNCEMENT_LOOPS
        is Action.AnnouncementShowFor -> ActionKind.ANNOUNCEMENT_SHOW_FOR
        is Action.AnnouncementSpeed -> ActionKind.ANNOUNCEMENT_SPEED
        is Action.AnnouncementFont -> ActionKind.ANNOUNCEMENT_FONT
        Action.ResetAnnouncementTimer -> ActionKind.ANNOUNCEMENT_TIMER_RESET
        Action.StopOtherMacros -> ActionKind.STOP_OTHERS
        is Action.RunMacroInBackground -> ActionKind.MACRO_BACKGROUND
        is Action.OperatorNote -> ActionKind.OPERATOR_NOTE
        is Action.IfLive -> ActionKind.IF_LIVE
        is Action.GoToSection -> ActionKind.SONG_GO_TO
        is Action.SongLine -> if (forward) ActionKind.NEXT_LINE else ActionKind.PREVIOUS_LINE
        Action.ClearText -> ActionKind.CLEAR_TEXT
        is Action.Blackout -> ActionKind.BLACKOUT
        Action.ReleaseScreens -> ActionKind.RELEASE_SCREENS
        is Action.SelectRow -> ActionKind.SELECT_ROW
        Action.HideLowerThird -> ActionKind.LOWER_THIRD_HIDE
        is Action.WaitUntil -> ActionKind.WAIT_UNTIL
        Action.WaitForMediaEnd -> ActionKind.WAIT_MEDIA
        is Action.WaitForOperator -> ActionKind.WAIT_OPERATOR
        is Action.Repeat -> ActionKind.REPEAT
        is Action.Unknown -> null
    }

/** One line saying what [action] does, for the chip under a row: its kind, then what it names. */
@Composable
internal fun actionSummary(action: Action, rows: List<ScheduleItem>): String {
    val kind = stringResource(action.kind?.label ?: Res.string.action_unknown)
    val detail = actionDetail(action, rows)
    return if (detail.isBlank()) kind else "$kind: $detail"
}

/** What [action] names -- its scene, preset, row, layer or wait -- or blank for one that names nothing. */
@Composable
fun actionDetail(action: Action, rows: List<ScheduleItem>): String =
    when (action) {
        is Action.ObsScene -> action.scene
        is Action.LowerThird -> action.preset
        is Action.Message -> action.template.ifBlank { action.text }
        is Action.Prop -> action.prop
        is Action.ClearGroup -> action.group
        is Action.Clear -> layerLabel(action.layer)
        is Action.HoldScreen -> {
            val mode = if (action.mode == "blank") {
                Res.string.action_hold_mode_black
            } else {
                Res.string.action_hold_mode_freeze
            }
            "${action.screen}, ${stringResource(mode)}"
        }
        is Action.GoLive -> rows.firstOrNull { it.id == action.rowId }?.displayText.orEmpty()
        is Action.ToPreview -> rows.firstOrNull { it.id == action.rowId }?.displayText.orEmpty()
        is Action.Wait -> stringResource(Res.string.action_wait_seconds, action.seconds.secondsText())
        is Action.AtemMacro -> (action.index + 1).toString()
        is Action.RunMacro -> action.name
        is Action.WaitUntil -> timeOfDayText(action.time)
        is Action.RunMacroInBackground -> action.name
        is Action.OperatorNote -> action.text
        is Action.IfLive -> liveConditionLabel(action)
        is Action.GoToSection -> action.label
        is Action.Blackout -> switchLabel(action.on)
        is Action.SelectRow -> rows.firstOrNull { it.id == action.rowId }?.displayText.orEmpty()
        is Action.AtemPreview -> action.input.toString()
        is Action.OpenWindow -> windowLabel(action.window)
        is Action.ShowWebPage -> action.url
        is Action.ShowScene -> action.name
        is Action.Captions -> switchLabel(action.on)
        is Action.FadeVolume -> "${action.percent}% · ${action.seconds.secondsText()}s"
        is Action.SwitchOutputProfile -> "${action.screen} · ${action.profile}"
        is Action.SwitchOutput -> listOf(outputKindLabel(action.kind), action.name, switchLabel(action.on))
            .filter { it.isNotBlank() }.joinToString(" · ")
        is Action.ObsStream -> switchLabel(action.on)
        is Action.ObsRecord -> switchLabel(action.on)
        is Action.HttpRequest -> "${action.method} ${action.url}"
        is Action.SendOsc -> listOf(action.address, action.argument).filter { it.isNotBlank() }.joinToString(" ")
        is Action.SendMidi -> "${action.number}"
        is Action.ShowAnnouncement, is Action.AnnouncementTextColor, is Action.AnnouncementBackground,
        is Action.AnnouncementPosition, is Action.AnnouncementAlignment, is Action.AnnouncementAnimation,
        is Action.AnnouncementLoops, is Action.AnnouncementShowFor, is Action.AnnouncementSpeed,
        is Action.AnnouncementFont,
        -> announcementDetail(action)
        is Action.WaitForOperator -> action.prompt
        is Action.Repeat -> if (action.times <= 0) {
            stringResource(Res.string.action_repeat_forever)
        } else {
            stringResource(Res.string.action_repeat_times, action.times)
        }
        is Action.BibleOrder -> LocalActionChoices.current.bibles.let { bibles ->
            action.translations.joinToString(" → ") { bibleName(bibles, it) }
        }
        is Action.SearchBible -> action.query
        is Action.ShowPassage -> action.reference
        is Action.ShowSong -> action.query
        is Action.SearchSongs -> action.query
        is Action.SongLanguageOrder -> LocalActionChoices.current.songLanguages.let { names ->
            action.languages.joinToString(" → ") { names.getOrNull(it) ?: (it + 1).toString() }
        }
        is Action.FilterSongbook -> action.songbook.ifBlank { stringResource(Res.string.action_field_all_songbooks) }
        is Action.OpenPictures -> pathName(action.folder)
        is Action.ShowPictures -> pathName(action.folder)
        is Action.OpenPresentation -> pathName(action.file)
        is Action.ShowPresentation -> pathName(action.file)
        is Action.ShowPicture -> (action.index + 1).toString()
        is Action.GoToSlide -> (action.index + 1).toString()
        is Action.PlaySlideshow -> playbackSummary(
            Playback(action.loop, action.interval, action.transitionMs, action.animation),
        )
        is Action.PlayPresentation -> playbackSummary(
            Playback(action.loop, action.interval, action.transitionMs, action.animation),
        )
        is Action.PresentationBlank -> switchLabel(action.on)
        is Action.PresentationLoop -> switchLabel(action.on)
        is Action.SelectTab -> Tabs.entries.firstOrNull { it.name == action.tab }
            ?.let { stringResource(it.labelRes) } ?: action.tab
        is Action.OpenMedia -> pathName(action.file)
        is Action.ShowMedia -> pathName(action.file)
        is Action.MediaSeek -> seekLabel(action)
        is Action.MediaVolume -> "${action.percent}%"
        is Action.MediaMute -> switchLabel(action.on)
        is Action.MediaSubtitles -> switchLabel(action.on)
        is Action.MediaLoop -> switchLabel(action.on)
        is Action.MediaScale -> scaleLabel(action.mode)
        else -> moreDetail(action)
    }

/** What [bibles] call the Bible in [fileName], or the file name where they name none. */
private fun bibleName(bibles: List<BibleChoice>, fileName: String): String =
    bibles.firstOrNull { it.fileName == fileName }?.name ?: fileName

/** [this] seconds as typed: whole seconds without a point. */
internal fun Double.secondsText(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

/** Whether [this] is a row with something to put on screen. */
internal fun ScheduleItem.isContent(): Boolean =
    this !is ScheduleItem.LabelItem && this !is ScheduleItem.CueItem

/** The layers an action can clear, as the live show names them, bottom to top. */
val ROW_ACTION_LAYERS = listOf("MEDIA", "SLIDE", "CAPTIONS", "GRAPHICS", "PROPS", "ANNOUNCEMENTS", "MESSAGES")

private const val DEFAULT_TIMER_SECONDS = 300
private const val DEFAULT_SKIP_SECONDS = 10.0

/** Whether a step's time of day reads on a 24-hour clock: the system's own, unless a test pins it. */
val LocalTwentyFourHourClock = staticCompositionLocalOf { isSystemUsing24HourFormat() }

@Composable
private fun timeOfDayText(typed: String): String =
    timeOfDayText(typed, LocalTwentyFourHourClock.current, Locale.getDefault())

/** A time of day as typed, shown on a 12- or 24-hour clock; as typed when it is not one. */
internal fun timeOfDayText(typed: String, twentyFourHour: Boolean, locale: Locale): String {
    val time = parseTimeOfDay(typed) ?: return typed
    val clock = if (twentyFourHour) "HH:mm" else "h:mm a"
    val pattern = if (time.second != 0) clock.replace("mm", "mm:ss") else clock
    return time.format(DateTimeFormatter.ofPattern(pattern, locale))
}
