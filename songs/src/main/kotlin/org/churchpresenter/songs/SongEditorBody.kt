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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.churchpresenter.core.models.songs.LyricSection
import org.churchpresenter.settings.AppSettings
import org.churchpresenter.sharedui.composables.PaneTab
import org.churchpresenter.sharedui.composables.PaneTabRow
import org.churchpresenter.settings.resolvedFor
import org.churchpresenter.settings.utils.Constants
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
import org.churchpresenter.theme.AppShape
import org.jetbrains.compose.resources.stringResource

/** The lyrics box, for tests to type into. */
const val SIMPLE_LYRICS_TAG = "simple_song_lyrics"

/** Test handles for the stage and the slide cards. */
internal const val SONG_STAGE_TAG = "song_editor_stage"
internal const val SLIDE_CARD_TAG = "song_editor_slide_"

private val LEFT_PANE_WIDTH = 380.dp
private val STAGE_MAX_WIDTH = 1100.dp
private val CardShape = AppShape(6.dp)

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
        Column(pane.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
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
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
    Column(modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(Res.string.simple_editor_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val scroll = rememberScrollState()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, EditSongCardShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, EditSongCardShape),
        ) {
            BasicTextField(
                value = field,
                onValueChange = { next ->
                    field = next
                    if (next.text != state.lyrics) state.editLyrics(next.text, isNewSong)
                    onCaretSlide(slideAtCaret(next.text, next.selection.start, state.title, state.number))
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(12.dp)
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
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(12.dp),
        )
        return
    }
    val listState = rememberLazyListState()
    val untitled = stringResource(Res.string.simple_editor_untitled_section)
    Box(modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp)) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(end = 14.dp),
        ) {
            itemsIndexed(slides) { index, slide ->
                SlideCard(index + 1, slideLabel(slide, untitled), slide.lines, index == selected) { onSelect(index) }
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
private fun SlideCard(position: Int, label: String, lines: List<String>, selected: Boolean, onClick: () -> Unit) {
    val accent = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, CardShape)
            .border(if (selected) 2.dp else 1.dp, accent, CardShape)
            .clickable(onClickLabel = label, onClick = onClick)
            .testTag(SLIDE_CARD_TAG + (position - 1)),
    ) {
        Text(
            "$position  $label",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) accent else MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            lines.forEach {
                Text(
                    SecondVoice.plain(it),
                    style = MaterialTheme.typography.bodySmall,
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
        modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        val profile = appSettings?.let { previewProfilesOf(it).first }
        if (appSettings == null || profile == null || slides.isEmpty()) {
            Text(
                stringResource(Res.string.song_editor_no_preview),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutputPreview(settings, output, shown, CaretSlide(shown, index, 0), lowerThird = false)
            val credit = listOf(state.title, state.author).filter { it.isNotBlank() }.joinToString(" - ")
            if (credit.isNotBlank()) {
                Text(credit, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
