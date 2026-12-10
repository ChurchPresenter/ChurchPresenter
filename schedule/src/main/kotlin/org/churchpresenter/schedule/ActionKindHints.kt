package org.churchpresenter.schedule

import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.action_hint_obs_scene
import org.churchpresenter.strings.generated.resources.action_hint_atem_key
import org.churchpresenter.strings.generated.resources.action_hint_atem_macro
import org.churchpresenter.strings.generated.resources.action_hint_companion
import org.churchpresenter.strings.generated.resources.action_hint_lower_third
import org.churchpresenter.strings.generated.resources.action_hint_message
import org.churchpresenter.strings.generated.resources.action_hint_prop
import org.churchpresenter.strings.generated.resources.action_hint_timer
import org.churchpresenter.strings.generated.resources.action_hint_media_open
import org.churchpresenter.strings.generated.resources.action_hint_media_show
import org.churchpresenter.strings.generated.resources.action_hint_media_play
import org.churchpresenter.strings.generated.resources.action_hint_media_pause
import org.churchpresenter.strings.generated.resources.action_hint_media_toggle
import org.churchpresenter.strings.generated.resources.action_hint_media_stop
import org.churchpresenter.strings.generated.resources.action_hint_media_seek
import org.churchpresenter.strings.generated.resources.action_hint_media_skip
import org.churchpresenter.strings.generated.resources.action_hint_media_volume
import org.churchpresenter.strings.generated.resources.action_hint_media_mute
import org.churchpresenter.strings.generated.resources.action_hint_media_subtitles
import org.churchpresenter.strings.generated.resources.action_hint_media_scale
import org.churchpresenter.strings.generated.resources.action_hint_media_loop
import org.churchpresenter.strings.generated.resources.action_hint_clear
import org.churchpresenter.strings.generated.resources.action_hint_clear_group
import org.churchpresenter.strings.generated.resources.action_hint_clear_all
import org.churchpresenter.strings.generated.resources.action_hint_hold_screen
import org.churchpresenter.strings.generated.resources.action_hint_go_live
import org.churchpresenter.strings.generated.resources.action_hint_preview
import org.churchpresenter.strings.generated.resources.action_hint_take
import org.churchpresenter.strings.generated.resources.action_hint_advance
import org.churchpresenter.strings.generated.resources.action_hint_next
import org.churchpresenter.strings.generated.resources.action_hint_previous
import org.churchpresenter.strings.generated.resources.action_hint_retreat
import org.churchpresenter.strings.generated.resources.action_hint_select_tab
import org.churchpresenter.strings.generated.resources.action_hint_bible_order
import org.churchpresenter.strings.generated.resources.action_hint_next_bible
import org.churchpresenter.strings.generated.resources.action_hint_previous_bible
import org.churchpresenter.strings.generated.resources.action_hint_swap_bibles
import org.churchpresenter.strings.generated.resources.action_hint_search_bible
import org.churchpresenter.strings.generated.resources.action_hint_show_passage
import org.churchpresenter.strings.generated.resources.action_hint_show_song
import org.churchpresenter.strings.generated.resources.action_hint_search_songs
import org.churchpresenter.strings.generated.resources.action_hint_next_section
import org.churchpresenter.strings.generated.resources.action_hint_previous_section
import org.churchpresenter.strings.generated.resources.action_hint_song_title
import org.churchpresenter.strings.generated.resources.action_hint_song_language_order
import org.churchpresenter.strings.generated.resources.action_hint_next_song_language
import org.churchpresenter.strings.generated.resources.action_hint_previous_song_language
import org.churchpresenter.strings.generated.resources.action_hint_filter_songbook
import org.churchpresenter.strings.generated.resources.action_hint_open_pictures
import org.churchpresenter.strings.generated.resources.action_hint_show_pictures
import org.churchpresenter.strings.generated.resources.action_hint_show_picture
import org.churchpresenter.strings.generated.resources.action_hint_next_picture
import org.churchpresenter.strings.generated.resources.action_hint_previous_picture
import org.churchpresenter.strings.generated.resources.action_hint_slideshow_play
import org.churchpresenter.strings.generated.resources.action_hint_slideshow_pause
import org.churchpresenter.strings.generated.resources.action_hint_slideshow_toggle
import org.churchpresenter.strings.generated.resources.action_hint_open_presentation
import org.churchpresenter.strings.generated.resources.action_hint_show_presentation
import org.churchpresenter.strings.generated.resources.action_hint_go_to_slide
import org.churchpresenter.strings.generated.resources.action_hint_next_slide
import org.churchpresenter.strings.generated.resources.action_hint_previous_slide
import org.churchpresenter.strings.generated.resources.action_hint_presentation_play
import org.churchpresenter.strings.generated.resources.action_hint_presentation_pause
import org.churchpresenter.strings.generated.resources.action_hint_presentation_toggle
import org.churchpresenter.strings.generated.resources.action_hint_presentation_blank
import org.churchpresenter.strings.generated.resources.action_hint_presentation_clear
import org.churchpresenter.strings.generated.resources.action_hint_presentation_loop
import org.churchpresenter.strings.generated.resources.action_hint_wait
import org.churchpresenter.strings.generated.resources.action_hint_macro
import org.churchpresenter.strings.generated.resources.action_hint_announcement_show
import org.churchpresenter.strings.generated.resources.action_hint_announcement_text_color
import org.churchpresenter.strings.generated.resources.action_hint_announcement_background
import org.churchpresenter.strings.generated.resources.action_hint_announcement_position
import org.churchpresenter.strings.generated.resources.action_hint_announcement_alignment
import org.churchpresenter.strings.generated.resources.action_hint_announcement_animation
import org.churchpresenter.strings.generated.resources.action_hint_announcement_loops
import org.churchpresenter.strings.generated.resources.action_hint_announcement_show_for
import org.churchpresenter.strings.generated.resources.action_hint_announcement_speed
import org.churchpresenter.strings.generated.resources.action_hint_announcement_font
import org.churchpresenter.strings.generated.resources.action_hint_announcement_timer_reset
import org.churchpresenter.strings.generated.resources.action_hint_stop_others
import org.churchpresenter.strings.generated.resources.action_hint_macro_background
import org.churchpresenter.strings.generated.resources.action_hint_operator_note
import org.churchpresenter.strings.generated.resources.action_hint_if_live
import org.churchpresenter.strings.generated.resources.action_hint_song_go_to
import org.churchpresenter.strings.generated.resources.action_hint_next_line
import org.churchpresenter.strings.generated.resources.action_hint_previous_line
import org.churchpresenter.strings.generated.resources.action_hint_clear_text
import org.churchpresenter.strings.generated.resources.action_hint_blackout
import org.churchpresenter.strings.generated.resources.action_hint_release_screens
import org.churchpresenter.strings.generated.resources.action_hint_select_row
import org.churchpresenter.strings.generated.resources.action_hint_lower_third_hide
import org.churchpresenter.strings.generated.resources.action_hint_atem_cut
import org.churchpresenter.strings.generated.resources.action_hint_atem_auto
import org.churchpresenter.strings.generated.resources.action_hint_atem_preview
import org.churchpresenter.strings.generated.resources.action_hint_obs_stream
import org.churchpresenter.strings.generated.resources.action_hint_obs_record
import org.churchpresenter.strings.generated.resources.action_hint_http_request
import org.churchpresenter.strings.generated.resources.action_hint_send_osc
import org.churchpresenter.strings.generated.resources.action_hint_send_midi
import org.churchpresenter.strings.generated.resources.action_hint_next_tab
import org.churchpresenter.strings.generated.resources.action_hint_previous_tab
import org.churchpresenter.strings.generated.resources.action_hint_open_window
import org.churchpresenter.strings.generated.resources.action_hint_show_web_page
import org.churchpresenter.strings.generated.resources.action_hint_show_scene
import org.churchpresenter.strings.generated.resources.action_hint_next_question
import org.churchpresenter.strings.generated.resources.action_hint_clear_question
import org.churchpresenter.strings.generated.resources.action_hint_captions
import org.churchpresenter.strings.generated.resources.action_hint_fade_volume
import org.churchpresenter.strings.generated.resources.action_hint_output_profile
import org.churchpresenter.strings.generated.resources.action_hint_output_switch
import org.churchpresenter.strings.generated.resources.action_hint_next_verse
import org.churchpresenter.strings.generated.resources.action_hint_previous_verse
import org.churchpresenter.strings.generated.resources.action_hint_next_chapter
import org.churchpresenter.strings.generated.resources.action_hint_previous_chapter
import org.churchpresenter.strings.generated.resources.action_hint_transpose
import org.churchpresenter.strings.generated.resources.action_hint_next_song_row
import org.churchpresenter.strings.generated.resources.action_hint_previous_song_row
import org.churchpresenter.strings.generated.resources.action_hint_add_to_schedule
import org.churchpresenter.strings.generated.resources.action_hint_load_schedule
import org.churchpresenter.strings.generated.resources.action_hint_show_picture_file
import org.churchpresenter.strings.generated.resources.action_hint_wait_event
import org.churchpresenter.strings.generated.resources.action_hint_play_sound
import org.churchpresenter.strings.generated.resources.action_hint_vmix
import org.churchpresenter.strings.generated.resources.action_hint_atem_aux
import org.churchpresenter.strings.generated.resources.action_hint_atem_transition
import org.churchpresenter.strings.generated.resources.action_hint_wait_until
import org.churchpresenter.strings.generated.resources.action_hint_wait_media
import org.churchpresenter.strings.generated.resources.action_hint_wait_operator
import org.churchpresenter.strings.generated.resources.action_hint_repeat
import org.jetbrains.compose.resources.StringResource

/** What a step of this kind does, in a sentence -- the action library's tooltip. */
@Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per kind of action, by design.
val ActionKind.hint: StringResource
    get() = when (this) {
        ActionKind.OBS_SCENE -> Res.string.action_hint_obs_scene
        ActionKind.ATEM_KEY -> Res.string.action_hint_atem_key
        ActionKind.ATEM_MACRO -> Res.string.action_hint_atem_macro
        ActionKind.NEXT_VERSE -> Res.string.action_hint_next_verse
        ActionKind.PREVIOUS_VERSE -> Res.string.action_hint_previous_verse
        ActionKind.NEXT_CHAPTER -> Res.string.action_hint_next_chapter
        ActionKind.PREVIOUS_CHAPTER -> Res.string.action_hint_previous_chapter
        ActionKind.TRANSPOSE -> Res.string.action_hint_transpose
        ActionKind.NEXT_SONG_ROW -> Res.string.action_hint_next_song_row
        ActionKind.PREVIOUS_SONG_ROW -> Res.string.action_hint_previous_song_row
        ActionKind.ADD_TO_SCHEDULE -> Res.string.action_hint_add_to_schedule
        ActionKind.LOAD_SCHEDULE -> Res.string.action_hint_load_schedule
        ActionKind.SHOW_PICTURE_FILE -> Res.string.action_hint_show_picture_file
        ActionKind.WAIT_EVENT -> Res.string.action_hint_wait_event
        ActionKind.PLAY_SOUND -> Res.string.action_hint_play_sound
        ActionKind.VMIX -> Res.string.action_hint_vmix
        ActionKind.ATEM_AUX -> Res.string.action_hint_atem_aux
        ActionKind.ATEM_TRANSITION -> Res.string.action_hint_atem_transition
        ActionKind.NEXT_TAB -> Res.string.action_hint_next_tab
        ActionKind.PREVIOUS_TAB -> Res.string.action_hint_previous_tab
        ActionKind.OPEN_WINDOW -> Res.string.action_hint_open_window
        ActionKind.SHOW_WEB_PAGE -> Res.string.action_hint_show_web_page
        ActionKind.SHOW_SCENE -> Res.string.action_hint_show_scene
        ActionKind.NEXT_QUESTION -> Res.string.action_hint_next_question
        ActionKind.CLEAR_QUESTION -> Res.string.action_hint_clear_question
        ActionKind.CAPTIONS -> Res.string.action_hint_captions
        ActionKind.FADE_VOLUME -> Res.string.action_hint_fade_volume
        ActionKind.OUTPUT_PROFILE -> Res.string.action_hint_output_profile
        ActionKind.OUTPUT_SWITCH -> Res.string.action_hint_output_switch
        ActionKind.ATEM_CUT -> Res.string.action_hint_atem_cut
        ActionKind.ATEM_AUTO -> Res.string.action_hint_atem_auto
        ActionKind.ATEM_PREVIEW -> Res.string.action_hint_atem_preview
        ActionKind.OBS_STREAM -> Res.string.action_hint_obs_stream
        ActionKind.OBS_RECORD -> Res.string.action_hint_obs_record
        ActionKind.HTTP_REQUEST -> Res.string.action_hint_http_request
        ActionKind.SEND_OSC -> Res.string.action_hint_send_osc
        ActionKind.SEND_MIDI -> Res.string.action_hint_send_midi
        ActionKind.COMPANION -> Res.string.action_hint_companion
        ActionKind.LOWER_THIRD -> Res.string.action_hint_lower_third
        ActionKind.MESSAGE -> Res.string.action_hint_message
        ActionKind.PROP -> Res.string.action_hint_prop
        ActionKind.TIMER -> Res.string.action_hint_timer
        ActionKind.MEDIA_OPEN -> Res.string.action_hint_media_open
        ActionKind.MEDIA_SHOW -> Res.string.action_hint_media_show
        ActionKind.MEDIA_PLAY -> Res.string.action_hint_media_play
        ActionKind.MEDIA_PAUSE -> Res.string.action_hint_media_pause
        ActionKind.MEDIA_TOGGLE -> Res.string.action_hint_media_toggle
        ActionKind.MEDIA_STOP -> Res.string.action_hint_media_stop
        ActionKind.MEDIA_SEEK -> Res.string.action_hint_media_seek
        ActionKind.MEDIA_SKIP -> Res.string.action_hint_media_skip
        ActionKind.MEDIA_VOLUME -> Res.string.action_hint_media_volume
        ActionKind.MEDIA_MUTE -> Res.string.action_hint_media_mute
        ActionKind.MEDIA_SUBTITLES -> Res.string.action_hint_media_subtitles
        ActionKind.MEDIA_SCALE -> Res.string.action_hint_media_scale
        ActionKind.MEDIA_LOOP -> Res.string.action_hint_media_loop
        ActionKind.CLEAR -> Res.string.action_hint_clear
        ActionKind.CLEAR_GROUP -> Res.string.action_hint_clear_group
        ActionKind.CLEAR_ALL -> Res.string.action_hint_clear_all
        ActionKind.HOLD_SCREEN -> Res.string.action_hint_hold_screen
        ActionKind.GO_LIVE -> Res.string.action_hint_go_live
        ActionKind.PREVIEW -> Res.string.action_hint_preview
        ActionKind.TAKE -> Res.string.action_hint_take
        ActionKind.NEXT -> Res.string.action_hint_next
        ActionKind.PREVIOUS -> Res.string.action_hint_previous
        ActionKind.ADVANCE -> Res.string.action_hint_advance
        ActionKind.RETREAT -> Res.string.action_hint_retreat
        ActionKind.SELECT_TAB -> Res.string.action_hint_select_tab
        ActionKind.BIBLE_ORDER -> Res.string.action_hint_bible_order
        ActionKind.NEXT_BIBLE -> Res.string.action_hint_next_bible
        ActionKind.PREVIOUS_BIBLE -> Res.string.action_hint_previous_bible
        ActionKind.SWAP_BIBLES -> Res.string.action_hint_swap_bibles
        ActionKind.SEARCH_BIBLE -> Res.string.action_hint_search_bible
        ActionKind.SHOW_PASSAGE -> Res.string.action_hint_show_passage
        ActionKind.SHOW_SONG -> Res.string.action_hint_show_song
        ActionKind.SEARCH_SONGS -> Res.string.action_hint_search_songs
        ActionKind.NEXT_SECTION -> Res.string.action_hint_next_section
        ActionKind.PREVIOUS_SECTION -> Res.string.action_hint_previous_section
        ActionKind.SONG_TITLE -> Res.string.action_hint_song_title
        ActionKind.SONG_LANGUAGE_ORDER -> Res.string.action_hint_song_language_order
        ActionKind.NEXT_SONG_LANGUAGE -> Res.string.action_hint_next_song_language
        ActionKind.PREVIOUS_SONG_LANGUAGE -> Res.string.action_hint_previous_song_language
        ActionKind.FILTER_SONGBOOK -> Res.string.action_hint_filter_songbook
        ActionKind.OPEN_PICTURES -> Res.string.action_hint_open_pictures
        ActionKind.SHOW_PICTURES -> Res.string.action_hint_show_pictures
        ActionKind.SHOW_PICTURE -> Res.string.action_hint_show_picture
        ActionKind.NEXT_PICTURE -> Res.string.action_hint_next_picture
        ActionKind.PREVIOUS_PICTURE -> Res.string.action_hint_previous_picture
        ActionKind.SLIDESHOW_PLAY -> Res.string.action_hint_slideshow_play
        ActionKind.SLIDESHOW_PAUSE -> Res.string.action_hint_slideshow_pause
        ActionKind.SLIDESHOW_TOGGLE -> Res.string.action_hint_slideshow_toggle
        ActionKind.OPEN_PRESENTATION -> Res.string.action_hint_open_presentation
        ActionKind.SHOW_PRESENTATION -> Res.string.action_hint_show_presentation
        ActionKind.GO_TO_SLIDE -> Res.string.action_hint_go_to_slide
        ActionKind.NEXT_SLIDE -> Res.string.action_hint_next_slide
        ActionKind.PREVIOUS_SLIDE -> Res.string.action_hint_previous_slide
        ActionKind.PRESENTATION_PLAY -> Res.string.action_hint_presentation_play
        ActionKind.PRESENTATION_PAUSE -> Res.string.action_hint_presentation_pause
        ActionKind.PRESENTATION_TOGGLE -> Res.string.action_hint_presentation_toggle
        ActionKind.PRESENTATION_BLANK -> Res.string.action_hint_presentation_blank
        ActionKind.PRESENTATION_CLEAR -> Res.string.action_hint_presentation_clear
        ActionKind.PRESENTATION_LOOP -> Res.string.action_hint_presentation_loop
        ActionKind.WAIT -> Res.string.action_hint_wait
        ActionKind.MACRO -> Res.string.action_hint_macro
        ActionKind.ANNOUNCEMENT_SHOW -> Res.string.action_hint_announcement_show
        ActionKind.ANNOUNCEMENT_TEXT_COLOR -> Res.string.action_hint_announcement_text_color
        ActionKind.ANNOUNCEMENT_BACKGROUND -> Res.string.action_hint_announcement_background
        ActionKind.ANNOUNCEMENT_POSITION -> Res.string.action_hint_announcement_position
        ActionKind.ANNOUNCEMENT_ALIGNMENT -> Res.string.action_hint_announcement_alignment
        ActionKind.ANNOUNCEMENT_ANIMATION -> Res.string.action_hint_announcement_animation
        ActionKind.ANNOUNCEMENT_LOOPS -> Res.string.action_hint_announcement_loops
        ActionKind.ANNOUNCEMENT_SHOW_FOR -> Res.string.action_hint_announcement_show_for
        ActionKind.ANNOUNCEMENT_SPEED -> Res.string.action_hint_announcement_speed
        ActionKind.ANNOUNCEMENT_FONT -> Res.string.action_hint_announcement_font
        ActionKind.ANNOUNCEMENT_TIMER_RESET -> Res.string.action_hint_announcement_timer_reset
        ActionKind.STOP_OTHERS -> Res.string.action_hint_stop_others
        ActionKind.MACRO_BACKGROUND -> Res.string.action_hint_macro_background
        ActionKind.OPERATOR_NOTE -> Res.string.action_hint_operator_note
        ActionKind.IF_LIVE -> Res.string.action_hint_if_live
        ActionKind.SONG_GO_TO -> Res.string.action_hint_song_go_to
        ActionKind.NEXT_LINE -> Res.string.action_hint_next_line
        ActionKind.PREVIOUS_LINE -> Res.string.action_hint_previous_line
        ActionKind.CLEAR_TEXT -> Res.string.action_hint_clear_text
        ActionKind.BLACKOUT -> Res.string.action_hint_blackout
        ActionKind.RELEASE_SCREENS -> Res.string.action_hint_release_screens
        ActionKind.SELECT_ROW -> Res.string.action_hint_select_row
        ActionKind.LOWER_THIRD_HIDE -> Res.string.action_hint_lower_third_hide
        ActionKind.WAIT_UNTIL -> Res.string.action_hint_wait_until
        ActionKind.WAIT_MEDIA -> Res.string.action_hint_wait_media
        ActionKind.WAIT_OPERATOR -> Res.string.action_hint_wait_operator
        ActionKind.REPEAT -> Res.string.action_hint_repeat
    }
