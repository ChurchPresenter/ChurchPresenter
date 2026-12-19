package org.churchpresenter.songs

import org.churchpresenter.strings.generated.resources.timer_step_decrease
import org.churchpresenter.strings.generated.resources.timer_step_increase
import org.churchpresenter.hosanna.composables.model.NumberFieldActions
import org.churchpresenter.hosanna.composables.model.NumberRange
import org.churchpresenter.hosanna.composables.field.NumberField
import org.churchpresenter.hosanna.composables.model.MenuEntry
import org.churchpresenter.hosanna.composables.field.Dropdown
import org.churchpresenter.theme.AppTheme
import org.churchpresenter.theme.spacing08
import org.churchpresenter.theme.spacing10
import org.churchpresenter.theme.spacing12
import org.churchpresenter.theme.spacing16
import org.churchpresenter.hosanna.composables.field.TextField
import org.churchpresenter.hosanna.composables.model.IconButtonSize
import org.churchpresenter.hosanna.composables.model.ButtonHierarchy
import org.churchpresenter.hosanna.composables.button.IconButton
import androidx.compose.foundation.background
import org.churchpresenter.sharedui.guide.GuideTargets
import org.churchpresenter.sharedui.guide.guideTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import org.churchpresenter.hosanna.composables.text.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.churchpresenter.strings.generated.resources.Res
import androidx.compose.ui.platform.testTag
import org.churchpresenter.sharedui.composables.tabMovesFocus
import org.churchpresenter.strings.generated.resources.song_comments
import org.churchpresenter.strings.generated.resources.song_comments_placeholder
import org.churchpresenter.strings.generated.resources.author
import org.churchpresenter.strings.generated.resources.cancel
import org.churchpresenter.strings.generated.resources.ccli_number
import org.churchpresenter.strings.generated.resources.composer
import org.churchpresenter.strings.generated.resources.duplicate_song_error
import org.churchpresenter.strings.generated.resources.song_book
import org.churchpresenter.strings.generated.resources.song_book_new
import org.churchpresenter.strings.generated.resources.song_book_none
import org.churchpresenter.strings.generated.resources.song_capo
import org.churchpresenter.strings.generated.resources.song_alias
import org.churchpresenter.strings.generated.resources.song_number
import org.churchpresenter.strings.generated.resources.song_tempo
import org.churchpresenter.strings.generated.resources.tune
import org.churchpresenter.theme.DefaultAppShapes
import org.jetbrains.compose.resources.stringResource

internal val EditSongCardShape = DefaultAppShapes.row

/**
 * The editor's metadata: two dense rows of labelled cards -- the titles and song book, then the
 * number, credits and, when [tuning] is given, capo and tempo -- and the duplicate-song warning.
 */
@Composable
internal fun EditSongMetadata(
    state: EditSongState,
    names: List<String>,
    tuning: EditSongTuning?,
    songbooks: List<String>,
    isVisible: Boolean,
    isDuplicate: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.colors.surfaceContainerLow)
            .padding(horizontal = spacing16, vertical = spacing12),
        verticalArrangement = Arrangement.spacedBy(spacing08)
    ) {
        EditSongTitleRow(state, names, songbooks, isVisible)
        EditSongDetailsRow(state, tuning)
        if (isDuplicate) {
            Text(
                text = stringResource(Res.string.duplicate_song_error),
                color = AppTheme.colors.error,
                style = AppTheme.typography.caption,
            )
        }
    }
}

@Composable
private fun EditSongTitleRow(
    state: EditSongState,
    names: List<String>,
    songbooks: List<String>,
    isVisible: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        FieldCard(
            label = primaryTitleLabel(names[0].trim()),
            value = state.title,
            onValueChange = { state.editTitle(it) },
            weight = 2.4f,
            emphasis = true,
        )
        // Every language that has a pane gets its own card, rather than one card following the
        // open pane: a song's titles are read together -- checking that the four languages are the
        // same song is the point of having them -- and a card that swaps its contents as the lyrics
        // pane changes shows one and hides the rest. A monolingual song still draws the single
        // Secondary card it always did, since it has exactly one pane.
        repeat(state.visibleTranslations) { slot ->
            FieldCard(
                label = translationTitleLabel(slot, state.languageName(slot, names)),
                value = state.translations[slot].title,
                onValueChange = { value -> state.editTranslationTitle(slot, value) },
                weight = 1f,
            )
        }
        SongbookCard(
            songbook = state.songbook,
            songbooks = songbooks,
            isVisible = isVisible,
            originalSongbook = state.originalSongbook,
            onSongbookChange = { state.songbook = it },
            weight = 1f,
            modifier = Modifier.guideTarget(GuideTargets.SONG_SONGBOOK),
        )
    }
}

@Composable
private fun EditSongDetailsRow(state: EditSongState, tuning: EditSongTuning?) {
    Row(horizontalArrangement = Arrangement.spacedBy(spacing08)) {
        FieldCard(
            label = stringResource(Res.string.song_number),
            value = state.number,
            onValueChange = { v -> if (v.all { it.isDigit() }) state.number = v },
            weight = 0.8f,
            modifier = Modifier.guideTarget(GuideTargets.SONG_NUMBER),
        )
        FieldCard(
            label = stringResource(Res.string.song_alias),
            value = state.alias,
            onValueChange = { state.alias = it },
            weight = 0.8f,
        )
        FieldCard(
            label = stringResource(Res.string.author),
            value = state.author,
            onValueChange = { state.author = it },
            weight = 1.6f,
            modifier = Modifier.guideTarget(GuideTargets.SONG_AUTHOR),
        )
        FieldCard(
            label = stringResource(Res.string.composer),
            value = state.composer,
            onValueChange = { state.composer = it },
            weight = 1.6f,
            modifier = Modifier.guideTarget(GuideTargets.SONG_COMPOSER),
        )
        FieldCard(
            label = stringResource(Res.string.ccli_number),
            value = state.ccli,
            onValueChange = { state.ccli = it },
            weight = 1f,
            modifier = Modifier.guideTarget(GuideTargets.SONG_CCLI),
        )
        FieldCard(
            label = stringResource(Res.string.tune),
            value = state.tune,
            onValueChange = { state.tune = it },
            weight = 0.8f,
            modifier = Modifier.guideTarget(GuideTargets.SONG_TUNE),
        )
        if (tuning != null) {
            val capoLabel = stringResource(Res.string.song_capo)
            NumberField(
                value = tuning.capo.toDoubleOrNull() ?: 0.0,
                onValueChange = { tuning.editCapo(tuningText(it)) },
                // Written out: Wick's catalog reads a tagged control's label from its own call.
                label = stringResource(Res.string.song_capo),
                range = NumberRange(0.0, MAX_CAPO.toDouble()),
                actions = stepActions(capoLabel),
                modifier = Modifier.weight(CAPO_WEIGHT).guideTarget(GuideTargets.SONG_CAPO),
            )
            val tempoLabel = stringResource(Res.string.song_tempo)
            NumberField(
                value = tuning.bpm.toDoubleOrNull() ?: 0.0,
                onValueChange = { tuning.editBpm(tuningText(it)) },
                label = stringResource(Res.string.song_tempo),
                range = NumberRange(0.0, MAX_BPM.toDouble()),
                actions = stepActions(tempoLabel),
                modifier = Modifier.weight(TEMPO_WEIGHT).guideTarget(GuideTargets.SONG_TEMPO),
            )
        }
    }
}

/**
 * The one type style every metadata card's value is set in.
 *
 * The line height is stated rather than inherited because the cards sit in a single row and are
 * read across: a value inheriting a taller line box than its neighbours — which is what happens
 * when a card puts its value next to an icon or a unit — sits visibly off the line they share.
 */
@Composable
internal fun fieldValueStyle(emphasis: Boolean = false): TextStyle = AppTheme.typography.body.copy(
    color = AppTheme.colors.onSurface,
    // One size for every card, emphasis carried by the weight alone. The song title used to be set
    // two points larger, and it shares its row with up to three translation titles and the song
    // book -- five cards where there used to be three, and the largest text in the narrowest space.
    fontSize = AppTheme.typography.body.fontSize,
    fontWeight = if (emphasis) FontWeight.SemiBold else FontWeight.Normal,
    lineHeight = 19.sp,
)

/** The tiny uppercase caption that names a metadata card. */
@Composable
internal fun CardLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = AppTheme.typography.micro.fontSize,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.0.sp,
        color = AppTheme.colors.onSurfaceVariant,
        maxLines = 1,
    )
}

/** A metadata field: its caption above, its value typed straight into the card. */
@Composable
internal fun RowScope.FieldCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    weight: Float,
    emphasis: Boolean = false,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.weight(weight),
        label = label,
        textStyle = if (emphasis) AppTheme.typography.bodyStrong else null,
    )
}

/**
 * The song's comments, the full width under the editor: for the team, never presented. Up to
 * three lines show; Tab leaves the field rather than typing into it.
 */
@Composable
internal fun EditSongComments(notes: String, onNotesChange: (String) -> Unit) {
    TextField(
        value = notes,
        onValueChange = onNotesChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing16, vertical = spacing10)
            .tabMovesFocus(),
        inputModifier = Modifier.testTag(EDIT_SONG_NOTES_TAG),
        label = stringResource(Res.string.song_comments),
        placeholder = stringResource(Res.string.song_comments_placeholder),
        multiline = true,
    )
}

/** How many lines of comments the editor shows before the field scrolls. */

/** The editor's comments field. */
const val EDIT_SONG_NOTES_TAG = "editSongNotes"

/** The dropdown's key for naming a new book; no folder can be called this. */
private const val NEW_SONGBOOK_KEY = "//new"

/**
 * The song book card: the one metadata field that picks from what already exists rather than
 * accepting free text, with an escape hatch for naming a new book. *No song book* is always offered
 * first: the song is kept at the top of the songs folder, where imported songs already sit, so a
 * library with no song book folders can still take a new song.
 */
@Composable
internal fun RowScope.SongbookCard(
    songbook: String,
    songbooks: List<String>,
    isVisible: Boolean,
    originalSongbook: String,
    onSongbookChange: (String) -> Unit,
    weight: Float,
    modifier: Modifier = Modifier,
) {
    var isAddingNew by remember(isVisible) { mutableStateOf(false) }

    if (isAddingNew) {
        TextField(
            value = songbook,
            onValueChange = onSongbookChange,
            modifier = modifier.weight(weight),
            label = stringResource(Res.string.song_book),
            trailing = {
                IconButton(
                    icon = Icons.Default.Close,
                    contentDescription = stringResource(Res.string.cancel),
                    onClick = { onSongbookChange(originalSongbook); isAddingNew = false },
                    size = IconButtonSize.Compact,
                    hierarchy = ButtonHierarchy.Tertiary,
                )
            },
        )
    } else {
        val none = stringResource(Res.string.song_book_none)
        // The library lists its top-level songs as "/"; here that is the entry above.
        val books = songbooks.filter { it.isNotBlank() && it != ROOT_SONGBOOK }
        val listed = listOf("" to none) + books.map { it to it }
        // A book the library does not list yet -- one just named -- is still the field's value.
        val extra = if (songbook.isBlank() || songbook in books) emptyList() else listOf(songbook to songbook)
        Dropdown(
            entries = (listed + extra).map { MenuEntry.Item(key = it.first, label = it.second) } +
                MenuEntry.Divider +
                MenuEntry.Item(key = NEW_SONGBOOK_KEY, label = stringResource(Res.string.song_book_new)),
            selectedKey = songbook.ifBlank { "" },
            onSelect = { picked ->
                if (picked == NEW_SONGBOOK_KEY) {
                    onSongbookChange("")
                    isAddingNew = true
                } else {
                    onSongbookChange(picked)
                }
            },
            modifier = modifier.weight(weight),
            label = stringResource(Res.string.song_book),
        )
    }
}

/** Capo's and Tempo's shares of the metadata row, as their cards had. */
private const val CAPO_WEIGHT = 0.8f
private const val TEMPO_WEIGHT = 0.9f

/** A tuning number as the edit buffer holds it: blank for 0, which is the off value. */
private fun tuningText(value: Double): String = value.toInt().takeIf { it > 0 }?.toString().orEmpty()

/** The arrows' screen-reader names: `Increase Capo`. */
@Composable
private fun stepActions(label: String) = NumberFieldActions(
    increase = stringResource(Res.string.timer_step_increase, label),
    decrease = stringResource(Res.string.timer_step_decrease, label),
)
