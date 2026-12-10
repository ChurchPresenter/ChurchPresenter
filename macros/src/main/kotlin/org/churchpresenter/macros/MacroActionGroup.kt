package org.churchpresenter.macros

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import org.churchpresenter.theme.elevationPalette
import org.churchpresenter.schedule.ActionKind
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.macro_group_display
import org.churchpresenter.strings.generated.resources.macro_group_flow
import org.churchpresenter.strings.generated.resources.macro_group_integrations
import org.churchpresenter.strings.generated.resources.macro_group_media
import org.churchpresenter.strings.generated.resources.macro_group_lower_third
import org.churchpresenter.strings.generated.resources.macro_group_outputs
import org.churchpresenter.strings.generated.resources.macro_group_qa
import org.churchpresenter.strings.generated.resources.macro_group_web_canvas
import org.churchpresenter.strings.generated.resources.macro_group_schedule
import org.churchpresenter.strings.generated.resources.macro_group_navigation
import org.churchpresenter.strings.generated.resources.macro_group_bible
import org.churchpresenter.strings.generated.resources.macro_group_announcements
import org.churchpresenter.strings.generated.resources.macro_group_songs
import org.churchpresenter.strings.generated.resources.macro_group_pictures
import org.churchpresenter.strings.generated.resources.macro_group_presentation
import org.jetbrains.compose.resources.StringResource
import org.churchpresenter.theme.MacroPalette
import org.churchpresenter.theme.AppTheme

/**
 * The Macro Builder's action library: what a step can do, in the groups the design lays out, each
 * with its color. Only actions the app can run are listed; the rest of the design's library is kept
 * below each group as a comment, to add as the show-control vocabulary grows.
 */
enum class MacroActionGroup(
    val title: StringResource,
    /** Its text color, and the badge's text. */
    val color: Color,
    /** The badge behind a step of this group, dark in every theme as the design has it. */
    val badge: Color,
    val kinds: List<ActionKind>,
) {
    DISPLAY(
        Res.string.macro_group_display,
        MacroPalette.displayInk,
        MacroPalette.displayBadge,
        listOf(
            ActionKind.CLEAR, ActionKind.CLEAR_TEXT, ActionKind.CLEAR_GROUP, ActionKind.CLEAR_ALL,
            ActionKind.HOLD_SCREEN, ActionKind.BLACKOUT, ActionKind.RELEASE_SCREENS, ActionKind.CAPTIONS,
            ActionKind.PROP,
        ),
        // Not built yet: Fade to black.
    ),
    LOWER_THIRD(
        Res.string.macro_group_lower_third,
        MacroPalette.lowerThirdInk,
        MacroPalette.lowerThirdBadge,
        listOf(ActionKind.LOWER_THIRD, ActionKind.LOWER_THIRD_HIDE),
    ),
    ANNOUNCEMENTS(
        Res.string.macro_group_announcements,
        MacroPalette.announcementsInk,
        MacroPalette.announcementsBadge,
        listOf(
            ActionKind.ANNOUNCEMENT_SHOW, ActionKind.ANNOUNCEMENT_TEXT_COLOR, ActionKind.ANNOUNCEMENT_BACKGROUND,
            ActionKind.ANNOUNCEMENT_POSITION, ActionKind.ANNOUNCEMENT_ALIGNMENT, ActionKind.ANNOUNCEMENT_ANIMATION,
            ActionKind.ANNOUNCEMENT_LOOPS, ActionKind.ANNOUNCEMENT_SHOW_FOR, ActionKind.ANNOUNCEMENT_SPEED,
            ActionKind.ANNOUNCEMENT_FONT, ActionKind.TIMER, ActionKind.ANNOUNCEMENT_TIMER_RESET,
        ),
    ),
    MEDIA(
        Res.string.macro_group_media,
        MacroPalette.mediaInk,
        MacroPalette.mediaBadge,
        listOf(
            ActionKind.MEDIA_OPEN, ActionKind.MEDIA_SHOW, ActionKind.MEDIA_PLAY, ActionKind.MEDIA_PAUSE,
            ActionKind.MEDIA_TOGGLE, ActionKind.MEDIA_STOP, ActionKind.MEDIA_SEEK, ActionKind.MEDIA_SKIP,
            ActionKind.MEDIA_VOLUME, ActionKind.MEDIA_MUTE, ActionKind.MEDIA_SUBTITLES, ActionKind.MEDIA_SCALE,
            ActionKind.MEDIA_LOOP, ActionKind.FADE_VOLUME, ActionKind.PLAY_SOUND,
        ),
    ),
    SCHEDULE(
        Res.string.macro_group_schedule,
        MacroPalette.scheduleInk,
        MacroPalette.scheduleBadge,
        listOf(
            ActionKind.GO_LIVE, ActionKind.PREVIEW, ActionKind.TAKE, ActionKind.NEXT, ActionKind.PREVIOUS,
            ActionKind.ADVANCE, ActionKind.RETREAT,
            ActionKind.SELECT_ROW, ActionKind.ADD_TO_SCHEDULE, ActionKind.LOAD_SCHEDULE,
        ),
    ),
    BIBLE(
        Res.string.macro_group_bible,
        MacroPalette.bibleInk,
        MacroPalette.bibleBadge,
        listOf(
            ActionKind.SHOW_PASSAGE, ActionKind.SEARCH_BIBLE, ActionKind.NEXT_VERSE, ActionKind.PREVIOUS_VERSE,
            ActionKind.NEXT_CHAPTER, ActionKind.PREVIOUS_CHAPTER, ActionKind.BIBLE_ORDER,
            ActionKind.NEXT_BIBLE, ActionKind.PREVIOUS_BIBLE, ActionKind.SWAP_BIBLES,
        ),
        // Not built yet: Show / hide reference, Set operator view.
    ),
    SONGS(
        Res.string.macro_group_songs,
        MacroPalette.songsInk,
        MacroPalette.songsBadge,
        listOf(
            ActionKind.SHOW_SONG, ActionKind.SEARCH_SONGS, ActionKind.FILTER_SONGBOOK, ActionKind.SONG_TITLE,
            ActionKind.NEXT_SECTION, ActionKind.PREVIOUS_SECTION, ActionKind.SONG_LANGUAGE_ORDER,
            ActionKind.NEXT_SONG_LANGUAGE, ActionKind.PREVIOUS_SONG_LANGUAGE, ActionKind.SONG_GO_TO,
            ActionKind.NEXT_LINE, ActionKind.PREVIOUS_LINE, ActionKind.NEXT_SONG_ROW, ActionKind.PREVIOUS_SONG_ROW,
            ActionKind.TRANSPOSE,
        ),
    ),
    PICTURES(
        Res.string.macro_group_pictures,
        MacroPalette.picturesInk,
        MacroPalette.picturesBadge,
        listOf(
            ActionKind.OPEN_PICTURES, ActionKind.SHOW_PICTURES, ActionKind.SHOW_PICTURE, ActionKind.SHOW_PICTURE_FILE,
            ActionKind.NEXT_PICTURE, ActionKind.PREVIOUS_PICTURE, ActionKind.SLIDESHOW_PLAY,
            ActionKind.SLIDESHOW_PAUSE, ActionKind.SLIDESHOW_TOGGLE,
        ),
        // Not built yet: Shuffle.
    ),
    PRESENTATION(
        Res.string.macro_group_presentation,
        MacroPalette.presentationInk,
        MacroPalette.presentationBadge,
        listOf(
            ActionKind.OPEN_PRESENTATION, ActionKind.SHOW_PRESENTATION, ActionKind.GO_TO_SLIDE,
            ActionKind.NEXT_SLIDE, ActionKind.PREVIOUS_SLIDE, ActionKind.PRESENTATION_PLAY,
            ActionKind.PRESENTATION_PAUSE, ActionKind.PRESENTATION_TOGGLE, ActionKind.PRESENTATION_LOOP,
            ActionKind.PRESENTATION_BLANK, ActionKind.PRESENTATION_CLEAR,
        ),
    ),
    WEB_CANVAS(
        Res.string.macro_group_web_canvas,
        MacroPalette.webCanvasInk,
        MacroPalette.webCanvasBadge,
        listOf(ActionKind.SHOW_WEB_PAGE, ActionKind.SHOW_SCENE),
    ),
    QA(
        Res.string.macro_group_qa,
        MacroPalette.qaInk,
        MacroPalette.qaBadge,
        listOf(ActionKind.NEXT_QUESTION, ActionKind.CLEAR_QUESTION),
    ),
    OUTPUTS(
        Res.string.macro_group_outputs,
        MacroPalette.outputsInk,
        MacroPalette.outputsBadge,
        listOf(ActionKind.OUTPUT_PROFILE, ActionKind.OUTPUT_SWITCH),
    ),
    NAVIGATION(
        Res.string.macro_group_navigation,
        MacroPalette.navigationInk,
        MacroPalette.navigationBadge,
        listOf(ActionKind.SELECT_TAB, ActionKind.NEXT_TAB, ActionKind.PREVIOUS_TAB, ActionKind.OPEN_WINDOW),
    ),
    FLOW(
        Res.string.macro_group_flow,
        MacroPalette.flowInk,
        MacroPalette.flowBadge,
        listOf(
            ActionKind.WAIT, ActionKind.WAIT_UNTIL, ActionKind.WAIT_MEDIA, ActionKind.WAIT_OPERATOR,
            ActionKind.REPEAT, ActionKind.MACRO, ActionKind.MACRO_BACKGROUND, ActionKind.STOP_OTHERS,
            ActionKind.IF_LIVE, ActionKind.OPERATOR_NOTE, ActionKind.WAIT_EVENT,
        ),
    ),
    INTEGRATIONS(
        Res.string.macro_group_integrations,
        MacroPalette.integrationsInk,
        MacroPalette.integrationsBadge,
        listOf(
            ActionKind.OBS_SCENE, ActionKind.OBS_STREAM, ActionKind.OBS_RECORD, ActionKind.ATEM_CUT,
            ActionKind.ATEM_AUTO, ActionKind.ATEM_PREVIEW, ActionKind.ATEM_TRANSITION, ActionKind.ATEM_AUX,
            ActionKind.ATEM_KEY, ActionKind.ATEM_MACRO, ActionKind.VMIX,
            ActionKind.COMPANION, ActionKind.SEND_OSC, ActionKind.SEND_MIDI, ActionKind.HTTP_REQUEST,
        ),
    ),
    // Groups not built yet:
    // SCREENS: Screen on / off, Identify screens.
    // LOGIC: If / Else, Variables, Random choice.
    // SCRIPT: Run script, Show notification, Write to service log.
    ;

    companion object {
        /** The group [kind] is listed under. */
        fun of(kind: ActionKind?): MacroActionGroup =
            entries.firstOrNull { kind in it.kinds } ?: FLOW
    }
}

/** [group]'s text color on the page: the design's on a dark theme, darkened enough to read on a light one. */
@Composable
internal fun groupInk(group: MacroActionGroup): Color =
    if (elevationPalette().isDark) group.color else lerp(group.color, AppTheme.colors.projector, LIGHT_THEME_DARKEN)

private const val LIGHT_THEME_DARKEN = 0.5f
