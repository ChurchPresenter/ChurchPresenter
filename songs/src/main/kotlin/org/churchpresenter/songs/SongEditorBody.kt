package org.churchpresenter.songs

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.hosanna.composables.surface.VerticalDivider
import org.churchpresenter.hosanna.composables.text.Text
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.settings.resolvedFor
import org.churchpresenter.settings.utils.Constants
import org.churchpresenter.sharedui.composables.PaneTab
import org.churchpresenter.sharedui.composables.PaneTabRow
import org.churchpresenter.sharedui.utils.previewOutputSize
import org.churchpresenter.sharedui.utils.sectionLabelOf
import org.churchpresenter.songchords.SecondVoice
import org.churchpresenter.strings.generated.resources.Res
import org.churchpresenter.strings.generated.resources.simple_editor_help
import org.churchpresenter.strings.generated.resources.simple_editor_lyrics
import org.churchpresenter.strings.generated.resources.simple_editor_no_slides
import org.churchpresenter.strings.generated.resources.simple_editor_untitled_section
import org.churchpresenter.strings.generated.resources.song_editor_no_preview
import org.churchpresenter.strings.generated.resources.song_editor_slides
import org.churchpresenter.strings.generated.resources.song_editor_words
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing04
import org.churchpresenter.theme.spacing06
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing24
import org.churchpresenter.theme.keyboardFocusRing
import org.jetbrains.compose.resources.stringResource

/** The lyrics box, for tests to type into. */
const val SIMPLE_LYRICS_TAG = "simple_song_lyrics"

/** Test handles for the stage and the slide cards. */
internal const val SONG_STAGE_TAG = "song_editor_stage"
internal const val SLIDE_CARD_TAG = "song_editor_slide_"

private val LEFT_PANE_WIDTH = 380.dp
private val STAGE_MAX_WIDTH = 1100.dp

/**
 * The editor's body, laid out as EasyWorship's song editor is: on the left the song's Words -- one
 * box, sections headed `[Verse 1]`, `[Chorus]` -- or its Slides, one card each; on the right the
 * slide being worked on, drawn by the projector's own renderer in the song's look.
 *
 * The slide shown follows the caret in Words and the card clicked in Slides, so formatting a song
 * is watching it change on the stage.
 */
@Composable
internal fun SongEditorBody(
    state: SimpleSongState,
    slides: List<LyricSection>,
    isNewSong: Boolean,
    appSettings: AppSettings?,
    modifier: Modifier = Modifier,
) {
    var showSlides by remember { mutableStateOf(false) }
    var selected by remember { mutableIntStateOf(0) }
    val current = selected.coerceIn(0, (slides.size - 1).coerceAtLeast(0))
    Row(modifier) {
        val pane = Modifier.width(LEFT_PANE_WIDTH).fillMaxHeight()
        Column(pane.background(AppTheme.colors.surfaceContainerLow)) {
            PaneTabRow {
                PaneTab(stringResource(Res.string.song_editor_words), !showSlides) { showSlides = false }
                PaneTab(stringResource(Res.string.song_editor_slides), showSlides) { showSlides = true }
            }
            if (showSlides) {
                SlideCards(slides, current, onSelect = { selected = it }, modifier = Modifier.weight(1f))
            } else {
                WordsBox(state, isNewSong, onCaretSlide = { selected = it }, modifier = Modifier.weight(1f))
            }
        }
        VerticalDivider(color = AppTheme.colors.outlineVariant)
        SongStage(state, slides, current, appSettings, Modifier.weight(1f).fillMaxHeight())
    }
}

/** Which slide the caret at [caret] in the simple [text] is on: the slides the text before it makes. */
internal fun slideAtCaret(text: String, caret: Int, title: String, number: String): Int {
    val before = text.substring(0, caret.coerceIn(0, text.length))
    return (lyricSlidesOf(lyricsFromSimpleText(before), title, number).size - 1).coerceAtLeast(0)
}

/** The Words tab: the whole song in one box, with the two rules it follows written above it. */
@Composable
private fun WordsBox(state: SimpleSongState, isNewSong: Boolean, onCaretSlide: (Int) -> Unit, modifier: Modifier) {
    val label = stringResource(Res.string.simple_editor_lyrics)
    var field by remember(state) { mutableStateOf(TextFieldValue(state.lyrics, TextRange(0))) }
    // A switch from the full editor, or a title that rewrites nothing here, keeps the box in step.
    LaunchedEffect(state.lyrics) { if (field.text != state.lyrics) field = field.copy(text = state.lyrics) }
    Column(modifier.padding(spacing12), verticalArrangement = Arrangement.spacedBy(spacing08)) {
        Text(
            stringResource(Res.string.simple_editor_help),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
        )
        val scroll = rememberScrollState()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(AppTheme.colors.surfaceContainerHigh, EditSongCardShape)
                .border(1.dp, AppTheme.colors.outlineVariant, EditSongCardShape),
        ) {
            BasicTextField(
                value = field,
                onValueChange = { next ->
                    field = next
                    if (next.text != state.lyrics) state.editLyrics(next.text, isNewSong)
                    onCaretSlide(slideAtCaret(next.text, next.selection.start, state.title, state.number))
                },
                textStyle = AppTheme.typography.code.copy(
                    color = AppTheme.colors.onSurface,
                ),
                cursorBrush = SolidColor(AppTheme.colors.primary),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(spacing12)
                    .testTag(SIMPLE_LYRICS_TAG)
                    .semantics { contentDescription = label },
            )
            VerticalScrollbar(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                adapter = rememberScrollbarAdapter(scroll),
            )
        }
    }
}

/** The Slides tab: one card per slide, numbered, the one on the stage marked; a click puts it there. */
@Composable
private fun SlideCards(slides: List<LyricSection>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    if (slides.isEmpty()) {
        Text(
            stringResource(Res.string.simple_editor_no_slides),
            style = AppTheme.typography.caption,
            color = AppTheme.colors.onSurfaceVariant,
            modifier = modifier.padding(spacing12),
        )
        return
    }
    val listState = rememberLazyListState()
    val untitled = stringResource(Res.string.simple_editor_untitled_section)
    Box(modifier.padding(start = spacing10, top = spacing10, bottom = spacing10)) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(spacing08),
            modifier = Modifier.padding(end = spacing12),
        ) {
            itemsIndexed(slides) { index, slide ->
                SlideCard(index, slideLabel(slide, untitled), slide.lines, index == selected) { onSelect(index) }
            }
        }
        VerticalScrollbar(
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            adapter = rememberScrollbarAdapter(listState),
        )
    }
}

private fun slideLabel(slide: LyricSection, untitled: String): String {
    val name = slide.header?.let(::sectionLabelOf) ?: untitled
    return if (slide.slideCount > 1) "$name (${slide.slideIndex + 1}/${slide.slideCount})" else name
}

@Composable
private fun SlideCard(index: Int, label: String, lines: List<String>, selected: Boolean, onClick: () -> Unit) {
    val accent = if (selected) AppTheme.colors.primary else AppTheme.colors.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .keyboardFocusRing(AppTheme.shapes.s)
            .clip(AppTheme.shapes.s)
            .background(AppTheme.colors.surface)
            .border(if (selected) 2.dp else 1.dp, accent, AppTheme.shapes.s)
            .clickable(onClickLabel = label, onClick = onClick)
            .testTag(SLIDE_CARD_TAG + index),
    ) {
        Text(
            label,
            style = AppTheme.typography.labelSemiBold,
            color = if (selected) AppTheme.colors.onPrimary else AppTheme.colors.primary,
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) accent else AppTheme.colors.surfaceContainer)
                .padding(horizontal = spacing10, vertical = spacing04),
        )
        Column(Modifier.padding(horizontal = spacing10, vertical = spacing06)) {
            lines.forEach {
                Text(
                    SecondVoice.plain(it),
                    style = AppTheme.typography.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The stage: the slide being worked on, as the full-screen output draws it -- its profile, its
 * background, and this song's look as the bar has it now -- with the song's credits under it.
 */
@Composable
private fun SongStage(
    state: SimpleSongState,
    slides: List<LyricSection>,
    index: Int,
    appSettings: AppSettings?,
    modifier: Modifier,
) {
    Box(
        modifier.background(AppTheme.colors.surfaceContainerHighest).padding(spacing24),
        contentAlignment = Alignment.Center,
    ) {
        val profile = appSettings?.let { previewProfilesOf(it).first }
        if (appSettings == null || profile == null || slides.isEmpty()) {
            Text(
                stringResource(Res.string.song_editor_no_preview),
                style = AppTheme.typography.body,
                color = AppTheme.colors.onSurfaceVariant,
            )
            return@Box
        }
        val settings = remember(appSettings, profile) {
            appSettings.resolvedFor(profile).withSongDisplayMode(Constants.SONG_DISPLAY_MODE_VERSE)
        }
        val output = remember(appSettings) { previewOutputSize(appSettings) }
        val shown = remember(slides, state.look) { slides.map { it.copy(textOverrides = state.look) } }
        Column(
            modifier = Modifier.widthIn(max = STAGE_MAX_WIDTH).fillMaxWidth().testTag(SONG_STAGE_TAG),
            verticalArrangement = Arrangement.spacedBy(spacing06),
        ) {
            OutputPreview(settings, output, shown, CaretSlide(shown, index, 0), lowerThird = false)
            val credit = listOf(state.title, state.author).filter { it.isNotBlank() }.joinToString(" - ")
            if (credit.isNotBlank()) {
                Text(credit, style = AppTheme.typography.labelSemiBold)
            }
        }
    }
}
