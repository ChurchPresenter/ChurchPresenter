package org.churchpresenter.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.OutputProfile
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.background_above_band_caption
import org.churchpresenter.strings.generated.resources.bible
import org.churchpresenter.strings.generated.resources.bible_letter_spacing
import org.churchpresenter.strings.generated.resources.bible_split_long_verses
import org.churchpresenter.strings.generated.resources.bible_word_spacing
import org.churchpresenter.strings.generated.resources.content_announcements
import org.churchpresenter.strings.generated.resources.content_pictures
import org.churchpresenter.strings.generated.resources.customize_background_opacity
import org.churchpresenter.strings.generated.resources.customize_background_type
import org.churchpresenter.strings.generated.resources.customize_show_abbreviation
import org.churchpresenter.strings.generated.resources.display_lower_third
import org.churchpresenter.strings.generated.resources.identify_screen
import org.churchpresenter.strings.generated.resources.media
import org.churchpresenter.strings.generated.resources.media_subtitles
import org.churchpresenter.strings.generated.resources.output_profile_delete
import org.churchpresenter.strings.generated.resources.output_profile_duplicate
import org.churchpresenter.strings.generated.resources.output_profile_scale
import org.churchpresenter.strings.generated.resources.profile_band_height
import org.churchpresenter.strings.generated.resources.profile_bg_row
import org.churchpresenter.strings.generated.resources.profile_caption_all_caps
import org.churchpresenter.strings.generated.resources.profile_caption_clear
import org.churchpresenter.strings.generated.resources.profile_caption_dim
import org.churchpresenter.strings.generated.resources.profile_caption_line_breaks
import org.churchpresenter.strings.generated.resources.profile_caption_max_chars
import org.churchpresenter.strings.generated.resources.profile_caption_reading_speed
import org.churchpresenter.strings.generated.resources.profile_caption_roll_up
import org.churchpresenter.strings.generated.resources.profile_caption_shape_band
import org.churchpresenter.strings.generated.resources.profile_caption_style
import org.churchpresenter.strings.generated.resources.profile_caption_style_pop_on
import org.churchpresenter.strings.generated.resources.profile_caption_style_ticker
import org.churchpresenter.strings.generated.resources.profile_caption_translation_size
import org.churchpresenter.strings.generated.resources.profile_caption_whole_words
import org.churchpresenter.strings.generated.resources.profile_content_align
import org.churchpresenter.strings.generated.resources.profile_content_width
import org.churchpresenter.strings.generated.resources.profile_context_standalone
import org.churchpresenter.strings.generated.resources.profile_crossfade
import org.churchpresenter.strings.generated.resources.profile_display_mode
import org.churchpresenter.strings.generated.resources.profile_duration
import org.churchpresenter.strings.generated.resources.profile_end_marker
import org.churchpresenter.strings.generated.resources.profile_fade_in
import org.churchpresenter.strings.generated.resources.profile_fade_out
import org.churchpresenter.strings.generated.resources.profile_group_look
import org.churchpresenter.strings.generated.resources.profile_group_placement
import org.churchpresenter.strings.generated.resources.profile_group_reading
import org.churchpresenter.strings.generated.resources.profile_layout
import org.churchpresenter.strings.generated.resources.profile_margins
import org.churchpresenter.strings.generated.resources.profile_name
import org.churchpresenter.strings.generated.resources.profile_nav_general
import org.churchpresenter.strings.generated.resources.profile_nav_live_captions
import org.churchpresenter.strings.generated.resources.profile_outputs_group
import org.churchpresenter.strings.generated.resources.profile_place_freely
import org.churchpresenter.strings.generated.resources.profile_reference
import org.churchpresenter.strings.generated.resources.profile_repeat_chorus
import org.churchpresenter.strings.generated.resources.profile_section_label
import org.churchpresenter.strings.generated.resources.profile_source_bible
import org.churchpresenter.strings.generated.resources.profile_source_songs
import org.churchpresenter.strings.generated.resources.profile_space_between_translations
import org.churchpresenter.strings.generated.resources.profile_text_alignment
import org.churchpresenter.strings.generated.resources.profile_text_autofit
import org.churchpresenter.strings.generated.resources.profile_text_color
import org.churchpresenter.strings.generated.resources.profile_text_font
import org.churchpresenter.strings.generated.resources.profile_text_highlight
import org.churchpresenter.strings.generated.resources.profile_text_letter_case
import org.churchpresenter.strings.generated.resources.profile_text_outline
import org.churchpresenter.strings.generated.resources.profile_text_shadow
import org.churchpresenter.strings.generated.resources.profile_text_size
import org.churchpresenter.strings.generated.resources.profile_text_style
import org.churchpresenter.strings.generated.resources.profile_title_slide
import org.churchpresenter.strings.generated.resources.profile_title_slide_background
import org.churchpresenter.strings.generated.resources.profile_translation_divider
import org.churchpresenter.strings.generated.resources.profile_vertical_alignment
import org.churchpresenter.strings.generated.resources.profile_word_wrap
import org.churchpresenter.strings.generated.resources.profile_x_offset
import org.churchpresenter.strings.generated.resources.profile_y_offset
import org.churchpresenter.strings.generated.resources.projection_content_web
import org.churchpresenter.strings.generated.resources.slide_bg_shared
import org.churchpresenter.strings.generated.resources.slide_key_color
import org.churchpresenter.strings.generated.resources.slide_key_softness
import org.churchpresenter.strings.generated.resources.slide_key_switch
import org.churchpresenter.strings.generated.resources.slide_key_threshold
import org.churchpresenter.strings.generated.resources.song_background_blur
import org.churchpresenter.strings.generated.resources.song_background_dim
import org.churchpresenter.strings.generated.resources.songs
import org.churchpresenter.strings.generated.resources.tab_canvas
import org.churchpresenter.strings.generated.resources.tab_dictionary
import org.churchpresenter.strings.generated.resources.tab_qa
import org.churchpresenter.theme.AppTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import java.util.Locale

/** The rows every text page has. */
private val TEXT_ROWS = listOf(
    Res.string.profile_text_font, Res.string.profile_text_size, Res.string.profile_text_color,
    Res.string.profile_text_style, Res.string.profile_text_alignment, Res.string.profile_text_letter_case,
    Res.string.bible_letter_spacing, Res.string.bible_word_spacing, Res.string.profile_text_outline,
    Res.string.profile_text_highlight, Res.string.profile_text_shadow,
)

/** The rows the Bible and Songs pages share beyond their text. */
private val PLACE_ROWS = listOf(
    Res.string.profile_bg_row, Res.string.profile_vertical_alignment, Res.string.profile_margins,
    Res.string.profile_content_width, Res.string.profile_content_align, Res.string.profile_x_offset,
    Res.string.profile_y_offset, Res.string.profile_place_freely, Res.string.profile_band_height,
    Res.string.profile_fade_in, Res.string.profile_fade_out,
    Res.string.profile_duration, Res.string.profile_crossfade, Res.string.profile_layout,
)

/**
 * The words each page's settings go by, for the section search.
 *
 * The rows themselves filter on what they are called, so a page is listed while the search holds
 * text only if one of its rows would still show -- which needs the names without composing every
 * page to find them. A row added to a page belongs in its list here too.
 */
private fun ProfilePage.searchTerms(): List<StringResource> = when (this) {
    ProfilePage.General -> listOf(
        Res.string.profile_name,
        Res.string.profile_display_mode,
        Res.string.output_profile_duplicate,
        Res.string.output_profile_delete,
    )
    ProfilePage.Outputs -> listOf(Res.string.profile_outputs_group, Res.string.identify_screen)
    ProfilePage.Content -> listOf(
        Res.string.bible, Res.string.songs, Res.string.tab_dictionary,
        Res.string.profile_source_bible, Res.string.profile_source_songs, Res.string.content_pictures,
        Res.string.media, Res.string.media_subtitles, Res.string.projection_content_web,
        Res.string.tab_canvas, Res.string.display_lower_third, Res.string.content_announcements,
        Res.string.tab_qa, Res.string.profile_nav_live_captions, Res.string.output_profile_scale,
        Res.string.profile_group_placement,
    )
    is ProfilePage.Appearance -> when (pane) {
        CustomizePane.BIBLE -> TEXT_ROWS + PLACE_ROWS + listOf(
            Res.string.customize_show_abbreviation, Res.string.profile_reference,
            Res.string.profile_translation_divider, Res.string.profile_space_between_translations,
            Res.string.bible_split_long_verses,
        )
        CustomizePane.SONGS -> TEXT_ROWS + PLACE_ROWS + listOf(
            Res.string.profile_text_autofit, Res.string.profile_title_slide,
            Res.string.profile_title_slide_background, Res.string.profile_word_wrap,
            Res.string.profile_repeat_chorus, Res.string.profile_end_marker, Res.string.profile_section_label,
        )
        CustomizePane.BACKGROUND -> listOf(
            Res.string.profile_bg_row,
            Res.string.customize_background_type,
            Res.string.song_background_dim,
            Res.string.customize_background_opacity,
            Res.string.song_background_blur,
            Res.string.background_above_band_caption,
        )
        CustomizePane.SLIDES -> listOf(
            Res.string.profile_bg_row, Res.string.slide_bg_shared, Res.string.slide_key_switch,
            Res.string.slide_key_color, Res.string.slide_key_threshold, Res.string.slide_key_softness,
            Res.string.customize_background_type, Res.string.song_background_dim,
            Res.string.customize_background_opacity, Res.string.song_background_blur,
        )
        CustomizePane.CAPTIONS -> listOf(
            Res.string.profile_group_reading, Res.string.profile_caption_style,
            Res.string.profile_caption_style_ticker, Res.string.profile_caption_style_pop_on,
            Res.string.profile_caption_shape_band, Res.string.profile_caption_clear,
            Res.string.profile_caption_reading_speed, Res.string.profile_caption_whole_words,
            Res.string.profile_caption_roll_up,
            Res.string.profile_caption_dim, Res.string.profile_caption_line_breaks,
            Res.string.profile_caption_max_chars, Res.string.profile_caption_all_caps,
            Res.string.profile_caption_translation_size, Res.string.profile_margins,
        )
        else -> listOf(Res.string.profile_group_look)
    }
}

/**
 * The page of [profile] a Wick tour names: [pageName] when it names one the profile has (`GENERAL`,
 * `OUTPUTS`, `CONTENT` or a pane), else the first page listing the row labelled [rowKey] -- [pageName]'s
 * pane first when both Songs and Bible list it. Null when neither leads anywhere.
 */
internal fun focusedPage(profile: OutputProfile, pageName: String?, rowKey: String?): ProfilePage? {
    val pages = listOf(ProfilePage.General, ProfilePage.Outputs, ProfilePage.Content) +
        customizePanes(profile.displayMode).map { ProfilePage.Appearance(it) }
    val named = pages.find { it.stableName() == pageName }
    val listing = rowKey?.let { key -> pages.filter { page -> page.searchTerms().any { it.key == key } } }.orEmpty()
    return when {
        named != null && (rowKey == null || named in listing || listing.isEmpty()) -> named
        else -> listing.firstOrNull()
    }
}

/** The name a [ProfileFocus][org.churchpresenter.sharedui.guide.ProfileFocus] gives this page. */
internal fun ProfilePage.stableName(): String = when (this) {
    ProfilePage.General -> "GENERAL"
    ProfilePage.Outputs -> "OUTPUTS"
    ProfilePage.Content -> "CONTENT"
    is ProfilePage.Appearance -> pane.name
}

/**
 * Every page of [profile] with its searchable words, run together. The words are read on
 * `Dispatchers.IO`: a string's first `stringResource` blocks the event thread on a resource read, and
 * this asks for dozens of them that no page has drawn yet. Until they land, a page is found by its
 * name alone.
 */
@Composable
internal fun profileSearchIndex(profile: OutputProfile): Map<ProfilePage, String> {
    val pages = profileNavSections(profile).flatMap { it.pages }
    val labels = pages.associateWith { it.label() }
    val terms by produceState(emptyMap(), pages, Locale.getDefault()) {
        value = withContext(Dispatchers.IO) {
            pages.associateWith { page -> page.searchTerms().map { getString(it) }.joinToString(" ") }
        }
    }
    return labels.mapValues { (page, label) -> listOfNotNull(terms[page], label).joinToString(" ") }
}

/** The context card of a profile linked to nothing. */
@Composable
internal fun StandaloneContextCard(onOpenGeneral: () -> Unit) {
    PreviewSideCard(Modifier.testTag(CONTEXT_CARD_TAG)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(Res.string.profile_context_standalone),
                fontSize = AppTheme.typography.caption.fontSize,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            LinkText(stringResource(Res.string.profile_nav_general), onOpenGeneral)
        }
    }
}

/** Test handle for the preview column's context card. */
internal const val CONTEXT_CARD_TAG = "profile_context_card"
